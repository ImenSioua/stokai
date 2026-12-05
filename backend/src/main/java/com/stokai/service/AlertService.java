package com.stokai.service;

import com.stokai.domain.MovementType;
import com.stokai.domain.StockLevel;
import com.stokai.domain.StockMovement;
import com.stokai.repo.StockMovementRepository;
import com.stokai.repo.StockLevelRepository;
import com.stokai.service.ForecastService.Forecast;
import com.stokai.web.Dtos.AlertDto;
import com.stokai.web.Dtos.AlertsView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Alertes calculées en direct : seuils, stocks négatifs, mouvements inhabituels et ruptures probables. */
@Service
public class AlertService {

    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final ForecastService forecasts;

    public AlertService(StockLevelRepository levels, StockMovementRepository movements, ForecastService forecasts) {
        this.levels = levels;
        this.movements = movements;
        this.forecasts = forecasts;
    }

    @Transactional(readOnly = true)
    public AlertsView view() {
        List<AlertDto> items = new ArrayList<>();
        List<StockMovement> recent = movements.findTop200ByOrderByCreatedAtDesc();
        Map<Long, LocalDateTime> lastMove = new HashMap<>();
        for (StockMovement m : recent) {
            lastMove.putIfAbsent(m.getProduct().getId(), m.getCreatedAt());
        }
        LocalDateTime now = LocalDateTime.now();
        List<Forecast> all = forecasts.forecastAll();
        Map<String, Forecast> byLevel = new HashMap<>();
        for (Forecast f : all) {
            byLevel.put(f.level().getProduct().getId() + "-" + f.level().getSite().getId(), f);
        }

        for (Forecast f : all) {
            StockLevel l = f.level();
            String ref = l.getProduct().getRef();
            String title = l.getProduct().getName() + " · " + ref;
            LocalDateTime at = lastMove.getOrDefault(l.getProduct().getId(), now.minusDays(1));
            if (l.getQuantity() < 0) {
                items.add(new AlertDto("negatif-" + l.getId(), "NEGATIF", "Stock négatif", "RED",
                        "Stock négatif · Réf. " + ref,
                        "Le stock de " + l.getSite().getName() + " est négatif (" + l.getQuantity()
                                + "). Une sortie a été enregistrée sans entrée correspondante.",
                        at, "Corriger", "/inventaires"));
            } else if (l.available() < l.getMinQty()) {
                boolean critical = l.available() <= l.getMinQty() * 0.5;
                items.add(new AlertDto("seuil-" + l.getId(), "SEUIL", "Seuil minimum", critical ? "RED" : "AMBER",
                        title, "Le stock est de " + l.available() + " unités pour un seuil de " + l.getMinQty()
                        + " au site « " + l.getSite().getName() + " ».", at, "Commander", "/reapprovisionnement"));
            } else if (f.daysLeft() <= 14) {
                items.add(new AlertDto("rupture-" + l.getId(), "IA_RUPTURE", "Détectée par l'IA", "INDIGO",
                        "Rupture probable · Réf. " + ref,
                        "Au rythme actuel, « " + l.getProduct().getName() + " » sera épuisé à "
                                + l.getSite().getName() + " dans " + (int) Math.floor(f.daysLeft()) + " jours.",
                        now.minusHours(6), "Voir la proposition", "/reapprovisionnement"));
            }
        }

        // Mouvements inhabituels : une sortie de plus de 5 fois la consommation journalière du site.
        LocalDateTime weekAgo = now.minusDays(7);
        for (StockMovement m : recent) {
            if (m.getType() != MovementType.SORTIE || m.getCreatedAt().isBefore(weekAgo) || m.getFromSite() == null) {
                continue;
            }
            Forecast f = byLevel.get(m.getProduct().getId() + "-" + m.getFromSite().getId());
            double daily = f == null ? 1 : Math.max(1, f.daily());
            if (m.getQuantity() >= 20 && m.getQuantity() >= 5 * daily) {
                int times = (int) Math.round(m.getQuantity() / daily);
                items.add(new AlertDto("mouvement-" + m.getId(), "IA_ANOMALIE", "Détectée par l'IA", "INDIGO",
                        "Mouvement inhabituel · Réf. " + m.getProduct().getRef(),
                        "Une sortie de " + m.getQuantity() + " unités en une fois est environ " + times
                                + " fois supérieure à la consommation habituelle d'une journée. À vérifier.",
                        m.getCreatedAt(), "Vérifier", "/mouvements"));
            }
        }

        items.sort(Comparator.comparingInt((AlertDto a) -> rank(a.severity())).thenComparing(AlertDto::at,
                Comparator.reverseOrder()));
        int threshold = 0, negative = 0, ai = 0;
        for (AlertDto a : items) {
            if (a.kind().equals("SEUIL")) {
                threshold++;
            } else if (a.kind().equals("NEGATIF")) {
                negative++;
            } else {
                ai++;
            }
        }
        return new AlertsView(items.size(), threshold, negative, ai, items);
    }

    private int rank(String severity) {
        return "RED".equals(severity) ? 0 : "AMBER".equals(severity) ? 1 : 2;
    }
}
