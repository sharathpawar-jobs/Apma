import { Map as MapIcon } from 'lucide-react';
import type { RoadmapPhaseDetail } from '../../types';

const COMPLEXITY_COLORS: Record<string, string> = {
  LOW: 'text-green-600 bg-green-50',
  MEDIUM: 'text-yellow-600 bg-yellow-50',
  HIGH: 'text-red-600 bg-red-50',
};

export default function RoadmapDetailPanel({ phases }: { phases: RoadmapPhaseDetail[] }) {
  if (!phases || phases.length === 0) return null;

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
        <MapIcon size={18} className="text-gray-700" /> Modernization Roadmap
      </h2>
      <div className="space-y-4">
        {phases.map((phase) => (
          <div key={phase.phase} className="flex gap-4">
            <div className="flex flex-col items-center flex-shrink-0">
              <div className="w-8 h-8 rounded-full bg-gray-800 text-white flex items-center justify-center text-sm font-bold">
                {phase.phase}
              </div>
              {phase.phase < phases.length && <div className="w-0.5 flex-1 bg-gray-200 mt-2" />}
            </div>
            <div className="flex-1 pb-4">
              <div className="flex items-center gap-2 mb-1 flex-wrap">
                <h3 className="font-medium text-gray-900">{phase.name}</h3>
                <span className={`text-xs font-bold px-2 py-0.5 rounded ${COMPLEXITY_COLORS[phase.complexity] || COMPLEXITY_COLORS.MEDIUM}`}>
                  {phase.complexity} complexity
                </span>
              </div>
              {phase.activities?.length > 0 && (
                <ul className="text-sm text-gray-700 list-disc list-inside mb-1">
                  {phase.activities.map((a, i) => <li key={i}>{a}</li>)}
                </ul>
              )}
              {phase.dependencies?.length > 0 && (
                <p className="text-xs text-gray-500 mb-1">Depends on: {phase.dependencies.join(', ')}</p>
              )}
              {phase.risks?.length > 0 && (
                <p className="text-xs text-red-600 mb-1">Risks: {phase.risks.join(', ')}</p>
              )}
              {phase.expectedOutcome && <p className="text-xs text-gray-600 italic">{phase.expectedOutcome}</p>}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
