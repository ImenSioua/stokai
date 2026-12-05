package com.stokai;

import com.stokai.service.ForecastMath;
import com.stokai.service.MiniJson;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ForecastMathTest {

    @Test
    void meanOfWeeklySales() {
        assertEquals(10.0, ForecastMath.mean(new double[]{8, 10, 12}), 0.0001);
        assertEquals(0.0, ForecastMath.mean(new double[]{}), 0.0001);
    }

    @Test
    void growthIsZeroWhenDemandIsStable() {
        assertEquals(0.0, ForecastMath.growth(new double[]{10, 10, 10, 10, 10, 10, 10, 10}), 0.0001);
    }

    @Test
    void growthIsBoundedAt40Percent() {
        double g = ForecastMath.growth(new double[]{10, 10, 10, 10, 10, 50, 50, 50});
        assertEquals(0.4, g, 0.0001);
    }

    @Test
    void dailyForecastIncludesTrend() {
        double[] stable = {14, 14, 14, 14, 14, 14, 14, 14};
        assertEquals(2.0, ForecastMath.dailyForecast(stable), 0.0001);
        double[] rising = {10, 10, 10, 10, 10, 12, 12, 12};
        assertTrue(ForecastMath.dailyForecast(rising) > ForecastMath.mean(rising) / 7.0);
    }

    @Test
    void daysLeftIsHugeWhenNoDemand() {
        assertEquals(999, ForecastMath.daysLeft(50, 0.0), 0.0001);
        assertEquals(6.0, ForecastMath.daysLeft(18, 3.0), 0.0001);
    }

    @Test
    void suggestedQuantityCoversLeadTimeAndSafetyMargin() {
        // 3 / jour, livraison 2 jours + 14 jours de couverture, marge 10 %, seuil 50, stock 18
        int q = ForecastMath.suggestQuantity(3.0, 2, 0.10, 50, 18);
        assertTrue(q >= 80, "quantité conseillée trop faible : " + q);
        assertEquals(0, q % 10);
    }

    @Test
    void noSuggestionWhenStockIsComfortable() {
        assertEquals(0, ForecastMath.suggestQuantity(0.5, 2, 0.10, 20, 500));
    }

    @Test
    @SuppressWarnings("unchecked")
    void miniJsonRoundTrip() {
        Map<String, Object> m = MiniJson.parseObject(
                "{\"a\":1,\"b\":[true,null,\"x\\n\\\"y\\\"\"],\"c\":{\"d\":2.5}}");
        assertEquals(1L, m.get("a"));
        assertEquals(List.of(true, "x\n\"y\""), ((List<Object>) m.get("b")).stream().filter(o -> o != null).toList());
        assertEquals(2.5, ((Map<String, Object>) m.get("c")).get("d"));
        String out = MiniJson.write(Map.of("k", "v\"q"));
        assertEquals("{\"k\":\"v\\\"q\"}", out);
    }
}
