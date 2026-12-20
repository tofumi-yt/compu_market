package kg.compumarket.store.model;

public record Product(long id, String name, String category, long price,
                      String image, int stock, String badge, int discountPercent, int powerW) {
    public Product {
        if (price < 0 || stock < 0 || discountPercent < 0 || discountPercent > 99 || powerW < 0) {
            throw new IllegalArgumentException("Некорректные цена, остаток или скидка товара");
        }
    }


    public long discountedPrice() {
        return Math.round(price * (100.0 - discountPercent) / 100.0);
    }

    public boolean isAvailable() {
        return stock > 0;
    }

    public boolean hasDiscount() {
        return discountPercent > 0;
    }


    public boolean hasPowerSpecification() {
        return "processor".equals(category) || "videocard".equals(category)
                || "power_supply".equals(category);
    }
}
