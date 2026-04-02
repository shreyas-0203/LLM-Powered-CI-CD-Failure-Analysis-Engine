package com.shreyas.cicd_intelligence_platform.controller;

import com.shreyas.cicd_intelligence_platform.entity.BuildRecord;
import com.shreyas.cicd_intelligence_platform.repository.BuildAnalysisRepository;
import com.shreyas.cicd_intelligence_platform.repository.BuildRecordRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/ui")
public class UiController {

    private final BuildRecordRepository buildRecordRepo;
    private final BuildAnalysisRepository buildAnalysisRepo;

    public UiController(BuildRecordRepository buildRecordRepo,
                        BuildAnalysisRepository buildAnalysisRepo) {
        this.buildRecordRepo = buildRecordRepo;
        this.buildAnalysisRepo = buildAnalysisRepo;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        List<BuildRecord> builds = buildRecordRepo.findAll();

        long totalBuilds   = builds.size();
        long totalFailures = builds.stream()
                .filter(b -> b.getStatus() == BuildRecord.BuildStatus.FAILURE).count();
        long analyzed      = builds.stream()
                .filter(b -> b.getAnalysis() != null).count();
        long vectorCount   = buildAnalysisRepo.count();

        model.addAttribute("builds",        builds);
        model.addAttribute("totalBuilds",   totalBuilds);
        model.addAttribute("totalFailures", totalFailures);
        model.addAttribute("analyzed",      analyzed);
        model.addAttribute("vectorCount",   vectorCount);

        return "dashboard";
    }

    @GetMapping("/builds/{id}")
    public String buildDetail(@PathVariable Long id, Model model) {
        BuildRecord record = buildRecordRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Build not found: " + id));

        model.addAttribute("build", record);

        // Fetch analysis separately — avoids lazy loading issue
        buildAnalysisRepo.findByBuildRecordId(id)
                .ifPresent(a -> model.addAttribute("analysis", a));

        return "build-detail";
    }
}