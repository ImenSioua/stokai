package com.stokai.repo;

import com.stokai.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AiLogRepository extends JpaRepository<AiLog, Long> {
    List<AiLog> findTop50ByOrderByCreatedAtDesc();
    List<AiLog> findTop15ByUserOrderByCreatedAtDesc(AppUser user);
    List<AiLog> findByCreatedAtAfter(LocalDateTime after);
}
