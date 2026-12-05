package com.stokai.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Couche d'abstraction vers un LLM compatible « OpenAI » (Groq par défaut, gratuit).
 * Pour changer de fournisseur (Ollama, Gemini...) il suffit de modifier l'URL, le modèle et la clé
 * dans application.properties : le reste de l'application ne change pas.
 */
@Component
public class LlmClient {

    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public LlmClient(@Value("${stokai.llm.base-url}") String baseUrl,
                     @Value("${stokai.llm.model}") String model,
                     @Value("${stokai.llm.api-key:}") String apiKey) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public boolean configured() {
        return !apiKey.isEmpty() && !apiKey.contains("COLLEZ");
    }

    public String model() {
        return model;
    }

    /** Envoie la conversation + la liste des outils, renvoie le message du modèle (objet JSON « message »). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chat(List<Object> messages, List<Object> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("tools", tools);
        body.put("tool_choice", "auto");
        body.put("temperature", 0.2);
        body.put("max_tokens", 800);
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(MiniJson.write(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                String b = resp.body() == null ? "" : resp.body();
                throw new IllegalStateException("Le service d'IA a répondu " + resp.statusCode()
                        + (b.length() > 160 ? " " + b.substring(0, 160) : " " + b));
            }
            Map<String, Object> json = MiniJson.parseObject(resp.body());
            List<Object> choices = (List<Object>) json.get("choices");
            Map<String, Object> first = (Map<String, Object>) choices.get(0);
            return (Map<String, Object>) first.get("message");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Appel à l'IA interrompu");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Service d'IA injoignable : " + e.getMessage());
        }
    }
}
