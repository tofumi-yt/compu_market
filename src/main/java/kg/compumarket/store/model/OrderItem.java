package kg.compumarket.store.model;

/** Строка заказа фиксирует цену товара на момент оформления. */
public record OrderItem(long productId, String productName, int quantity, long unitPrice) {
    public OrderItem {
        if (quantity < 1 || unitPrice < 0) {
            throw new IllegalArgumentException("В позиции заказа должны быть положительное количество и цена");
        }
    }

    public long lineTotal() {
        return unitPrice * quantity;
    }
}
