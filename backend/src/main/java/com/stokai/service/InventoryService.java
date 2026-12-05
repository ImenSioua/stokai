package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.InventoryRepository;
import com.stokai.repo.SiteRepository;
import com.stokai.repo.StockLevelRepository;
import com.stokai.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Inventaire : comptage physique d'un site, puis ajustement du stock par l'administrateur. */
@Service
public class InventoryService {

    private final InventoryRepository inventories;
    private final SiteRepository sites;
    private final StockLevelRepository levels;
    private final StockService stock;

    public InventoryService(InventoryRepository inventories, SiteRepository sites, StockLevelRepository levels,
                            StockService stock) {
        this.inventories = inventories;
        this.sites = sites;
        this.levels = levels;
        this.stock = stock;
    }

    @Transactional(readOnly = true)
    public List<InventoryRow> list() {
        List<InventoryRow> out = new ArrayList<>();
        for (Inventory i : inventories.findAllByOrderByCreatedAtDesc()) {
            InventoryDetail d = detail(i);
            out.add(new InventoryRow(i.getId(), i.code(), i.getSite().getName(), i.getStatus().name(),
                    i.getCreatedAt(), d.progress(), d.countedProducts(), d.totalProducts(), d.gaps()));
        }
        return out;
    }

    @Transactional
    public Inventory create(Long siteId, AppUser user) {
        Site site = sites.findById(siteId).orElseThrow(() -> new NotFoundException("Site introuvable."));
        Inventory inv = new Inventory();
        inv.setSite(site);
        inv.setCreatedBy(user);
        for (StockLevel l : levels.findBySite(site)) {
            if (!l.getProduct().isActive()) {
                continue;
            }
            InventoryLine line = new InventoryLine();
            line.setInventory(inv);
            line.setProduct(l.getProduct());
            line.setTheoretical(l.getQuantity());
            inv.getLines().add(line);
        }
        if (inv.getLines().isEmpty()) {
            throw new BusinessException("Ce site ne contient aucun produit à inventorier.");
        }
        inv.getLines().sort(Comparator.comparing((InventoryLine l) -> l.getProduct().getRef()));
        return inventories.save(inv);
    }

    @Transactional
    public Inventory saveCounts(Long id, CountForm form) {
        Inventory inv = get(id);
        if (inv.getStatus() != InventoryStatus.EN_COURS) {
            throw new BusinessException("Cet inventaire est déjà clôturé.");
        }
        if (form != null && form.lines() != null) {
            for (CountLine cl : form.lines()) {
                for (InventoryLine l : inv.getLines()) {
                    if (l.getId().equals(cl.lineId())) {
                        if (cl.counted() != null && cl.counted() < 0) {
                            throw new BusinessException("Une quantité comptée ne peut pas être négative.");
                        }
                        l.setCounted(cl.counted());
                    }
                }
            }
        }
        return inventories.save(inv);
    }

    /** Clôture : chaque écart devient un mouvement « AJUSTEMENT » tracé dans l'historique. */
    @Transactional
    public Inventory validate(Long id, AppUser admin) {
        Inventory inv = get(id);
        if (inv.getStatus() != InventoryStatus.EN_COURS) {
            throw new BusinessException("Cet inventaire est déjà clôturé.");
        }
        for (InventoryLine l : inv.getLines()) {
            if (l.getCounted() == null) {
                continue;
            }
            StockLevel level = stock.levelOrCreate(l.getProduct(), inv.getSite());
            int delta = l.getCounted() - level.getQuantity();
            if (delta != 0) {
                stock.record(MovementType.AJUSTEMENT, l.getProduct(), null, inv.getSite(), delta, admin,
                        "Ajustement " + inv.code());
            }
        }
        inv.setStatus(InventoryStatus.TERMINE);
        return inventories.save(inv);
    }

    public Inventory get(Long id) {
        return inventories.findById(id).orElseThrow(() -> new NotFoundException("Inventaire introuvable."));
    }

    public InventoryDetail detail(Inventory inv) {
        List<InventoryLineDto> lines = new ArrayList<>();
        int counted = 0;
        int gaps = 0;
        InventoryLine worst = null;
        for (InventoryLine l : inv.getLines()) {
            Integer gap = l.getCounted() == null ? null : l.getCounted() - l.getTheoretical();
            if (l.getCounted() != null) {
                counted++;
                if (gap != 0) {
                    gaps++;
                    if (worst == null || Math.abs(gap) > Math.abs(worst.getCounted() - worst.getTheoretical())) {
                        worst = l;
                    }
                }
            }
            lines.add(new InventoryLineDto(l.getId(), l.getProduct().getId(), l.getProduct().getRef(),
                    l.getProduct().getName(), l.getTheoretical(), l.getCounted(), gap));
        }
        int total = inv.getLines().size();
        int progress = total == 0 ? 0 : (int) Math.round(counted * 100.0 / total);
        return new InventoryDetail(inv.getId(), inv.code(), inv.getSite().getId(), inv.getSite().getName(),
                inv.getStatus().name(), progress, counted, total, gaps, hint(worst, gaps), lines);
    }

    private String hint(InventoryLine worst, int gaps) {
        if (worst == null) {
            return "Aucun écart détecté pour l'instant. Continuez le comptage.";
        }
        int gap = worst.getCounted() - worst.getTheoretical();
        double pct = worst.getTheoretical() == 0 ? 100 : Math.abs(gap) * 100.0 / worst.getTheoretical();
        String sign = gap > 0 ? "+" : "−";
        StringBuilder sb = new StringBuilder();
        sb.append("Le plus gros écart est de ").append(sign).append(Math.abs(gap)).append(" unité(s) sur la réf. ")
                .append(worst.getProduct().getRef()).append(" (").append(Math.round(pct))
                .append(" % du stock théorique). Conseil : recomptez cette référence avant d'ajuster.");
        if (gaps > 1) {
            sb.append(" ").append(gaps - 1).append(" autre(s) écart(s) à contrôler.");
        }
        return sb.toString();
    }
}
