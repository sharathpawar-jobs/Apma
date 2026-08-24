import { Flame } from 'lucide-react';
import type { RepositoryComplexityResult } from '../../types';

function scoreColor(score: number): string {
  if (score >= 60) return 'text-red-600';
  if (score >= 30) return 'text-yellow-600';
  return 'text-green-600';
}

export default function ComplexityHotspotsTable({ hotspots }: { hotspots: RepositoryComplexityResult['hotspots'] }) {
  if (!hotspots || hotspots.length === 0) return null;

  return (
    <div className="card p-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <Flame size={18} className="text-orange-500" /> Complexity Hotspots
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        The files most likely to slow down or de-risk a modernization effort, ranked by combined issue count,
        method complexity, and size.
      </p>
      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-xs text-gray-500 uppercase border-b border-gray-200">
              <th className="pb-2 pr-4">File</th>
              <th className="pb-2 pr-4">Score</th>
              <th className="pb-2 pr-4">Severity</th>
              <th className="pb-2 pr-4">Primary Issue</th>
              <th className="pb-2">Recommendation</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-100">
            {hotspots.map((h) => (
              <tr key={h.filePath}>
                <td className="py-2 pr-4 font-mono text-xs text-gray-900">{h.filePath}</td>
                <td className={`py-2 pr-4 font-semibold ${scoreColor(h.complexityScore)}`}>{h.complexityScore.toFixed(0)}</td>
                <td className="py-2 pr-4 text-gray-600">{h.severity}</td>
                <td className="py-2 pr-4 text-gray-700">{h.primaryIssue}</td>
                <td className="py-2 text-gray-500">{h.recommendation}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
