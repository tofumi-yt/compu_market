package kg.compumarket.store.model;

/** Покупатель или администратор, зарегистрированный по имени и телефону. */
public record Customer(long id, String name, String phone, String role) {
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
