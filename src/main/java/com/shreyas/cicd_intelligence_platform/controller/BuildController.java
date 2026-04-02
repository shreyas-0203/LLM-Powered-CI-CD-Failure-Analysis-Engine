package com.shreyas.cicd_intelligence_platform.controller;

import com.shreyas.cicd_intelligence_platform.entity.BuildAnalysis;
import com.shreyas.cicd_intelligence_platform.entity.BuildRecord;
import com.shreyas.cicd_intelligence_platform.repository.BuildAnalysisRepository;
import com.shreyas.cicd_intelligence_platform.repository.BuildRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/builds")
@Slf4j
public class BuildController {

    private final BuildRecordRepository buildRecordRepo;
    private final BuildAnalysisRepository buildAnalysisRepo;

    public BuildController(BuildRecordRepository buildRecordRepo,
                           BuildAnalysisRepository buildAnalysisRepo) {
        this.buildRecordRepo = buildRecordRepo;
        this.buildAnalysisRepo = buildAnalysisRepo;
    }

    @GetMapping
    public ResponseEntity<List<BuildRecord>> getAllBuilds() {
        return ResponseEntity.ok(buildRecordRepo.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BuildRecord> getBuild(@PathVariable Long id) {
        return buildRecordRepo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/analysis")
    public ResponseEntity<?> getAnalysis(@PathVariable Long id) {
        return buildRecordRepo.findById(id)
                .map(record -> {
                    if (record.getAnalysis() != null) {
                        return ResponseEntity.ok(record.getAnalysis());
                    }
                    return ResponseEntity.notFound().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/failures")
    public ResponseEntity<List<BuildRecord>> getFailures() {
        return ResponseEntity.ok(
                buildRecordRepo.findByStatus(
                        BuildRecord.BuildStatus.FAILURE));
    }
}