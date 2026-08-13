import { Code2 } from 'lucide-react';
import type { CodeQualityFinding } from '../../types';

const CATEGORY_LABELS: Record<CodeQualityFinding['category'], string> = {
  LARGE_CLASS: 'Large Class',
  LARGE_METHOD: 'Large Method',
  DUPLICATION: 'Code Duplication',
  DEAD_CODE: 'Dead Code',
  TIGHT_COUPLING: 'Tight Coupling',
  DESIGN_PATTERN: 'Design Pattern Opportunity',
  TECH_DEBT: 'Technical Debt',
};

export default function CodeQualityFindingsPanel({ findings }: { findings: CodeQualityFinding[] }) {
  if (!findings || findings.length === 0) return null;

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
        <Code2 size={18} className="text-blue-500" /> Code Quality Findings
      </h2>
      <div className="space-y-3">
        {findings.map((f, i) => (
          <div key={i} className="p-3 border border-gray-200 rounded-lg">
            <div className="flex items-center gap-2 mb-1">
              <span className="badge-info text-xs">{CATEGORY_LABELS[f.category] || f.category}</span>
              {f.location && <span className="text-xs text-gray-400 font-mono">{f.location}</span>}
            </div>
            <p className="text-sm text-gray-700 mb-1">{f.description}</p>
            <p className="text-xs text-gray-500"><span className="font-medium">Remediation:</span> {f.remediation}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
