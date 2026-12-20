package kg.compumarket.store.service;

import java.util.ArrayList;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Stream;
import java.util.List;
import java.util.Map;
import kg.compumarket.store.model.Customer;
import kg.compumarket.store.model.OrderItem;
import kg.compumarket.store.model.Product;
import kg.compumarket.store.model.StoreOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Бизнес-правила магазина */
@Service
public class StoreService {
    private static final List<String> CATEGORIES = List.of(
            "processor", "videocard", "cooler", "memory", "ssd", "hdd",
            "motherboard", "case", "power_supply", "keyboard", "mouse", "headset", "monitor", "webcam");

    private final StoreRepository repository;
    private final String adminPhone;
    private final String adminName;
    private final Path imageFolder;
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp", "gif");

    public StoreService(StoreRepository repository,
                        @Value("${store.admin.phone}") String adminPhone,
                        @Value("${store.admin.name}") String adminName,
                        @Value("${store.image-folder:${user.home}/Pictures/final_project}") String imageFolder) {
        this.repository = repository;
        this.adminPhone = normalizePhone(adminPhone);
        this.adminName = adminName;
        this.imageFolder = Path.of(imageFolder).toAbsolutePath().normalize();
    }

    public List<Product> findProducts(String category, String query) {
        return repository.findActiveProducts(category, query);
    }

    public Customer register(String name, String phoneInput) {
        validateIdentity(name, phoneInput);
        String phone = normalizePhone(phoneInput);
        if (phone.equals(adminPhone)) throw bad("Этот номер зарезервирован для администратора");
        repository.registerCustomer(name.trim(), phone);
        return findCustomer(phone);
    }

    public Customer authenticate(String name, String phoneInput) {
        String phone = normalizePhone(phoneInput);
        if (name != null && !name.isBlank() && phone.equals(adminPhone)
                && adminName.equalsIgnoreCase(name.trim())) {
            return new Customer(0, adminName, phone, "ADMIN");
        }
        validateIdentity(name, phoneInput);
        Customer customer = repository.findCustomerByPhoneAndRole(phone, "CUSTOMER").orElse(null);
        if (customer == null || !customer.name().equalsIgnoreCase(name.trim())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Проверьте имя и номер телефона");
        }
        return customer;
    }

    public Customer findCustomer(String phone) {
        if (phone == null || phone.isBlank()) return null;
        return repository.findCustomerByPhone(normalizePhone(phone)).orElse(null);
    }

    @Transactional
    public Map<String, Object> placeOrder(Map<Long, Integer> requestedItems, String address,
                                          String paymentMethod, Double latitude, Double longitude,
                                          String fulfillmentMethod, String phone) {
        Customer customer = requireCustomer(phone);
        boolean pickup = "PICKUP".equalsIgnoreCase(fulfillmentMethod);
        if (requestedItems == null || requestedItems.isEmpty()
                || (!pickup && (address == null || address.isBlank()))) {
            throw bad("Добавьте товары и адрес доставки");
        }

        long subtotal = 0;
        List<OrderItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> line : requestedItems.entrySet()) {
            int quantity = line.getValue() == null ? 0 : line.getValue();
            if (quantity < 1 || quantity > 20) {
                throw bad("Количество товара должно быть от 1 до 20");
            }
            Product product = repository.lockActiveProduct(line.getKey())
                    .orElseThrow(() -> bad("Товар больше не доступен"));
            if (product.stock() < quantity) {
                throw bad("Недостаточно товара на складе: " + product.name());
            }
            long price = product.discountedPrice();
            subtotal += price * quantity;
            items.add(new OrderItem(line.getKey(), product.name(), quantity, price));
        }

        long deliveryFee = pickup || subtotal >= 30_000 ? 0 : 300;
        long total = subtotal + deliveryFee;
        String payment = "CARD".equalsIgnoreCase(paymentMethod) ? "CARD" : "CASH";
        String fulfillment = pickup ? "PICKUP" : "DELIVERY";
        String deliveryAddress = pickup ? "Самовывоз — Compu Market" : address.trim();
        StoreOrder order = new StoreOrder(customer.id(), total, payment, fulfillment,
                deliveryAddress, pickup ? null : latitude, pickup ? null : longitude, items);

        long orderId = repository.createOrder(order);
        for (OrderItem item : order.items()) {
            repository.addOrderItem(orderId, item);
            repository.decreaseProductStock(item.productId(), item.quantity());
        }
        return Map.of("id", orderId, "total", total, "status", "NEW",
                "fulfillmentMethod", fulfillment);
    }

    public List<Map<String, Object>> customerOrders(String phone) {
        Customer customer = requireCustomer(phone);
        List<Map<String, Object>> orders = repository.findCustomerOrders(customer.id());
        for (Map<String, Object> order : orders) {
            order.put("items", repository.findOrderItems(((Number) order.get("id")).longValue()));
        }
        return orders;
    }

    public Map<String, Object> adminStats(String phone) {
        requireAdmin(phone);
        Map<String, Object> stats = new java.util.LinkedHashMap<>(repository.findAdminOverview());
        stats.put("top_products", repository.findTopProducts());
        stats.put("slow_products", repository.findSlowProducts());
        stats.put("low_stock_products", repository.findLowStockProducts());
        stats.put("top_categories", repository.findTopCategories());
        return stats;
    }

    public List<Map<String, Object>> adminOrders(String phone) {
        requireAdmin(phone);
        return repository.findAdminOrders();
    }

    public void updateOrderStatus(long id, String status, String phone) {
        requireAdmin(phone);
        if (!List.of("NEW", "CONFIRMED", "ASSEMBLING", "DELIVERING", "COMPLETED", "CANCELLED")
                .contains(status)) throw bad("Неизвестный статус заказа");
        if (!repository.updateOrderStatus(id, status)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Заказ не найден");
        }
    }

    public List<Map<String, String>> productImages(String category, String phone) {
        requireAdmin(phone);
        String folder = imageCategoryFolder(category);
        Path directory = imageFolder.resolve(folder).normalize();
        if (!directory.startsWith(imageFolder) || !Files.isDirectory(directory)) return List.of();
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> IMAGE_EXTENSIONS.contains(extension(file)))
                    .sorted(Comparator.comparing(file -> file.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .map(file -> Map.of("name", file.getFileName().toString(),
                            "image", "/api/product-images/" + folder + "/" + file.getFileName()))
                    .toList();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Не удалось прочитать папку изображений", e);
        }
    }

    public Path productImage(String category, String filename) {
        String folder = imageCategoryFolder(category);
        if (filename == null || filename.isBlank() || filename.contains("/") || filename.contains("\\")
                || !IMAGE_EXTENSIONS.contains(extension(Path.of(filename)))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Изображение не найдено");
        }
        Path directory = imageFolder.resolve(folder).normalize();
        Path file = directory.resolve(filename).normalize();
        if (!file.startsWith(directory) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Изображение не найдено");
        }
        return file;
    }

    private static String imageCategoryFolder(String category) {
        if (category == null || !CATEGORIES.contains(category)) {
            throw bad("Неизвестная категория изображения");
        }
        return category.equals("ssd") || category.equals("hdd") ? "storage" : category;
    }

    private static String extension(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT);
    }

    public long createProduct(Product product, String phone) {
        requireAdmin(phone);
        validateProduct(product);
        return repository.createProduct(product);
    }

    public void updateProduct(long id, Product product, String phone) {
        requireAdmin(phone);
        validateProduct(product);
        if (!repository.updateProduct(id, product)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Товар не найден");
        }
    }

    public void removeProduct(long id, String phone) {
        requireAdmin(phone);
        if (!repository.removeProduct(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Товар не найден");
        }
    }

    private Customer requireCustomer(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Войдите в аккаунт");
        }
        Customer customer = findCustomer(phone);
        if (customer == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Войдите в аккаунт");
        return customer;
    }

    private Customer requireAdmin(String phone) {
        Customer customer = requireCustomer(phone);
        if (!customer.isAdmin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Доступ только для администратора");
        }
        return customer;
    }

    private static void validateIdentity(String name, String phone) {
        if (name == null || name.isBlank() || normalizePhone(phone).length() < 10) {
            throw bad("Укажите имя и корректный номер телефона");
        }
    }

    private static void validateProduct(Product product) {
        if (product == null || product.name() == null || product.name().isBlank()) {
            throw bad("Введите название товара");
        }
        if (!CATEGORIES.contains(product.category())) throw bad("Выберите категорию товара");
        if (product.price() < 1) throw bad("Укажите цену больше нуля");
        if (product.stock() < 0) throw bad("Остаток не может быть отрицательным");
        if (product.discountPercent() < 0 || product.discountPercent() > 99) {
            throw bad("Скидка должна быть от 0 до 99 процентов");
        }
        if (product.hasPowerSpecification() && product.powerW() < 1) {
            throw bad("Укажи мощность в ваттах для этого товара");
        }
    }

    private static String normalizePhone(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
