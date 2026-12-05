package com.stokai.web;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.BusinessException;
import com.stokai.service.NotFoundException;
import com.stokai.service.StockService;
import com.stokai.web.Dtos.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/** Stock par site et mouvements (entrées, sorties, transferts). */
@RestController
@RequestMapping("/api")
public class StockController {

    private final StockLevelRepository levels;
    private final SiteRepository sites;
    private final ProductRepository products;
    private final StockMovementRepository movements;
    private final StockService stock;
    private final CurrentUser current;

    public StockController(StockLevelRepository levels, SiteRepository sites, ProductRepository products,
                           StockMovementRepository movements, StockService stock, CurrentUser current) {
        this.levels = levels;
        this.sites = sites;
        this.products = products;
        this.movements = movements;
        this.stock = stock;
        this.current = current;
    }

    @GetMapping("/stocks")
    @Transactional(readOnly = true)
    public StockOverview stocks() {
        List<Site> siteList = new ArrayList<>(sites.findAll());
        siteList.sort(Comparator.comparing(Site::getId));
        Map<Long, Map<Long, StockLevel>> byProduct = new HashMap<>();
        Map<Long, BigDecimal> valueBySite = new HashMap<>();
        Map<Long, Long> refsBySite = new HashMap<>();
        for (StockLevel l : levels.findAll()) {
            byProduct.computeIfAbsent(l.getProduct().getId(), k -> new HashMap<>()).put(l.getSite().getId(), l);
            if (l.getQuantity() > 0) {
                valueBySite.merge(l.getSite().getId(),
                        l.getProduct().getPurchasePrice().multiply(BigDecimal.valueOf(l.getQuantity())), BigDecimal::add);
                refsBySite.merge(l.getSite().getId(), 1L, Long::sum);
            }
        }
        List<SiteSummary> summaries = new ArrayList<>();
        for (Site s : siteList) {
            summaries.add(new SiteSummary(s.getId(), s.getName(), valueBySite.getOrDefault(s.getId(), BigDecimal.ZERO),
                    refsBySite.getOrDefault(s.getId(), 0L)));
        }
        List<StockRow> rows = new ArrayList<>();
        for (Product p : products.findByActiveTrueOrderByRefAsc()) {
            Map<Long, StockLevel> m = byProduct.getOrDefault(p.getId(), Map.of());
            List<SiteQty> per = new ArrayList<>();
            int total = 0;
            int reserved = 0;
            for (Site s : siteList) {
                StockLevel l = m.get(s.getId());
                int q = l == null ? 0 : l.getQuantity();
                total += q;
                reserved += l == null ? 0 : l.getReserved();
                per.add(new SiteQty(s.getId(), q, l != null && l.available() < l.getMinQty()));
            }
            rows.add(new StockRow(p.getId(), p.getRef(), p.getName(), per, total, reserved, total - reserved));
        }
        return new StockOverview(summaries, rows);
    }

    @GetMapping("/movements")
    @Transactional(readOnly = true)
    public List<MovementDto> movements(@RequestParam(required = false) String type) {
        List<MovementDto> out = new ArrayList<>();
        for (StockMovement m : movements.findTop200ByOrderByCreatedAtDesc()) {
            if (type == null || type.isBlank() || m.getType().name().equals(type)) {
                out.add(Mapper.movement(m));
            }
        }
        return out;
    }

    @PostMapping("/movements")
    public MovementDto record(@RequestBody MovementForm f, Authentication auth) {
        MovementType type;
        try {
            type = MovementType.valueOf(f.type());
        } catch (RuntimeException e) {
            throw new BusinessException("Type de mouvement invalide.");
        }
        if (type == MovementType.AJUSTEMENT) {
            throw new BusinessException("Les ajustements se font depuis un inventaire.");
        }
        if (f.productId() == null || f.quantity() == null) {
            throw new BusinessException("Choisissez un produit et une quantité.");
        }
        Product p = products.findById(f.productId()).orElseThrow(() -> new NotFoundException("Produit introuvable."));
        Site from = f.fromSiteId() == null ? null : sites.findById(f.fromSiteId())
                .orElseThrow(() -> new NotFoundException("Site d'origine introuvable."));
        Site to = f.toSiteId() == null ? null : sites.findById(f.toSiteId())
                .orElseThrow(() -> new NotFoundException("Site de destination introuvable."));
        StockMovement m = stock.record(type, p, from, to, f.quantity(), current.get(auth), f.note());
        return Mapper.movement(m);
    }
}
