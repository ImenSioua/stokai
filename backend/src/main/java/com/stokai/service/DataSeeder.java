package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Données de démonstration (créées une seule fois, au premier lancement, si la base est vide).
 * ATTENTION : l'historique des ventes est SIMULÉ (aucune vraie vente n'existe) : il sert à démontrer la prévision.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final AppUserRepository users;
    private final SiteRepository sites;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final SaleRecordRepository sales;
    private final PurchaseOrderRepository orders;
    private final InventoryRepository inventories;
    private final AiLogRepository aiLogs;
    private final PasswordEncoder encoder;

    public DataSeeder(AppUserRepository users, SiteRepository sites, CategoryRepository categories,
                      SupplierRepository suppliers, ProductRepository products, StockLevelRepository levels,
                      StockMovementRepository movements, SaleRecordRepository sales, PurchaseOrderRepository orders,
                      InventoryRepository inventories, AiLogRepository aiLogs, PasswordEncoder encoder) {
        this.users = users;
        this.sites = sites;
        this.categories = categories;
        this.suppliers = suppliers;
        this.products = products;
        this.levels = levels;
        this.movements = movements;
        this.sales = sales;
        this.orders = orders;
        this.inventories = inventories;
        this.aiLogs = aiLogs;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        Random rnd = new Random(7);

        // ----- sites -----
        Site tun = site("TUN-01", "Entrepôt Tunis", "Entrepôt", "Tunis", 48);
        Site sfx = site("SFX-01", "Dépôt Sfax", "Dépôt", "Sfax", 32);
        Site sou = site("SOU-01", "Dépôt Sousse", "Dépôt", "Sousse", 24);
        Site lac = site("TUN-02", "Magasin Lac", "Magasin", "Tunis", 12);
        List<Site> allSites = List.of(tun, sfx, sou, lac);

        // ----- catégories -----
        Map<String, Category> cat = new LinkedHashMap<>();
        cat.put("Câbles", category("Câbles", "Câbles et fils électriques", 40));
        cat.put("Appareillage", category("Appareillage", "Prises, interrupteurs, disjoncteurs", 60));
        cat.put("Conduits", category("Conduits", "Gaines, goulottes, tubes", 40));
        cat.put("Tableaux", category("Tableaux", "Coffrets et tableaux électriques", 15));
        cat.put("Éclairage", category("Éclairage", "Lampes, projecteurs, luminaires", 50));

        // ----- fournisseurs -----
        Map<String, Supplier> sup = new LinkedHashMap<>();
        sup.put("ElecPro", supplier("ElecPro", "contact@elecpro.tn", "71 000 000", 2, 96));
        sup.put("Voltix", supplier("Voltix", "ventes@voltix.tn", "71 111 111", 4, 91));
        sup.put("Câblor", supplier("Câblor", "info@cablor.tn", "74 222 222", 8, 78));
        sup.put("Tunis Tubes", supplier("Tunis Tubes", "commercial@tunistubes.tn", "71 333 333", 5, 88));

        // ----- utilisateurs (2 rôles) -----
        AppUser admin = user("Administrateur", "admin@entreprise.tn", "Admin123!", Role.ADMIN, null);
        AppUser sami = user("Sami Ben Ali", "sami@entreprise.tn", "Magasin123!", Role.MAGASINIER, tun);
        AppUser nour = user("Nour Trabelsi", "nour@entreprise.tn", "Magasin123!", Role.MAGASINIER, sfx);
        AppUser yassine = user("Yassine Gharbi", "yassine@entreprise.tn", "Magasin123!", Role.MAGASINIER, sou);
        List<AppUser> staff = List.of(sami, nour, yassine, admin);

        // ----- produits : réf, nom, catégorie, fournisseur, prix achat, prix vente, seuil -----
        String[][] catalog = {
                {"A-204", "Câble 3×1,5 mm²", "Câbles", "ElecPro", "1.80", "2.40", "50"},
                {"A-310", "Câble 3×2,5 mm²", "Câbles", "Câblor", "2.70", "3.60", "40"},
                {"A-120", "Câble 2×1 mm²", "Câbles", "Câblor", "1.10", "1.60", "60"},
                {"A-415", "Câble 4×6 mm²", "Câbles", "ElecPro", "6.20", "8.50", "30"},
                {"A-050", "Fil rigide 1,5 mm² bleu", "Câbles", "Câblor", "0.45", "0.70", "80"},
                {"B-031", "Disjoncteur 16 A", "Appareillage", "ElecPro", "9.00", "12.00", "60"},
                {"B-045", "Disjoncteur 32 A", "Appareillage", "ElecPro", "11.50", "15.00", "40"},
                {"B-060", "Interrupteur différentiel 25 A", "Appareillage", "Voltix", "28.00", "36.00", "20"},
                {"C-118", "Prise murale blanche", "Appareillage", "Voltix", "3.10", "4.20", "100"},
                {"C-130", "Prise double blanche", "Appareillage", "Voltix", "5.20", "7.00", "60"},
                {"E-450", "Interrupteur double", "Appareillage", "Voltix", "4.00", "5.60", "40"},
                {"E-210", "Interrupteur simple", "Appareillage", "Voltix", "2.60", "3.60", "60"},
                {"E-500", "Interrupteur va-et-vient", "Appareillage", "Voltix", "3.40", "4.60", "40"},
                {"D-009", "Gaine ICTA 20 mm", "Conduits", "ElecPro", "0.90", "1.45", "40"},
                {"D-016", "Gaine ICTA 16 mm", "Conduits", "Tunis Tubes", "0.70", "1.10", "50"},
                {"D-025", "Gaine ICTA 25 mm", "Conduits", "Tunis Tubes", "1.20", "1.80", "30"},
                {"D-100", "Goulotte 40×16 mm", "Conduits", "Tunis Tubes", "2.40", "3.30", "30"},
                {"D-200", "Tube IRL 20 mm", "Conduits", "Tunis Tubes", "1.60", "2.30", "30"},
                {"F-072", "Tableau 12 modules", "Tableaux", "Voltix", "38.00", "49.00", "20"},
                {"F-040", "Tableau 8 modules", "Tableaux", "Voltix", "27.00", "35.00", "15"},
                {"F-110", "Coffret étanche IP65", "Tableaux", "ElecPro", "18.00", "24.00", "15"},
                {"F-300", "Bornier de terre", "Tableaux", "Voltix", "4.50", "6.00", "20"},
                {"L-010", "Ampoule LED 9 W", "Éclairage", "Voltix", "1.80", "2.90", "100"},
                {"L-020", "Ampoule LED 12 W", "Éclairage", "Voltix", "2.40", "3.80", "80"},
                {"L-100", "Projecteur LED 50 W", "Éclairage", "ElecPro", "24.00", "32.00", "15"},
                {"L-150", "Plafonnier LED 24 W", "Éclairage", "ElecPro", "14.00", "19.00", "20"},
                {"L-200", "Réglette LED 120 cm", "Éclairage", "Voltix", "9.50", "13.00", "30"},
                {"L-300", "Spot encastrable LED", "Éclairage", "Voltix", "3.20", "4.90", "60"}
        };
        Map<String, Product> prod = new LinkedHashMap<>();
        int idx = 1;
        for (String[] r : catalog) {
            Product p = new Product();
            p.setRef(r[0]);
            p.setName(r[1]);
            p.setCategory(cat.get(r[2]));
            p.setSupplier(sup.get(r[3]));
            p.setPurchasePrice(new BigDecimal(r[4]));
            p.setSalePrice(new BigDecimal(r[5]));
            p.setMinStock(Integer.parseInt(r[6]));
            p.setBarcode("619123450" + String.format("%04d", idx++));
            p.setDescription(r[1] + " - référence " + r[0] + ", catégorie " + r[2] + ".");
            prod.put(r[0], products.save(p));
        }
        prod.get("A-204").setDescription("Câble souple, 3 conducteurs de 1,5 mm², vendu au mètre.");
        products.save(prod.get("A-204"));

        // ----- niveaux de stock : {quantité, seuil, réservé} imposés pour l'histoire de démonstration -----
        Map<String, int[]> fixed = new HashMap<>();
        fixed.put("A-204@TUN-01", new int[]{18, 50, 10});
        fixed.put("A-204@SFX-01", new int[]{85, 30, 0});
        fixed.put("A-204@SOU-01", new int[]{15, 20, 0});
        fixed.put("B-031@TUN-01", new int[]{120, 60, 0});
        fixed.put("B-031@SFX-01", new int[]{42, 60, 0});
        fixed.put("B-031@SOU-01", new int[]{50, 40, 0});
        fixed.put("C-118@TUN-01", new int[]{75, 100, 20});
        fixed.put("C-118@SFX-01", new int[]{95, 60, 0});
        fixed.put("C-118@SOU-01", new int[]{80, 50, 0});
        fixed.put("D-009@TUN-01", new int[]{60, 40, 0});
        fixed.put("D-009@SFX-01", new int[]{45, 30, 0});
        fixed.put("D-009@SOU-01", new int[]{9, 40, 0});
        fixed.put("F-072@TUN-01", new int[]{8, 20, 2});
        fixed.put("F-072@SFX-01", new int[]{15, 10, 0});
        fixed.put("F-072@SOU-01", new int[]{8, 10, 0});
        fixed.put("E-450@TUN-01", new int[]{64, 40, 4});
        fixed.put("E-450@SFX-01", new int[]{60, 40, 0});
        fixed.put("E-450@SOU-01", new int[]{40, 30, 0});
        // demande hebdomadaire imposée : {ventes par semaine, tendance en %}
        Map<String, double[]> demand = new HashMap<>();
        demand.put("A-204@TUN-01", new double[]{18, 0.5});
        demand.put("A-204@SFX-01", new double[]{6, 0});
        demand.put("A-204@SOU-01", new double[]{8, 0.1});
        demand.put("B-031@SFX-01", new double[]{27, 0.1});
        demand.put("B-031@TUN-01", new double[]{20, 0});
        demand.put("C-118@TUN-01", new double[]{12, 0});
        demand.put("D-009@SOU-01", new double[]{42, 0.1});
        demand.put("D-009@TUN-01", new double[]{14, 0});
        demand.put("F-072@TUN-01", new double[]{9, 0.2});

        double[] siteFactor = {1.0, 0.6, 0.6, 0.4};
        LocalDate monday = StockService.mondayOf(LocalDate.now());
        List<SaleRecord> saleBatch = new ArrayList<>();
        for (Product p : prod.values()) {
            boolean retail = p.getCategory().getName().equals("Éclairage") || p.getCategory().getName().equals("Appareillage");
            for (int si = 0; si < allSites.size(); si++) {
                Site s = allSites.get(si);
                if (s == lac && !retail) {
                    continue;
                }
                String key = p.getRef() + "@" + s.getCode();
                int[] f = fixed.get(key);
                int min = f != null ? f[1] : Math.max(5, (int) Math.round(p.getMinStock() * siteFactor[si]));
                int qty = f != null ? f[0] : min * 2 + rnd.nextInt(60);
                StockLevel l = new StockLevel();
                l.setProduct(p);
                l.setSite(s);
                l.setQuantity(qty);
                l.setMinQty(min);
                l.setReserved(f != null ? f[2] : (rnd.nextInt(5) == 0 ? 2 : 0));
                levels.save(l);

                double[] d = demand.get(key);
                double base = d != null ? d[0] : Math.max(2, min * 0.3 * (0.7 + rnd.nextDouble() * 0.6));
                double trend = d != null ? d[1] : (rnd.nextDouble() - 0.5) * 0.2;
                for (int w = 12; w >= 1; w--) {
                    double pos = (12 - w) / 11.0 - 0.5;
                    int q = (int) Math.round(base * (1 + trend * pos * 2) * (0.9 + rnd.nextDouble() * 0.2));
                    saleBatch.add(sale(p, s, monday.minusWeeks(w), Math.max(0, q)));
                }
                int today = LocalDate.now().getDayOfWeek().getValue();
                saleBatch.add(sale(p, s, monday, (int) Math.round(base * today / 7.0)));
            }
        }
        sales.saveAll(saleBatch);

        // ----- historique de mouvements (ne modifie pas les niveaux ci-dessus) -----
        LocalDateTime now = LocalDateTime.now();
        mv(MovementType.TRANSFERT, prod.get("B-031"), sfx, tun, 30, admin, now.minusDays(1).withHour(14).withMinute(20));
        mv(MovementType.ENTREE, prod.get("A-204"), null, tun, 200, sami, now.minusDays(1).withHour(11).withMinute(5));
        mv(MovementType.SORTIE, prod.get("C-118"), sou, null, 25, yassine, now.minusDays(1).withHour(9).withMinute(40));
        mv(MovementType.ENTREE, prod.get("D-009"), null, sou, 150, admin, now.minusDays(2).withHour(16).withMinute(12));
        mv(MovementType.SORTIE, prod.get("E-450"), tun, null, 12, sami, now.minusDays(2).withHour(10).withMinute(30));
        mv(MovementType.TRANSFERT, prod.get("F-072"), tun, sfx, 8, admin, now.minusDays(3).withHour(15).withMinute(48));
        mv(MovementType.SORTIE, prod.get("B-031"), sfx, null, 90, nour, now.minusDays(1).withHour(17).withMinute(2));
        mv(MovementType.SORTIE, prod.get("A-204"), tun, null, 14, sami, now.minusDays(3).withHour(12).withMinute(15));
        mv(MovementType.SORTIE, prod.get("D-009"), sou, null, 20, yassine, now.minusDays(4).withHour(9).withMinute(10));
        mv(MovementType.ENTREE, prod.get("L-010"), null, tun, 300, sami, now.minusDays(5).withHour(10).withMinute(0));
        mv(MovementType.SORTIE, prod.get("L-020"), lac, null, 18, admin, now.minusDays(5).withHour(15).withMinute(30));
        mv(MovementType.TRANSFERT, prod.get("C-130"), tun, lac, 25, sami, now.minusDays(6).withHour(11).withMinute(45));
        // quelques entrées étalées sur 12 semaines (alimente le graphique « Achats »)
        String[] refs = {"A-310", "B-045", "D-016", "E-210", "L-100", "A-120"};
        for (int w = 1; w <= 11; w++) {
            for (int k = 0; k < 2; k++) {
                Product p = prod.get(refs[rnd.nextInt(refs.length)]);
                LocalDateTime when = monday.minusWeeks(w).plusDays(rnd.nextInt(5)).atTime(9 + rnd.nextInt(8), rnd.nextInt(60));
                mv(MovementType.ENTREE, p, null, allSites.get(rnd.nextInt(3)), 40 + rnd.nextInt(8) * 20,
                        staff.get(rnd.nextInt(staff.size())), when);
            }
        }

        // ----- commandes fournisseurs -----
        order(sup.get("ElecPro"), tun, OrderStatus.A_RECEPTIONNER, OrderOrigin.MANUELLE, admin, now.minusDays(6),
                LocalDate.now().plusDays(1), new String[][]{{"A-415", "50"}, {"B-045", "40"}}, prod, null);
        order(sup.get("Câblor"), tun, OrderStatus.RECEPTION_PARTIELLE, OrderOrigin.MANUELLE, admin, now.minusDays(9),
                LocalDate.now().minusDays(1), new String[][]{{"A-310", "100"}, {"A-120", "300"}, {"A-050", "500"}}, prod,
                new int[]{60, 180, 0});
        order(sup.get("Voltix"), tun, OrderStatus.A_VALIDER, OrderOrigin.IA, sami, now.minusDays(1),
                LocalDate.now().plusDays(5), new String[][]{{"L-010", "200"}, {"L-020", "100"}}, prod, null);
        order(sup.get("Tunis Tubes"), sfx, OrderStatus.A_VALIDER, OrderOrigin.IA, nour, now.minusHours(20),
                LocalDate.now().plusDays(6), new String[][]{{"D-100", "60"}}, prod, null);
        order(sup.get("Voltix"), tun, OrderStatus.TERMINEE, OrderOrigin.IA, admin, now.minusDays(16),
                LocalDate.now().minusDays(10), new String[][]{{"E-210", "150"}}, prod, new int[]{150});

        // ----- un inventaire en cours à l'Entrepôt Tunis -----
        Inventory inv = new Inventory();
        inv.setSite(tun);
        inv.setCreatedBy(sami);
        inv.setCreatedAt(now.minusDays(1));
        int n = 0;
        List<StockLevel> tunLevels = new ArrayList<>(levels.findBySite(tun));
        tunLevels.sort(Comparator.comparing((StockLevel l) -> l.getProduct().getRef()));
        for (StockLevel l : tunLevels) {
            InventoryLine line = new InventoryLine();
            line.setInventory(inv);
            line.setProduct(l.getProduct());
            line.setTheoretical(l.getQuantity());
            if (n < 18) {
                int counted = l.getQuantity();
                if (l.getProduct().getRef().equals("D-009")) {
                    counted -= 6;
                } else if (l.getProduct().getRef().equals("B-031")) {
                    counted -= 1;
                } else if (l.getProduct().getRef().equals("E-450")) {
                    counted += 2;
                }
                line.setCounted(counted);
            }
            inv.getLines().add(line);
            n++;
        }
        inventories.save(inv);

        // ----- journal de l'IA (exemples) -----
        ai(admin, "Quels produits vont manquer ?", "prevision_demande, stock_par_site", 1800, AiResult.VALIDEE, now.minusMinutes(25), "llm");
        ai(sami, "Transférer 40 unités A-204", "stock_par_site, verifier_transfert", 1200, AiResult.EN_ATTENTE, now.minusMinutes(70), "llm");
        ai(nour, "Analyse la réf. D-009", "prevision_demande", 2400, AiResult.REPONSE_SEULE, now.minusMinutes(110), "llm");
        ai(admin, "Commander 200 unités D-009", "fournisseur_info, proposer_commande", 2100, AiResult.REFUSEE, now.minusMinutes(150), "llm");
        ai(yassine, "Stock de B-031 à Sfax", "stock_par_site", 900, AiResult.REPONSE_SEULE, now.minusMinutes(190), "llm");
    }

    // ---------------------------------------------------------------- aides

    private Site site(String code, String name, String type, String city, int locations) {
        Site s = new Site();
        s.setCode(code);
        s.setName(name);
        s.setType(type);
        s.setCity(city);
        s.setLocations(locations);
        return sites.save(s);
    }

    private Category category(String name, String description, int min) {
        Category c = new Category();
        c.setName(name);
        c.setDescription(description);
        c.setDefaultMin(min);
        return categories.save(c);
    }

    private Supplier supplier(String name, String email, String phone, int lead, int punctuality) {
        Supplier s = new Supplier();
        s.setName(name);
        s.setEmail(email);
        s.setPhone(phone);
        s.setLeadTimeDays(lead);
        s.setPunctuality(punctuality);
        return suppliers.save(s);
    }

    private AppUser user(String name, String email, String password, Role role, Site site) {
        AppUser u = new AppUser();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        u.setSite(site);
        return users.save(u);
    }

    private SaleRecord sale(Product p, Site s, LocalDate week, int qty) {
        SaleRecord r = new SaleRecord();
        r.setProduct(p);
        r.setSite(s);
        r.setWeekStart(week);
        r.setQuantity(qty);
        return r;
    }

    private void mv(MovementType type, Product p, Site from, Site to, int qty, AppUser u, LocalDateTime when) {
        StockMovement m = new StockMovement();
        m.setType(type);
        m.setProduct(p);
        m.setFromSite(from);
        m.setToSite(to);
        m.setQuantity(qty);
        m.setUser(u);
        m.setCreatedAt(when);
        m.setNote("Données de démonstration");
        movements.save(m);
    }

    private void order(Supplier s, Site site, OrderStatus status, OrderOrigin origin, AppUser by, LocalDateTime created,
                       LocalDate expected, String[][] lines, Map<String, Product> prod, int[] received) {
        PurchaseOrder o = new PurchaseOrder();
        o.setSupplier(s);
        o.setDeliverySite(site);
        o.setStatus(status);
        o.setOrigin(origin);
        o.setCreatedBy(by);
        o.setCreatedAt(created);
        o.setExpectedAt(expected);
        if (status != OrderStatus.A_VALIDER) {
            o.setValidatedBy(by);
            o.setValidatedAt(created.plusHours(2));
        }
        for (int i = 0; i < lines.length; i++) {
            OrderLine l = new OrderLine();
            l.setOrder(o);
            l.setProduct(prod.get(lines[i][0]));
            l.setQuantity(Integer.parseInt(lines[i][1]));
            l.setUnitPrice(l.getProduct().getPurchasePrice());
            l.setReceived(received != null && i < received.length ? received[i] : 0);
            o.getLines().add(l);
        }
        orders.save(o);
    }

    private void ai(AppUser u, String question, String tools, long ms, AiResult result, LocalDateTime when, String mode) {
        AiLog l = new AiLog();
        l.setUser(u);
        l.setQuestion(question);
        l.setTools(tools);
        l.setDurationMs(ms);
        l.setResult(result);
        l.setCreatedAt(when);
        l.setMode(mode);
        StringBuilder st = new StringBuilder();
        for (String t : tools.split(", ")) {
            st.append(t).append("|Outil exécuté\n");
        }
        l.setSteps(st.toString());
        aiLogs.save(l);
    }
}
