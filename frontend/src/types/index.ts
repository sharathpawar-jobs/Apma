import type { ComputePlatform } from '../constants/targetPlatform';
export type { ComputePlatform };

export interface User {
  id: string;
  email: string;
  fullName: string;
  role: 'USER' | 'ADMIN' | 'VIEWER';
  organizationId?: string;
}

export interface Project {
  id: string;
  name: string;
  description?: string;
  repositoryUrl: string;
  branch: string;
  status: ProjectStatus;
  sourceTechnology?: SourceTechnology;
  targetPlatform: ComputePlatform;
  failureReason?: string | null;
  // Real, honest "Deployment-Ready Package" tracking - APMA never deploys,
  // so these record Terraform generation/validation facts, never a
  // deployment outcome.
  terraformGeneratedAt?: string | null;
  terraformResourceCount?: number | null;
  terraformValidated?: boolean | null;
  ownerId?: string;
  createdAt: string;
  updatedAt: string;
}

// Ends at ASSESSED - APMA's own pipeline stops at generating a
// Deployment-Ready Package, it never deploys.
export type ProjectStatus =
  | 'CREATED' | 'CLONING' | 'ANALYZING' | 'ANALYZED'
  | 'ASSESSING' | 'ASSESSED' | 'FAILED';

export type SourceTechnology =
  | 'JAVA_LEGACY' | 'DOTNET_FRAMEWORK' | 'COBOL'
  | 'PHP' | 'PYTHON_LEGACY' | 'NODEJS_LEGACY';

export interface AnalysisResult {
  id: string;
  projectId: string;
  totalFiles: number;
  totalLinesOfCode: number;
  primaryLanguage: string;
  languageBreakdown: Record<string, number>;
  dependencies: Record<string, string>;
  frameworksDetected: Record<string, unknown>;
  complexityScore: number;
  databaseType: string;
  hasTests: boolean;
  testCoveragePercent?: number;
  apiEndpoints?: ApiEndpoint[];
  architecturePattern?: { repositoryInventory?: RepositoryInventory; [key: string]: unknown };
  createdAt: string;
}

export interface ApiEndpoint {
  method: string;
  path: string;
  controller: string;
}

// Deterministic (regex-based), evidence-only findings from GitAnalyzerService -
// file/line/type/confidence, never the matched secret text itself.
export interface SecurityFinding {
  file: string;
  line: number;
  type: 'HARDCODED_AWS_KEY' | 'HARDCODED_SECRET' | 'SQL_INJECTION_RISK';
  confidence: 'HIGH' | 'MEDIUM';
}

export interface MavenDependency {
  groupId: string;
  artifactId: string;
  version: string;
  scope: string;
}

export interface NpmDependency {
  name: string;
  version: string;
  type: 'dependency' | 'devDependency';
}

export interface DependencyInventory {
  maven: MavenDependency[];
  npm: NpmDependency[];
  parseErrors: string[];
}

// Curated, static-lookup EOL/deprecated-technology flags - not a live CVE feed.
export interface EolFinding {
  technology: string;
  detectedVersion: string;
  status: 'EOL' | 'DEPRECATED' | 'APPROACHING_EOL';
  detail: string;
}

export interface CircularDependency {
  cycle: string[];
  length: number;
}

// Deterministic, evidence-based facts computed by GitAnalyzerService - the
// "Detected" half of the assessment, as opposed to Bedrock's "Inferred" half.
export interface RepositoryInventory {
  totalFiles: number;
  classCount: number;
  interfaceCount: number;
  controllerCount: number;
  apiEndpointCount: number;
  configFileCount: number;
  moduleCount: number;
  hasDockerfile: boolean;
  hasDockerCompose: boolean;
  hasKubernetesManifests: boolean;
  hasTerraform: boolean;
  hasCloudFormation: boolean;
  hasCdk: boolean;
  hasCiCd: boolean;
  hasReadme: boolean;
  hasOpenApiSpec: boolean;
  securityFindings: SecurityFinding[];
  dependencyInventory: DependencyInventory;
  eolFindings: EolFinding[];
  circularDependencies: CircularDependency[];
  dependencyRiskScore: number;
}

export interface Assessment {
  id: string;
  projectId: string;
  modernizationStrategy: ModernizationStrategy;
  readinessScore: number;
  estimatedEffortWeeks: number;
  riskLevel: RiskLevel;
  summary: string;
  targetArchitecture: Record<string, string>;
  migrationPhases: MigrationPhase[];
  recommendations: Recommendation[];
  scores?: ExecutiveScores;
  detailedFindings?: DetailedFindings;
  deepFindings?: DeepFindings;
  createdAt: string;
}

// Output of the second, isolated Bedrock call - best-effort, may be absent
// if that call failed or the assessment predates this feature. Always
// "Inferred" (LLM reasoning), never "Detected" ground truth.
export interface MicroserviceCandidateDetail {
  name: string;
  businessCapability: string;
  sourcePackages: string[];
  dependencies: string[];
  apis: string[];
  databaseDependencies: string[];
  couplingLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  complexity: 'LOW' | 'MEDIUM' | 'HIGH';
  migrationPriority: 'LOW' | 'MEDIUM' | 'HIGH';
}

export interface CodeQualityFinding {
  category: 'LARGE_CLASS' | 'LARGE_METHOD' | 'DUPLICATION' | 'DEAD_CODE' | 'TIGHT_COUPLING' | 'DESIGN_PATTERN' | 'TECH_DEBT';
  description: string;
  location: string;
  remediation: string;
}

export interface RoadmapPhaseDetail {
  phase: number;
  name: string;
  activities: string[];
  dependencies: string[];
  complexity: 'LOW' | 'MEDIUM' | 'HIGH';
  risks: string[];
  expectedOutcome: string;
}

export interface DeepFindings {
  microservicesCandidates: MicroserviceCandidateDetail[];
  codeQualityFindings: CodeQualityFinding[];
  roadmapDetail: RoadmapPhaseDetail[];
}

// Executive Dashboard - the 9 scores from the 19-category assessment, plus 2
// deterministically-computed additions (dependencyHealthScore, apiMaturityScore
// - optional since older assessments predate them).
export interface ExecutiveScores {
  overallModernizationScore: number;
  microservicesReadiness: number;
  containerizationReadiness: number;
  kubernetesReadiness: number;
  securityScore: number;
  codeQualityScore: number;
  devOpsReadiness: number;
  iacReadiness: number;
  cloudNativeReadiness: number;
  dependencyHealthScore?: number;
  apiMaturityScore?: number;
}

export interface MonolithAssessment {
  type: string;
  couplingScore: number;
  complexityScore: number;
  reasoning: string;
}

export interface MicroservicesDecomposition {
  candidateServices: string[];
  boundedContexts: string;
}

export interface KubernetesAssessment {
  // The platform is now decided by the project's targetPlatform, not chosen
  // freely by the AI - see PLATFORM_META. reasoning still comes from the AI,
  // grounded in that already-selected platform.
  reasoning: string;
}

export interface TechnicalRisks {
  high: string[];
  medium: string[];
  low: string[];
}

export interface AiModernizationOpportunity {
  service: string;
  opportunity: string;
}

export interface RoadmapPhase {
  phase: number;
  name: string;
  focus: string;
}

// The interpretive half of the 19-category assessment - see
// AIAssessmentService.extractDetailedFindings on the backend.
export interface DetailedFindings {
  monolithAssessment?: MonolithAssessment;
  microservicesDecomposition?: MicroservicesDecomposition;
  containerizationAssessment?: string;
  kubernetesAssessment?: KubernetesAssessment;
  codeQualityAssessment?: string;
  securityAssessment?: string;
  apiMaturityAssessment?: string;
  devOpsAssessment?: string;
  iacAssessment?: string;
  technicalRisks?: TechnicalRisks;
  aiModernizationOpportunities?: AiModernizationOpportunity[];
  roadmap?: RoadmapPhase[];
  awsServicesRecommended?: string[];
}

export type ModernizationStrategy =
  | 'REHOST' | 'REPLATFORM' | 'REFACTOR' | 'REARCHITECT' | 'REBUILD' | 'REPLACE';

export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface MigrationPhase {
  phase: number;
  name: string;
  duration: string;
  description: string;
}

export interface Recommendation {
  id: string;
  title: string;
  description: string;
  category: RecommendationCategory;
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  effortEstimate: string;
  awsServices: string;
  isAutomated: boolean;
}

export type RecommendationCategory =
  | 'COMPUTE' | 'DATABASE' | 'STORAGE' | 'NETWORKING'
  | 'SECURITY' | 'MONITORING' | 'CICD' | 'CONTAINERIZATION';

export interface CostLineItem {
  service: string;
  configuration: string;
  quantity: string;
  monthlyCost: number;
  percentOfTotal: number;
}

export interface CostDriver {
  service: string;
  monthlyCost: number;
  percentOfTotal: number;
}

// AWS-only cost estimate for the project's target architecture - no
// current/on-premise/legacy cost or savings concept (P1-adjacent fix, see
// backend CostEstimationResult).
export interface CostEstimation {
  region: string;
  regionDisplayName: string;
  environment: string;
  platformLabel: string;
  serviceBreakdown: CostLineItem[];
  monthlyCost: number;
  annualCost: number;
  topCostDrivers: CostDriver[];
  assumptions: string[];
  optimizationTips: string[];
  pricingDisclaimer: string;
  pricingVersion: string;
}

export interface ServiceHealth {
  name: string;
  status: 'healthy' | 'degraded' | 'down';
  latency: number;
  uptime: number;
}

// The full "Deployment-Ready Package" APMA generates - Terraform files plus
// static validation, a security review of the generated configuration, and
// an architecture-consistency note. APMA never executes any of this itself.
export interface TerraformValidationCheck {
  name: string;
  status: 'PASS' | 'FAIL';
  message: string;
}

export interface TerraformValidationResult {
  status: 'PASS' | 'FAIL';
  checks: TerraformValidationCheck[];
  disclaimer: string;
}

export interface TerraformSecurityFinding {
  file: string | null;
  resource: string | null;
  type: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' | 'INFORMATIONAL';
  message: string;
}

export interface TerraformTraceabilityRow {
  component: string;
  architectureShown: boolean;
  terraformRequired: boolean;
  terraformGenerated: boolean;
  status: 'OK' | 'REVIEW_REQUIRED';
}

export interface TerraformGenerationResult {
  files: Record<string, string>;
  resourceCount: number;
  validation: TerraformValidationResult;
  securityFindings: TerraformSecurityFinding[];
  architectureConsistent: boolean;
  architectureNote: string;
  recommendedServices: string[];
  fixedCoreServices: string[];
  traceabilityMatrix: TerraformTraceabilityRow[];
}
