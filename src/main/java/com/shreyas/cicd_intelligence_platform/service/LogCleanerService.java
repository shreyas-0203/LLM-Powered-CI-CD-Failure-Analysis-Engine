package com.shreyas.cicd_intelligence_platform.service;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LogCleanerService {

    private static final int MAX_CHARS = 12000;

    private static final Pattern ANSI =
            Pattern.compile("\u001B\\[[0-9;]*m");

    private static final List<String> NOISE_PREFIXES = List.of(
            "Downloading:", "Downloaded:", "Progress (",
            "[Pipeline] {", "[Pipeline] }",
            "+ echo ", "+ set +x"
    );

    private static final List<String> ERROR_KEYWORDS = List.of(
            "ERROR", "EXCEPTION", "FATAL", "BUILD FAILED",
            "Caused by:", "at com.", "NullPointerException",
            "NoSuchBeanDefinitionException", "ConnectException",
            "ORA-", "WebLogic", "FAILED", "Exception in thread"
    );

    public String clean(String rawLog) {
        if (rawLog == null || rawLog.isBlank()) return "";

        String[] lines = rawLog.split("\n");

        List<String> cleaned = Arrays.stream(lines)
                .map(l -> ANSI.matcher(l).replaceAll(""))
                .filter(l -> !l.isBlank())
                .filter(l -> NOISE_PREFIXES.stream()
                        .noneMatch(l.trim()::startsWith))
                .collect(Collectors.toList());

        List<String> failureSection = extractFailureSection(cleaned);

        String result = String.join("\n", failureSection);

        if (result.length() > MAX_CHARS) {
            result = result.substring(result.length() - MAX_CHARS);
        }

        return result;
    }

    private List<String> extractFailureSection(List<String> lines) {
        List<String> result = new ArrayList<>();
        boolean inStackTrace = false;

        for (String line : lines) {
            boolean isErrorLine = ERROR_KEYWORDS.stream()
                    .anyMatch(line::contains);

            if (isErrorLine) {
                result.add(line);
                inStackTrace = true;
            } else if (inStackTrace && line.trim().startsWith("at ")) {
                result.add(line);
            } else {
                inStackTrace = false;
            }
        }

        // Always append last 50 lines for context
        int start = Math.max(0, lines.size() - 50);
        List<String> tail = lines.subList(start, lines.size());
        tail.forEach(l -> {
            if (!result.contains(l)) result.add(l);
        });

        return result;
    }
}