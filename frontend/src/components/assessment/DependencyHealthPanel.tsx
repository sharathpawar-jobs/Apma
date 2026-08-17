import { useState } from 'react';
import { GitBranch, AlertTriangle, RefreshCw } from 'lucide-react';
import type { DependencyInventory, EolFinding, CircularDependency } from '../../types';

function riskColor(score: number): string {
  if (score >= 60) return 'text-red-600 bg-red-50 border-red-200';
  if (score >= 30) return 'text-yellow-600 bg-yellow-50 border-yellow-200';
  return 'text-green-600 bg-green-50 border-green-200';
}

const STATUS_COLORS: Record<EolFinding['status'], string> = {
  EOL: 'bg-red-100 text-red-700',
  DEPRECATED: 'bg-yellow-100 text-yellow-700',
  APPROACHING_EOL: 'bg-yellow-100 text-yellow-700',
};

interface Props {
  dependencyInventory: DependencyInventory | null | undefined;
  eolFindings: EolFinding[];
  circularDependencies: CircularDependency[];
  riskScore: number;
}

export default function DependencyHealthPanel({ dependencyInventory, eolFindings, circularDependencies, riskScore }: Props) {
  const [showAllDeps, setShowAllDeps] = useState(false);
  // Defensive against older analyses that predate this field, regardless of
  // what the caller passes - this is the second of two independent guards
  // for the exact bug that used to blank the whole page on that data shape.
  const maven = dependencyInventory?.maven || [];
  const npm = dependencyInventory?.npm || [];
  const parseErrors = dependencyInventory?.parseErrors || [];
  const allDeps = [
    ...maven.map((d) => ({ name: `${d.groupId}:${d.artifactId}`, version: d.version, source: 'Maven' })),
    ...npm.map((d) => ({ name: d.name, version: d.version, source: `npm (${d.type})` })),
  ];
  const visibleDeps = showAllDeps ? allDeps : allDeps.slice(0, 15);

  return (
    <div className="card p-6 mb-6">
      <div className="flex items-center justify-between mb-1">
        <h2 className="text-lg font-semibold flex items-center gap-2">
          <GitBranch size={18} className="text-indigo-500" /> Dependency Analysis
        </h2>
        <span className={`px-3 py-1 rounded-full text-sm font-bold border ${riskColor(riskScore)}`}>
          Risk score: {riskScore}/100
        </span>
      </div>
      <p className="text-xs text-gray-500 mb-4">
        Dependency versions parsed from pom.xml/package.json (Maven and npm only). EOL/deprecated flags are from a
        small curated reference list, not a live vulnerability feed.
      </p>

      {parseErrors.length > 0 && (
        <div className="mb-4 p-2 bg-gray-50 border border-gray-200 rounded text-xs text-gray-600">
          {parseErrors.join('; ')}
        </div>
      )}

      {eolFindings.length > 0 && (
        <div className="mb-4">
          <h3 className="text-sm font-semibold text-gray-700 mb-2 flex items-center gap-1.5">
            <AlertTriangle size={14} className="text-yellow-500" /> End-of-life / Deprecated Technologies
          </h3>
          <div className="space-y-1.5">
            {eolFindings.map((f, i) => (
              <div key={i} className="flex items-start gap-2 text-sm">
                <span className={`px-2 py-0.5 rounded text-xs font-bold flex-shrink-0 ${STATUS_COLORS[f.status]}`}>
                  {f.status.replace(/_/g, ' ')}
                </span>
                <span className="text-gray-700">
                  <strong>{f.technology} {f.detectedVersion}</strong> — {f.detail}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

      {circularDependencies.length > 0 && (
        <div className="mb-4">
          <h3 className="text-sm font-semibold text-gray-700 mb-2 flex items-center gap-1.5">
            <RefreshCw size={14} className="text-red-500" /> Circular Dependencies ({circularDependencies.length})
          </h3>
          <div className="space-y-1">
            {circularDependencies.slice(0, 10).map((c, i) => (
              <p key={i} className="text-xs font-mono text-gray-600">{c.cycle.join(' → ')}</p>
            ))}
          </div>
        </div>
      )}

      {allDeps.length > 0 && (
        <div>
          <h3 className="text-sm font-semibold text-gray-700 mb-2">Dependencies ({allDeps.length})</h3>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-1.5">
            {visibleDeps.map((d, i) => (
              <div key={i} className="flex justify-between text-xs bg-gray-50 rounded px-2 py-1">
                <span className="text-gray-700 truncate mr-2">{d.name}</span>
                <span className="text-gray-500 flex-shrink-0">{d.version || '—'}</span>
              </div>
            ))}
          </div>
          {allDeps.length > 15 && (
            <button
              onClick={() => setShowAllDeps(!showAllDeps)}
              className="text-xs text-aws-blue mt-2 hover:underline"
            >
              {showAllDeps ? 'Show fewer' : `Show all ${allDeps.length} dependencies`}
            </button>
          )}
        </div>
      )}
    </div>
  );
}
