package com.stokai.web;

import com.stokai.domain.AiLog;
import com.stokai.domain.AiResult;
import com.stokai.domain.AppUser;
import com.stokai.domain.Role;
import com.stokai.repo.AiLogRepository;
import com.stokai.service.*;
import com.stokai.web.Dtos.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Partie IA : réapprovisionnement intelligent, assistant (agent), supervision et réglages. */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final ReplenishmentService replenishment;
    private final AssistantService assistant;
    private final AiLogRepository logs;
    private final AiLogService aiLog;
    private final SettingsService settings;
    private final LlmClient llm;
    private final CurrentUser current;

    public AiController(ReplenishmentService replenishment, AssistantService assistant, AiLogRepository logs,
                        AiLogService aiLog, SettingsService settings, LlmClient llm, CurrentUser current) {
        this.replenishment = replenishment;
        this.assistant = assistant;
        this.logs = logs;
        this.aiLog = aiLog;
        this.settings = settings;
        this.llm = llm;
        this.current = current;
    }

    // ---------------- réapprovisionnement ----------------
    @GetMapping("/replenishment")
    public ReplenishmentView replenishment() {
        return replenishment.view();
    }

    @PostMapping("/replenishment/validate")
    public ActionResult validate(@RequestBody ActionForm form, Authentication auth) {
        return replenishment.validate(form, current.get(auth));
    }

    @PostMapping("/replenishment/ignore")
    public ActionResult ignore(@RequestBody ActionForm form, Authentication auth) {
        return replenishment.ignore(form, current.get(auth));
    }

    // ---------------- assistant ----------------
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest req, Authentication auth) {
        return assistant.chat(current.get(auth), req.message());
    }

    @GetMapping("/history")
    public List<HistoryItem> history(Authentication auth) {
        return assistant.history(current.get(auth));
    }

    @GetMapping("/history/{id}")
    public ChatResponse historyItem(@PathVariable Long id, Authentication auth) {
        AppUser me = current.get(auth);
        AiLog l = logs.findById(id).orElseThrow(() -> new NotFoundException("Discussion introuvable."));
        if (me.getRole() != Role.ADMIN && (l.getUser() == null || !l.getUser().getId().equals(me.getId()))) {
            throw new NotFoundException("Discussion introuvable.");
        }
        return new ChatResponse(l.getId(), l.getQuestion(), l.getAnswer(), AiLogService.parseSteps(l.getSteps()),
                List.of(), false, l.getDurationMs(), l.getMode(), l.getCreatedAt());
    }

    /** L'humain valide ou refuse ce que l'IA a proposé : la décision est enregistrée. */
    @PostMapping("/decisions/{id}")
    public ActionResult decide(@PathVariable Long id, @RequestBody DecisionForm form, Authentication auth) {
        AppUser me = current.get(auth);
        AiLog l = logs.findById(id).orElseThrow(() -> new NotFoundException("Journal introuvable."));
        if (me.getRole() != Role.ADMIN && (l.getUser() == null || !l.getUser().getId().equals(me.getId()))) {
            throw new NotFoundException("Journal introuvable.");
        }
        AiResult r = "VALIDEE".equals(form.decision()) ? AiResult.VALIDEE : AiResult.REFUSEE;
        aiLog.decide(id, r);
        return new ActionResult(0, 0, "Décision enregistrée.");
    }

    // ---------------- supervision (administrateur) ----------------
    @GetMapping("/logs")
    public List<AiLogRow> logs() {
        List<AiLogRow> out = new ArrayList<>();
        for (AiLog l : logs.findTop50ByOrderByCreatedAtDesc()) {
            out.add(row(l));
        }
        return out;
    }

    @GetMapping("/logs/{id}")
    public AiLogDetail logDetail(@PathVariable Long id) {
        AiLog l = logs.findById(id).orElseThrow(() -> new NotFoundException("Journal introuvable."));
        return new AiLogDetail(row(l), l.getAnswer(), AiLogService.parseSteps(l.getSteps()));
    }

    @GetMapping("/stats")
    public AiStats stats() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime yesterdayStart = todayStart.minusDays(1);
        long today = 0;
        long yesterday = 0;
        long totalMs = 0;
        int timed = 0;
        int validated = 0;
        int refused = 0;
        long errors = 0;
        for (AiLog l : logs.findByCreatedAtAfter(yesterdayStart)) {
            if (l.getCreatedAt().isBefore(todayStart)) {
                yesterday++;
                continue;
            }
            today++;
            if (l.getDurationMs() > 0) {
                totalMs += l.getDurationMs();
                timed++;
            }
            if (l.getResult() == AiResult.VALIDEE) {
                validated++;
            } else if (l.getResult() == AiResult.REFUSEE) {
                refused++;
            }
            if (l.getError() != null && !l.getError().isBlank()) {
                errors++;
            }
        }
        int decided = validated + refused;
        int vp = decided == 0 ? 0 : (int) Math.round(validated * 100.0 / decided);
        double avg = timed == 0 ? 0 : Math.round(totalMs / (double) timed / 100.0) / 10.0;
        String note = errors == 0 ? "aucune erreur aujourd'hui" : "appel au LLM en échec : " + errors + " (secours local utilisé)";
        return new AiStats(today, yesterday, avg, vp, decided == 0 ? 0 : 100 - vp, errors, note);
    }

    private AiLogRow row(AiLog l) {
        return new AiLogRow(l.getId(), l.getCreatedAt(), l.getUser() == null ? "—" : l.getUser().getFullName(),
                l.getQuestion(), l.getTools() == null ? "" : l.getTools(), l.getDurationMs(), l.getResult().name(),
                l.getMode(), l.getError());
    }

    // ---------------- réglages ----------------
    @GetMapping("/settings")
    public SettingsDto settings() {
        return new SettingsDto(settings.historyWeeks(), settings.safetyMarginPct(), llm.configured(), llm.model());
    }

    @PutMapping("/settings")
    public SettingsDto saveSettings(@RequestBody SettingsForm f) {
        settings.save(f.historyWeeks() == null ? settings.historyWeeks() : f.historyWeeks(),
                f.safetyMarginPct() == null ? settings.safetyMarginPct() : f.safetyMarginPct());
        return settings();
    }
}
