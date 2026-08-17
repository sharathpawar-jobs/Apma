import type { ProjectStatus } from '../types';

export interface StageDefinition {
  label: string;
  insight: string;
}

// The 15 categories AIAssessmentService actually evaluates in one atomic
// Bedrock call (see AIAssessmentService.buildAssessmentPrompt /
// extractDetailedFindings on the backend). ASSESSING has no sub-stage
// tracking, so these are rendered as a single collective "coverage
// checklist" that moves together - never as independently-completing steps,
// since the backend can't actually distinguish which of these has "finished"
// mid-flight. Insight text stays descriptive of the category, never asserts
// a specific finding before the assessment exists.
export const AI_ASSESSMENT_STAGES: StageDefinition[] = [
  { label: 'Repository Validation', insight: 'Confirms the repository is reachable and repository analysis completed before assessment begins.' },
  { label: 'Repository Structure Analysis', insight: 'Reviews file counts, module boundaries, and directory structure captured during repository analysis.' },
  { label: 'Technology Stack Detection', insight: 'Considers the languages, frameworks, and runtime already detected in your codebase.' },
  { label: 'Dependency Analysis', insight: 'APMA analyzes application dependencies to identify tightly coupled components.' },
  { label: 'Application Architecture Analysis', insight: 'Reasons over layering, module boundaries, and cross-component communication patterns.' },
  { label: 'Monolith Detection', insight: 'Classifies monolithic characteristics such as coupling and complexity.' },
  { label: 'Microservices Boundary Analysis', insight: 'APMA identifies potential bounded contexts that can become independent microservices.' },
  { label: 'Code Quality Assessment', insight: 'Evaluates maintainability signals and technical debt indicators found in the source.' },
  { label: 'Security Assessment', insight: 'APMA looks for security vulnerabilities and configuration risks in the source code.' },
  { label: 'API Analysis', insight: 'Reviews REST endpoints, controllers, and API maturity for microservice boundary candidates.' },
  { label: 'Containerization Readiness', insight: 'APMA evaluates whether application components are suitable for containerization.' },
  { label: 'Cloud-Native Readiness', insight: 'Assesses statelessness, externalized configuration, and horizontal scaling potential.' },
  { label: 'AWS Service Mapping', insight: 'APMA maps application capabilities to appropriate AWS services.' },
  { label: 'Modernization Recommendations', insight: 'Prioritizes actionable recommendations based on effort, risk, and impact.' },
  { label: 'Final Assessment Generation', insight: 'Compiles findings into the executive dashboard, roadmap, and detailed report.' },
];

// Groups the 15 detailed stages above under the 7 named phases users see as
// the progress bar's current-phase label - a display layer only, the 15-item
// detail checklist itself is unchanged.
export const AI_ASSESSMENT_PHASE_GROUPS: { phase: string; stageIndices: number[] }[] = [
  { phase: 'Repository Analysis', stageIndices: [0, 1] },
  { phase: 'Code Analysis', stageIndices: [2, 3] },
  { phase: 'Architecture Analysis', stageIndices: [4, 5, 6] },
  { phase: 'Modernization Assessment', stageIndices: [7, 8] },
  { phase: 'AWS Service Mapping', stageIndices: [9, 10, 11, 12] },
  { phase: 'Recommendation Generation', stageIndices: [13] },
  { phase: 'Finalizing Results', stageIndices: [14] },
];

export interface RepositoryAnalysisStage extends StageDefinition {
  // Which real, backend-observable phase this item belongs to - CLONING vs
  // ANALYZING are genuinely distinct ProjectStatus values, so (unlike the
  // assessment checklist above) this one is allowed to show honest partial
  // progress instead of moving everything together.
  phase: 'clone' | 'analyze';
}

// Grounded in the fields GitAnalyzerService/AnalysisResult actually populate.
export const REPOSITORY_ANALYSIS_STAGES: RepositoryAnalysisStage[] = [
  { label: 'Cloning Repository', phase: 'clone', insight: 'APMA securely clones your repository to begin analysis.' },
  { label: 'Scanning File Structure', phase: 'analyze', insight: 'Counts files, lines of code, and language breakdown across the codebase.' },
  { label: 'Detecting Frameworks & Dependencies', phase: 'analyze', insight: 'Identifies frameworks, build tools, and declared dependencies from manifest files.' },
  { label: 'Identifying Database & Architecture Patterns', phase: 'analyze', insight: 'Looks for database drivers, ORM usage, and structural architecture signals.' },
  { label: 'Scanning for Security Patterns', phase: 'analyze', insight: 'Flags hardcoded credentials, secrets, and risky code patterns found directly in source.' },
  { label: 'Calculating Complexity Score', phase: 'analyze', insight: 'Scores codebase complexity to inform the migration strategy.' },
];

export function repositoryAnalysisStageState(phase: 'clone' | 'analyze', status: ProjectStatus | undefined): 'pending' | 'active' | 'complete' {
  if (status === 'CLONING') return phase === 'clone' ? 'active' : 'pending';
  if (status === 'ANALYZING') return phase === 'clone' ? 'complete' : 'active';
  if (status === 'CREATED') return 'pending';
  return 'complete';
}
