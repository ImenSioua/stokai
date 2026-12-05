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
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 30)
    private String ref;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(length = 500)
    private String description;
    @Column(length = 40)
    private String barcode;
    @ManyToOne(optional = false)
    private Category category;
    @ManyToOne
    private Supplier supplier;
    @Column(precision = 12, scale = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2)
    private BigDecimal salePrice = BigDecimal.ZERO;
    private int minStock;
    private boolean active = true;
}
