package com.modernize.platform.dto;

import java.util.List;

// APMA's AWS cost estimate for a project's target architecture. Deliberately
// has NO current/on-premise/legacy cost concept and NO savings/break-even
// fields - APMA estimates AWS target-architecture cost only (P1-adjacent
// fix; the previous shape fabricated an on-premise baseline with no real
// user input behind it). See CostEstimationService.estimateCosts().
public record CostEstimationResult(
        String region,
        String regionDisplayName,
        String environment,
        String platformLabel,
        List<CostLineItem> serviceBreakdown,
        double monthlyCost,
        double annualCost,
        List<CostDriver> topCostDrivers,
        List<String> assumptions,
        List<String> optimizationTips,
        String pricingDisclaimer,
        String pricingVersion
) {
    public record CostLineItem(
            String service, String configuration, String quantity, double monthlyCost, double percentOfTotal
    ) {
    }

    public record CostDriver(String service, double monthlyCost, double percentOfTotal) {
    }
}
