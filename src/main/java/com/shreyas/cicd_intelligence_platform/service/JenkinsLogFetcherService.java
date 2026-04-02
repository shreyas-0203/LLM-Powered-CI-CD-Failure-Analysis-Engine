package com.shreyas.cicd_intelligence_platform.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;
import java.util.Base64;

@Service
@Slf4j
public class JenkinsLogFetcherService {

    @Value("${jenkins.base-url:http://localhost:8080}")
    private String jenkinsBaseUrl;

    @Value("${jenkins.username:admin}")
    private String jenkinsUsername;

    @Value("${jenkins.api-token:dummy-token}")
    private String jenkinsApiToken;

    @Value("${jenkins.log-max-lines:500}")
    private int logMaxLines;

    private final RestTemplate restTemplate;

    public JenkinsLogFetcherService() {
        this.restTemplate = new RestTemplate();
    }

    public String fetchLog(String jobName, int buildNumber) {
        // renamed 'log' → 'result' to avoid conflict with Slf4j logger
        String result = tryFetch(jenkinsBaseUrl, jobName, buildNumber);
        if (!result.isBlank()) return result;

        if (!jenkinsBaseUrl.contains("localhost") &&
                !jenkinsBaseUrl.contains("127.0.0.1")) {
            log.warn("Primary Jenkins URL failed, trying localhost:8080 fallback");
            return tryFetch("http://localhost:8080", jobName, buildNumber);
        }
        return "";
    }


    private String tryFetch(String baseUrl, String jobName, int buildNumber) {
        try {
            String url = String.format(
                    "%s/job/%s/%d/consoleText",
                    baseUrl, jobName, buildNumber);

            log.info("Fetching Jenkins log from: {}", url);

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", buildBasicAuth());

            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, String.class);

            String consoleLog = response.getBody();
            log.info("Fetched log for job {} #{} — {} chars",
                    jobName, buildNumber,
                    consoleLog != null ? consoleLog.length() : 0);

            return limitLines(consoleLog);

        } catch (Exception e) {
            log.warn("Could not fetch Jenkins log from {} for job {} #{}: {}",
                    baseUrl, jobName, buildNumber, e.getMessage());
            return "";
        }
    }

    private String buildBasicAuth() {
        String credentials = jenkinsUsername + ":" + jenkinsApiToken;
        return "Basic " + Base64.getEncoder()
                .encodeToString(credentials.getBytes());
    }

    private String limitLines(String consoleLog) {
        if (consoleLog == null) return "";
        String[] lines = consoleLog.split("\n");
        if (lines.length <= logMaxLines) return consoleLog;

        StringBuilder sb = new StringBuilder();
        for (int i = lines.length - logMaxLines; i < lines.length; i++) {
            sb.append(lines[i]).append("\n");
        }
        return sb.toString();
    }
}