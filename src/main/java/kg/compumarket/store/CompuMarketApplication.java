package kg.compumarket.store;

import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import kg.compumarket.store.model.Product;
import kg.compumarket.store.service.StoreRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;

@SpringBootApplication
public class CompuMarketApplication {
    public static void main(String[] args) {
        SpringApplication.run(CompuMarketApplication.class, args);
    }

    @Bean
    CommandLineRunner seed(StoreRepository repository,
                           @Value("${store.admin.phone}") String phone,
                           @Value("${store.admin.name}") String name) {
        return args -> {
            repository.seedAdministrator(name, phone);
            seedBuiltInCatalog(repository);
            seedJsonCatalog(repository);
        };
    }

    private static void seedBuiltInCatalog(StoreRepository repository) {
        String[][] catalog = {
                {"AMD Ryzen 5 5600", "processor", "13990", "processor/AMD Ryzen 5 5600.webp", "Хит", "65"},
                {"AMD Ryzen 5 7500F", "processor", "18990", "processor/AMD Ryzen 5 7500F.jpg", "AM5", "65"},
                {"Intel Core i5 12400", "processor", "17990", "processor/Intel Core i5 12400.webp", "Хит", "65"},
                {"AMD Ryzen 9 9950X", "processor", "64990", "processor/AMD Ryzen 9 9950x.webp", "PRO", "170"},
                {"NVIDIA GeForce RTX 5060 8GB", "videocard", "36990", "videocard/NVIDIA RTX 5060 8 GB.jpg", "Новинка", "145"},
                {"NVIDIA GeForce RTX 5080 16GB", "videocard", "124990", "videocard/NVIDIA RTX 5080 16 GB.webp", "Мощная", "360"},
                {"AMD Radeon RX 9060 XT 16GB", "videocard", "49990", "videocard/AMD RX 9060 XT 16 GB.webp", "16 GB", "160"},
                {"NVIDIA RTX 3090 24GB", "videocard", "89990", "videocard/NVIDIA RTX 3090 24 GB.webp", "24 GB", "350"},
                {"Deepcool GAMMAXX 400", "cooler", "3490", "cooler/Deepcool gamax 400.webp", "Тихая"},
                {"Deepcool WaterGlass 360", "cooler", "11490", "cooler/Deepcool WaterGlass 360.webp", "360 мм"},
                {"Aerocool WaterPro 360", "cooler", "9990", "cooler/Aerocool Waterpro 360.jpg", "СЖО"},
                {"Kingston Fury 16GB DDR4", "memory", "4990", "memory/Kingston FURY 16 GB.webp", "DDR4"},
                {"G.Skill 32GB (2×16) DDR5", "memory", "10990", "memory/GSKILL 2x16 GB.jpeg", "DDR5"},
                {"Kingston Fury 32GB (2×16)", "memory", "9990", "memory/Kingstion FURY 2x16 GB.webp", "Хит"},
                {"Gigabyte SSD 1TB NVMe", "ssd", "6990", "storage/GIGABYTE ssd 1 TB.webp", "NVMe"},
                {"Crucial SSD 512GB", "ssd", "3990", "storage/Crucial ssd 512 GB.jpg", "SSD"},
                {"WD Green SSD 2TB", "ssd", "11990", "storage/WD Green ssd 2 TB.webp", "2 TB"},
                {"Toshiba P300 2TB", "hdd", "6990", "storage/Toshiba P300 2 TB.jpg", "HDD"},
                {"MSI PRO ATX", "motherboard", "11990", "motherboard/MSI Pro ATX.webp", "AM5"},
                {"ASUS TUF ITX", "motherboard", "15990", "motherboard/AsRock TUF ITX.jpg", "Компактная"},
                {"MSI Gaming ATX", "motherboard", "21990", "motherboard/MSI Gaming ATX.png", "Gaming"},
                {"Aerocool Super Gaming", "case", "8990", "case/Aerocool Super Gaming.webp", "ARGB"},
                {"Aerocool Wood", "case", "10990", "case/Aerocool Wood.webp", "Дизайн"},
                {"Deepcool Matrexx 3D", "case", "6490", "case/Deepcool Matrex 3D.webp", "Стекло"},
                {"Logitech G Pro X", "keyboard", "8990", "keyboard/Logitech Gaming mini.webp", "Игровая"},
                {"A4Tech Bloody Mini", "keyboard", "5990", "keyboard/A4Tech Bloody mini.jpg", "Механическая"},
                {"Logitech Office", "keyboard", "2990", "keyboard/Logitech Office.webp", "Бесшумная"},
                {"Logitech Gaming Mouse", "mouse", "5490", "mouse/Logitech Gaming.webp", "Беспроводная"},
                {"MSI Advanced Gaming", "mouse", "3990", "mouse/MSI Advanced Gaming.webp", "Gaming"},
                {"Logitech Ergo", "mouse", "4490", "mouse/Logitech Ergo.webp", "Эргономичная"},
                {"HyperX Cloud", "headset", "7990", "headset/HyperX Cloud.webp", "Игровая"},
                {"Logitech G321", "headset", "5990", "headset/Logitech G321.webp", "7.1"},
                {"Razer DeathHead", "headset", "9990", "headset/RAZER Deathhead.webp", "Pro"},
                {"AOC Gaming QHD 27″", "monitor", "24990", "monitor/AOC Gaming QHD.webp", "165 Гц"},
                {"ASUS UltraWide 4K", "monitor", "59990", "monitor/Asus Ultra Wide 4K.webp", "4K"},
                {"Philips Home FHD", "monitor", "13990", "monitor/Philips Home FHD.jpg", "Full HD"},
                {"Razer Kiyo 4K", "webcam", "11990", "webcam/RAZER KIYO webcam 4K.jpg", "4K"},
                {"Logitech Webcam FHD", "webcam", "5990", "webcam/Logitech webcam FHD.jpg", "1080p"}
        };
        for (String[] item : catalog) {
            int powerW = item.length > 5 ? Integer.parseInt(item[5]) : 0;
            repository.seedProductIfImageMissing(new Product(0, item[0], item[1],
                    Long.parseLong(item[2]), item[3], 8, item[4], 0, powerW));
        }
    }

    private static void seedJsonCatalog(StoreRepository repository) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TypeReference<List<Map<String, Object>>> type = new TypeReference<>() { };
        try (var input = new ClassPathResource("static/catalog.json").getInputStream()) {
            for (Map<String, Object> row : mapper.readValue(input, type)) {
                repository.seedProductIfImageMissing(new Product(0, String.valueOf(row.get("name")),
                        String.valueOf(row.get("category")), ((Number) row.get("price")).longValue(),
                        String.valueOf(row.getOrDefault("image", "")),
                        ((Number) row.getOrDefault("stock", 0)).intValue(),
                        row.get("badge") == null ? null : String.valueOf(row.get("badge")),
                        ((Number) row.getOrDefault("discountPercent", 0)).intValue(),
                        ((Number) row.getOrDefault("powerW", 0)).intValue()));
            }
        }
    }
}
