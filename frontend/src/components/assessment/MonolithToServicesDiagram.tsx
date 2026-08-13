import { Box, ArrowRight } from 'lucide-react';
import type { MicroserviceCandidateDetail } from '../../types';

const PRIORITY_COLORS: Record<string, string> = {
  HIGH: 'border-red-300 bg-red-50',
  MEDIUM: 'border-yellow-300 bg-yellow-50',
  LOW: 'border-gray-300 bg-gray-50',
};

export default function MonolithToServicesDiagram({ candidates, monolithLabel }: { candidates: MicroserviceCandidateDetail[]; monolithLabel: string }) {
  if (!candidates || candidates.length === 0) return null;

  return (
    <div className="card p-8 mb-6 overflow-x-auto">
      <h2 className="text-lg font-semibold mb-6">Monolith &rarr; Candidate Microservices</h2>
      <div className="flex items-center gap-6 min-w-[600px]">
        <div className="flex flex-col items-center gap-2 flex-shrink-0">
          <div className="w-24 h-24 rounded-xl bg-gray-700 flex items-center justify-center shadow-sm">
            <Box size={36} className="text-white" />
          </div>
          <p className="text-xs font-semibold text-gray-900 text-center max-w-[100px]">{monolithLabel}</p>
        </div>

        <ArrowRight size={28} className="text-gray-300 flex-shrink-0" />

        <div className="flex-1 grid grid-cols-1 md:grid-cols-2 gap-3">
          {candidates.map((c) => (
            <div key={c.name} className={`p-3 rounded-lg border ${PRIORITY_COLORS[c.migrationPriority] || PRIORITY_COLORS.MEDIUM}`}>
              <p className="text-sm font-semibold text-gray-900">{c.name}</p>
              <p className="text-xs text-gray-600 mt-0.5">{c.businessCapability}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
