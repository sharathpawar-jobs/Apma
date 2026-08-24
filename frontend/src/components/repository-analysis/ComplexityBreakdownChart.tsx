import { BarChart3 } from 'lucide-react';
import type { RepositoryComplexityResult } from '../../types';

const COMPONENT_LABELS: Record<string, string> = {
  cyclomaticComplexity: 'Cyclomatic Complexity',
  cognitiveComplexity: 'Cognitive Complexity',
  duplication: 'Code Duplication',
  couplingDependencyRisk: 'Coupling / Dependency Risk',
  locFileDensity: 'LOC / File Density',
  technicalDebtDensity: 'Technical Debt Markers',
};

// Renders whatever weights the backend actually used, never hardcoding
// percentages independently of RepositoryComplexityAnalyzer - if the engine's
// weighting changes, this chart updates automatically instead of drifting.
export default function ComplexityBreakdownChart({ result }: { result: RepositoryComplexityResult }) {
  const components = Object.keys(result.weights);

  return (
    <div className="card p-6">
      <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
        <BarChart3 size={18} className="text-purple-500" /> Complexity Breakdown
      </h2>
      <div className="space-y-3">
        {components.map((key) => {
          const score = result.componentScores[key] ?? 0;
          const weight = result.weights[key] ?? 0;
          return (
            <div key={key}>
              <div className="flex justify-between text-sm mb-1">
                <span className="text-gray-700">{COMPONENT_LABELS[key] ?? key}</span>
                <span className="text-gray-500">
                  {score.toFixed(1)}/100 <span className="text-gray-400">(weight {(weight * 100).toFixed(0)}%)</span>
                </span>
              </div>
              <div className="w-full bg-gray-200 rounded-full h-2">
                <div className="bg-aws-blue h-2 rounded-full" style={{ width: `${Math.min(100, score)}%` }} />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
