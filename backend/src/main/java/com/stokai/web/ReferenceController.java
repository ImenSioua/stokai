package com.stokai.web;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.BusinessException;
import com.stokai.service.NotFoundException;
import com.stokai.web.Dtos.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Sites, catégories et fournisseurs. Lecture : tout le monde. Écriture : administrateur (voir SecurityConfig). */
@RestController
@RequestMapping("/api")
public class ReferenceController {

    private final SiteRepository sites;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final StockLevelRepository levels;
    private final PurchaseOrderRepository orders;

    public ReferenceController(SiteRepository sites, CategoryRepository categories, SupplierRepository suppliers,
                               ProductRepository products, StockLevelRepository levels,
                               PurchaseOrderRepository orders) {
        this.sites = sites;
        this.categories = categories;
        this.suppliers = suppliers;
        this.products = products;
        this.levels = levels;
        this.orders = orders;
    }

    // ---------------- sites ----------------
    @GetMapping("/sites")
    public List<SiteDto> sites() {
        List<SiteDto> out = new ArrayList<>();
        for (Site s : sites.findAll()) {
            out.add(siteDto(s));
        }
        return out;
    }

    @PostMapping("/sites")
    public SiteDto createSite(@RequestBody SiteForm f) {
        if (f.code() == null || f.code().isBlank() || f.name() == null || f.name().isBlank()) {
            throw new BusinessException("Le code et le nom du site sont obligatoires.");
        }
        if (sites.existsByCode(f.code().trim().toUpperCase())) {
            throw new BusinessException("Ce code de site existe déjà.");
        }
        Site s = new Site();
        fillSite(s, f);
        return siteDto(sites.save(s));
    }

    @PutMapping("/sites/{id}")
    public SiteDto updateSite(@PathVariable Long id, @RequestBody SiteForm f) {
        Site s = sites.findById(id).orElseThrow(() -> new NotFoundException("Site introuvable."));
        fillSite(s, f);
        return siteDto(sites.save(s));
    }

    private void fillSite(Site s, SiteForm f) {
        if (f.code() != null && !f.code().isBlank()) {
            s.setCode(f.code().trim().toUpperCase());
        }
        if (f.name() != null && !f.name().isBlank()) {
            s.setName(f.name().trim());
        }
        s.setType(f.type() == null || f.type().isBlank() ? "Dépôt" : f.type());
        s.setCity(f.city() == null || f.city().isBlank() ? "—" : f.city().trim());
        s.setLocations(f.locations() == null ? 0 : f.locations());
    }

    private SiteDto siteDto(Site s) {
        long refs = 0;
        BigDecimal value = BigDecimal.ZERO;
        for (StockLevel l : levels.findBySite(s)) {
            if (l.getQuantity() > 0) {
                refs++;
                value = value.add(l.getProduct().getPurchasePrice().multiply(BigDecimal.valueOf(l.getQuantity())));
            }
        }
        return new SiteDto(s.getId(), s.getCode(), s.getName(), s.getType(), s.getCity(), s.getLocations(), refs, value);
    }

    // ---------------- catégories ----------------
    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        List<CategoryDto> out = new ArrayList<>();
        for (Category c : categories.findAll()) {
            out.add(new CategoryDto(c.getId(), c.getName(), c.getDescription(), c.getDefaultMin(),
                    products.countByCategory(c)));
        }
        return out;
    }

    @PostMapping("/categories")
    public CategoryDto createCategory(@RequestBody CategoryForm f) {
        if (f.name() == null || f.name().isBlank()) {
            throw new BusinessException("Le nom de la catégorie est obligatoire.");
        }
        Category c = new Category();
        c.setName(f.name().trim());
        c.setDescription(f.description());
        c.setDefaultMin(f.defaultMin() == null ? 0 : f.defaultMin());
        Category saved = categories.save(c);
        return new CategoryDto(saved.getId(), saved.getName(), saved.getDescription(), saved.getDefaultMin(), 0);
    }

    @PutMapping("/categories/{id}")
    public CategoryDto updateCategory(@PathVariable Long id, @RequestBody CategoryForm f) {
        Category c = categories.findById(id).orElseThrow(() -> new NotFoundException("Catégorie introuvable."));
        if (f.name() != null && !f.name().isBlank()) {
            c.setName(f.name().trim());
        }
        c.setDescription(f.description());
        if (f.defaultMin() != null) {
            c.setDefaultMin(f.defaultMin());
        }
        Category saved = categories.save(c);
        return new CategoryDto(saved.getId(), saved.getName(), saved.getDescription(), saved.getDefaultMin(),
                products.countByCategory(saved));
    }

    // ---------------- fournisseurs ----------------
    @GetMapping("/suppliers")
    public List<SupplierDto> suppliers() {
        List<SupplierDto> out = new ArrayList<>();
        for (Supplier s : suppliers.findAll()) {
            out.add(supplierDto(s));
        }
        return out;
    }

    @PostMapping("/suppliers")
    public SupplierDto createSupplier(@RequestBody SupplierForm f) {
        if (f.name() == null || f.name().isBlank()) {
            throw new BusinessException("Le nom du fournisseur est obligatoire.");
        }
        Supplier s = new Supplier();
        fillSupplier(s, f);
        return supplierDto(suppliers.save(s));
    }

    @PutMapping("/suppliers/{id}")
    public SupplierDto updateSupplier(@PathVariable Long id, @RequestBody SupplierForm f) {
        Supplier s = suppliers.findById(id).orElseThrow(() -> new NotFoundException("Fournisseur introuvable."));
        fillSupplier(s, f);
        return supplierDto(suppliers.save(s));
    }

    private void fillSupplier(Supplier s, SupplierForm f) {
        if (f.name() != null && !f.name().isBlank()) {
            s.setName(f.name().trim());
        }
        s.setEmail(f.email());
        s.setPhone(f.phone());
        if (f.leadTimeDays() != null) {
            if (f.leadTimeDays() < 0) {
                throw new BusinessException("Le délai de livraison ne peut pas être négatif.");
            }
            s.setLeadTimeDays(f.leadTimeDays());
        }
    }

    private SupplierDto supplierDto(Supplier s) {
        return new SupplierDto(s.getId(), s.getName(), s.getEmail(), s.getPhone(), s.getLeadTimeDays(),
                s.getPunctuality(), orders.countBySupplier(s));
    }
}
