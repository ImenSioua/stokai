package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.web.Dtos.OrderForm;
import com.stokai.web.Dtos.OrderLineForm;
import com.stokai.web.Dtos.ReceiveForm;
import com.stokai.web.Dtos.ReceiveLine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Cycle de vie d'une commande fournisseur : créée → validée → réceptionnée. */
@Service
public class OrderService {

    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;
    private final SiteRepository sites;
    private final ProductRepository products;
    private final StockService stock;

    public OrderService(PurchaseOrderRepository orders, SupplierRepository suppliers, SiteRepository sites,
                        ProductRepository products, StockService stock) {
        this.orders = orders;
        this.suppliers = suppliers;
        this.sites = sites;
        this.products = products;
        this.stock = stock;
    }

    @Transactional
    public PurchaseOrder create(OrderForm form, AppUser user, OrderOrigin origin) {
        if (form.supplierId() == null) {
            throw new BusinessException("Choisissez un fournisseur.");
        }
        if (form.lines() == null || form.lines().isEmpty()) {
            throw new BusinessException("Ajoutez au moins un produit à la commande.");
        }
        Supplier supplier = suppliers.findById(form.supplierId())
                .orElseThrow(() -> new NotFoundException("Fournisseur introuvable."));
        PurchaseOrder o = new PurchaseOrder();
        o.setSupplier(supplier);
        o.setOrigin(origin);
        o.setCreatedBy(user);
        if (form.siteId() != null) {
            o.setDeliverySite(sites.findById(form.siteId())
                    .orElseThrow(() -> new NotFoundException("Site introuvable.")));
        }
        o.setExpectedAt(form.expectedAt() != null ? form.expectedAt()
                : LocalDate.now().plusDays(supplier.getLeadTimeDays()));
        for (OrderLineForm lf : form.lines()) {
            if (lf.productId() == null || lf.quantity() == null || lf.quantity() <= 0) {
                throw new BusinessException("Chaque ligne doit avoir un produit et une quantité positive.");
            }
            Product p = products.findById(lf.productId())
                    .orElseThrow(() -> new NotFoundException("Produit introuvable."));
            OrderLine l = new OrderLine();
            l.setOrder(o);
            l.setProduct(p);
            l.setQuantity(lf.quantity());
            l.setUnitPrice(lf.unitPrice() != null ? lf.unitPrice() : p.getPurchasePrice());
            o.getLines().add(l);
        }
        // L'administrateur valide directement ; un magasinier prépare, l'administrateur valide ensuite.
        if (user != null && user.getRole() == Role.ADMIN) {
            o.setStatus(OrderStatus.A_RECEPTIONNER);
            o.setValidatedBy(user);
            o.setValidatedAt(LocalDateTime.now());
        } else {
            o.setStatus(OrderStatus.A_VALIDER);
        }
        return orders.save(o);
    }

    @Transactional
    public PurchaseOrder validate(Long id, AppUser admin) {
        PurchaseOrder o = get(id);
        if (o.getStatus() != OrderStatus.A_VALIDER) {
            throw new BusinessException("Cette commande n'est pas en attente de validation.");
        }
        o.setStatus(OrderStatus.A_RECEPTIONNER);
        o.setValidatedBy(admin);
        o.setValidatedAt(LocalDateTime.now());
        return orders.save(o);
    }

    @Transactional
    public PurchaseOrder refuse(Long id, AppUser admin) {
        PurchaseOrder o = get(id);
        if (o.getStatus() != OrderStatus.A_VALIDER) {
            throw new BusinessException("Cette commande n'est pas en attente de validation.");
        }
        o.setStatus(OrderStatus.REFUSEE);
        o.setValidatedBy(admin);
        o.setValidatedAt(LocalDateTime.now());
        return orders.save(o);
    }

    /** Enregistre une réception (totale ou partielle) : chaque quantité reçue devient une ENTRÉE de stock. */
    @Transactional
    public PurchaseOrder receive(Long id, ReceiveForm form, AppUser user) {
        PurchaseOrder o = get(id);
        if (o.getStatus() != OrderStatus.A_RECEPTIONNER && o.getStatus() != OrderStatus.RECEPTION_PARTIELLE) {
            throw new BusinessException("Cette commande ne peut pas être réceptionnée dans son état actuel.");
        }
        Site site = o.getDeliverySite();
        if (site == null) {
            site = sites.findAll().stream().findFirst()
                    .orElseThrow(() -> new BusinessException("Aucun site de livraison."));
        }
        boolean any = false;
        if (form != null && form.lines() != null) {
            for (ReceiveLine rl : form.lines()) {
                if (rl.lineId() == null || rl.quantity() == null || rl.quantity() <= 0) {
                    continue;
                }
                OrderLine line = o.getLines().stream().filter(l -> l.getId().equals(rl.lineId())).findFirst()
                        .orElseThrow(() -> new NotFoundException("Ligne de commande introuvable."));
                int remaining = line.getQuantity() - line.getReceived();
                if (rl.quantity() > remaining) {
                    throw new BusinessException("Quantité reçue trop grande pour " + line.getProduct().getRef()
                            + " : il reste " + remaining + " à recevoir.");
                }
                line.setReceived(line.getReceived() + rl.quantity());
                stock.record(MovementType.ENTREE, line.getProduct(), null, site, rl.quantity(), user,
                        "Réception " + o.number());
                any = true;
            }
        }
        if (!any) {
            throw new BusinessException("Saisissez au moins une quantité reçue.");
        }
        boolean complete = o.getLines().stream().allMatch(l -> l.getReceived() >= l.getQuantity());
        o.setStatus(complete ? OrderStatus.TERMINEE : OrderStatus.RECEPTION_PARTIELLE);
        return orders.save(o);
    }

    public PurchaseOrder get(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Commande introuvable."));
    }

    public BigDecimal total(PurchaseOrder o) {
        return o.total();
    }

    public List<OrderStatus> openStatuses() {
        return List.of(OrderStatus.A_VALIDER, OrderStatus.A_RECEPTIONNER, OrderStatus.RECEPTION_PARTIELLE);
    }
}
