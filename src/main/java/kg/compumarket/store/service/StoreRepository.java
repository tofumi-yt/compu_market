package kg.compumarket.store.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import kg.compumarket.store.model.Customer;
import kg.compumarket.store.model.OrderItem;
import kg.compumarket.store.model.Product;
import kg.compumarket.store.model.StoreOrder;

/** Контракт операций хранения магазина */
public interface StoreRepository {
    void seedAdministrator(String name, String phone);
    void seedProductIfImageMissing(Product product);
    List<Product> findActiveProducts(String category, String query);
    void registerCustomer(String name, String phone);
    Optional<Customer> findCustomerByPhone(String phone);
    Optional<Customer> findCustomerByPhoneAndRole(String phone, String role);
    Optional<Product> lockActiveProduct(long id);
    long createOrder(StoreOrder order);
    void addOrderItem(long orderId, OrderItem item);
    void decreaseProductStock(long productId, int quantity);
    List<Map<String, Object>> findCustomerOrders(long customerId);
    List<Map<String, Object>> findOrderItems(long orderId);
    Map<String, Object> findAdminOverview();
    List<Map<String, Object>> findTopProducts();
    List<Map<String, Object>> findSlowProducts();
    List<Map<String, Object>> findLowStockProducts();
    List<Map<String, Object>> findTopCategories();
    List<Map<String, Object>> findAdminOrders();
    boolean updateOrderStatus(long id, String status);
    long createProduct(Product product);
    boolean updateProduct(long id, Product product);
    boolean removeProduct(long id);
}
