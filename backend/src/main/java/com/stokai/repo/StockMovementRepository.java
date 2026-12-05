package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findTop200ByOrderByCreatedAtDesc();
    List<StockMovement> findTop10ByProductOrderByCreatedAtDesc(Product product);
    List<StockMovement> findByCreatedAtAfterOrderByCreatedAtDesc(LocalDateTime after);
}
