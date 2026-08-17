package com.modernize.platform.service;

import java.util.Map;

// Single source of truth for the AWS regions APMA offers on the Cost
// Estimation page, and the approximate price multiplier applied to every
// line item for that region. Deliberately static multipliers, not a live
// AWS Pricing API call - matches TerraformService.validateTerraform()'s
// same reasoning for avoiding live external calls in a synchronous request
// path (latency, new IAM surface, per-service filter complexity) for a
// feature that is explicitly an estimate, not a bill. Multipliers are
// relative to us-east-1 (AWS's usual reference/cheapest region) and are
// approximate - see CostEstimationService's pricingDisclaimer.
public final class RegionPricingCatalog {

    private RegionPricingCatalog() {
    }

    public record RegionInfo(String code, String displayName, double priceMultiplier) {
    }

    public static final String DEFAULT_REGION = "ap-south-1";

    private static final Map<String, RegionInfo> REGIONS = Map.of(
            "ap-south-1", new RegionInfo("ap-south-1", "Asia Pacific (Mumbai)", 1.00),
            "us-east-1", new RegionInfo("us-east-1", "US East (N. Virginia)", 0.92),
            "us-west-2", new RegionInfo("us-west-2", "US West (Oregon)", 0.95),
            "eu-west-1", new RegionInfo("eu-west-1", "Europe (Ireland)", 1.05)
    );

    public static RegionInfo get(String code) {
        if (code == null || !REGIONS.containsKey(code)) {
            return REGIONS.get(DEFAULT_REGION);
        }
        return REGIONS.get(code);
    }

    public static Map<String, RegionInfo> all() {
        return REGIONS;
    }
}
