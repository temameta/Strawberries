package org.strawberries.productservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.strawberries.productservice.entity.CategoryEntity;
import org.strawberries.productservice.entity.ProductEntity;
import org.strawberries.productservice.repository.CategoryRepository;
import org.strawberries.productservice.repository.ProductRepository;

import java.math.BigDecimal;

/**
 * Наполняет каталог демонстрационными товарами при первом запуске,
 * чтобы сценарий «выбрать товар и оформить заказ» работал на чистой базе.
 */
@Component
@RequiredArgsConstructor
public class DemoDataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }

        CategoryEntity berries = categoryRepository.findByName("Berries")
                .orElseGet(() -> categoryRepository.save(CategoryEntity.builder()
                        .name("Berries")
                        .description("Fresh berries")
                        .active(true)
                        .build()));

        CategoryEntity fruits = categoryRepository.findByName("Fruits")
                .orElseGet(() -> categoryRepository.save(CategoryEntity.builder()
                        .name("Fruits")
                        .description("Fresh fruits")
                        .active(true)
                        .build()));

        productRepository.save(ProductEntity.builder()
                .name("Strawberry")
                .description("Sweet fresh strawberry")
                .price(new BigDecimal("350.00"))
                .discount(0)
                .quantity(100)
                .active(true)
                .category(berries)
                .build());

        productRepository.save(ProductEntity.builder()
                .name("Raspberry")
                .description("Fresh raspberry")
                .price(new BigDecimal("450.00"))
                .discount(10)
                .quantity(80)
                .active(true)
                .category(berries)
                .build());

        productRepository.save(ProductEntity.builder()
                .name("Blueberry")
                .description("Fresh blueberry")
                .price(new BigDecimal("600.00"))
                .discount(0)
                .quantity(60)
                .active(true)
                .category(berries)
                .build());

        productRepository.save(ProductEntity.builder()
                .name("Apple")
                .description("Green apple")
                .price(new BigDecimal("120.00"))
                .discount(0)
                .quantity(200)
                .active(true)
                .category(fruits)
                .build());
    }
}
