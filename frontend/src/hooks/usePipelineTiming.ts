import { useEffect, useState } from 'react';

export interface ProgressPhase {
  label: string;
  averageSeconds: number;
}

// Conservative seed estimates (seconds) for each named phase - there's no
// backend telemetry to derive these from yet (see pipelineStages.ts), so
// they're deliberately generous rather than optimistic, since the progress
// bar caps at 95% regardless and undershooting reads worse than a bar that
// briefly slows down.
export const AI_ASSESSMENT_PHASES: ProgressPhase[] = [
  { label: 'Repository Analysis', averageSeconds: 45 },
  { label: 'Code Analysis', averageSeconds: 60 },
  { label: 'Architecture Analysis', averageSeconds: 50 },
  { label: 'Modernization Assessment', averageSeconds: 90 },
  { label: 'AWS Service Mapping', averageSeconds: 40 },
  { label: 'Recommendation Generation', averageSeconds: 70 },
  { label: 'Finalizing Results', averageSeconds: 20 },
];

export const REPOSITORY_ANALYSIS_PHASES: ProgressPhase[] = [
  { label: 'Cloning Repository', averageSeconds: 15 },
  { label: 'Analyzing Codebase', averageSeconds: 45 },
];

export interface PipelineProgressState {
  percent: number;
  currentPhaseLabel: string;
}

// Elapsed-time-based proxy for 0-100% progress. The backend only exposes one
// coarse in-flight status (ASSESSING/CLONING/ANALYZING - no real sub-stage
// signal to poll), so this is deliberately a *controlled* proxy driven by
// real elapsed time against seeded phase durations - never a random or
// fabricated percentage. Monotonic (elapsed time only grows) and clamped at
// 95% while in-flight so it never claims "done" before the backend actually
// reports completion; only `isDone` flips it to 100%.
export function usePipelineProgress(
  startedAt: string | null,
  isDone: boolean,
  phases: ProgressPhase[] = AI_ASSESSMENT_PHASES,
): PipelineProgressState {
  const [, setTick] = useState(0);

  useEffect(() => {
    if (!startedAt || isDone) return;
    const interval = setInterval(() => setTick((t) => t + 1), 1000);
    return () => clearInterval(interval);
  }, [startedAt, isDone]);

  const totalSeconds = phases.reduce((sum, p) => sum + p.averageSeconds, 0);

  if (isDone) {
    return { percent: 100, currentPhaseLabel: phases[phases.length - 1].label };
  }
  if (!startedAt) {
    return { percent: 0, currentPhaseLabel: phases[0].label };
  }

  const elapsedSeconds = Math.max(0, (Date.now() - new Date(startedAt).getTime()) / 1000);
  const percent = Math.min(95, Math.max(0, Math.floor((elapsedSeconds / totalSeconds) * 100)));

  let cumulative = 0;
  let currentPhaseLabel = phases[0].label;
  for (const phase of phases) {
    cumulative += phase.averageSeconds;
    currentPhaseLabel = phase.label;
    if (elapsedSeconds < cumulative) break;
  }

  return { percent, currentPhaseLabel };
}

function storageKey(projectId: string, stage: 'analysis' | 'assessment') {
  return `apma:pipeline-start:${projectId}:${stage}`;
}

// Tracks when a pipeline stage (repository analysis or AI assessment) started,
// backed by localStorage (same persistence convention already used by
// projectStore's zustand/persist) so "Start time" / elapsed time survives a
// page refresh instead of resetting to zero on every remount.
export function usePipelineStartTime(
  projectId: string | undefined,
  stage: 'analysis' | 'assessment',
  isInFlight: boolean,
): string | null {
  const [startedAt, setStartedAt] = useState<string | null>(null);

  useEffect(() => {
    if (!projectId) return;
    const key = storageKey(projectId, stage);

    if (isInFlight) {
      const existing = localStorage.getItem(key);
      if (existing) {
        setStartedAt(existing);
      } else {
        const now = new Date().toISOString();
        localStorage.setItem(key, now);
        setStartedAt(now);
      }
    } else {
      localStorage.removeItem(key);
      setStartedAt(null);
    }
  }, [projectId, stage, isInFlight]);

  return startedAt;
}
