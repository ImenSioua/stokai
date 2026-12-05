package com.stokai.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter @Setter @NoArgsConstructor
public class AiLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    @ManyToOne
    private AppUser user;
    @Column(length = 1000)
    private String question;
    @Column(length = 255)
    private String tools;
    private long durationMs;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiResult result = AiResult.REPONSE_SEULE;
    @Column(columnDefinition = "TEXT")
    private String answer;
    @Column(columnDefinition = "TEXT")
    private String steps;
    @Column(length = 20)
    private String mode;
    @Column(length = 255)
    private String error;
}
