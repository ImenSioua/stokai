package com.stokai.service;

import com.stokai.domain.AiLog;
import com.stokai.domain.AiResult;
import com.stokai.domain.AppUser;
import com.stokai.repo.AiLogRepository;
import com.stokai.web.Dtos.StepDto;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** Journal de toutes les décisions de l'IA (écran « Supervision »). */
@Service
public class AiLogService {

    private final AiLogRepository repo;

    public AiLogService(AiLogRepository repo) {
        this.repo = repo;
    }

    public AiLog log(AppUser user, String question, List<StepDto> steps, long millis, AiResult result,
                     String answer, String mode, String error) {
        AiLog l = new AiLog();
        l.setUser(user);
        l.setQuestion(cut(question, 1000));
        StringBuilder tools = new StringBuilder();
        StringBuilder stepText = new StringBuilder();
        for (StepDto s : steps) {
            if (tools.indexOf(s.tool()) < 0) {
                if (tools.length() > 0) {
                    tools.append(", ");
                }
                tools.append(s.tool());
            }
            stepText.append(s.tool()).append('|').append(s.summary().replace('\n', ' ')).append('\n');
        }
        l.setTools(cut(tools.toString(), 250));
        l.setSteps(stepText.toString());
        l.setDurationMs(millis);
        l.setResult(result);
        l.setAnswer(answer);
        l.setMode(mode);
        l.setError(cut(error, 250));
        return repo.save(l);
    }

    public void decide(Long logId, AiResult result) {
        if (logId == null) {
            return;
        }
        repo.findById(logId).ifPresent(l -> {
            l.setResult(result);
            repo.save(l);
        });
    }

    public static List<StepDto> parseSteps(String text) {
        List<StepDto> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        for (String line : text.split("\n")) {
            int i = line.indexOf('|');
            if (i > 0) {
                out.add(new StepDto(line.substring(0, i), line.substring(i + 1)));
            }
        }
        return out;
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
