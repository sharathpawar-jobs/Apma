import { useEffect, useState } from 'react';
import { CheckCircle2, Clock, Loader2, GitBranch } from 'lucide-react';

export type StageState = 'pending' | 'active' | 'complete';

export interface ChecklistItem {
  label: string;
  insight?: string;
  // Optional per-item override. When omitted, the item falls back to the
  // collective `stageState` - callers that can't honestly distinguish
  // individual stages (e.g. one atomic backend call) should leave this unset
  // on every item so they all move together, rather than fabricating
  // granularity the backend doesn't actually report.
  state?: StageState;
}

export interface PipelineProgressProps {
  projectName?: string;
  repositoryUrl?: string;
  statusLabel: string;
  stageState: StageState;
  checklist: ChecklistItem[];
  insights: string[];
  startedAt: string | null;
  headline: string;
  bodyCopy: string;
  // Real 0-100% proxy progress (see usePipelineProgress) and the phase name
  // it currently maps to. phaseNames, when provided, renders a slim stepper
  // above the checklist showing where currentPhaseLabel sits among them.
  progressPercent: number;
  currentPhaseLabel: string;
  phaseNames?: string[];
}

function useElapsedLabel(startedAt: string | null): string {
  const [, setTick] = useState(0);

  useEffect(() => {
    if (!startedAt) return;
    const interval = setInterval(() => setTick((t) => t + 1), 1000);
    return () => clearInterval(interval);
  }, [startedAt]);

  if (!startedAt) return '--:--';
  const elapsedMs = Date.now() - new Date(startedAt).getTime();
  const totalSeconds = Math.max(0, Math.floor(elapsedMs / 1000));
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return hours > 0 ? `${pad(hours)}:${pad(minutes)}:${pad(seconds)}` : `${pad(minutes)}:${pad(seconds)}`;
}

function useRotatingInsight(insights: string[]): string {
  const [index, setIndex] = useState(0);

  useEffect(() => {
    if (insights.length <= 1) return;
    const interval = setInterval(() => setIndex((i) => (i + 1) % insights.length), 4500);
    return () => clearInterval(interval);
  }, [insights.length]);

  return insights[index] || '';
}

function StageIcon({ state }: { state: StageState }) {
  if (state === 'complete') return <CheckCircle2 size={16} className="text-green-600 flex-shrink-0" />;
  if (state === 'active') return <Loader2 size={16} className="text-aws-blue animate-spin flex-shrink-0" />;
  return <Clock size={16} className="text-gray-300 flex-shrink-0" />;
}

export default function PipelineProgress({
  projectName,
  repositoryUrl,
  statusLabel,
  stageState,
  checklist,
  insights,
  startedAt,
  headline,
  bodyCopy,
  progressPercent,
  currentPhaseLabel,
  phaseNames,
}: PipelineProgressProps) {
  const elapsed = useElapsedLabel(startedAt);
  const currentInsight = useRotatingInsight(insights);

  return (
    <div>
      {/* Header */}
      <div className="card p-6 mb-6">
        <div className="flex items-start justify-between flex-wrap gap-4">
          <div>
            {projectName && <h2 className="text-lg font-semibold text-gray-900">{projectName}</h2>}
            {repositoryUrl && (
              <p className="text-sm text-gray-500 flex items-center gap-1.5 mt-1">
                <GitBranch size={14} /> {repositoryUrl}
              </p>
            )}
          </div>
          <div className="flex items-center gap-6">
            <div className="text-right">
              <p className="text-xs text-gray-500 uppercase tracking-wide">Status</p>
              <span className="inline-flex items-center gap-1.5 mt-0.5 px-2.5 py-1 rounded-full text-xs font-semibold bg-blue-50 text-aws-blue border border-blue-100">
                <span className="w-1.5 h-1.5 rounded-full bg-aws-blue animate-pulse" />
                {statusLabel}
              </span>
            </div>
            <div className="text-right">
              <p className="text-xs text-gray-500 uppercase tracking-wide">Elapsed</p>
              <p className="text-lg font-mono font-semibold text-gray-900 mt-0.5">{elapsed}</p>
            </div>
          </div>
        </div>
      </div>

      {/* Progress + required copy */}
      <div className="card p-6 mb-6 text-center">
        <div className="flex items-center justify-between mb-1.5">
          <span className="text-xs font-semibold text-aws-blue uppercase tracking-wide">{currentPhaseLabel}</span>
          <span className="text-xs font-mono text-gray-500">{progressPercent}%</span>
        </div>
        <div className="w-full bg-gray-100 rounded-full h-2 overflow-hidden mb-4">
          <div
            className="h-full bg-aws-blue rounded-full transition-all duration-500 ease-out"
            style={{ width: `${progressPercent}%` }}
          />
        </div>
        <h3 className="font-semibold text-gray-900">{headline}</h3>
        <p className="text-sm text-gray-500 mt-1 max-w-lg mx-auto">{bodyCopy}</p>
        {currentInsight && (
          <p className="text-sm text-aws-blue mt-4 min-h-[20px] transition-opacity duration-500">
            {currentInsight}
          </p>
        )}
      </div>

      {/* Phase stepper */}
      {phaseNames && phaseNames.length > 0 && (
        <div className="card p-4 mb-6 overflow-x-auto">
          <div className="flex items-center min-w-max">
            {phaseNames.map((name, i) => {
              const currentIndex = phaseNames.indexOf(currentPhaseLabel);
              const phaseDone = i < currentIndex || (progressPercent >= 95 && i <= currentIndex);
              const phaseActive = i === currentIndex && !phaseDone;
              return (
                <div key={name} className="flex items-center">
                  <div className="flex flex-col items-center gap-1 w-28">
                    <div
                      className={`w-6 h-6 rounded-full flex items-center justify-center text-[10px] font-bold ${
                        phaseDone
                          ? 'bg-green-100 text-green-700'
                          : phaseActive
                          ? 'bg-aws-blue text-white animate-pulse'
                          : 'bg-gray-100 text-gray-400'
                      }`}
                    >
                      {phaseDone ? <CheckCircle2 size={14} /> : i + 1}
                    </div>
                    <p className={`text-[10px] text-center leading-tight ${phaseActive ? 'text-gray-900 font-semibold' : 'text-gray-400'}`}>
                      {name}
                    </p>
                  </div>
                  {i < phaseNames.length - 1 && (
                    <div className={`h-0.5 w-6 -mt-4 ${phaseDone ? 'bg-green-300' : 'bg-gray-200'}`} />
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Coverage checklist */}
      <div className="card p-6">
        <h3 className="text-sm font-semibold text-gray-700 uppercase tracking-wide mb-4">
          What APMA is Analyzing
        </h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-x-6 gap-y-3">
          {checklist.map((item) => {
            const itemState = item.state ?? stageState;
            return (
              <div key={item.label} className="flex items-start gap-2.5">
                <StageIcon state={itemState} />
                <div>
                  <p className={`text-sm font-medium ${itemState === 'pending' ? 'text-gray-400' : 'text-gray-900'}`}>
                    {item.label}
                  </p>
                  {item.insight && <p className="text-xs text-gray-500 mt-0.5">{item.insight}</p>}
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
