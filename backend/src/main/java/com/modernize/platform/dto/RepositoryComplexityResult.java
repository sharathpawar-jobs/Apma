package com.modernize.platform.dto;

import java.util.List;
import java.util.Map;

// Deterministic, evidence-based 0-100 Repository Complexity Score (see
// RepositoryComplexityAnalyzer) - distinct from AnalysisResult.complexityScore
// (the existing 1-10 LOC/file-count/methods-per-class heuristic, unchanged
// and still fed to the AI assessment as ground truth). This is a composite
// of real code metrics: cyclomatic/cognitive complexity, duplication,
// coupling, LOC/file density, and technical-debt marker density - never
// naming quality or architectural judgment, which stay AI-driven
// (see AIAssessmentService's namingQualityFindings).
public record RepositoryComplexityResult(
        double repositoryComplexityScore,
        String band,
        Map<String, Double> weights,
        Map<String, Double> componentScores,
        List<ComplexityFinding> findings,
        List<ComplexityHotspot> hotspots
) {
    public record ComplexityFinding(
            String category,
            String severity,
            String file,
            Integer line,
            String description,
            String recommendation
    ) {
    }

    public record ComplexityHotspot(
            String filePath,
            double complexityScore,
            String primaryIssue,
            String severity,
            String modernizationImpact,
            String recommendation
    ) {
    }
}
