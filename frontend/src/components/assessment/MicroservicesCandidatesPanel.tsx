import { Boxes } from 'lucide-react';
import type { MicroserviceCandidateDetail } from '../../types';

const LEVEL_COLORS: Record<string, string> = {
  LOW: 'text-green-600 bg-green-50',
  MEDIUM: 'text-yellow-600 bg-yellow-50',
  HIGH: 'text-red-600 bg-red-50',
};

export default function MicroservicesCandidatesPanel({ candidates }: { candidates: MicroserviceCandidateDetail[] }) {
  if (!candidates || candidates.length === 0) return null;

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
        <Boxes size={18} className="text-purple-500" /> Microservices Candidate Detail
      </h2>
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {candidates.map((c) => (
          <div key={c.name} className="p-4 border border-gray-200 rounded-lg">
            <div className="flex items-center justify-between mb-2">
              <h3 className="font-semibold text-gray-900">{c.name}</h3>
              <span className={`text-xs font-bold px-2 py-0.5 rounded ${LEVEL_COLORS[c.migrationPriority] || LEVEL_COLORS.MEDIUM}`}>
                {c.migrationPriority} priority
              </span>
            </div>
            <p className="text-sm text-gray-700 mb-3">{c.businessCapability}</p>
            <div className="grid grid-cols-2 gap-2 text-xs mb-3">
              <div><span className="text-gray-500">Coupling:</span> <span className="font-medium">{c.couplingLevel}</span></div>
              <div><span className="text-gray-500">Complexity:</span> <span className="font-medium">{c.complexity}</span></div>
            </div>
            {(c.sourcePackages?.length ?? 0) > 0 && (
              <div className="mb-2">
                <p className="text-xs text-gray-500 mb-1">Suggested packages</p>
                <div className="flex flex-wrap gap-1">
                  {c.sourcePackages.map((p, i) => <span key={i} className="badge-info text-xs font-mono">{p}</span>)}
                </div>
              </div>
            )}
            {(c.dependencies?.length ?? 0) > 0 && (
              <p className="text-xs text-gray-600"><span className="text-gray-500">Depends on:</span> {c.dependencies.join(', ')}</p>
            )}
            {(c.apis?.length ?? 0) > 0 && (
              <p className="text-xs text-gray-600 mt-1"><span className="text-gray-500">APIs:</span> {c.apis.join(', ')}</p>
            )}
            {(c.databaseDependencies?.length ?? 0) > 0 && (
              <p className="text-xs text-gray-600 mt-1"><span className="text-gray-500">Data:</span> {c.databaseDependencies.join(', ')}</p>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}
