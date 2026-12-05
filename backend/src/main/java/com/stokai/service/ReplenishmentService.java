package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.ForecastService.Forecast;
import com.stokai.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Réapprovisionnement intelligent : propose des commandes (ou des transferts entre sites)
 * à partir de la prévision. L'IA ne fait JAMAIS d'action seule : tout passe par une validation humaine.
 */
@Service
public class ReplenishmentService {

    private final ForecastService forecasts;
    private final SettingsService settings;
    private final PurchaseOrderRepository orders;
    private final StockLevelRepository levels;
    private final ProductRepository products;
    private final SiteRepository sites;
    private final SupplierRepository suppliers;
    private final OrderService orderService;
    private final StockService stock;
    private final AiLogService aiLog;

    public ReplenishmentService(ForecastService forecasts, SettingsService settings, PurchaseOrderRepository orders,
                                StockLevelRepository levels, ProductRepository products, SiteRepository sites,
                                SupplierRepository suppliers, OrderService orderService, StockService stock,
                                AiLogService aiLog) {
        this.forecasts = forecasts;
        this.settings = settings;
        this.orders = orders;
        this.levels = levels;
        this.products = products;
        this.sites = sites;
        this.suppliers = suppliers;
        this.orderService = orderService;
        this.stock = stock;
        this.aiLog = aiLog;
    }

    @Transactional(readOnly = true)
    public ReplenishmentView view() {
        List<Suggestion> list = suggestions();
        BigDecimal total = BigDecimal.ZERO;
        int avoided = 0;
        for (Suggestion s : list) {
            if (s.amount() != null) {
                total = total.add(s.amount());
            }
            if ("URGENT".equals(s.urgency())) {
                avoided++;
            }
        }
        int minutes = list.size() * 13;
        return new ReplenishmentView(list, new ReplenishmentKpis(list.size(), avoided, total, minutes));
    }

    /** Liste des actions conseillées, des plus urgentes aux moins urgentes. */
    @Transactional(readOnly = true)
    public List<Suggestion> suggestions() {
        double margin = settings.safetyMargin();
        List<Forecast> all = forecasts.forecastAll();
        Map<Long, List<Forecast>> byProduct = new HashMap<>();
        for (Forecast f : all) {
            byProduct.computeIfAbsent(f.level().getProduct().getId(), k -> new ArrayList<>()).add(f);
        }
        // Quantités déjà en commande (à ne pas recommander une seconde fois)
        Map<Long, Integer> incoming = new HashMap<>();
        for (PurchaseOrder o : orders.findByStatusIn(orderService.openStatuses())) {
            for (OrderLine l : o.getLines()) {
                incoming.merge(l.getProduct().getId(), Math.max(0, l.getQuantity() - l.getReceived()), Integer::sum);
            }
        }
        List<Forecast> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparingDouble(Forecast::daysLeft));

        List<Suggestion> out = new ArrayList<>();
        Set<String> donorUsed = new HashSet<>();
        for (Forecast f : sorted) {
            StockLevel l = f.level();
            Product p = l.getProduct();
            Supplier sup = p.getSupplier();
            int lead = sup != null ? sup.getLeadTimeDays() : 5;
            int available = l.available();
            boolean low = available < l.getMinQty();
            boolean soon = f.daysLeft() <= lead + 10;
            if (!low && !soon) {
                continue;
            }
            int qty = ForecastMath.suggestQuantity(f.daily(), lead, margin, l.getMinQty(), available);
            if (qty <= 0) {
                continue;
            }
            Integer days = f.daysLeft() >= 999 ? null : (int) Math.floor(f.daysLeft());
            String urgency = (days != null && days <= 7) || (days == null && available <= 0) ? "URGENT" : "BIENTOT";
            String label = urgency.equals("URGENT") ? "Urgent" : "Bientôt";
            label += days != null ? " · rupture dans " + days + " jour" + (days > 1 ? "s" : "")
                    : " · sous le seuil minimum";

            // 1) Un autre site a-t-il du surplus ? Alors on propose un transfert (moins cher et plus rapide).
            Forecast donor = null;
            int donorSurplus = 0;
            for (Forecast other : byProduct.getOrDefault(p.getId(), List.of())) {
                if (other.level().getSite().getId().equals(l.getSite().getId())) {
                    continue;
                }
                int keep = (int) Math.ceil(Math.max(other.level().getMinQty() * 1.5, other.daily() * 30));
                int surplus = other.level().available() - keep;
                String used = p.getId() + "-" + other.level().getSite().getId();
                if (surplus > donorSurplus && !donorUsed.contains(used)) {
                    donor = other;
                    donorSurplus = surplus;
                }
            }
            if (donor != null && donorSurplus >= 10 && donorSurplus >= qty / 2) {
                int move = Math.min(donorSurplus, qty);
                donorUsed.add(p.getId() + "-" + donor.level().getSite().getId());
                out.add(new Suggestion("TRANSFERT", p.getId(), p.getRef(), p.getName(), l.getSite().getId(),
                        l.getSite().getName(), donor.level().getSite().getId(), donor.level().getSite().getName(),
                        available, l.getMinQty(), days, urgency, label,
                        reason(f, lead, true, donor.level().getSite().getName()), move, null, null, null, null));
                continue;
            }

            // 2) Sinon, on propose une commande fournisseur (en retirant ce qui est déjà commandé).
            int pending = incoming.getOrDefault(p.getId(), 0);
            if (pending > 0) {
                int used = Math.min(pending, qty);
                qty -= used;
                incoming.put(p.getId(), pending - used);
                if (qty <= 0) {
                    continue;
                }
            }
            BigDecimal price = p.getPurchasePrice() == null ? BigDecimal.ZERO : p.getPurchasePrice();
            out.add(new Suggestion("COMMANDE", p.getId(), p.getRef(), p.getName(), l.getSite().getId(),
                    l.getSite().getName(), null, null, available, l.getMinQty(), days, urgency, label,
                    reason(f, lead, false, null), qty, sup == null ? null : sup.getId(),
                    sup == null ? "—" : sup.getName(), price, price.multiply(BigDecimal.valueOf(qty))));
        }
        out.sort(Comparator.comparing((Suggestion s) -> !"URGENT".equals(s.urgency()))
                .thenComparing(s -> s.daysLeft() == null ? 0 : s.daysLeft()));
        return out;
    }

    private String reason(Forecast f, int lead, boolean transfer, String donorName) {
        StringBuilder sb = new StringBuilder();
        int pct = (int) Math.round(f.growth() * 100);
        if (pct >= 10) {
            sb.append("Les ventes ont augmenté de ").append(pct).append(" % sur 3 semaines");
        } else if (f.daily() >= 0.5) {
            sb.append("Consommation régulière d'environ ").append(Math.max(1, Math.round(f.daily())))
                    .append(" unités par jour");
        } else {
            sb.append("Stock sous le seuil minimum du site");
        }
        if (transfer) {
            sb.append(" ; ").append(donorName).append(" a un surplus qui ne tourne pas.");
        } else {
            sb.append(" et le fournisseur livre en ").append(lead).append(" jours.");
        }
        return sb.toString();
    }

    /** Validation humaine : crée les commandes (une par fournisseur) et exécute les transferts. */
    @Transactional
    public ActionResult validate(ActionForm form, AppUser user) {
        if (form == null || form.items() == null || form.items().isEmpty()) {
            throw new BusinessException("Aucune action à valider.");
        }
        Map<Long, List<ActionItem>> bySupplier = new LinkedHashMap<>();
        int transfers = 0;
        List<StepDto> steps = new ArrayList<>();
        for (ActionItem it : form.items()) {
            if (it.productId() == null || it.quantity() == null || it.quantity() <= 0) {
                throw new BusinessException("Action invalide : produit ou quantité manquants.");
            }
            if ("TRANSFERT".equals(it.kind())) {
                Product p = products.findById(it.productId())
                        .orElseThrow(() -> new NotFoundException("Produit introuvable."));
                if (it.fromSiteId() == null || it.siteId() == null) {
                    throw new BusinessException("Transfert invalide : site d'origine ou de destination manquant.");
                }
                Site from = sites.findById(it.fromSiteId()).orElseThrow(() -> new BusinessException("Site d'origine manquant."));
                Site to = sites.findById(it.siteId()).orElseThrow(() -> new BusinessException("Site de destination manquant."));
                stock.record(MovementType.TRANSFERT, p, from, to, it.quantity(), user, "Transfert proposé par l'IA");
                transfers++;
                steps.add(new StepDto("transfert", it.quantity() + " × " + p.getRef() + " : " + from.getName() + " → " + to.getName()));
            } else {
                if (it.supplierId() == null) {
                    throw new BusinessException("Ce produit n'a pas de fournisseur : créez la commande à la main.");
                }
                bySupplier.computeIfAbsent(it.supplierId(), k -> new ArrayList<>()).add(it);
            }
        }
        int created = 0;
        for (Map.Entry<Long, List<ActionItem>> e : bySupplier.entrySet()) {
            List<OrderLineForm> lines = new ArrayList<>();
            Long siteId = null;
            for (ActionItem it : e.getValue()) {
                lines.add(new OrderLineForm(it.productId(), it.quantity(), null));
                if (siteId == null) {
                    siteId = it.siteId();
                }
            }
            PurchaseOrder o = orderService.create(new OrderForm(e.getKey(), siteId, null, lines), user, OrderOrigin.IA);
            created++;
            steps.add(new StepDto("commande", o.number() + " créée (" + o.getStatus() + ")"));
        }
        String msg = created + " commande(s) créée(s)" + (transfers > 0 ? ", " + transfers + " transfert(s) effectué(s)" : "")
                + (user.getRole() == Role.ADMIN || created == 0 ? "." : " : elles attendent la validation de l'administrateur.");
        decide(form.logId(), user, AiResult.VALIDEE, "Validation de " + form.items().size() + " action(s) conseillée(s)", steps);
        return new ActionResult(created, transfers, msg);
    }

    /** « Ignorer » est aussi une décision : elle est enregistrée dans la supervision. */
    @Transactional
    public ActionResult ignore(ActionForm form, AppUser user) {
        int n = form == null || form.items() == null ? 0 : form.items().size();
        decide(form == null ? null : form.logId(), user, AiResult.REFUSEE,
                "Refus de " + n + " action(s) conseillée(s)", List.of());
        return new ActionResult(0, 0, "Proposition ignorée.");
    }

    private void decide(Long logId, AppUser user, AiResult result, String question, List<StepDto> steps) {
        if (logId != null) {
            aiLog.decide(logId, result);
        } else {
            List<StepDto> all = new ArrayList<>();
            all.add(new StepDto("prévision_demande", "Propositions de réapprovisionnement"));
            all.addAll(steps);
            aiLog.log(user, question, all, 0, result, question, "local", null);
        }
    }

    public LocalDate today() {
        return LocalDate.now();
    }
}
