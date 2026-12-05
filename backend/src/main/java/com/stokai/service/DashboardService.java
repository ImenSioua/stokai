package com.stokai.service;

import com.stokai.domain.*;
import com.stokai.repo.*;
import com.stokai.service.ForecastService.Forecast;
import com.stokai.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DashboardService {

    private static final int PAST_WEEKS = 12;
    private static final int FUTURE_WEEKS = 4;

    private final ProductRepository products;
    private final SiteRepository sites;
    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final ForecastService forecasts;
    private final ReplenishmentService replenishment;
    private final AlertService alerts;

    public DashboardService(ProductRepository products, SiteRepository sites, StockLevelRepository levels,
                            StockMovementRepository movements, ForecastService forecasts,
                            ReplenishmentService replenishment, AlertService alerts) {
        this.products = products;
        this.sites = sites;
        this.levels = levels;
        this.movements = movements;
        this.forecasts = forecasts;
        this.replenishment = replenishment;
        this.alerts = alerts;
    }

    @Transactional(readOnly = true)
    public Dashboard build() {
        List<StockLevel> all = levels.findAll();
        BigDecimal value = BigDecimal.ZERO;
        int totalStock = 0;
        List<LowRow> low = new ArrayList<>();
        for (StockLevel l : all) {
            if (!l.getProduct().isActive()) {
                continue;
            }
            int q = Math.max(0, l.getQuantity());
            totalStock += q;
            value = value.add(l.getProduct().getPurchasePrice().multiply(BigDecimal.valueOf(q)));
            if (l.available() < l.getMinQty()) {
                boolean critical = l.available() <= l.getMinQty() * 0.5;
                low.add(new LowRow(l.getProduct().getName() + " · Réf. " + l.getProduct().getRef(),
                        l.getSite().getName(), l.available(), l.getMinQty(), critical ? "Critique" : "Bas"));
            }
        }
        low.sort(Comparator.comparingDouble((LowRow r) -> r.min() == 0 ? 1 : (double) r.qty() / r.min()));
        List<LowRow> lowTop = low.size() > 8 ? new ArrayList<>(low.subList(0, 8)) : low;

        List<Forecast> fc = forecasts.forecastAll();
        long ruptures = fc.stream().filter(f -> f.daysLeft() <= 14).count();
        AlertsView av = alerts.view();

        List<Kpi> kpis = List.of(
                new Kpi("Produits actifs", fmtInt(products.countByActiveTrue()), "sur " + sites.count() + " sites"),
                new Kpi("Valeur du stock", fmtValue(value), "mise à jour à l'instant"),
                new Kpi("Alertes de seuil", String.valueOf(av.threshold() + av.negative()), "à traiter aujourd'hui"),
                new Kpi("Ruptures prévues par l'IA", String.valueOf(ruptures), "dans les 14 prochains jours"));

        // ----- graphique : ventes réelles, achats (entrées) et stock reconstitué + prévision -----
        LocalDate monday = StockService.mondayOf(LocalDate.now());
        LocalDate start = monday.minusWeeks(PAST_WEEKS);
        double[] sales = forecasts.totalWeekly(PAST_WEEKS);
        double[] purchases = new double[PAST_WEEKS];
        for (StockMovement m : movements.findByCreatedAtAfterOrderByCreatedAtDesc(start.atStartOfDay())) {
            if (m.getType() == MovementType.ENTREE) {
                long idx = ChronoUnit.WEEKS.between(start, m.getCreatedAt().toLocalDate());
                if (idx >= 0 && idx < PAST_WEEKS) {
                    purchases[(int) idx] += m.getQuantity();
                }
            }
        }
        double[] stockSeries = new double[PAST_WEEKS];
        stockSeries[PAST_WEEKS - 1] = totalStock;
        for (int k = PAST_WEEKS - 1; k >= 1; k--) {
            stockSeries[k - 1] = Math.max(0, stockSeries[k] + sales[k] - purchases[k]);
        }
        double weeklyForecast = 0;
        for (Forecast f : fc) {
            weeklyForecast += f.daily() * 7;
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM");
        List<String> labels = new ArrayList<>();
        for (int k = 0; k < PAST_WEEKS + FUTURE_WEEKS; k++) {
            labels.add(start.plusWeeks(k).format(fmt));
        }
        List<Double> stock = new ArrayList<>();
        List<Double> stockF = new ArrayList<>();
        List<Double> purch = new ArrayList<>();
        List<Double> sal = new ArrayList<>();
        List<Double> salF = new ArrayList<>();
        for (int k = 0; k < PAST_WEEKS + FUTURE_WEEKS; k++) {
            if (k < PAST_WEEKS) {
                stock.add(round(stockSeries[k]));
                purch.add(round(purchases[k]));
                sal.add(round(sales[k]));
                stockF.add(k == PAST_WEEKS - 1 ? round(stockSeries[k]) : null);
                salF.add(k == PAST_WEEKS - 1 ? round(sales[k]) : null);
            } else {
                int j = k - PAST_WEEKS + 1;
                stock.add(null);
                purch.add(null);
                sal.add(null);
                stockF.add(round(Math.max(0, totalStock - weeklyForecast * j)));
                salF.add(round(weeklyForecast));
            }
        }
        ChartData chart = new ChartData(labels, stock, stockF, purch, sal, salF);

        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        double in = 0;
        double out = 0;
        for (StockMovement m : movements.findByCreatedAtAfterOrderByCreatedAtDesc(monthStart)) {
            if (m.getType() == MovementType.ENTREE) {
                in += m.getQuantity();
            } else if (m.getType() == MovementType.SORTIE) {
                out += m.getQuantity();
            }
        }
        double soldPeriod = Arrays.stream(sales).sum();
        double rotation = totalStock <= 0 ? 0 : Math.round(soldPeriod * (52.0 / PAST_WEEKS) / totalStock * 10) / 10.0;

        List<Suggestion> recos = replenishment.suggestions();
        if (recos.size() > 3) {
            recos = new ArrayList<>(recos.subList(0, 3));
        }
        return new Dashboard(kpis, chart, in, out, rotation, recos, lowTop);
    }

    private Double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private String fmtInt(long n) {
        return String.format(Locale.FRENCH, "%,d", n);
    }

    private String fmtValue(BigDecimal v) {
        double d = v.doubleValue();
        if (d >= 1_000_000) {
            return String.format(Locale.FRENCH, "%.2f M DT", d / 1_000_000);
        }
        return String.format(Locale.FRENCH, "%,.0f DT", d);
    }
}
