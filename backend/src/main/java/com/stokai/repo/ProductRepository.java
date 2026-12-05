package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByRefIgnoreCase(String ref);
    boolean existsByRefIgnoreCase(String ref);
    List<Product> findByActiveTrueOrderByRefAsc();
    long countByActiveTrue();
    long countByCategory(Category category);
}
