package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.ForecastService.Forecast;
import com.stokai.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class ProductService {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final StockLevelRepository levels;
    private final SiteRepository sites;
    private final ForecastService forecasts;
    private final ReplenishmentService replenishment;

    public ProductService(ProductRepository products, CategoryRepository categories, SupplierRepository suppliers,
                          StockLevelRepository levels, SiteRepository sites, ForecastService forecasts,
                          ReplenishmentService replenishment) {
        this.products = products;
        this.categories = categories;
        this.suppliers = suppliers;
        this.levels = levels;
        this.sites = sites;
        this.forecasts = forecasts;
        this.replenishment = replenishment;
    }

    @Transactional(readOnly = true)
    public List<ProductRow> list(String q, Long categoryId, String status) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Map<Long, List<StockLevel>> byProduct = new HashMap<>();
        for (StockLevel l : levels.findAll()) {
            byProduct.computeIfAbsent(l.getProduct().getId(), k -> new ArrayList<>()).add(l);
        }
        Map<Long, Suggestion> hints = new HashMap<>();
        for (Suggestion s : replenishment.suggestions()) {
            hints.putIfAbsent(s.productId(), s);
        }
        List<ProductRow> out = new ArrayList<>();
        for (Product p : products.findByActiveTrueOrderByRefAsc()) {
            if (!needle.isEmpty() && !(p.getName().toLowerCase(Locale.ROOT).contains(needle)
                    || p.getRef().toLowerCase(Locale.ROOT).contains(needle)
                    || (p.getBarcode() != null && p.getBarcode().contains(needle)))) {
                continue;
            }
            if (categoryId != null && !p.getCategory().getId().equals(categoryId)) {
                continue;
            }
            List<StockLevel> ls = byProduct.getOrDefault(p.getId(), List.of());
            String st = statusOf(ls);
            if ("BAS".equals(status) && !st.equals("BAS")) {
                continue;
            }
            if ("RUPTURE".equals(status) && !(st.equals("RUPTURE") || st.equals("PROCHE"))) {
                continue;
            }
            int total = ls.stream().mapToInt(StockLevel::getQuantity).sum();
            Suggestion s = hints.get(p.getId());
            String hint = s == null ? "—" : ("TRANSFERT".equals(s.kind()) ? "Transférer " : "Commander ") + s.quantity();
            out.add(new ProductRow(p.getId(), p.getRef(), p.getName(), p.getCategory().getName(), total,
                    p.getSalePrice(), st, hint));
        }
        return out;
    }

    private String statusOf(List<StockLevel> ls) {
        int sumAvail = 0;
        boolean critical = false;
        boolean low = false;
        for (StockLevel l : ls) {
            sumAvail += l.available();
            if (l.available() <= l.getMinQty() * 0.5 && l.getMinQty() > 0) {
                critical = true;
            }
            if (l.available() < l.getMinQty()) {
                low = true;
            }
        }
        if (!ls.isEmpty() && sumAvail <= 0) {
            return "RUPTURE";
        }
        if (critical) {
            return "PROCHE";
        }
        return low ? "BAS" : "NORMAL";
    }

    @Transactional(readOnly = true)
    public ProductDetail detail(Long id) {
        Product p = get(id);
        List<SiteStock> sitesStock = new ArrayList<>();
        double daily = 0;
        double weightedGrowth = 0;
        int totalAvail = 0;
        for (Site s : sites.findAll()) {
            Optional<StockLevel> ol = levels.findByProductAndSite(p, s);
            if (ol.isPresent()) {
                StockLevel l = ol.get();
                sitesStock.add(new SiteStock(s.getId(), s.getName(), l.getQuantity(), l.getMinQty(),
                        l.available() < l.getMinQty()));
                Forecast f = forecasts.forecast(l);
                daily += f.daily();
                weightedGrowth += f.growth() * f.daily();
                totalAvail += l.available();
            } else {
                sitesStock.add(new SiteStock(s.getId(), s.getName(), 0, p.getMinStock(), false));
            }
        }
        int growthPct = daily > 0 ? (int) Math.round(weightedGrowth / daily * 100) : 0;
        Integer daysLeft = daily < 0.05 ? null : (int) Math.floor(Math.max(0, totalAvail) / daily);
        int suggested = 0;
        for (Suggestion s : replenishment.suggestions()) {
            if (s.productId().equals(p.getId()) && "COMMANDE".equals(s.kind())) {
                suggested += s.quantity();
            }
        }
        String supName = p.getSupplier() == null ? "—" : p.getSupplier().getName();
        StringBuilder text = new StringBuilder();
        text.append("Ventes moyennes : ").append(Math.max(0, Math.round(daily))).append(" unités par jour");
        if (growthPct != 0) {
            text.append(", ").append(growthPct > 0 ? "en hausse" : "en baisse").append(" de ").append(Math.abs(growthPct)).append(" %");
        }
        text.append(".");
        if (daysLeft != null) {
            text.append(" Rupture estimée dans ").append(daysLeft).append(" jours (tous sites).");
        }
        if (suggested > 0) {
            text.append(" Quantité conseillée : ").append(suggested).append(" unités chez ").append(supName).append(".");
        } else {
            text.append(" Aucune commande n'est nécessaire pour le moment.");
        }
        ProductAnalysis analysis = new ProductAnalysis(Math.round(daily * 10) / 10.0, growthPct, daysLeft,
                suggested, supName, text.toString());
        return new ProductDetail(p.getId(), p.getRef(), p.getName(), p.getDescription(), p.getBarcode(),
                p.getCategory().getId(), p.getCategory().getName(),
                p.getSupplier() == null ? null : p.getSupplier().getId(), supName, p.getPurchasePrice(),
                p.getSalePrice(), p.getMinStock(), p.isActive(), sitesStock, analysis);
    }

    @Transactional
    public Product create(ProductForm f) {
        if (f.ref() == null || f.ref().isBlank() || f.name() == null || f.name().isBlank()) {
            throw new BusinessException("La référence et le nom sont obligatoires.");
        }
        if (products.existsByRefIgnoreCase(f.ref().trim())) {
            throw new BusinessException("Cette référence existe déjà.");
        }
        Product p = new Product();
        apply(p, f);
        return products.save(p);
    }

    @Transactional
    public Product update(Long id, ProductForm f) {
        Product p = get(id);
        if (f.ref() != null && !f.ref().isBlank() && !f.ref().trim().equalsIgnoreCase(p.getRef())
                && products.existsByRefIgnoreCase(f.ref().trim())) {
            throw new BusinessException("Cette référence existe déjà.");
        }
        apply(p, f);
        Product saved = products.save(p);
        // Le seuil du produit devient le seuil par défaut des sites où il est stocké
        if (f.minStock() != null) {
            for (StockLevel l : levels.findByProduct(saved)) {
                l.setMinQty(f.minStock());
                levels.save(l);
            }
        }
        return saved;
    }

    private void apply(Product p, ProductForm f) {
        if (f.ref() != null && !f.ref().isBlank()) {
            p.setRef(f.ref().trim().toUpperCase(Locale.ROOT));
        }
        if (f.name() != null && !f.name().isBlank()) {
            p.setName(f.name().trim());
        }
        p.setDescription(f.description());
        p.setBarcode(f.barcode() == null || f.barcode().isBlank() ? null : f.barcode().trim());
        if (f.categoryId() != null) {
            p.setCategory(categories.findById(f.categoryId())
                    .orElseThrow(() -> new NotFoundException("Catégorie introuvable.")));
        }
        if (p.getCategory() == null) {
            throw new BusinessException("Choisissez une catégorie.");
        }
        p.setSupplier(f.supplierId() == null ? null : suppliers.findById(f.supplierId())
                .orElseThrow(() -> new NotFoundException("Fournisseur introuvable.")));
        p.setPurchasePrice(f.purchasePrice() == null ? BigDecimal.ZERO : f.purchasePrice());
        p.setSalePrice(f.salePrice() == null ? BigDecimal.ZERO : f.salePrice());
        if (f.minStock() != null) {
            if (f.minStock() < 0) {
                throw new BusinessException("Le seuil minimum ne peut pas être négatif.");
            }
            p.setMinStock(f.minStock());
        }
    }

    public Product get(Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Produit introuvable."));
    }
}
