package com.stokai.service;

/**
 * Calcul de prévision volontairement simple et explicable (pas de boîte noire) :
 * prévision journalière = moyenne des ventes sur N semaines x (1 + tendance récente).
 */
public final class ForecastMath {

    private ForecastMath() {
    }

    public static double mean(double[] v) {
        if (v == null || v.length == 0) {
            return 0;
        }
        double s = 0;
        for (double x : v) {
            s += x;
        }
        return s / v.length;
    }

    /** Tendance : moyenne des 3 dernières semaines comparée aux semaines précédentes, bornée entre -20 % et +40 %. */
    public static double growth(double[] weekly) {
        if (weekly == null || weekly.length < 4) {
            return 0;
        }
        int n = weekly.length;
        double[] recent = new double[3];
        double[] older = new double[n - 3];
        System.arraycopy(weekly, n - 3, recent, 0, 3);
        System.arraycopy(weekly, 0, older, 0, n - 3);
        double o = mean(older);
        if (o <= 0) {
            return 0;
        }
        double g = mean(recent) / o - 1;
        return Math.max(-0.2, Math.min(0.4, g));
    }

    public static double dailyForecast(double[] weekly) {
        return mean(weekly) / 7.0 * (1 + growth(weekly));
    }

    /** Jours restants avant la rupture (999 si la demande est quasi nulle). */
    public static double daysLeft(int available, double daily) {
        if (daily < 0.05) {
            return 999;
        }
        return Math.max(0, available) / daily;
    }

    /**
     * Quantité conseillée : couvrir (délai fournisseur + 14 jours) avec une marge de sécurité,
     * puis revenir au seuil minimum. Arrondie à la dizaine supérieure.
     */
    public static int suggestQuantity(double daily, int leadDays, double margin, int minQty, int available) {
        double target = daily * (leadDays + 14) * (1 + margin) + minQty - available;
        if (target <= 0) {
            return 0;
        }
        int q = (int) Math.ceil(target);
        return ((q + 9) / 10) * 10;
    }
}
