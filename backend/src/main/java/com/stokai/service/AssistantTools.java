package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.ForecastService.Forecast;
import com.stokai.web.Dtos.AlertDto;
import com.stokai.web.Dtos.AlertsView;
import com.stokai.web.Dtos.Suggestion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.*;

/**
 * Les « outils » que l'agent IA peut appeler. Ils LISENT les vraies données de l'application
 * (stock, prévision, fournisseurs, alertes). Aucun outil ne modifie quoi que ce soit : l'IA propose, l'humain valide.
 */
@Service
public class AssistantTools {

    /** Résultat d'un outil : données pour le LLM, texte lisible, et résumé pour le journal. */
    public record ToolResult(Map<String, Object> data, String text, String summary) {
    }

    /** État d'une conversation : ce que l'IA a trouvé et proposé. */
    public static class Context {
        public final List<com.stokai.web.Dtos.StepDto> steps = new ArrayList<>();
        public List<Suggestion> suggestions = new ArrayList<>();
        public boolean canPrepare = false;
    }

    private final ProductRepository products;
    private final SiteRepository sites;
    private final SupplierRepository suppliers;
    private final StockLevelRepository levels;
    private final ForecastService forecasts;
    private final ReplenishmentService replenishment;
    private final AlertService alerts;
    private final SettingsService settings;
    private final PurchaseOrderRepository orders;

    public AssistantTools(ProductRepository products, SiteRepository sites, SupplierRepository suppliers,
                          StockLevelRepository levels, ForecastService forecasts,
                          ReplenishmentService replenishment, AlertService alerts, SettingsService settings,
                          PurchaseOrderRepository orders) {
        this.products = products;
        this.sites = sites;
        this.suppliers = suppliers;
        this.levels = levels;
        this.forecasts = forecasts;
        this.replenishment = replenishment;
        this.alerts = alerts;
        this.settings = settings;
        this.orders = orders;
    }

    /** Exécute un outil par son nom. Ne lève jamais d'exception : une erreur devient un résultat lisible. */
    @Transactional(readOnly = true)
    public ToolResult run(String name, Map<String, Object> args, Context ctx) {
        ToolResult r;
        try {
            switch (name) {
                case "stock_par_site":
                    r = stockParSite(str(args, "query"));
                    break;
                case "prevision_demande":
                    r = previsionDemande(str(args, "query"), ctx);
                    break;
                case "fournisseur_info":
                    r = fournisseurInfo(str(args, "query"));
                    break;
                case "alertes_semaine":
                    r = alertesSemaine();
                    break;
                case "verifier_transfert":
                    r = verifierTransfert(str(args, "query"), str(args, "site_origine"),
                            str(args, "site_destination"), num(args, "quantite"));
                    break;
                case "proposer_commande":
                    r = proposerCommande(ctx);
                    break;
                default:
                    r = error("Outil inconnu : " + name);
            }
        } catch (RuntimeException e) {
            r = error("L'outil " + name + " a rencontré un problème : " + e.getMessage());
        }
        ctx.steps.add(new com.stokai.web.Dtos.StepDto(name, r.summary()));
        return r;
    }

    // ---------------------------------------------------------------- outils

    private ToolResult stockParSite(String query) {
        Optional<Product> op = findProduct(query);
        if (op.isEmpty()) {
            return error("Produit introuvable : « " + query + " ». Donnez la référence (ex. A-204).");
        }
        Product p = op.get();
        List<Map<String, Object>> rows = new ArrayList<>();
        StringBuilder text = new StringBuilder("Stock de " + p.getName() + " (" + p.getRef() + ") : ");
        int total = 0;
        boolean first = true;
        for (Site s : sites.findAll()) {
            Optional<StockLevel> ol = levels.findByProductAndSite(p, s);
            int q = ol.map(StockLevel::getQuantity).orElse(0);
            int avail = ol.map(StockLevel::available).orElse(0);
            int min = ol.map(StockLevel::getMinQty).orElse(0);
            total += q;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("site", s.getName());
            row.put("quantite", q);
            row.put("disponible", avail);
            row.put("seuil_minimum", min);
            rows.add(row);
            text.append(first ? "" : ", ").append(s.getName()).append(" ").append(q);
            first = false;
        }
        text.append(". Total : ").append(total).append(".");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("produit", p.getRef() + " - " + p.getName());
        data.put("sites", rows);
        data.put("total", total);
        return new ToolResult(data, text.toString(), p.getRef() + " : " + total + " unités au total");
    }

    private ToolResult previsionDemande(String query, Context ctx) {
        int weeks = settings.historyWeeks();
        if (query != null && !query.isBlank()) {
            Optional<Product> op = findProduct(query);
            if (op.isEmpty()) {
                return error("Produit introuvable : « " + query + " ».");
            }
            Product p = op.get();
            List<Map<String, Object>> rows = new ArrayList<>();
            StringBuilder text = new StringBuilder("Prévision pour " + p.getName() + " (" + p.getRef() + ") sur "
                    + weeks + " semaines d'historique : ");
            boolean first = true;
            for (Site s : sites.findAll()) {
                Optional<StockLevel> ol = levels.findByProductAndSite(p, s);
                if (ol.isEmpty()) {
                    continue;
                }
                Forecast f = forecasts.forecast(ol.get());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("site", s.getName());
                row.put("ventes_par_jour", Math.round(f.daily() * 10) / 10.0);
                row.put("tendance_pct", Math.round(f.growth() * 100));
                row.put("jours_avant_rupture", f.daysLeft() >= 999 ? "aucune rupture prévue" : (Object) (int) Math.floor(f.daysLeft()));
                rows.add(row);
                text.append(first ? "" : " ; ").append(s.getName()).append(" : ")
                        .append(Math.round(f.daily() * 10) / 10.0).append(" unités/jour, rupture ")
                        .append(f.daysLeft() >= 999 ? "non prévue" : "dans " + (int) Math.floor(f.daysLeft()) + " jours");
                first = false;
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("produit", p.getRef());
            data.put("par_site", rows);
            return new ToolResult(data, text.toString(), "Prévision de " + p.getRef());
        }
        List<Suggestion> list = replenishment.suggestions();
        ctx.suggestions = list;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Suggestion s : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("reference", s.ref());
            row.put("produit", s.name());
            row.put("site", s.siteName());
            row.put("stock", s.stock());
            row.put("rupture_dans_jours", s.daysLeft() == null ? "déjà sous le seuil" : (Object) s.daysLeft());
            row.put("action", s.kind().equals("TRANSFERT") ? "transférer depuis " + s.fromSiteName() : "commander");
            row.put("quantite_conseillee", s.quantity());
            row.put("fournisseur", s.supplierName() == null ? "" : s.supplierName());
            rows.add(row);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("semaines_historique", weeks);
        data.put("produits_a_risque", rows);
        String text = list.isEmpty()
                ? "D'après les ventes des " + weeks + " dernières semaines, aucun produit ne risque la rupture dans les 14 prochains jours."
                : "D'après les ventes des " + weeks + " dernières semaines, " + list.size()
                + " produit(s) nécessitent une action dans les 14 prochains jours.";
        return new ToolResult(data, text, list.size() + " produit(s) à risque");
    }

    private ToolResult fournisseurInfo(String query) {
        Supplier sup = null;
        String q = norm(query);
        Optional<Product> op = findProduct(query);
        if (op.isPresent() && op.get().getSupplier() != null) {
            sup = op.get().getSupplier();
        } else {
            for (Supplier s : suppliers.findAll()) {
                if (!q.isEmpty() && q.contains(norm(s.getName()))) {
                    sup = s;
                }
            }
        }
        if (sup == null) {
            List<Map<String, Object>> rows = new ArrayList<>();
            StringBuilder text = new StringBuilder("Fournisseurs : ");
            for (Supplier s : suppliers.findAll()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("nom", s.getName());
                row.put("delai_jours", s.getLeadTimeDays());
                row.put("ponctualite_pct", s.getPunctuality());
                rows.add(row);
                text.append(s.getName()).append(" (").append(s.getLeadTimeDays()).append(" j, ")
                        .append(s.getPunctuality()).append(" % à l'heure) ; ");
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("fournisseurs", rows);
            return new ToolResult(data, text.toString(), rows.size() + " fournisseur(s)");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("nom", sup.getName());
        data.put("delai_jours", sup.getLeadTimeDays());
        data.put("ponctualite_pct", sup.getPunctuality());
        data.put("contact", sup.getEmail());
        data.put("commandes", orders.countBySupplier(sup));
        String text = sup.getName() + " : livraison en " + sup.getLeadTimeDays() + " jours, ponctualité "
                + sup.getPunctuality() + " %.";
        return new ToolResult(data, text, "Fournisseur " + sup.getName());
    }

    private ToolResult alertesSemaine() {
        AlertsView v = alerts.view();
        List<String> top = new ArrayList<>();
        for (AlertDto a : v.items()) {
            if (top.size() < 5) {
                top.add(a.title());
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", v.total());
        data.put("seuil_minimum", v.threshold());
        data.put("stock_negatif", v.negative());
        data.put("detectees_par_ia", v.ai());
        data.put("principales", top);
        String text = v.total() + " alerte(s) : " + v.threshold() + " sous le seuil minimum, " + v.negative()
                + " stock(s) négatif(s), " + v.ai() + " détectée(s) par l'IA."
                + (top.isEmpty() ? "" : " Principales : " + String.join(" ; ", top) + ".");
        return new ToolResult(data, text, v.total() + " alerte(s)");
    }

    private ToolResult verifierTransfert(String query, String from, String to, Double qty) {
        Optional<Product> op = findProduct(query);
        if (op.isEmpty()) {
            return error("Produit introuvable : « " + query + " ».");
        }
        Optional<Site> sf = findSite(from);
        Optional<Site> st = findSite(to);
        if (sf.isEmpty() || st.isEmpty() || qty == null || qty <= 0) {
            return error("Précisez le produit, la quantité, le site d'origine et le site de destination.");
        }
        Product p = op.get();
        Optional<StockLevel> ol = levels.findByProductAndSite(p, sf.get());
        int avail = ol.map(StockLevel::available).orElse(0);
        int min = ol.map(StockLevel::getMinQty).orElse(0);
        int q = qty.intValue();
        boolean possible = avail >= q;
        int remaining = avail - q;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("possible", possible);
        data.put("disponible_origine", avail);
        data.put("restant_apres", remaining);
        data.put("seuil_origine", min);
        String text;
        if (!possible) {
            text = "Non : " + sf.get().getName() + " n'a que " + avail + " unité(s) disponible(s) de " + p.getRef()
                    + " (" + q + " demandées).";
        } else {
            text = "Oui : " + sf.get().getName() + " a " + avail + " unités disponibles de " + p.getRef()
                    + ". Après le transfert de " + q + " vers " + st.get().getName() + ", il lui en resterait "
                    + remaining + (remaining >= min ? ", au-dessus" : ", sous") + " de son seuil de " + min
                    + ". Le transfert n'est pas encore fait : il faut le valider dans « Mouvements ».";
        }
        return new ToolResult(data, text, "Transfert " + p.getRef() + " : " + (possible ? "possible" : "impossible"));
    }

    private ToolResult proposerCommande(Context ctx) {
        if (ctx.suggestions.isEmpty()) {
            ctx.suggestions = replenishment.suggestions();
        }
        ctx.canPrepare = !ctx.suggestions.isEmpty();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("proposition_prete", ctx.canPrepare);
        data.put("statut", "en attente de validation humaine");
        return new ToolResult(data,
                ctx.canPrepare ? "Une proposition de commande est prête ; elle attend votre validation."
                        : "Il n'y a rien à commander pour le moment.",
                ctx.canPrepare ? "Proposition en attente de validation" : "Rien à commander");
    }

    // ---------------------------------------------------------------- utilitaires

    private ToolResult error(String message) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("erreur", message);
        return new ToolResult(data, message, "Erreur : " + message);
    }

    private static String str(Map<String, Object> args, String key) {
        Object v = args.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    private static Double num(Map<String, Object> args, String key) {
        Object v = args.get(key);
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        if (v != null) {
            try {
                return Double.parseDouble(String.valueOf(v).replace(',', '.'));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public static String norm(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).trim();
    }

    /** Trouve un produit par référence exacte (A-204) ou, à défaut, par morceau de nom. */
    public Optional<Product> findProduct(String query) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        String q = query.trim();
        Optional<Product> exact = products.findByRefIgnoreCase(q);
        if (exact.isPresent()) {
            return exact;
        }
        String nq = norm(q);
        for (Product p : products.findByActiveTrueOrderByRefAsc()) {
            if (nq.contains(norm(p.getRef())) || norm(p.getName()).contains(nq)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public Optional<Site> findSite(String query) {
        String q = norm(query);
        if (q.isEmpty()) {
            return Optional.empty();
        }
        for (Site s : sites.findAll()) {
            if (norm(s.getName()).contains(q) || q.contains(norm(s.getCity())) || q.contains(norm(s.getName()))) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }
}
