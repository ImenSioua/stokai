package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SaleRecordRepository extends JpaRepository<SaleRecord, Long> {
    Optional<SaleRecord> findByProductAndSiteAndWeekStart(Product product, Site site, LocalDate weekStart);
    List<SaleRecord> findByWeekStartGreaterThanEqual(LocalDate from);
}
