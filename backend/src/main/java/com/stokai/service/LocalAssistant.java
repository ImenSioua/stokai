package com.stokai.service;

import com.stokai.service.AssistantTools.Context;
import com.stokai.service.AssistantTools.ToolResult;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Assistant de secours SANS LLM : il comprend les questions les plus fréquentes avec des règles simples
 * et utilise les mêmes outils que l'agent. L'application fonctionne donc même sans clé ni internet.
 */
@Component
public class LocalAssistant {

    private static final Pattern REF = Pattern.compile("\\b([a-zA-Z]-\\d{3})\\b");
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{1,5})\\b");

    private final AssistantTools tools;

    public LocalAssistant(AssistantTools tools) {
        this.tools = tools;
    }

    public String answer(String question, Context ctx) {
        String q = AssistantTools.norm(question);
        Matcher refMatch = REF.matcher(question);
        String ref = refMatch.find() ? refMatch.group(1).toUpperCase(Locale.ROOT) : "";

        if (q.contains("transf")) {
            return transfer(question, q, ref, ctx);
        }
        if (q.contains("alerte") || q.contains("resume")) {
            return tools.run("alertes_semaine", Map.of(), ctx).text();
        }
        if (q.contains("fournisseur")) {
            return tools.run("fournisseur_info", Map.of("query", ref.isEmpty() ? question : ref), ctx).text();
        }
        if (!ref.isEmpty() && (q.contains("analys") || q.contains("prevision") || q.contains("stock") || q.length() < 40)) {
            StringBuilder sb = new StringBuilder();
            sb.append(tools.run("stock_par_site", Map.of("query", ref), ctx).text()).append("\n");
            sb.append(tools.run("prevision_demande", Map.of("query", ref), ctx).text()).append("\n");
            sb.append(tools.run("fournisseur_info", Map.of("query", ref), ctx).text());
            return sb.toString();
        }
        if (q.contains("manqu") || q.contains("rupture") || q.contains("command") || q.contains("reappro")
                || q.contains("prevoi") || q.contains("prevision") || q.contains("besoin")) {
            ToolResult r = tools.run("prevision_demande", Map.of(), ctx);
            tools.run("proposer_commande", Map.of(), ctx);
            return r.text() + (ctx.canPrepare ? " Voici ce que je recommande. Souhaitez-vous que je prépare la commande ?" : "");
        }
        if (q.contains("stock")) {
            Optional<com.stokai.domain.Product> p = tools.findProduct(question.replaceAll("(?i)stock|de|du|la|le|les|des|\\?", " ").trim());
            if (p.isPresent()) {
                return tools.run("stock_par_site", Map.of("query", p.get().getRef()), ctx).text();
            }
        }
        return "Je n'ai pas bien compris. Essayez par exemple : « Quels produits vont manquer ? », "
                + "« Analyse la réf. A-204 », « Résumé des alertes » ou « Puis-je transférer 40 unités de A-204 de Sfax vers Tunis ? ».";
    }

    private String transfer(String question, String q, String ref, Context ctx) {
        Matcher n = NUMBER.matcher(question.replaceAll("[a-zA-Z]-\\d{3}", " "));
        Integer qty = n.find() ? Integer.valueOf(n.group(1)) : null;
        // Sites cités dans l'ordre d'apparition
        List<String> found = new ArrayList<>();
        Map<Integer, String> positions = new TreeMap<>();
        for (String city : List.of("tunis", "sfax", "sousse", "lac")) {
            int pos = q.indexOf(city);
            if (pos >= 0) {
                positions.put(pos, city);
            }
        }
        found.addAll(positions.values());
        if (ref.isEmpty() || qty == null || found.isEmpty()) {
            return "Pour vérifier un transfert, indiquez la référence, la quantité et les sites. "
                    + "Exemple : « Puis-je transférer 40 unités de A-204 de Sfax vers Tunis ? »";
        }
        String from;
        String to;
        if (found.size() >= 2) {
            int vers = q.indexOf("vers");
            if (vers >= 0) {
                String before = null;
                String after = null;
                for (Map.Entry<Integer, String> e : positions.entrySet()) {
                    if (e.getKey() < vers) {
                        before = e.getValue();
                    } else if (after == null) {
                        after = e.getValue();
                    }
                }
                from = before != null ? before : found.get(0);
                to = after != null ? after : found.get(1);
            } else {
                from = found.get(0);
                to = found.get(1);
            }
        } else {
            return "J'ai trouvé un seul site (" + found.get(0) + "). Précisez le site d'origine ET le site de destination.";
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("query", ref);
        args.put("site_origine", from);
        args.put("site_destination", to);
        args.put("quantite", qty);
        return tools.run("verifier_transfert", args, ctx).text();
    }
}
