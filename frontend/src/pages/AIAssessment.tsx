import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { assessmentApi, analysisApi, projectApi } from '../services/api';
import { Brain, Shield, Clock, TrendingUp, Loader2, Zap, AlertTriangle, RefreshCw, Sparkles, Boxes, Network } from 'lucide-react';
import type { Assessment, ExecutiveScores } from '../types';

const scoreLabels: Record<keyof ExecutiveScores, string> = {
  overallModernizationScore: 'Overall',
  microservicesReadiness: 'Microservices',
  containerizationReadiness: 'Containerization',
  kubernetesReadiness: 'Kubernetes',
  securityScore: 'Security',
  codeQualityScore: 'Code Quality',
  devOpsReadiness: 'DevOps',
  iacReadiness: 'IaC',
  cloudNativeReadiness: 'Cloud-Native',
};

function scoreColor(score: number): string {
  if (score >= 70) return 'text-green-600 bg-green-50 border-green-200';
  if (score >= 40) return 'text-yellow-600 bg-yellow-50 border-yellow-200';
  return 'text-red-600 bg-red-50 border-red-200';
}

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

  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
  });
  const projectStatus = projectData?.data?.status;

  const { data, isLoading, refetch } = useQuery({
    queryKey: ['assessment', id],
    queryFn: () => assessmentApi.get(id!),
    enabled: !!id && id !== 'latest',
    retry: false,
    refetchInterval: (query) => {
      // Keep polling while assessment is being generated
      const err = query.state.error as any;
      if (err?.response?.status === 404) return false;
      if (!query.state.data?.data) return 3000;
      return false;
    },
  });

  const generateMutation = useMutation({
    mutationFn: () => assessmentApi.generate(id!),
    onSuccess: () => {
      setTimeout(() => refetch(), 5000);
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

  if (isLoading) {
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
        <p className="text-gray-500 max-w-md mx-auto mb-6">
          The pipeline failed before an assessment could be generated. Retrying
          re-runs analysis and assessment from the start.
        </p>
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

  if (!assessment && projectStatus && ['CREATED', 'CLONING', 'ANALYZING', 'ASSESSING'].includes(projectStatus)) {
    return (
      <div className="flex flex-col items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="mt-3 text-gray-600">Pipeline still running - assessment isn't ready yet.</span>
      </div>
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

      {/* Executive Dashboard Scores */}
      {assessment.scores && (
        <div className="card p-6 mb-6">
          <h2 className="text-lg font-semibold mb-4">Executive Dashboard</h2>
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-5 gap-3">
            {(Object.keys(scoreLabels) as (keyof ExecutiveScores)[]).map((key) => {
              const value = assessment.scores![key];
              return (
                <div key={key} className={`p-3 rounded-lg border text-center ${scoreColor(value)}`}>
                  <p className="text-2xl font-bold">{value}</p>
                  <p className="text-xs font-medium mt-1">{scoreLabels[key]}</p>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Detailed Findings */}
      {assessment.detailedFindings && (
        <>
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
                  {assessment.detailedFindings.microservicesDecomposition.candidateServices.map((s, i) => (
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
                  Kubernetes / Orchestration &mdash; <span className="text-aws-blue">{assessment.detailedFindings.kubernetesAssessment.recommendation.replace(/_/g, ' ')}</span>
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
            <div className="card p-6 mb-6">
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

          {/* Modernization Roadmap */}
          {assessment.detailedFindings.roadmap && assessment.detailedFindings.roadmap.length > 0 && (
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
          )}
        </>
      )}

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
          {assessment.recommendations.map((rec, idx) => (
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
