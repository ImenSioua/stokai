package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();
    long countByStatus(OrderStatus status);
    List<PurchaseOrder> findByStatusIn(List<OrderStatus> statuses);
    long countBySupplier(Supplier supplier);
    long countByStatusAndCreatedAtAfter(OrderStatus status, LocalDateTime after);
}
