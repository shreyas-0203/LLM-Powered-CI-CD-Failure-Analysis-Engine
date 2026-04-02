package com.shreyas.cicd_intelligence_platform.repository;

import com.shreyas.cicd_intelligence_platform.entity.BuildAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BuildAnalysisRepository extends JpaRepository<BuildAnalysis, Long> {
    Optional<BuildAnalysis> findByBuildRecordId(Long buildRecordId);  // ← add this

}