package com.stokai.service;

import com.stokai.domain.AppSetting;
import com.stokai.repo.AppSettingRepository;
import org.springframework.stereotype.Service;

/** Réglages de l'IA modifiables par l'administrateur (stockés en base). */
@Service
public class SettingsService {

    private final AppSettingRepository repo;

    public SettingsService(AppSettingRepository repo) {
        this.repo = repo;
    }

    public int historyWeeks() {
        return readInt("historyWeeks", 8);
    }

    public int safetyMarginPct() {
        return readInt("safetyMarginPct", 10);
    }

    public double safetyMargin() {
        return safetyMarginPct() / 100.0;
    }

    public void save(int historyWeeks, int safetyMarginPct) {
        if (historyWeeks != 8 && historyWeeks != 12) {
            throw new BusinessException("La période d'historique doit être de 8 ou 12 semaines.");
        }
        if (safetyMarginPct != 10 && safetyMarginPct != 20) {
            throw new BusinessException("La marge de sécurité doit être de 10 % ou 20 %.");
        }
        repo.save(new AppSetting("historyWeeks", String.valueOf(historyWeeks)));
        repo.save(new AppSetting("safetyMarginPct", String.valueOf(safetyMarginPct)));
    }

    private int readInt(String key, int fallback) {
        return repo.findById(key).map(s -> {
            try {
                return Integer.parseInt(s.getValue());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }).orElse(fallback);
    }
}
