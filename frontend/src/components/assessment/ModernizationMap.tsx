import { Box, Layers, Search, GitBranch, Cloud, Network, ArrowRight } from 'lucide-react';
import { platformMeta, type ComputePlatform } from '../../constants/targetPlatform';

interface ModernizationMapProps {
  monolithLabel: string;
  componentCount?: number;
  candidateCount: number;
  targetPlatform: ComputePlatform;
  awsServicesRecommended: string[];
  targetArchitecture?: Record<string, string>;
}

function titleCase(token: string): string {
  return token.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());
}

// Same visual language as MonolithToServicesDiagram (rounded icon badges +
// arrow connectors) - a summary strip across the full pipeline, not a
// duplicate of the detailed candidate cards or the full ArchitectureDiagram.
export default function ModernizationMap({
  monolithLabel,
  componentCount,
  candidateCount,
  targetPlatform,
  awsServicesRecommended,
  targetArchitecture,
}: ModernizationMapProps) {
  const platform = platformMeta(targetPlatform);
  const ta = targetArchitecture || {};
  const topServices = awsServicesRecommended.slice(0, 4);
  const extraServiceCount = Math.max(0, awsServicesRecommended.length - topServices.length);
  // e.g. ECS: ['Containerization', 'Amazon ECR', 'Amazon ECS', 'ECS Services / Tasks']
  const [, ecrStage, computeStage, computeUnitStage] = platform.modernizationMapComputeStages;

  const stages: { icon: typeof Box; bg: string; label: string; content: React.ReactNode }[] = [
    {
      icon: Box, bg: 'bg-gray-700', label: 'Monolithic Application',
      content: <p className="text-[11px] text-gray-600 text-center max-w-[110px]">{monolithLabel}</p>,
    },
    {
      icon: Layers, bg: 'bg-slate-600', label: 'Application Components',
      content: <p className="text-[11px] text-gray-600 text-center">{componentCount != null ? `${componentCount} classes` : 'Analyzed'}</p>,
    },
    {
      icon: Search, bg: 'bg-cyan-600', label: 'Assessment',
      content: <p className="text-[11px] text-gray-600 text-center">AI-generated readiness &amp; risk</p>,
    },
    {
      icon: GitBranch, bg: 'bg-indigo-600', label: 'Modernization Candidates',
      content: <p className="text-[11px] text-gray-600 text-center">{candidateCount} candidate{candidateCount === 1 ? '' : 's'}</p>,
    },
    {
      icon: Cloud, bg: 'bg-teal-600', label: 'AWS Target Services',
      content: (
        <div className="flex flex-col items-center gap-1">
          <p className="text-[10px] font-medium text-teal-700">{ecrStage}</p>
          <div className="flex flex-wrap justify-center gap-1 max-w-[130px]">
            {topServices.map((s) => (
              <span key={s} className="text-[9px] px-1.5 py-0.5 rounded bg-teal-50 text-teal-700 font-medium">{titleCase(s)}</span>
            ))}
            {extraServiceCount > 0 && <span className="text-[9px] px-1.5 py-0.5 rounded bg-gray-100 text-gray-500">+{extraServiceCount} more</span>}
          </div>
        </div>
      ),
    },
    {
      icon: Network, bg: 'bg-purple-600', label: 'Target Architecture',
      content: (
        <p className="text-[11px] text-gray-600 text-center max-w-[130px]">
          {computeStage} &middot; {computeUnitStage}
          {ta.database ? ` · ${ta.database}` : ''}
        </p>
      ),
    },
  ];

  return (
    <div className="card p-8 mb-6 overflow-x-auto">
      <h2 className="text-lg font-semibold mb-6">Modernization Map</h2>
      <div className="flex items-start gap-3 min-w-[900px]">
        {stages.map((stage, i) => (
          <div key={stage.label} className="flex items-start gap-3">
            <div className="flex flex-col items-center gap-2 w-32">
              <div className={`w-16 h-16 rounded-xl ${stage.bg} flex items-center justify-center shadow-sm`}>
                <stage.icon size={26} className="text-white" />
              </div>
              <p className="text-xs font-semibold text-gray-900 text-center">{stage.label}</p>
              {stage.content}
            </div>
            {i < stages.length - 1 && <ArrowRight size={20} className="text-gray-300 flex-shrink-0 mt-6" />}
          </div>
        ))}
      </div>
    </div>
  );
}
