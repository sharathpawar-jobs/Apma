// Single source of truth for AWS target-compute-platform terminology. Every
// screen that needs to say "ECS" / "EKS" / "Lambda" / "EC2" (AI Assessment,
// Modernization Map, Target Architecture, Infrastructure, Reports) imports
// from here instead of hardcoding platform-specific strings independently -
// that duplication is exactly what caused the Kubernetes-terminology leak
// this module replaces (a "Kubernetes / Orchestration" panel that rendered
// unconditionally regardless of the actually-selected platform).
export type ComputePlatform = 'ECS_FARGATE' | 'ECS_EC2' | 'EKS' | 'LAMBDA' | 'EC2';

export interface PlatformMeta {
  value: ComputePlatform;
  label: string;
  shortLabel: string;
  computeLabel: string;
  computeSublabel: string;
  entryPointLabel: 'Application Load Balancer' | 'API Gateway';
  usesAlb: boolean;
  orchestrationPanelHeading: string;
  /** Modernization Map's platform-specific final two stages. */
  modernizationMapComputeStages: string[];
  /** True once TerraformService can actually generate this platform's IaC. */
  terraformAutomated: boolean;
}

export const PLATFORM_META: Record<ComputePlatform, PlatformMeta> = {
  ECS_FARGATE: {
    value: 'ECS_FARGATE',
    label: 'Amazon ECS (Fargate)',
    shortLabel: 'ECS',
    computeLabel: 'ECS Service / Tasks',
    computeSublabel: 'Serverless containers',
    entryPointLabel: 'Application Load Balancer',
    usesAlb: true,
    orchestrationPanelHeading: 'Container Orchestration — Amazon ECS',
    modernizationMapComputeStages: ['Containerization', 'Amazon ECR', 'Amazon ECS', 'ECS Services / Tasks'],
    terraformAutomated: true,
  },
  ECS_EC2: {
    value: 'ECS_EC2',
    label: 'Amazon ECS on EC2',
    shortLabel: 'ECS on EC2',
    computeLabel: 'ECS Service / Tasks',
    computeSublabel: 'EC2-backed containers',
    entryPointLabel: 'Application Load Balancer',
    usesAlb: true,
    orchestrationPanelHeading: 'Container Orchestration — Amazon ECS on EC2',
    modernizationMapComputeStages: ['Containerization', 'Amazon ECR', 'Amazon ECS on EC2', 'ECS Tasks on EC2 Capacity'],
    terraformAutomated: true,
  },
  EKS: {
    value: 'EKS',
    label: 'Amazon EKS (Kubernetes)',
    shortLabel: 'EKS',
    computeLabel: 'EKS Node Group',
    computeSublabel: 'Managed Kubernetes',
    entryPointLabel: 'Application Load Balancer',
    usesAlb: true,
    orchestrationPanelHeading: 'Kubernetes / Orchestration — Amazon EKS',
    modernizationMapComputeStages: ['Containerization', 'Amazon ECR', 'Amazon EKS', 'Kubernetes Deployments / Services'],
    terraformAutomated: true,
  },
  LAMBDA: {
    value: 'LAMBDA',
    label: 'AWS Lambda (Serverless)',
    shortLabel: 'Lambda',
    computeLabel: 'Lambda Functions',
    computeSublabel: 'Serverless compute',
    entryPointLabel: 'API Gateway',
    usesAlb: false,
    orchestrationPanelHeading: 'Serverless Compute — AWS Lambda',
    modernizationMapComputeStages: ['Function Decomposition', 'AWS Lambda', 'Amazon API Gateway', 'Event-Driven Functions'],
    terraformAutomated: true,
  },
  EC2: {
    value: 'EC2',
    label: 'Amazon EC2',
    shortLabel: 'EC2',
    computeLabel: 'EC2 Instances',
    computeSublabel: 'Auto Scaling Group',
    entryPointLabel: 'Application Load Balancer',
    usesAlb: true,
    orchestrationPanelHeading: 'Compute — Amazon EC2',
    modernizationMapComputeStages: ['Application Packaging', 'Deployment Artifact', 'Amazon EC2', 'Auto Scaling Group'],
    terraformAutomated: true,
  },
};

export const PLATFORM_OPTIONS: PlatformMeta[] = [
  PLATFORM_META.ECS_FARGATE,
  PLATFORM_META.ECS_EC2,
  PLATFORM_META.EKS,
  PLATFORM_META.LAMBDA,
  PLATFORM_META.EC2,
];

export function isKubernetesPlatform(platform: ComputePlatform | undefined): boolean {
  return platform === 'EKS';
}

export function platformMeta(platform: ComputePlatform | undefined): PlatformMeta {
  return PLATFORM_META[platform || 'ECS_FARGATE'];
}
