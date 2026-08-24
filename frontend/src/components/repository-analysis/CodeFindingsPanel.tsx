import { useState } from 'react';
import { ListChecks } from 'lucide-react';
import type { ComplexityFinding } from '../../types';

const SEVERITY_ORDER: ComplexityFinding['severity'][] = ['ERROR', 'WARNING', 'CODE_SMELL', 'RECOMMENDATION'];

const SEVERITY_META: Record<ComplexityFinding['severity'], { label: string; color: string }> = {
  ERROR: { label: 'Error', color: 'text-red-700 bg-red-50 border-red-200' },
  WARNING: { label: 'Warning', color: 'text-orange-700 bg-orange-50 border-orange-200' },
  CODE_SMELL: { label: 'Code Smell', color: 'text-yellow-700 bg-yellow-50 border-yellow-200' },
  RECOMMENDATION: { label: 'Recommendation', color: 'text-blue-700 bg-blue-50 border-blue-200' },
};

const CATEGORY_LABELS: Record<ComplexityFinding['category'], string> = {
  TODO_MARKER: 'TODO / FIXME / HACK',
  COMMENTED_CODE: 'Commented-Out Code',
  DEAD_CODE: 'Dead Code',
  LONG_METHOD: 'Long Method',
  LONG_CLASS: 'Long Class/File',
  DEEP_NESTING: 'Deep Nesting',
  UNUSED_IMPORT: 'Unused Import',
  DUPLICATION: 'Duplication',
  HIGH_CYCLOMATIC_COMPLEXITY: 'High Cyclomatic Complexity',
};

// Deterministic findings from RepositoryComplexityAnalyzer (backend) - never
// AI-generated. Grouped by the Error/Warning/Code-Smell/Recommendation
// taxonomy the findings already carry, with a severity filter since a real
// legacy repository can produce hundreds of these.
export default function CodeFindingsPanel({ findings }: { findings: ComplexityFinding[] }) {
  const [filter, setFilter] = useState<ComplexityFinding['severity'] | 'ALL'>('ALL');

  if (!findings || findings.length === 0) {
    return (
      <div className="card p-6">
        <h2 className="text-lg font-semibold mb-2 flex items-center gap-2">
          <ListChecks size={18} className="text-green-600" /> Code Findings
        </h2>
        <p className="text-sm text-gray-600">No deterministic code-quality findings for this repository.</p>
      </div>
    );
  }

  const counts = SEVERITY_ORDER.reduce<Record<string, number>>((acc, s) => {
    acc[s] = findings.filter((f) => f.severity === s).length;
    return acc;
  }, {});

  const visible = (filter === 'ALL' ? findings : findings.filter((f) => f.severity === filter)).slice(0, 100);

  return (
    <div className="card p-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <ListChecks size={18} className="text-aws-blue" /> Code Findings ({findings.length})
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        Deterministic - computed directly from source code (Java: real AST metrics; other languages: text-scan
        heuristics), never AI-generated.
      </p>

      <div className="flex flex-wrap gap-2 mb-4">
        <button
          onClick={() => setFilter('ALL')}
          className={`text-xs font-medium px-2.5 py-1 rounded-full border ${filter === 'ALL' ? 'bg-gray-900 text-white border-gray-900' : 'bg-white text-gray-600 border-gray-200'}`}
        >
          All ({findings.length})
        </button>
        {SEVERITY_ORDER.filter((s) => counts[s] > 0).map((s) => (
          <button
            key={s}
            onClick={() => setFilter(s)}
            className={`text-xs font-medium px-2.5 py-1 rounded-full border ${filter === s ? SEVERITY_META[s].color.replace('bg-', 'bg-').concat(' font-bold') : 'bg-white text-gray-500 border-gray-200'}`}
          >
            {SEVERITY_META[s].label} ({counts[s]})
          </button>
        ))}
      </div>

      <div className="space-y-2 max-h-[500px] overflow-y-auto pr-1">
        {visible.map((f, i) => (
          <div key={i} className={`p-3 rounded-lg border ${SEVERITY_META[f.severity].color}`}>
            <div className="flex items-center justify-between mb-1">
              <span className="font-medium text-sm">{CATEGORY_LABELS[f.category] ?? f.category}</span>
              <span className="text-xs font-bold uppercase px-2 py-0.5 rounded-full bg-white/60">{f.severity}</span>
            </div>
            <p className="text-xs font-mono mb-1.5">{f.file}{f.line ? `:${f.line}` : ''}</p>
            <p className="text-xs mb-1">{f.description}</p>
            <p className="text-xs opacity-80"><span className="font-medium">Recommendation:</span> {f.recommendation}</p>
          </div>
        ))}
      </div>
      {findings.length > 100 && filter === 'ALL' && (
        <p className="text-xs text-gray-400 mt-3">Showing the first 100 of {findings.length} findings — use a severity filter to narrow down.</p>
      )}
    </div>
  );
}
