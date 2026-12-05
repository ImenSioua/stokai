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
public class PurchaseOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private Supplier supplier;
    @ManyToOne
    private Site deliverySite;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.A_VALIDER;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderOrigin origin = OrderOrigin.MANUELLE;
    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDate expectedAt;
    @ManyToOne
    private AppUser createdBy;
    @ManyToOne
    private AppUser validatedBy;
    private LocalDateTime validatedAt;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    public String number() {
        return String.format("CF-%04d", id == null ? 0 : id);
    }

    public BigDecimal total() {
        BigDecimal t = BigDecimal.ZERO;
        for (OrderLine l : lines) {
            t = t.add(l.total());
        }
        return t;
    }
}
