package com.modernize.platform.service;

import com.modernize.platform.model.Project.ComputePlatform;

import java.util.List;
import java.util.Map;

// Single source of truth, backend side, for everything that varies by target
// compute platform: the label the AI assessment must describe, whether the
// platform fronts with an ALB or API Gateway, and which Terraform modules its
// compute layer requires. Replaces the two previously-duplicated
// platformDescription()/platformLabel() switch statements in
// AIAssessmentService/TerraformService, which could (and did) drift from each
// other and from what Terraform actually generates.
//
// This is deliberately backend-only - the frontend keeps its own equivalent
// catalog (constants/targetPlatform.ts) for visual/label concerns. The two
// are kept consistent by sharing the same ComputePlatform enum key, not by a
// shared schema file (different runtimes, no codegen pipeline between them
// today - see the plan this was built from for the reasoning).
public final class PlatformCatalog {

    private PlatformCatalog() {
    }

    // One compute-layer component this platform's target architecture shows -
    // a human-readable label paired with the terraform-modules/<name>
    // directory that backs it. TerraformService's architecture-to-Terraform
    // traceability matrix is built directly from this list, so the "what the
    // architecture shows" and "what Terraform must generate" can never drift
    // out of sync with each other for the compute layer.
    public record ComputeModule(String componentLabel, String moduleSourceName) {
    }

    public record PlatformInfo(
            ComputePlatform platform,
            String displayLabel,
            // Authoritative value for the AI assessment's targetArchitecture.compute
            // field - AIAssessmentService force-overwrites the model's returned
            // value with this after parsing, so it can never drift.
            String targetArchitectureCompute,
            String targetArchitectureNetworking,
            boolean usesAlb,
            String entryPointLabel,
            // One sentence of prompt guidance describing this platform's compute
            // layer, interpolated into the assessment prompt.
            String promptGuidance,
            List<ComputeModule> computeModules,
            boolean requiresContainerImage
    ) {
    }

    private static final Map<ComputePlatform, PlatformInfo> CATALOG = Map.ofEntries(
            Map.entry(ComputePlatform.ECS_FARGATE, new PlatformInfo(
                    ComputePlatform.ECS_FARGATE,
                    "Amazon ECS on AWS Fargate",
                    "Amazon ECS on AWS Fargate",
                    "VPC, Multi-AZ private subnets, Application Load Balancer",
                    true,
                    "Application Load Balancer",
                    "compute is Amazon ECS running on AWS Fargate (serverless containers, no managed EC2 capacity) "
                            + "behind an Application Load Balancer",
                    List.of(
                            new ComputeModule("Amazon ECR", "ecr"),
                            new ComputeModule("Application Load Balancer", "alb"),
                            new ComputeModule("Amazon ECS (Fargate)", "ecs")),
                    true)),
            Map.entry(ComputePlatform.ECS_EC2, new PlatformInfo(
                    ComputePlatform.ECS_EC2,
                    "Amazon ECS on EC2",
                    "Amazon ECS on EC2",
                    "VPC, Multi-AZ private subnets, Application Load Balancer, EC2 Auto Scaling Group",
                    true,
                    "Application Load Balancer",
                    "compute is Amazon ECS using the EC2 launch type - ECS tasks run on a customer-managed EC2 "
                            + "Auto Scaling Group (not Fargate) - behind an Application Load Balancer",
                    List.of(
                            new ComputeModule("Amazon ECR", "ecr"),
                            new ComputeModule("Application Load Balancer", "alb"),
                            new ComputeModule("Amazon ECS on EC2 + Auto Scaling Group", "ecs-ec2")),
                    true)),
            Map.entry(ComputePlatform.EKS, new PlatformInfo(
                    ComputePlatform.EKS,
                    "Amazon EKS",
                    "Amazon EKS (Kubernetes)",
                    "VPC, Multi-AZ private subnets, Application Load Balancer, EKS managed node group",
                    true,
                    "Application Load Balancer",
                    "compute is Amazon EKS - an AWS-managed Kubernetes control plane with a managed worker node "
                            + "group running application pods across multiple Availability Zones - behind an "
                            + "Application Load Balancer. The EKS control plane itself is fully AWS-managed, never "
                            + "customer-managed EC2 instances - only the worker/data-plane node group is",
                    List.of(
                            new ComputeModule("Amazon ECR", "ecr"),
                            new ComputeModule("Application Load Balancer", "alb"),
                            new ComputeModule("EKS Control Plane + Worker Node Group", "eks")),
                    true)),
            Map.entry(ComputePlatform.LAMBDA, new PlatformInfo(
                    ComputePlatform.LAMBDA,
                    "AWS Lambda",
                    "AWS Lambda (serverless)",
                    "VPC, Amazon API Gateway (HTTP API)",
                    false,
                    "API Gateway",
                    "compute is AWS Lambda functions invoked through Amazon API Gateway (HTTP API) - no Application "
                            + "Load Balancer, no long-running containers, no managed servers",
                    List.of(
                            new ComputeModule("Amazon API Gateway", "api-gateway"),
                            new ComputeModule("AWS Lambda", "lambda")),
                    false)),
            Map.entry(ComputePlatform.EC2, new PlatformInfo(
                    ComputePlatform.EC2,
                    "Amazon EC2",
                    "Amazon EC2",
                    "VPC, Multi-AZ private subnets, Application Load Balancer, EC2 Auto Scaling Group",
                    true,
                    "Application Load Balancer",
                    "compute is Amazon EC2 instances in an Auto Scaling Group behind an Application Load Balancer, "
                            + "with no container orchestration layer (no ECS, no EKS)",
                    List.of(
                            new ComputeModule("Application Load Balancer", "alb"),
                            new ComputeModule("EC2 Auto Scaling Group", "ec2")),
                    false))
    );

    public static PlatformInfo get(ComputePlatform platform) {
        return CATALOG.get(platform);
    }
}
