import { Gauge } from 'lucide-react';
import type { RepositoryComplexityResult } from '../../types';

const BAND_META: Record<RepositoryComplexityResult['band'], { label: string; color: string; bar: string }> = {
  LOW: { label: 'Low', color: 'text-green-700 bg-green-50 border-green-200', bar: 'bg-green-500' },
  MEDIUM: { label: 'Medium', color: 'text-yellow-700 bg-yellow-50 border-yellow-200', bar: 'bg-yellow-500' },
  HIGH: { label: 'High', color: 'text-orange-700 bg-orange-50 border-orange-200', bar: 'bg-orange-500' },
  VERY_HIGH: { label: 'Very High', color: 'text-red-700 bg-red-50 border-red-200', bar: 'bg-red-500' },
};

// Evidence-based 0-100 composite (RepositoryComplexityAnalyzer, backend) -
// deliberately rendered as a visually distinct section from the existing
// 1-10 heuristic complexity bar elsewhere on this page, never conflated
// with it (the two are separate fields end-to-end).
export default function ComplexityScoreGauge({ result }: { result: RepositoryComplexityResult }) {
  const band = BAND_META[result.band] ?? BAND_META.MEDIUM;

  return (
    <div className="card p-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <Gauge size={18} className="text-aws-blue" /> Repository Complexity Score
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        Evidence-based composite: cyclomatic/cognitive complexity, duplication, coupling, LOC/file density, and
        technical-debt marker density. Deterministic — computed from your source code, not AI-estimated.
      </p>
      <div className="flex items-center gap-4">
        <div className="flex-1 bg-gray-200 rounded-full h-4">
          <div
            className={`h-4 rounded-full transition-all ${band.bar}`}
            style={{ width: `${Math.min(100, result.repositoryComplexityScore)}%` }}
          />
        </div>
        <span className="text-2xl font-bold text-gray-900">{result.repositoryComplexityScore.toFixed(1)}</span>
        <span className={`text-xs font-bold uppercase px-2.5 py-1 rounded-full border ${band.color}`}>
          {band.label}
        </span>
      </div>
      <div className="flex justify-between text-[10px] text-gray-400 mt-1.5 px-0.5">
        <span>0 · Low</span>
        <span>25</span>
        <span>50</span>
        <span>75</span>
        <span>100 · Very High</span>
      </div>
    </div>
  );
}
