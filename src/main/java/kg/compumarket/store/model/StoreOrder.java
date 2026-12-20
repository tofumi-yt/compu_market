package kg.compumarket.store.model;

import java.util.List;

/** Заказ с типом получения, способом оплаты и сохранённым адресом. */
public record StoreOrder(long customerId, long total, String paymentMethod,
                         String fulfillmentMethod, String address,
                         Double latitude, Double longitude, List<OrderItem> items) {
    public StoreOrder {
        items = List.copyOf(items);
        if (total < 0 || items.isEmpty()) {
            throw new IllegalArgumentException("Заказ должен содержать товары и корректную сумму");
        }
    }

    public long itemsTotal() {
        return items.stream().mapToLong(OrderItem::lineTotal).sum();
    }

    public int itemCount() {
        return items.stream().mapToInt(OrderItem::quantity).sum();
    }
}
