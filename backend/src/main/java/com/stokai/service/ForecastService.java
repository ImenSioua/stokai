package com.stokai.service;

import com.stokai.domain.SaleRecord;
import com.stokai.domain.StockLevel;
import com.stokai.repo.SaleRecordRepository;
import com.stokai.repo.StockLevelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Prévision de la demande par produit et par site, à partir de l'historique des ventes. */
@Service
public class ForecastService {

    /** Résultat de prévision pour un produit dans un site. */
    public record Forecast(StockLevel level, double daily, double growth, double daysLeft, double[] weekly) {
    }

    private final StockLevelRepository levels;
    private final SaleRecordRepository sales;
    private final SettingsService settings;

    public ForecastService(StockLevelRepository levels, SaleRecordRepository sales, SettingsService settings) {
        this.levels = levels;
        this.sales = sales;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public List<Forecast> forecastAll() {
        int weeks = settings.historyWeeks();
        Map<String, double[]> series = loadSeries(weeks);
        List<Forecast> out = new ArrayList<>();
        for (StockLevel l : levels.findAll()) {
            if (!l.getProduct().isActive()) {
                continue;
            }
            out.add(build(l, series.get(key(l.getProduct().getId(), l.getSite().getId())), weeks));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Forecast forecast(StockLevel level) {
        int weeks = settings.historyWeeks();
        Map<String, double[]> series = loadSeries(weeks);
        return build(level, series.get(key(level.getProduct().getId(), level.getSite().getId())), weeks);
    }

    /** Ventes hebdomadaires totales (toutes références) des {@code weeks} dernières semaines terminées. */
    @Transactional(readOnly = true)
    public double[] totalWeekly(int weeks) {
        LocalDate currentMonday = StockService.mondayOf(LocalDate.now());
        LocalDate start = currentMonday.minusWeeks(weeks);
        double[] total = new double[weeks];
        for (SaleRecord r : sales.findByWeekStartGreaterThanEqual(start)) {
            long idx = ChronoUnit.WEEKS.between(start, r.getWeekStart());
            if (idx >= 0 && idx < weeks) {
                total[(int) idx] += r.getQuantity();
            }
        }
        return total;
    }

    private Forecast build(StockLevel l, double[] weekly, int weeks) {
        double[] w = weekly == null ? new double[weeks] : weekly;
        double daily = ForecastMath.dailyForecast(w);
        double growth = ForecastMath.growth(w);
        double daysLeft = ForecastMath.daysLeft(l.available(), daily);
        return new Forecast(l, daily, growth, daysLeft, w);
    }

    private Map<String, double[]> loadSeries(int weeks) {
        LocalDate currentMonday = StockService.mondayOf(LocalDate.now());
        LocalDate start = currentMonday.minusWeeks(weeks);
        Map<String, double[]> map = new HashMap<>();
        for (SaleRecord r : sales.findByWeekStartGreaterThanEqual(start)) {
            if (!r.getWeekStart().isBefore(currentMonday)) {
                continue; // la semaine en cours est incomplète : on l'ignore
            }
            long idx = ChronoUnit.WEEKS.between(start, r.getWeekStart());
            if (idx < 0 || idx >= weeks) {
                continue;
            }
            double[] arr = map.computeIfAbsent(key(r.getProduct().getId(), r.getSite().getId()),
                    k -> new double[weeks]);
            arr[(int) idx] += r.getQuantity();
        }
        return map;
    }

    private String key(Long productId, Long siteId) {
        return productId + "-" + siteId;
    }
}
