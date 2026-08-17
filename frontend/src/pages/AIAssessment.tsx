import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { assessmentApi, analysisApi, projectApi } from '../services/api';
import { Brain, Shield, Clock, TrendingUp, Loader2, Zap, AlertTriangle, RefreshCw, Sparkles, Boxes, Network, CheckCircle2, ArrowRight } from 'lucide-react';
import type { Assessment } from '../types';
import PipelineProgress from '../components/PipelineProgress';
import { AI_ASSESSMENT_STAGES, AI_ASSESSMENT_PHASE_GROUPS } from '../constants/pipelineStages';
import { usePipelineStartTime, usePipelineProgress } from '../hooks/usePipelineTiming';
import { platformMeta } from '../constants/targetPlatform';
import SecurityFindingsPanel from '../components/assessment/SecurityFindingsPanel';
import ContainerizationChecklist from '../components/assessment/ContainerizationChecklist';
import ApiEndpointsPanel from '../components/assessment/ApiEndpointsPanel';
import DependencyHealthPanel from '../components/assessment/DependencyHealthPanel';
import MonolithToServicesDiagram from '../components/assessment/MonolithToServicesDiagram';
import ModernizationMap from '../components/assessment/ModernizationMap';
import MicroservicesCandidatesPanel from '../components/assessment/MicroservicesCandidatesPanel';
import CodeQualityFindingsPanel from '../components/assessment/CodeQualityFindingsPanel';
import RoadmapDetailPanel from '../components/assessment/RoadmapDetailPanel';
import DisclaimerBanner from '../components/assessment/DisclaimerBanner';
import EvidenceBadge from '../components/assessment/EvidenceBadge';
import ExecutiveDashboardCharts from '../components/assessment/ExecutiveDashboardCharts';

const strategyLabels: Record<string, string> = {
  REHOST: 'Rehost (Lift & Shift)',
  REPLATFORM: 'Replatform',
  REFACTOR: 'Refactor',
  REARCHITECT: 'Re-architect',
  REBUILD: 'Rebuild',
  REPLACE: 'Replace',
};

const riskColors: Record<string, string> = {
  LOW: 'text-green-600 bg-green-100',
  MEDIUM: 'text-yellow-600 bg-yellow-100',
  HIGH: 'text-orange-600 bg-orange-100',
  CRITICAL: 'text-red-600 bg-red-100',
};

export default function AIAssessment() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const { data: projectData, isLoading: isProjectLoading } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
    refetchInterval: (query) => {
      // Keep polling while the pipeline is running so this page can actually
      // observe ANALYZED -> ASSESSING -> ASSESSED/FAILED as it happens.
      const status = query.state.data?.data?.status;
      return ['CREATED', 'CLONING', 'ANALYZING', 'ASSESSING'].includes(status) ? 3000 : false;
    },
  });
  const projectStatus = projectData?.data?.status;

  const { data, isLoading: isAssessmentLoading } = useQuery({
    queryKey: ['assessment', id],
    queryFn: () => assessmentApi.get(id!),
    enabled: !!id && id !== 'latest',
    retry: false,
    refetchInterval: (query) => (
      // Getting a 404 here just means the assessment doesn't exist YET (it's
      // still generating) - keep polling through that, only stop once real
      // data has actually arrived.
      query.state.data?.data ? false : 3000
    ),
  });

  const { data: analysisData } = useQuery({
    queryKey: ['analysis', id],
    queryFn: () => analysisApi.getLatest(id!),
    enabled: !!id && id !== 'latest' && !!projectStatus && !['CREATED', 'CLONING', 'ANALYZING'].includes(projectStatus),
    retry: false,
  });
  const analysis = analysisData?.data || null;
  const repositoryInventory = analysis?.architecturePattern?.repositoryInventory;

  const generateMutation = useMutation({
    mutationFn: () => assessmentApi.generate(id!),
    onSuccess: () => {
      // The project flips to ASSESSING asynchronously (there's a short delay
      // before it does) - give it a moment before invalidating so the
      // project-status poller above picks up the in-progress state.
      setTimeout(() => {
        queryClient.invalidateQueries({ queryKey: ['project', id] });
      }, 1000);
    },
  });

  const retryMutation = useMutation({
    mutationFn: () => analysisApi.trigger(id!),
    onSuccess: () => {
      setTimeout(() => {
        queryClient.invalidateQueries({ queryKey: ['project', id] });
      }, 1000);
    },
  });

  const assessment: Assessment | null = data?.data || null;
  const isAssessing = !assessment && projectStatus === 'ASSESSING';
  const startedAt = usePipelineStartTime(id, 'assessment', isAssessing);
  const { percent: assessmentProgressPercent, currentPhaseLabel: assessmentPhaseLabel } =
    usePipelineProgress(startedAt, !isAssessing);

  // Track whether we actually observed this assessment go from in-progress
  // to complete this session, so the completion banner only shows for that
  // real transition - never on a cold load of an already-finished assessment.
  const inProgressKey = id ? `apma:assessment-inprogress-seen:${id}` : '';
  const [showCompletionBanner, setShowCompletionBanner] = useState(false);

  useEffect(() => {
    if (isAssessing && inProgressKey) {
      sessionStorage.setItem(inProgressKey, '1');
    }
  }, [isAssessing, inProgressKey]);

  useEffect(() => {
    if (assessment && inProgressKey && sessionStorage.getItem(inProgressKey) === '1') {
      setShowCompletionBanner(true);
      sessionStorage.removeItem(inProgressKey);
    }
  }, [assessment, inProgressKey]);

  // Wait for BOTH queries before falling through to any status-driven branch
  // below - the assessment query alone resolving first (e.g. its 404 comes
  // back before the project query's status does) previously caused a
  // transient flash of "No Assessment Generated" instead of "In Progress"
  // on a cold page load while an assessment was genuinely still running.
  if (isAssessmentLoading || isProjectLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="ml-3 text-gray-600">Loading assessment...</span>
      </div>
    );
  }

  if (!assessment && projectStatus === 'FAILED') {
    return (
      <div className="card p-12 text-center">
        <AlertTriangle size={48} className="mx-auto text-red-300 mb-4" />
        <h3 className="text-lg font-medium text-red-700 mb-2">Assessment Failed</h3>
        <p className="text-gray-500 max-w-md mx-auto mb-2">
          The pipeline failed before an assessment could be generated. Retrying
          re-runs analysis and assessment from the start.
        </p>
        {projectData?.data?.failureReason && (
          <p className="text-sm text-red-600 font-mono bg-red-50 border border-red-100 rounded-md px-3 py-2 max-w-lg mx-auto mb-6 break-words">
            {projectData.data.failureReason}
          </p>
        )}
        {retryMutation.isError && (
          <p className="text-sm text-red-600 mb-4">Couldn't start a retry. Please try again.</p>
        )}
        <button
          onClick={() => retryMutation.mutate()}
          disabled={retryMutation.isPending}
          className="btn-primary inline-flex items-center gap-2"
        >
          {retryMutation.isPending
            ? <Loader2 size={16} className="animate-spin" />
            : <RefreshCw size={16} />}
          {retryMutation.isPending ? 'Retrying...' : 'Retry'}
        </button>
      </div>
    );
  }

  if (!assessment && projectStatus && ['CREATED', 'CLONING', 'ANALYZING'].includes(projectStatus)) {
    return (
      <div className="card p-12 text-center">
        <Loader2 size={32} className="mx-auto animate-spin text-aws-blue mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">Repository Analysis Still Running</h3>
        <p className="text-gray-500 max-w-md mx-auto mb-6">
          AI Assessment needs a completed repository analysis first. Track its progress on the
          Repository Analysis tab.
        </p>
        <button
          onClick={() => navigate(`/projects/${id}/analysis`)}
          className="btn-secondary inline-flex items-center gap-2"
        >
          View Repository Analysis <ArrowRight size={16} />
        </button>
      </div>
    );
  }

  if (isAssessing) {
    return (
      <PipelineProgress
        projectName={projectData?.data?.name}
        repositoryUrl={projectData?.data?.repositoryUrl}
        statusLabel="Assessing"
        stageState="active"
        checklist={AI_ASSESSMENT_STAGES}
        insights={AI_ASSESSMENT_STAGES.map((s) => s.insight)}
        startedAt={startedAt}
        headline="APMA is analyzing your application."
        bodyCopy="The assessment may take a few minutes depending on repository size and complexity."
        progressPercent={assessmentProgressPercent}
        currentPhaseLabel={assessmentPhaseLabel}
        phaseNames={AI_ASSESSMENT_PHASE_GROUPS.map((g) => g.phase)}
      />
    );
  }

  if (!assessment) {
    return (
      <div className="card p-12 text-center">
        <Brain size={48} className="mx-auto text-gray-300 mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">No Assessment Generated</h3>
        <p className="text-gray-500 mb-6">Generate an AI-powered modernization assessment for your project.</p>
        <button
          onClick={() => generateMutation.mutate()}
          disabled={generateMutation.isPending}
          className="btn-primary inline-flex items-center gap-2"
        >
          {generateMutation.isPending ? <Loader2 size={16} className="animate-spin" /> : <Brain size={16} />}
          Generate Assessment
        </button>
      </div>
    );
  }

    return (
    <div>
      {/* Project Navigation Tabs */}
      <div className="flex space-x-4 mb-6 border-b border-gray-200 pb-3">
        <button onClick={() => navigate(`/projects/${id}/analysis`)} className="px-4 py-2 text-sm font-medium text-gray-500 hover:text-aws-blue">
          Repository Analysis
        </button>
        <button className="px-4 py-2 text-sm font-medium text-aws-blue border-b-2 border-aws-blue">
          AI Assessment
        </button>
      </div>

      <div className="mb-6">

        <h1 className="text-2xl font-bold text-gray-900">AI Assessment</h1>
        <p className="text-sm text-gray-600 mt-1">AI-powered modernization recommendations</p>
      </div>

      <DisclaimerBanner />

      {showCompletionBanner && (() => {
        const candidateCount = assessment?.detailedFindings?.microservicesDecomposition?.candidateServices?.length;
        const fileCount = analysis?.totalFiles;
        if (!candidateCount && !fileCount) return null;
        const clauses = [
          fileCount ? `analyzed ${fileCount.toLocaleString()} files` : null,
          candidateCount ? `identified ${candidateCount} candidate microservice${candidateCount === 1 ? '' : 's'}` : null,
        ].filter(Boolean);
        return (
          <div className="mb-6 p-4 bg-green-50 border border-green-200 rounded-lg flex items-start justify-between gap-4">
            <div className="flex items-start gap-2.5">
              <CheckCircle2 size={18} className="text-green-600 flex-shrink-0 mt-0.5" />
              <p className="text-sm text-green-800">
                Assessment completed successfully. APMA {clauses.join(' and ')}.
              </p>
            </div>
            <button onClick={() => setShowCompletionBanner(false)} className="text-green-600 hover:text-green-800 text-sm flex-shrink-0">
              Dismiss
            </button>
          </div>
        );
      })()}

      {/* Overview Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4 mb-6">
        <div className="card p-4">
          <div className="flex items-center gap-3">
            <TrendingUp size={20} className="text-blue-600" />
            <div>
              <p className="text-xl font-bold">{strategyLabels[assessment.modernizationStrategy]}</p>
              <p className="text-sm text-gray-500">Strategy</p>
            </div>
          </div>
        </div>
        <div className="card p-4">
          <p className="text-2xl font-bold text-aws-blue">{assessment.readinessScore}%</p>
          <p className="text-sm text-gray-500">Readiness Score</p>
        </div>
        <div className="card p-4">
          <div className="flex items-center gap-2">
            <Clock size={18} className="text-gray-500" />
            <p className="text-xl font-bold">{assessment.estimatedEffortWeeks} weeks</p>
          </div>
          <p className="text-sm text-gray-500">Estimated Effort</p>
        </div>
        <div className="card p-4">
          <span className={`inline-flex items-center gap-1 px-3 py-1 rounded-full text-sm font-medium ${riskColors[assessment.riskLevel]}`}>
            <Shield size={14} />
            {assessment.riskLevel} Risk
          </span>
        </div>
      </div>

      {/* Summary */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-3">Assessment Summary</h2>
        <p className="text-gray-700 leading-relaxed">{assessment.summary}</p>
      </div>

      {/* Executive Dashboard */}
      {assessment.scores && (
        <div className="mb-6">
          <h2 className="text-lg font-semibold mb-4">Executive Dashboard</h2>
          <ExecutiveDashboardCharts
            projectId={id!}
            scores={assessment.scores}
            detailedFindings={assessment.detailedFindings}
            deepFindings={assessment.deepFindings}
            analysis={analysis}
            targetPlatform={projectData?.data?.targetPlatform || 'ECS_FARGATE'}
          />
        </div>
      )}

      {/* Detailed Findings */}
      {assessment.detailedFindings && (
        <>
          <div id="modernization-map-section">
            <ModernizationMap
              monolithLabel={projectData?.data?.name || 'Current Application'}
              componentCount={repositoryInventory?.classCount}
              candidateCount={
                assessment.deepFindings?.microservicesCandidates?.length
                ?? assessment.detailedFindings.microservicesDecomposition?.candidateServices?.length
                ?? 0
              }
              targetPlatform={projectData?.data?.targetPlatform || 'ECS_FARGATE'}
              awsServicesRecommended={assessment.detailedFindings.awsServicesRecommended || []}
              targetArchitecture={assessment.targetArchitecture}
            />
          </div>
          <div id="ai-generated-insights" className="flex items-center gap-2 mb-3">
            <h2 className="text-sm font-semibold text-gray-500 uppercase tracking-wide">AI-Generated Insights</h2>
            <EvidenceBadge tier="Inferred" />
          </div>
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 mb-6">
            {assessment.detailedFindings.monolithAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2 flex items-center gap-2">
                  <Boxes size={16} className="text-blue-500" /> Monolith Assessment
                </h3>
                <p className="text-sm text-gray-500 mb-2">
                  {assessment.detailedFindings.monolithAssessment.type.replace(/_/g, ' ')} &middot;
                  {' '}Coupling {assessment.detailedFindings.monolithAssessment.couplingScore}/10 &middot;
                  {' '}Complexity {assessment.detailedFindings.monolithAssessment.complexityScore}/10
                </p>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.monolithAssessment.reasoning}</p>
              </div>
            )}
            {assessment.detailedFindings.microservicesDecomposition && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2 flex items-center gap-2">
                  <Network size={16} className="text-purple-500" /> Microservices Decomposition
                </h3>
                <div className="flex flex-wrap gap-1.5 mb-2">
                  {(assessment.detailedFindings.microservicesDecomposition.candidateServices || []).map((s, i) => (
                    <span key={i} className="badge-info text-xs">{s}</span>
                  ))}
                </div>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.microservicesDecomposition.boundedContexts}</p>
              </div>
            )}
            {assessment.detailedFindings.containerizationAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">Containerization</h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.containerizationAssessment}</p>
              </div>
            )}
            {assessment.detailedFindings.kubernetesAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">
                  {platformMeta(projectData?.data?.targetPlatform).orchestrationPanelHeading}
                </h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.kubernetesAssessment.reasoning}</p>
              </div>
            )}
            {assessment.detailedFindings.codeQualityAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">Code Quality</h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.codeQualityAssessment}</p>
              </div>
            )}
            {assessment.detailedFindings.securityAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2 flex items-center gap-2">
                  <Shield size={16} className="text-red-500" /> Security
                </h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.securityAssessment}</p>
              </div>
            )}
            {assessment.detailedFindings.apiMaturityAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">API Maturity</h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.apiMaturityAssessment}</p>
              </div>
            )}
            {assessment.detailedFindings.devOpsAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">DevOps</h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.devOpsAssessment}</p>
              </div>
            )}
            {assessment.detailedFindings.iacAssessment && (
              <div className="card p-5">
                <h3 className="font-semibold text-gray-900 mb-2">Infrastructure as Code</h3>
                <p className="text-sm text-gray-700">{assessment.detailedFindings.iacAssessment}</p>
              </div>
            )}
          </div>

          {/* Technical Risks */}
          {assessment.detailedFindings.technicalRisks && (
            <div id="technical-risks-section" className="card p-6 mb-6">
              <h2 className="text-lg font-semibold mb-4">Technical Risks</h2>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                {(['high', 'medium', 'low'] as const).map((tier) => {
                  const items = assessment.detailedFindings!.technicalRisks![tier];
                  if (!items || items.length === 0) return null;
                  const tierColor = tier === 'high' ? 'border-red-200 bg-red-50' : tier === 'medium' ? 'border-yellow-200 bg-yellow-50' : 'border-gray-200 bg-gray-50';
                  return (
                    <div key={tier} className={`rounded-lg border p-4 ${tierColor}`}>
                      <p className="text-xs font-bold uppercase text-gray-600 mb-2">{tier} Risk</p>
                      <ul className="space-y-1.5 text-sm text-gray-700 list-disc list-inside">
                        {items.map((item, i) => <li key={i}>{item}</li>)}
                      </ul>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* AI Modernization Opportunities */}
          {assessment.detailedFindings.aiModernizationOpportunities && assessment.detailedFindings.aiModernizationOpportunities.length > 0 && (
            <div className="card p-6 mb-6">
              <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
                <Sparkles size={18} className="text-purple-500" /> AI Modernization Opportunities
              </h2>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {assessment.detailedFindings.aiModernizationOpportunities.map((opp, i) => (
                  <div key={i} className="p-3 bg-purple-50 border border-purple-100 rounded-lg">
                    <p className="text-xs font-bold text-purple-700 uppercase mb-1">{opp.service.replace(/_/g, ' ')}</p>
                    <p className="text-sm text-gray-700">{opp.opportunity}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Modernization Roadmap - the richer per-phase version from the
              deep-findings call when available, falling back to the thin
              phase/focus grid from the base assessment otherwise. */}
          {assessment.deepFindings?.roadmapDetail && assessment.deepFindings.roadmapDetail.length > 0 ? (
            <RoadmapDetailPanel phases={assessment.deepFindings.roadmapDetail} />
          ) : (
            assessment.detailedFindings.roadmap && assessment.detailedFindings.roadmap.length > 0 && (
              <div className="card p-6 mb-6">
                <h2 className="text-lg font-semibold mb-4">Modernization Roadmap</h2>
                <div className="grid grid-cols-1 md:grid-cols-5 gap-3">
                  {assessment.detailedFindings.roadmap.map((phase) => (
                    <div key={phase.phase} className="p-3 border border-gray-200 rounded-lg">
                      <div className="w-6 h-6 rounded-full bg-gray-800 text-white flex items-center justify-center text-xs font-bold mb-2">
                        {phase.phase}
                      </div>
                      <p className="font-medium text-gray-900 text-sm">{phase.name}</p>
                      <p className="text-xs text-gray-600 mt-1">{phase.focus}</p>
                    </div>
                  ))}
                </div>
              </div>
            )
          )}

          {/* Deep-findings content (best-effort, from the second Bedrock call -
              always "Inferred", never "Detected"). */}
          {assessment.deepFindings?.microservicesCandidates && assessment.deepFindings.microservicesCandidates.length > 0 && (
            <>
              <MonolithToServicesDiagram
                candidates={assessment.deepFindings.microservicesCandidates}
                monolithLabel={projectData?.data?.name || 'Current Application'}
              />
              <div id="microservices-candidates-section">
                <MicroservicesCandidatesPanel candidates={assessment.deepFindings.microservicesCandidates} />
              </div>
            </>
          )}
          {assessment.deepFindings?.codeQualityFindings && assessment.deepFindings.codeQualityFindings.length > 0 && (
            <CodeQualityFindingsPanel findings={assessment.deepFindings.codeQualityFindings} />
          )}
        </>
      )}

      {/* Deterministic, evidence-based panels - sourced from static repository
          analysis (GitAnalyzerService), not Bedrock. */}
      {repositoryInventory && (
        <>
          <div id="repository-evidence" className="flex items-center gap-2 mb-3">
            <h2 className="text-sm font-semibold text-gray-500 uppercase tracking-wide">Repository Evidence</h2>
            <EvidenceBadge tier="Detected" />
          </div>
          <SecurityFindingsPanel findings={repositoryInventory.securityFindings || []} />
          <ContainerizationChecklist inventory={repositoryInventory} />
          <DependencyHealthPanel
            dependencyInventory={repositoryInventory.dependencyInventory || { maven: [], npm: [], parseErrors: [] }}
            eolFindings={repositoryInventory.eolFindings || []}
            circularDependencies={repositoryInventory.circularDependencies || []}
            riskScore={repositoryInventory.dependencyRiskScore ?? 0}
          />
        </>
      )}
      {analysis?.apiEndpoints && <ApiEndpointsPanel endpoints={analysis.apiEndpoints} />}

      {/* Target Architecture */}
      {assessment.targetArchitecture && (
        <div className="card p-6 mb-6">
          <h2 className="text-lg font-semibold mb-4">Target Architecture</h2>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
            {Object.entries(assessment.targetArchitecture).map(([key, value]) => (
              <div key={key} className="p-3 bg-blue-50 rounded-lg border border-blue-100">
                <p className="text-xs font-medium text-blue-600 uppercase">{key}</p>
                <p className="text-sm font-semibold text-gray-900 mt-1">{value}</p>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Recommendations */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-4">Recommendations</h2>
        <div className="space-y-4">
          {(assessment.recommendations || []).map((rec, idx) => (
            <div key={rec.id || idx} className="p-4 border border-gray-200 rounded-lg hover:border-aws-blue transition-colors">
              <div className="flex items-start justify-between">
                <div className="flex-1">
                  <div className="flex items-center gap-2 mb-1">
                    <h3 className="font-medium text-gray-900">{rec.title}</h3>
                    {rec.isAutomated && (
                      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs bg-purple-100 text-purple-700">
                        <Zap size={10} /> Automatable
                      </span>
                    )}
                  </div>
                  <p className="text-sm text-gray-600 mb-2">{rec.description}</p>
                  <div className="flex items-center gap-4 text-xs text-gray-500">
                    <span className="badge-info">{rec.category}</span>
                    <span>Effort: {rec.effortEstimate}</span>
                    <span>Services: {rec.awsServices}</span>
                  </div>
                </div>
                <span className={`text-xs font-medium px-2 py-1 rounded ${
                  rec.priority === 'HIGH' || rec.priority === 'CRITICAL' ? 'bg-red-100 text-red-700' :
                  rec.priority === 'MEDIUM' ? 'bg-yellow-100 text-yellow-700' : 'bg-gray-100 text-gray-700'
                }`}>
                  {rec.priority}
                </span>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Migration Phases */}
      {assessment.migrationPhases && assessment.migrationPhases.length > 0 && (
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4">Migration Phases</h2>
          <div className="relative">
            {assessment.migrationPhases.map((phase, idx) => (
              <div key={idx} className="flex gap-4 mb-4 last:mb-0">
                <div className="flex flex-col items-center">
                  <div className="w-8 h-8 rounded-full bg-aws-blue text-white flex items-center justify-center text-sm font-bold">
                    {phase.phase}
                  </div>
                  {idx < assessment.migrationPhases.length - 1 && (
                    <div className="w-0.5 h-full bg-gray-200 mt-2" />
                  )}
                </div>
                <div className="flex-1 pb-4">
                  <h3 className="font-medium text-gray-900">{phase.name}</h3>
                  <p className="text-sm text-gray-600">{phase.description}</p>
                  <span className="text-xs text-gray-500">Duration: {phase.duration}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
