package kg.compumarket.store.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import kg.compumarket.store.model.Customer;
import kg.compumarket.store.model.OrderItem;
import kg.compumarket.store.model.Product;
import kg.compumarket.store.model.StoreOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** PostgreSQL-реализация контракта StoreRepository на базе Spring JdbcTemplate. */
@Repository
public class JdbcStoreRepository implements StoreRepository {
    private static final String PRODUCT_COLUMNS =
            "id,name,category,price,image,stock,badge,discount_percent,power_w";
    private static final String CUSTOMER_COLUMNS = "id,name,phone,role";

    private final JdbcTemplate db;

    public JdbcStoreRepository(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    public void seedAdministrator(String name, String phone) {
        db.update("INSERT INTO customers(name,phone,role) VALUES(?,?,'ADMIN') "
                + "ON CONFLICT(phone) DO UPDATE SET name=EXCLUDED.name, role='ADMIN'", name, phone);
    }

    @Override
    public void seedProductIfImageMissing(Product product) {
        db.update("INSERT INTO products(name,category,price,image,stock,badge,discount_percent,power_w) "
                        + "SELECT ?,?,?,?,?,?,?,? WHERE NOT EXISTS (SELECT 1 FROM products WHERE image=?)",
                product.name(), product.category(), product.price(), safeImage(product.image()),
                product.stock(), product.badge(), product.discountPercent(), product.powerW(), safeImage(product.image()));
        if (product.powerW() > 0) {
            db.update("UPDATE products SET power_w=? WHERE image=? AND category=? AND power_w=0",
                    product.powerW(), safeImage(product.image()), product.category());
        }
    }

    @Override
    public List<Product> findActiveProducts(String category, String query) {
        StringBuilder sql = new StringBuilder("SELECT ").append(PRODUCT_COLUMNS)
                .append(" FROM products WHERE active=true");
        if (category != null && !category.isBlank()) {
            sql.append(" AND category=?");
            return db.query(sql + " ORDER BY id", this::mapProduct, category);
        }
        if (query != null && !query.isBlank()) {
            sql.append(" AND name ILIKE ?");
            return db.query(sql + " ORDER BY id", this::mapProduct, "%" + query + "%");
        }
        return db.query(sql + " ORDER BY id", this::mapProduct);
    }

    @Override
    public void registerCustomer(String name, String phone) {
        db.update("INSERT INTO customers(name,phone) VALUES(?,?) "
                + "ON CONFLICT(phone) DO UPDATE SET name=EXCLUDED.name "
                + "WHERE customers.role='CUSTOMER'", name, phone);
    }

    @Override
    public Optional<Customer> findCustomerByPhone(String phone) {
        return db.query("SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE phone=?",
                (rs, row) -> new Customer(rs.getLong("id"), rs.getString("name"),
                        rs.getString("phone"), rs.getString("role")), phone).stream().findFirst();
    }

    @Override
    public Optional<Customer> findCustomerByPhoneAndRole(String phone, String role) {
        return db.query("SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE phone=? AND role=?",
                (rs, row) -> new Customer(rs.getLong("id"), rs.getString("name"),
                        rs.getString("phone"), rs.getString("role")), phone, role).stream().findFirst();
    }

    @Override
    public Optional<Product> lockActiveProduct(long id) {
        return db.query("SELECT " + PRODUCT_COLUMNS
                        + " FROM products WHERE id=? AND active=true FOR UPDATE",
                this::mapProduct, id).stream().findFirst();
    }

    @Override
    public long createOrder(StoreOrder order) {
        Long id = db.queryForObject("INSERT INTO orders(customer_id,total,payment_method,fulfillment_method,delivery_address,latitude,longitude) "
                        + "VALUES(?,?,?,?,?,?,?) RETURNING id", Long.class,
                order.customerId(), order.total(), order.paymentMethod(), order.fulfillmentMethod(),
                order.address(), order.latitude(), order.longitude());
        if (id == null) throw new IllegalStateException("PostgreSQL не вернул ID созданного заказа");
        return id;
    }

    @Override
    public void addOrderItem(long orderId, OrderItem item) {
        db.update("INSERT INTO order_items(order_id,product_id,product_name,quantity,unit_price) VALUES(?,?,?,?,?)",
                orderId, item.productId(), item.productName(), item.quantity(), item.unitPrice());
    }

    @Override
    public void decreaseProductStock(long productId, int quantity) {
        db.update("UPDATE products SET stock=stock-? WHERE id=?", quantity, productId);
    }

    @Override
    public List<Map<String, Object>> findCustomerOrders(long customerId) {
        return db.queryForList("SELECT id,total,payment_method,fulfillment_method,status,delivery_address,created_at "
                + "FROM orders WHERE customer_id=? ORDER BY created_at DESC", customerId);
    }

    @Override
    public List<Map<String, Object>> findOrderItems(long orderId) {
        return db.queryForList("SELECT product_name,quantity,unit_price FROM order_items WHERE order_id=? ORDER BY id",
                orderId);
    }

    @Override
    public Map<String, Object> findAdminOverview() {
        return db.queryForMap("SELECT (SELECT count(*) FROM products WHERE active) AS products,"
                + "(SELECT count(*) FROM customers WHERE role='CUSTOMER') AS customers,"
                + "(SELECT count(*) FROM orders) AS orders,"
                + "(SELECT COALESCE(sum(total),0) FROM orders WHERE status<>'CANCELLED') AS revenue,"
                + "(SELECT count(*) FROM orders WHERE status='NEW') AS pending,"
                + "(SELECT count(*) FROM products WHERE active AND stock<3) AS low_stock,"
                + "(SELECT count(*) FROM products WHERE active AND stock=0) AS out_of_stock");
    }

    @Override
    public List<Map<String, Object>> findTopProducts() {
        return db.queryForList("SELECT oi.product_id AS id,oi.product_name AS name,SUM(oi.quantity) AS units_sold,"
                + "SUM(oi.quantity*oi.unit_price) AS revenue FROM order_items oi JOIN orders o ON o.id=oi.order_id "
                + "WHERE o.status<>'CANCELLED' GROUP BY oi.product_id,oi.product_name "
                + "ORDER BY units_sold DESC,revenue DESC LIMIT 8");
    }

    @Override
    public List<Map<String, Object>> findSlowProducts() {
        return db.queryForList("SELECT p.id,p.name,COALESCE(SUM(oi.quantity) FILTER (WHERE o.status<>'CANCELLED'),0) AS units_sold "
                + "FROM products p LEFT JOIN order_items oi ON oi.product_id=p.id "
                + "LEFT JOIN orders o ON o.id=oi.order_id WHERE p.active GROUP BY p.id,p.name "
                + "ORDER BY units_sold ASC,p.name LIMIT 8");
    }

    @Override
    public List<Map<String, Object>> findLowStockProducts() {
        return db.queryForList("SELECT id,name,category,stock FROM products WHERE active AND stock<3 ORDER BY stock,id");
    }

    @Override
    public List<Map<String, Object>> findTopCategories() {
        return db.queryForList("SELECT p.category,SUM(oi.quantity) AS units_sold,SUM(oi.quantity*oi.unit_price) AS revenue "
                + "FROM order_items oi JOIN orders o ON o.id=oi.order_id JOIN products p ON p.id=oi.product_id "
                + "WHERE o.status<>'CANCELLED' GROUP BY p.category ORDER BY units_sold DESC LIMIT 8");
    }

    @Override
    public List<Map<String, Object>> findAdminOrders() {
        return db.queryForList("SELECT o.id,o.total,o.payment_method,o.fulfillment_method,o.status,"
                + "o.delivery_address,o.created_at,c.name,c.phone FROM orders o "
                + "JOIN customers c ON c.id=o.customer_id ORDER BY o.created_at DESC");
    }

    @Override
    public boolean updateOrderStatus(long id, String status) {
        return db.update("UPDATE orders SET status=? WHERE id=?", status, id) > 0;
    }

    @Override
    public long createProduct(Product product) {
        Long id = db.queryForObject("INSERT INTO products(name,category,price,image,stock,badge,discount_percent,power_w) "
                        + "VALUES(?,?,?,?,?,?,?,?) RETURNING id", Long.class, product.name().trim(),
                product.category(), product.price(), safeImage(product.image()), product.stock(),
                product.badge(), product.discountPercent(), product.powerW());
        if (id == null) throw new IllegalStateException("PostgreSQL не вернул ID созданного товара");
        return id;
    }

    @Override
    public boolean updateProduct(long id, Product product) {
        return db.update("UPDATE products SET name=?,category=?,price=?,image=?,stock=?,badge=?,discount_percent=?,power_w=?,active=true WHERE id=?",
                product.name().trim(), product.category(), product.price(), safeImage(product.image()),
                product.stock(), product.badge(), product.discountPercent(), product.powerW(), id) > 0;
    }

    @Override
    public boolean removeProduct(long id) {
        return db.update("UPDATE products SET active=false WHERE id=?", id) > 0;
    }

    private Product mapProduct(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new Product(rs.getLong("id"), rs.getString("name"), rs.getString("category"),
                rs.getLong("price"), rs.getString("image"), rs.getInt("stock"),
                rs.getString("badge"), rs.getInt("discount_percent"), rs.getInt("power_w"));
    }

    private static String safeImage(String image) {
        return image == null ? "" : image.trim();
    }
}
