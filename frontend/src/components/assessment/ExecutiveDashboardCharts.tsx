import { useQuery } from '@tanstack/react-query';
import { PieChart, Pie, Cell, BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, CartesianGrid } from 'recharts';
import { Target, Boxes, AlertOctagon, GitBranch, Cloud, DollarSign, Calendar } from 'lucide-react';
import type { ExecutiveScores, DetailedFindings, DeepFindings, AnalysisResult, CostEstimation } from '../../types';
import { platformMeta, type ComputePlatform } from '../../constants/targetPlatform';
import { reportApi } from '../../services/api';

interface Props {
  projectId: string;
  scores: ExecutiveScores;
  detailedFindings?: DetailedFindings;
  deepFindings?: DeepFindings;
  analysis?: AnalysisResult | null;
  targetPlatform: ComputePlatform;
}

const scoreLabels: Record<keyof ExecutiveScores, string> = {
  overallModernizationScore: 'Overall',
  microservicesReadiness: 'Microservices',
  containerizationReadiness: 'Containerization',
  kubernetesReadiness: 'Orchestration',
  securityScore: 'Security',
  codeQualityScore: 'Code Quality',
  devOpsReadiness: 'DevOps',
  iacReadiness: 'IaC',
  cloudNativeReadiness: 'Cloud-Native',
  dependencyHealthScore: 'Dependency Health',
  apiMaturityScore: 'API Maturity',
};

function scoreColor(score: number): string {
  if (score >= 70) return '#16a34a';
  if (score >= 40) return '#ca8a04';
  return '#dc2626';
}

function scrollToId(id: string) {
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

const RISK_COLORS = { high: '#dc2626', medium: '#ca8a04', low: '#16a34a' };

function KpiCard({ icon: Icon, label, value, onClick, accent }: {
  icon: typeof Target; label: string; value: string | number; onClick?: () => void; accent: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={!onClick}
      className={`p-4 rounded-lg border text-left bg-white ${onClick ? 'hover:shadow-md hover:border-aws-blue cursor-pointer transition' : 'cursor-default'}`}
    >
      <div className="flex items-center justify-between mb-2">
        <div className={`w-9 h-9 rounded-lg flex items-center justify-center ${accent}`}>
          <Icon size={18} className="text-white" />
        </div>
      </div>
      <p className="text-2xl font-bold text-gray-900">{value}</p>
      <p className="text-xs text-gray-500 mt-0.5">{label}</p>
    </button>
  );
}

export default function ExecutiveDashboardCharts({ projectId, scores, detailedFindings, deepFindings, analysis, targetPlatform }: Props) {
  const platform = platformMeta(targetPlatform);

  // Same query key CostEstimation.tsx uses (no overrides - both read the
  // project's persisted InfrastructureConfig) so a save on the Infrastructure
  // page invalidates this card too, and the two never show different numbers
  // for the same project.
  const { data: costData } = useQuery({
    queryKey: ['cost-estimation', projectId],
    queryFn: () => reportApi.getCostEstimation(projectId),
    enabled: !!projectId,
    retry: false,
  });
  const cost: CostEstimation | null = costData?.data || null;

  const servicesIdentified = detailedFindings?.microservicesDecomposition?.candidateServices?.length ?? 0;
  const highRiskCount = detailedFindings?.technicalRisks?.high?.length ?? 0;
  const modernizationCandidates = deepFindings?.microservicesCandidates?.length ?? servicesIdentified;
  const awsServicesCount = detailedFindings?.awsServicesRecommended?.length ?? 0;

  const riskData = [
    { name: 'High', value: detailedFindings?.technicalRisks?.high?.length ?? 0, color: RISK_COLORS.high },
    { name: 'Medium', value: detailedFindings?.technicalRisks?.medium?.length ?? 0, color: RISK_COLORS.medium },
    { name: 'Low', value: detailedFindings?.technicalRisks?.low?.length ?? 0, color: RISK_COLORS.low },
  ].filter((d) => d.value > 0);

  const scoreBarData = (Object.keys(scoreLabels) as (keyof ExecutiveScores)[])
    .map((key) => ({ key, name: scoreLabels[key], value: scores[key] }))
    .filter((d): d is { key: keyof ExecutiveScores; name: string; value: number } => d.value != null);

  const languageData = analysis?.languageBreakdown
    ? Object.entries(analysis.languageBreakdown)
        .sort((a, b) => b[1] - a[1])
        .slice(0, 6)
        .map(([name, value], i) => ({ name, value, color: ['#2563eb', '#7c3aed', '#0891b2', '#ea580c', '#65a30d', '#db2777'][i % 6] }))
    : [];

  return (
    <div className="mb-6">
      {/* KPI cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-7 gap-3 mb-4">
        <KpiCard icon={Target} label="Modernization Readiness" value={`${scores.overallModernizationScore}%`} accent="bg-aws-blue" onClick={() => scrollToId('ai-generated-insights')} />
        <KpiCard icon={Boxes} label="Services Identified" value={servicesIdentified} accent="bg-purple-600" onClick={() => scrollToId('modernization-map-section')} />
        <KpiCard icon={AlertOctagon} label="High-Risk Components" value={highRiskCount} accent="bg-red-600" onClick={() => scrollToId('technical-risks-section')} />
        <KpiCard icon={GitBranch} label="Modernization Candidates" value={modernizationCandidates} accent="bg-indigo-600" onClick={() => scrollToId('microservices-candidates-section')} />
        <KpiCard icon={Cloud} label={`${platform.shortLabel} Services Recommended`} value={awsServicesCount} accent="bg-teal-600" onClick={() => scrollToId('repository-evidence')} />
        {cost && (
          <>
            <KpiCard icon={DollarSign} label="Estimated AWS Monthly Cost" value={`$${cost.monthlyCost.toLocaleString()}`} accent="bg-blue-600" />
            <KpiCard icon={Calendar} label="Estimated AWS Annual Cost" value={`$${cost.annualCost.toLocaleString()}`} accent="bg-green-600" />
          </>
        )}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        {/* Score bar chart */}
        <div className="lg:col-span-2 card p-5">
          <h3 className="text-sm font-semibold text-gray-700 mb-3">Readiness by Category</h3>
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={scoreBarData} layout="vertical" margin={{ left: 8, right: 16 }}>
              <CartesianGrid strokeDasharray="3 3" horizontal={false} stroke="#f0f0f0" />
              <XAxis type="number" domain={[0, 100]} tick={{ fontSize: 11, fill: '#6b7280' }} />
              <YAxis type="category" dataKey="name" width={110} tick={{ fontSize: 11, fill: '#374151' }} />
              <Tooltip formatter={(v) => [`${v}/100`, 'Score']} contentStyle={{ fontSize: 12, borderRadius: 8 }} />
              <Bar dataKey="value" radius={[0, 4, 4, 0]}>
                {scoreBarData.map((d) => <Cell key={d.key} fill={scoreColor(d.value)} />)}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </div>

        {/* Risk donut */}
        <div className="card p-5">
          <h3 className="text-sm font-semibold text-gray-700 mb-3">Risk Breakdown</h3>
          {riskData.length > 0 ? (
            <ResponsiveContainer width="100%" height={200}>
              <PieChart>
                <Pie data={riskData} dataKey="value" nameKey="name" innerRadius={45} outerRadius={75} paddingAngle={2}>
                  {riskData.map((d) => <Cell key={d.name} fill={d.color} />)}
                </Pie>
                <Tooltip contentStyle={{ fontSize: 12, borderRadius: 8 }} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <p className="text-sm text-gray-400 text-center py-10">No risks identified</p>
          )}
          <div className="flex justify-center gap-4 text-xs text-gray-600 mt-1">
            {riskData.map((d) => (
              <span key={d.name} className="flex items-center gap-1">
                <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: d.color }} />
                {d.name} ({d.value})
              </span>
            ))}
          </div>
        </div>
      </div>

      {languageData.length > 0 && (
        <div className="card p-5 mt-4">
          <h3 className="text-sm font-semibold text-gray-700 mb-3">Technology Distribution</h3>
          <div className="flex flex-col md:flex-row items-center gap-4">
            <ResponsiveContainer width="100%" height={180} className="md:w-1/2">
              <PieChart>
                <Pie data={languageData} dataKey="value" nameKey="name" outerRadius={75}>
                  {languageData.map((d) => <Cell key={d.name} fill={d.color} />)}
                </Pie>
                <Tooltip contentStyle={{ fontSize: 12, borderRadius: 8 }} />
              </PieChart>
            </ResponsiveContainer>
            <div className="flex flex-col gap-1.5 text-xs text-gray-600">
              {languageData.map((d) => (
                <span key={d.name} className="flex items-center gap-1.5">
                  <span className="w-2.5 h-2.5 rounded-full flex-shrink-0" style={{ backgroundColor: d.color }} />
                  {d.name}: {d.value.toLocaleString()} LOC
                </span>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
