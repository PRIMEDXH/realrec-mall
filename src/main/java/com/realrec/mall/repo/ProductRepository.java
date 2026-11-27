package com.realrec.mall.repo;

import com.realrec.mall.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findAllByOrderBySalesDesc();
    List<Product> findByCategoryKeyOrderBySalesDesc(String categoryKey);
    Optional<Product> findFirstByName(String name);
    long countByCategoryKey(String categoryKey);
}
