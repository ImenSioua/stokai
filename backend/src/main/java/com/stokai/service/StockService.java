package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.SaleRecordRepository;
import com.stokai.repo.StockLevelRepository;
import com.stokai.repo.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Toute modification de stock passe par ici : règles de contrôle + historique des mouvements. */
@Service
public class StockService {

    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final SaleRecordRepository sales;

    public StockService(StockLevelRepository levels, StockMovementRepository movements, SaleRecordRepository sales) {
        this.levels = levels;
        this.movements = movements;
        this.sales = sales;
    }

    public static LocalDate mondayOf(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Transactional
    public StockLevel levelOrCreate(Product product, Site site) {
        return levels.findByProductAndSite(product, site).orElseGet(() -> {
            StockLevel l = new StockLevel();
            l.setProduct(product);
            l.setSite(site);
            l.setMinQty(product.getMinStock());
            return levels.save(l);
        });
    }

    @Transactional
    public StockMovement record(MovementType type, Product product, Site from, Site to, int qty,
                                AppUser user, String note) {
        if (type == null || product == null) {
            throw new BusinessException("Type de mouvement et produit obligatoires.");
        }
        if (qty == 0) {
            throw new BusinessException("La quantité doit être différente de zéro.");
        }
        if (type != MovementType.AJUSTEMENT && qty < 0) {
            throw new BusinessException("La quantité doit être positive.");
        }
        switch (type) {
            case ENTREE: {
                require(to, "Choisissez le site de destination.");
                StockLevel l = levelOrCreate(product, to);
                l.setQuantity(l.getQuantity() + qty);
                levels.save(l);
                break;
            }
            case SORTIE: {
                require(from, "Choisissez le site d'origine.");
                StockLevel l = levelOrCreate(product, from);
                ensureAvailable(l, qty);
                l.setQuantity(l.getQuantity() - qty);
                levels.save(l);
                recordSale(product, from, qty);
                break;
            }
            case TRANSFERT: {
                require(from, "Choisissez le site d'origine.");
                require(to, "Choisissez le site de destination.");
                if (from.getId().equals(to.getId())) {
                    throw new BusinessException("Le site d'origine et le site de destination doivent être différents.");
                }
                StockLevel a = levelOrCreate(product, from);
                ensureAvailable(a, qty);
                a.setQuantity(a.getQuantity() - qty);
                levels.save(a);
                StockLevel b = levelOrCreate(product, to);
                b.setQuantity(b.getQuantity() + qty);
                levels.save(b);
                break;
            }
            case AJUSTEMENT: {
                require(to, "Choisissez le site concerné.");
                StockLevel l = levelOrCreate(product, to);
                l.setQuantity(l.getQuantity() + qty);
                levels.save(l);
                break;
            }
            default:
                throw new BusinessException("Type de mouvement inconnu.");
        }
        StockMovement m = new StockMovement();
        m.setType(type);
        m.setProduct(product);
        m.setFromSite(from);
        m.setToSite(to);
        m.setQuantity(qty);
        m.setUser(user);
        m.setNote(note);
        return movements.save(m);
    }

    private void require(Site site, String message) {
        if (site == null) {
            throw new BusinessException(message);
        }
    }

    private void ensureAvailable(StockLevel l, int qty) {
        if (l.available() < qty) {
            throw new BusinessException("Stock insuffisant à " + l.getSite().getName() + " : "
                    + Math.max(0, l.available()) + " unité(s) disponible(s), " + qty + " demandée(s).");
        }
    }

    /** Une sortie compte comme une vente : elle alimente l'historique utilisé pour la prévision. */
    private void recordSale(Product product, Site site, int qty) {
        LocalDate week = mondayOf(LocalDate.now());
        SaleRecord r = sales.findByProductAndSiteAndWeekStart(product, site, week).orElseGet(() -> {
            SaleRecord n = new SaleRecord();
            n.setProduct(product);
            n.setSite(site);
            n.setWeekStart(week);
            return n;
        });
        r.setQuantity(r.getQuantity() + qty);
        sales.save(r);
    }
}
