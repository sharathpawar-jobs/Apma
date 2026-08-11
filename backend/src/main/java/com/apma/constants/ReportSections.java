package com.apma.constants;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ReportSections {

    private ReportSections() {}

    public static final String EXECUTIVE_SUMMARY = "EXECUTIVE_SUMMARY";
    public static final String TECH_STACK_ANALYSIS = "TECH_STACK_ANALYSIS";
    public static final String ARCHITECTURE_ASSESSMENT = "ARCHITECTURE_ASSESSMENT";
    public static final String CODE_QUALITY = "CODE_QUALITY";
    public static final String MODERNIZATION_RECOMMENDATIONS = "MODERNIZATION_RECOMMENDATIONS";
    public static final String TARGET_ARCHITECTURE = "TARGET_ARCHITECTURE";
    public static final String MIGRATION_STRATEGY = "MIGRATION_STRATEGY";
    public static final String RISK_ASSESSMENT = "RISK_ASSESSMENT";
    public static final String EFFORT_ESTIMATION = "EFFORT_ESTIMATION";
    public static final String COST_BENEFIT = "COST_BENEFIT";

    public static Map<String, String> getStandardSections() {
        Map<String, String> sections = new LinkedHashMap<>();
        sections.put(EXECUTIVE_SUMMARY, "Executive Summary");
        sections.put(TECH_STACK_ANALYSIS, "Technology Stack Analysis");
        sections.put(ARCHITECTURE_ASSESSMENT, "Architecture Assessment");
        sections.put(CODE_QUALITY, "Code Quality & Complexity Metrics");
        sections.put(MODERNIZATION_RECOMMENDATIONS, "Modernization Recommendations");
        sections.put(TARGET_ARCHITECTURE, "Target Architecture (AWS)");
        sections.put(MIGRATION_STRATEGY, "Migration Strategy");
        sections.put(RISK_ASSESSMENT, "Risk Assessment & Mitigation");
        sections.put(EFFORT_ESTIMATION, "Effort Estimation & Timeline");
        sections.put(COST_BENEFIT, "Cost-Benefit Analysis");
        return sections;
    }

    public static int getTotalSections() {
        return getStandardSections().size();
    }
}
