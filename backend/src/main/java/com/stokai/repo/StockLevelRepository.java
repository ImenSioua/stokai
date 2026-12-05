package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StockLevelRepository extends JpaRepository<StockLevel, Long> {
    Optional<StockLevel> findByProductAndSite(Product product, Site site);
    List<StockLevel> findByProduct(Product product);
    List<StockLevel> findBySite(Site site);
}
