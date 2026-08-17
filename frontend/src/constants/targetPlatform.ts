// Single source of truth for AWS target-compute-platform terminology. Every
// screen that needs to say "ECS" / "EKS" / "Lambda" (AI Assessment,
// Modernization Map, Target Architecture, Infrastructure, Reports) imports
// from here instead of hardcoding platform-specific strings independently -
// that duplication is exactly what caused the Kubernetes-terminology leak
// this module replaces (a "Kubernetes / Orchestration" panel that rendered
// unconditionally regardless of the actually-selected platform).
export type ComputePlatform = 'ECS_FARGATE' | 'EKS' | 'LAMBDA';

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
    terraformAutomated: false,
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
    terraformAutomated: false,
  },
};

export const PLATFORM_OPTIONS: PlatformMeta[] = [
  PLATFORM_META.ECS_FARGATE,
  PLATFORM_META.EKS,
  PLATFORM_META.LAMBDA,
];

export function isKubernetesPlatform(platform: ComputePlatform | undefined): boolean {
  return platform === 'EKS';
}

export function platformMeta(platform: ComputePlatform | undefined): PlatformMeta {
  return PLATFORM_META[platform || 'ECS_FARGATE'];
}
