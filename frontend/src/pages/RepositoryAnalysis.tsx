import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { analysisApi, projectApi, assessmentApi } from '../services/api';
import { FileCode, Database, TestTube, Layers, Loader2, RefreshCw, AlertTriangle } from 'lucide-react';
import type { AnalysisResult, Assessment, Project } from '../types';
import { useEffect } from 'react';
import PipelineProgress from '../components/PipelineProgress';
import { REPOSITORY_ANALYSIS_STAGES, repositoryAnalysisStageState } from '../constants/pipelineStages';
import { usePipelineStartTime, usePipelineProgress, REPOSITORY_ANALYSIS_PHASES } from '../hooks/usePipelineTiming';
import ComplexityScoreGauge from '../components/repository-analysis/ComplexityScoreGauge';
import ComplexityBreakdownChart from '../components/repository-analysis/ComplexityBreakdownChart';
import ComplexityHotspotsTable from '../components/repository-analysis/ComplexityHotspotsTable';
import CodeFindingsPanel from '../components/repository-analysis/CodeFindingsPanel';
import NamingQualityPanel from '../components/repository-analysis/NamingQualityPanel';
import SecurityFindingsPanel from '../components/assessment/SecurityFindingsPanel';
import DependencyHealthPanel from '../components/assessment/DependencyHealthPanel';

export default function RepositoryAnalysis() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  // If 'latest', fetch all projects and redirect to the most recent one
  const { data: projectsData } = useQuery({
    queryKey: ['projects'],
    queryFn: () => projectApi.getAll(),
    enabled: id === 'latest',
  });

  useEffect(() => {
    if (id === 'latest' && projectsData?.data) {
      const projects: Project[] = projectsData.data;
      if (projects.length > 0) {
        // Sort by createdAt descending, pick the latest
        const sorted = [...projects].sort((a, b) =>
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
        navigate(`/projects/${sorted[0].id}/analysis`, { replace: true });
      }
    }
  }, [id, projectsData, navigate]);

  // Fetch project status to show progress
  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
    refetchInterval: (query) => {
      const status = query.state.data?.data?.status;
      // Poll every 3s while pipeline is running
      if (['CREATED', 'CLONING', 'ANALYZING', 'ASSESSING'].includes(status)) return 3000;
      return false;
    },
  });

  const projectStatus = projectData?.data?.status;
  const projectName = projectData?.data?.name;
  const repositoryUrl = projectData?.data?.repositoryUrl;
  const isPipelineRunning = !!projectStatus && ['CREATED', 'CLONING', 'ANALYZING'].includes(projectStatus);
  const startedAt = usePipelineStartTime(id, 'analysis', isPipelineRunning);
  const { percent: analysisProgressPercent } =
    usePipelineProgress(startedAt, !isPipelineRunning, REPOSITORY_ANALYSIS_PHASES);

  const { data, isLoading, isError } = useQuery({
    queryKey: ['analysis', id],
    queryFn: async () => {
      try {
        return await analysisApi.getLatest(id!);
      } catch (err: any) {
        if (err?.response?.status === 404) return { data: null };
        throw err;
      }
    },
    enabled: !!id && id !== 'latest' && !!projectStatus && !['CREATED', 'CLONING', 'ANALYZING'].includes(projectStatus),
  });

  const analysis: AnalysisResult | null = data?.data || null;

  // namingQualityFindings lives on Assessment.deepFindings, not AnalysisResult
  // - only fetched once the pipeline has produced an analysis to show.
  const { data: assessmentData } = useQuery({
    queryKey: ['assessment', id],
    queryFn: async () => {
      try {
        return await assessmentApi.get(id!);
      } catch (err: any) {
        if (err?.response?.status === 404) return { data: null };
        throw err;
      }
    },
    enabled: !!id && id !== 'latest' && !!analysis,
  });
  const assessment: Assessment | null = assessmentData?.data || null;

  const repositoryInventory = analysis?.architecturePattern?.repositoryInventory;
  const complexityAnalysis = repositoryInventory?.complexityAnalysis;

  const retryMutation = useMutation({
    mutationFn: () => analysisApi.trigger(id!),
    onSuccess: () => {
      // The pipeline flips status away from FAILED asynchronously (there's a
      // short delay before it does); give it a moment before refetching so
      // the poller picks up the in-progress state instead of stale FAILED.
      setTimeout(() => {
        queryClient.invalidateQueries({ queryKey: ['project', id] });
      }, 1000);
    },
  });

  // Show loading while redirecting from 'latest'
  if (id === 'latest') {
    if (!projectsData?.data || projectsData.data.length === 0) {
      return (
        <div className="card p-12 text-center">
          <FileCode size={48} className="mx-auto text-gray-300 mb-4" />
          <h3 className="text-lg font-medium text-gray-900 mb-2">No Analysis Available</h3>
          <p className="text-gray-500">Create a project from the dashboard first.</p>
        </div>
      );
    }
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="ml-3 text-gray-600">Loading...</span>
      </div>
    );
  }

  if (isPipelineRunning) {
    const statusLabel = projectStatus === 'CLONING' ? 'Cloning' :
                         projectStatus === 'ANALYZING' ? 'Analyzing' : 'Starting';
    const checklist = REPOSITORY_ANALYSIS_STAGES.map((stage) => ({
      label: stage.label,
      insight: stage.insight,
      state: repositoryAnalysisStageState(stage.phase, projectStatus),
    }));
    return (
      <PipelineProgress
        projectName={projectName}
        repositoryUrl={repositoryUrl}
        statusLabel={statusLabel}
        stageState="active"
        checklist={checklist}
        insights={REPOSITORY_ANALYSIS_STAGES.map((s) => s.insight)}
        startedAt={startedAt}
        headline="APMA is analyzing your repository."
        bodyCopy="This typically finishes in under a minute, but larger repositories can take longer."
        progressPercent={analysisProgressPercent}
        // Real status tells us exactly which of the 2 phases we're in - more
        // honest than the elapsed-time guess usePipelineProgress falls back
        // to when there's no ground truth (used for the % bar width only).
        currentPhaseLabel={projectStatus === 'CLONING' ? 'Cloning Repository' : 'Analyzing Codebase'}
        phaseNames={REPOSITORY_ANALYSIS_PHASES.map((p) => p.label)}
      />
    );
  }

  if (projectStatus === 'FAILED') {
    return (
      <div className="card p-12 text-center">
        <AlertTriangle size={48} className="mx-auto text-red-300 mb-4" />
        <h3 className="text-lg font-medium text-red-700 mb-2">Analysis Failed</h3>
        <p className="text-gray-500 max-w-md mx-auto mb-2">
          {projectName && <>Something went wrong processing "{projectName}". </>}
          This usually means the repository URL is unreachable, the repository
          (or the branch you specified) is private without access configured,
          or the branch doesn't exist. Double-check the repository details on
          the project's page, then retry.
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
          {retryMutation.isPending ? 'Retrying...' : 'Retry Analysis'}
        </button>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="ml-3 text-gray-600">Loading analysis results...</span>
      </div>
    );
  }

  if (isError || !analysis) {
    return (
      <div className="card p-12 text-center">
        <FileCode size={48} className="mx-auto text-gray-300 mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">No Analysis Available</h3>
        <p className="text-gray-500">Select a project from the dashboard to view analysis results.</p>
      </div>
    );
  }

    return (
    	<div>
      {/* Project Navigation Tabs */}
      <div className="flex space-x-4 mb-6 border-b border-gray-200 pb-3">
        <button className="px-4 py-2 text-sm font-medium text-aws-blue border-b-2 border-aws-blue">
          Repository Analysis
        </button>
        <button onClick={() => navigate(`/projects/${id}/assessment`)} className="px-4 py-2 text-sm font-medium text-gray-500 hover:text-aws-blue">
          AI Assessment
        </button>
      </div>

      <div className="mb-6">

        <h1 className="text-2xl font-bold text-gray-900">Repository Analysis</h1>
        <p className="text-sm text-gray-600 mt-1">
          {projectName ? `Analysis for "${projectName}"` : 'Detailed breakdown of your codebase'}
        </p>
      </div>

      {/* Summary Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4 mb-6">
        <div className="card p-4">
          <div className="flex items-center gap-3">
            <FileCode size={20} className="text-blue-600" />
            <div>
              <p className="text-2xl font-bold">{analysis.totalFiles?.toLocaleString()}</p>
              <p className="text-sm text-gray-500">Total Files</p>
            </div>
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center gap-3">
            <Layers size={20} className="text-purple-600" />
            <div>
              <p className="text-2xl font-bold">{analysis.totalLinesOfCode?.toLocaleString()}</p>
              <p className="text-sm text-gray-500">Lines of Code</p>
            </div>
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center gap-3">
            <Database size={20} className="text-green-600" />
            <div>
              <p className="text-2xl font-bold">{analysis.databaseType || 'N/A'}</p>
              <p className="text-sm text-gray-500">Database</p>
            </div>
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center gap-3">
            <TestTube size={20} className="text-orange-600" />
            <div>
              <p className="text-2xl font-bold">{analysis.hasTests ? 'Yes' : 'No'}</p>
              <p className="text-sm text-gray-500">Has Tests</p>
            </div>
          </div>
        </div>
      </div>

      {/* Complexity Score */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-4">Complexity Score</h2>
        <div className="flex items-center gap-4">
          <div className="flex-1 bg-gray-200 rounded-full h-4">
            <div
              className="bg-gradient-to-r from-green-500 via-yellow-500 to-red-500 h-4 rounded-full transition-all"
              style={{ width: `${(analysis.complexityScore / 10) * 100}%` }}
            />
          </div>
          <span className="text-2xl font-bold text-gray-900">{analysis.complexityScore?.toFixed(1)}/10</span>
        </div>
        <p className="text-sm text-gray-500 mt-2">
          {analysis.complexityScore <= 3 ? 'Low complexity — straightforward migration' :
           analysis.complexityScore <= 6 ? 'Medium complexity — manageable with planning' :
           'High complexity — requires careful phased approach'}
        </p>
      </div>

      {/* Repository Complexity Score (0-100, evidence-based) - visually
          distinct from and never conflated with the 1-10 bar above. */}
      {complexityAnalysis && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 mb-6">
          <ComplexityScoreGauge result={complexityAnalysis} />
          <ComplexityBreakdownChart result={complexityAnalysis} />
        </div>
      )}

      {complexityAnalysis && complexityAnalysis.hotspots?.length > 0 && (
        <div className="mb-6">
          <ComplexityHotspotsTable hotspots={complexityAnalysis.hotspots} />
        </div>
      )}

      {complexityAnalysis && complexityAnalysis.findings?.length > 0 && (
        <div className="mb-6">
          <CodeFindingsPanel findings={complexityAnalysis.findings} />
        </div>
      )}

      {assessment?.deepFindings?.namingQualityFindings && assessment.deepFindings.namingQualityFindings.length > 0 && (
        <div className="mb-6">
          <NamingQualityPanel findings={assessment.deepFindings.namingQualityFindings} />
        </div>
      )}

      {/* Previously computed server-side but only ever rendered on the AI
          Assessment page - surfaced here too since this is the dedicated
          Repository Analysis page. */}
      {repositoryInventory && (
        <>
          <SecurityFindingsPanel findings={repositoryInventory.securityFindings} />
          <DependencyHealthPanel
            dependencyInventory={repositoryInventory.dependencyInventory}
            eolFindings={repositoryInventory.eolFindings}
            circularDependencies={repositoryInventory.circularDependencies}
            riskScore={repositoryInventory.dependencyRiskScore}
          />
        </>
      )}

      {/* Language Breakdown */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4">Language Breakdown</h2>
          <div className="space-y-3">
            {analysis.languageBreakdown && Object.entries(analysis.languageBreakdown)
              .sort(([, a], [, b]) => b - a)
              .slice(0, 8)
              .map(([lang, lines]) => {
                const percent = (lines / analysis.totalLinesOfCode) * 100;
                return (
                  <div key={lang}>
                    <div className="flex justify-between text-sm mb-1">
                      <span className="font-medium">{lang}</span>
                      <span className="text-gray-500">{lines.toLocaleString()} lines ({percent.toFixed(1)}%)</span>
                    </div>
                    <div className="w-full bg-gray-200 rounded-full h-2">
                      <div className="bg-aws-blue h-2 rounded-full" style={{ width: `${percent}%` }} />
                    </div>
                  </div>
                );
              })}
          </div>
        </div>

        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4">Dependencies Detected</h2>
          <div className="space-y-2">
            {analysis.dependencies && Object.entries(analysis.dependencies).map(([key, value]) => (
              <div key={key} className="flex items-center justify-between py-2 border-b border-gray-100 last:border-0">
                <span className="text-sm font-medium text-gray-700 capitalize">{key.replace('_', ' ')}</span>
                <span className="badge-info">{value}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
