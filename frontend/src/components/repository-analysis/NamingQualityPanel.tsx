import { Sparkles } from 'lucide-react';
import type { NamingQualityFinding } from '../../types';

const ASPECT_LABELS: Record<NamingQualityFinding['aspect'], string> = {
  CLASS_NAMING: 'Class Naming',
  METHOD_NAMING: 'Method Naming',
  PACKAGE_STRUCTURE: 'Package Structure',
  RESPONSIBILITY_COHESION: 'Responsibility Cohesion',
};

// AI-driven, qualitative naming/architectural judgment - grounded in (but not
// a recomputation of) the deterministic Repository Complexity Score. Never
// rendered as if it were a deterministic finding.
export default function NamingQualityPanel({ findings }: { findings?: NamingQualityFinding[] }) {
  if (!findings || findings.length === 0) return null;

  return (
    <div className="card p-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <Sparkles size={18} className="text-violet-500" /> Naming & Structure Quality
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        AI-driven qualitative review of naming, package structure, and responsibility cohesion — grounded in the
        deterministic complexity data above, not a recomputation of it.
      </p>
      <div className="space-y-3">
        {findings.map((f, i) => (
          <div key={i} className="p-3 border border-violet-100 bg-violet-50/50 rounded-lg">
            <span className="badge-info text-xs">{ASPECT_LABELS[f.aspect] ?? f.aspect}</span>
            <p className="text-sm text-gray-700 mt-1.5">{f.observation}</p>
            <p className="text-xs text-gray-500 mt-1"><span className="font-medium">Recommendation:</span> {f.recommendation}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
