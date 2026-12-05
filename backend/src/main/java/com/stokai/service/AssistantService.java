package com.stokai.service;

import com.stokai.domain.AiLog;
import com.stokai.domain.AiResult;
import com.stokai.domain.AppUser;
import com.stokai.repo.AiLogRepository;
import com.stokai.service.AssistantTools.Context;
import com.stokai.service.AssistantTools.ToolResult;
import com.stokai.web.Dtos.*;
import org.springframework.stereotype.Service;

import java.util.*;

/** Agent IA : le LLM choisit des outils, l'application les exécute, puis le LLM rédige la réponse. */
@Service
public class AssistantService {

    private static final int MAX_ROUNDS = 5;

    private static final String SYSTEM_PROMPT =
            "Tu es l'assistant de Stokaï, une application de gestion de stock de matériel électrique utilisée par "
                    + "des magasiniers et des administrateurs. Réponds en français, en phrases courtes et claires. "
                    + "Pour toute question sur le stock, les ventes, les fournisseurs, les transferts ou les alertes, "
                    + "utilise TOUJOURS les outils : n'invente jamais un chiffre. "
                    + "Tu ne peux effectuer AUCUNE action toi-même (commande, transfert, modification) : tu peux seulement "
                    + "proposer, et l'humain valide avec un bouton. Si tu recommandes de commander, appelle d'abord "
                    + "prevision_demande (sans argument) puis proposer_commande. Si un outil ne trouve pas l'information, "
                    + "dis-le honnêtement. N'écris pas de tableau : un tableau est affiché automatiquement par l'application "
                    + "quand tu appelles proposer_commande. Quand des produits risquent de manquer, appelle proposer_commande "
                    + "puis résume en 2 ou 3 phrases.";

    private final LlmClient llm;
    private final LocalAssistant local;
    private final AssistantTools tools;
    private final AiLogService aiLog;
    private final AiLogRepository logs;

    public AssistantService(LlmClient llm, LocalAssistant local, AssistantTools tools, AiLogService aiLog,
                            AiLogRepository logs) {
        this.llm = llm;
        this.local = local;
        this.tools = tools;
        this.aiLog = aiLog;
        this.logs = logs;
    }

    public ChatResponse chat(AppUser user, String message) {
        if (message == null || message.isBlank()) {
            throw new BusinessException("Écrivez votre question.");
        }
        String question = message.trim();
        if (question.length() > 500) {
            question = question.substring(0, 500);
        }
        long t0 = System.currentTimeMillis();
        Context ctx = new Context();
        String answer = null;
        String mode = "local";
        String error = null;

        if (llm.configured()) {
            try {
                answer = runAgent(question, ctx);
                mode = "llm";
                if (!ctx.suggestions.isEmpty()) {
                    ctx.canPrepare = true; // des propositions existent : l'humain peut les valider par bouton
                }
            } catch (RuntimeException e) {
                error = e.getMessage();
                ctx = new Context();
            }
        }
        if (answer == null) {
            answer = local.answer(question, ctx);
            mode = llm.configured() ? "secours" : "local";
        }
        long ms = System.currentTimeMillis() - t0;
        AiResult result = ctx.canPrepare ? AiResult.EN_ATTENTE : AiResult.REPONSE_SEULE;
        AiLog log = aiLog.log(user, question, ctx.steps, ms, result, answer, mode, error);
        return new ChatResponse(log.getId(), question, answer, ctx.steps, ctx.canPrepare ? ctx.suggestions : List.of(),
                ctx.canPrepare, ms, mode, log.getCreatedAt());
    }

    @SuppressWarnings("unchecked")
    private String runAgent(String question, Context ctx) {
        List<Object> messages = new ArrayList<>();
        messages.add(msg("system", SYSTEM_PROMPT));
        messages.add(msg("user", question));
        List<Object> toolDefs = toolDefinitions();
        for (int round = 0; round < MAX_ROUNDS; round++) {
            Map<String, Object> m = llm.chat(messages, toolDefs);
            List<Object> calls = m.get("tool_calls") instanceof List ? (List<Object>) m.get("tool_calls") : List.of();
            Object content = m.get("content");
            if (calls.isEmpty()) {
                String text = content == null ? "" : String.valueOf(content).trim();
                if (text.isEmpty()) {
                    throw new IllegalStateException("Réponse vide du service d'IA");
                }
                return text;
            }
            Map<String, Object> assistant = new LinkedHashMap<>();
            assistant.put("role", "assistant");
            assistant.put("content", content == null ? "" : String.valueOf(content));
            assistant.put("tool_calls", calls);
            messages.add(assistant);
            for (Object c : calls) {
                Map<String, Object> call = (Map<String, Object>) c;
                Map<String, Object> fn = (Map<String, Object>) call.get("function");
                String name = String.valueOf(fn.get("name"));
                Map<String, Object> args = new LinkedHashMap<>();
                Object raw = fn.get("arguments");
                if (raw instanceof String && !((String) raw).isBlank() && !"null".equals(((String) raw).trim())) {
                    try {
                        args = MiniJson.parseObject((String) raw);
                    } catch (RuntimeException e) {
                        args = new LinkedHashMap<>();
                    }
                }
                ToolResult r = tools.run(name, args, ctx);
                Map<String, Object> toolMsg = new LinkedHashMap<>();
                toolMsg.put("role", "tool");
                toolMsg.put("tool_call_id", String.valueOf(call.get("id")));
                Map<String, Object> payload = new LinkedHashMap<>(r.data());
                payload.put("texte", r.text());
                toolMsg.put("content", MiniJson.write(payload));
                messages.add(toolMsg);
            }
        }
        throw new IllegalStateException("L'agent n'a pas terminé dans le nombre d'étapes autorisé");
    }

    private Map<String, Object> msg(String role, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    private List<Object> toolDefinitions() {
        List<Object> defs = new ArrayList<>();
        defs.add(tool("stock_par_site", "Donne le stock d'un produit dans chaque site.",
                Map.of("query", prop("string", "Référence (ex. A-204) ou nom du produit"))));
        defs.add(tool("prevision_demande",
                "Prévision de la demande. Sans argument : liste des produits qui vont manquer et les actions conseillées. "
                        + "Avec une référence : prévision détaillée de ce produit.",
                Map.of("query", prop("string", "Référence ou nom du produit (facultatif)"))));
        defs.add(tool("fournisseur_info", "Délai de livraison et ponctualité d'un fournisseur ou du fournisseur d'un produit.",
                Map.of("query", prop("string", "Nom du fournisseur ou référence du produit"))));
        defs.add(tool("alertes_semaine", "Résumé des alertes en cours (seuils, stocks négatifs, anomalies).", Map.of()));
        Map<String, Object> tr = new LinkedHashMap<>();
        tr.put("query", prop("string", "Référence du produit"));
        tr.put("site_origine", prop("string", "Site d'origine (ex. Sfax)"));
        tr.put("site_destination", prop("string", "Site de destination (ex. Tunis)"));
        tr.put("quantite", prop("number", "Quantité à transférer"));
        defs.add(tool("verifier_transfert", "Vérifie si un transfert est possible (ne l'exécute pas).", tr));
        defs.add(tool("proposer_commande", "Prépare une proposition de commande, en attente de validation humaine.", Map.of()));
        return defs;
    }

    private Map<String, Object> prop(String type, String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type);
        p.put("description", description);
        return p;
    }

    private Map<String, Object> tool(String name, String description, Map<String, Object> properties) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");
        params.put("properties", properties);
        params.put("required", new ArrayList<String>());
        Map<String, Object> fn = new LinkedHashMap<>();
        fn.put("name", name);
        fn.put("description", description);
        fn.put("parameters", params);
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("type", "function");
        t.put("function", fn);
        return t;
    }

    public List<HistoryItem> history(AppUser user) {
        List<HistoryItem> out = new ArrayList<>();
        for (AiLog l : logs.findTop15ByUserOrderByCreatedAtDesc(user)) {
            String q = l.getQuestion() == null ? "" : l.getQuestion();
            boolean decision = q.startsWith("Validation de ") || q.startsWith("Refus de ");
            if (!decision && l.getAnswer() != null) {
                out.add(new HistoryItem(l.getId(), l.getQuestion(), l.getCreatedAt()));
            }
        }
        return out;
    }
}