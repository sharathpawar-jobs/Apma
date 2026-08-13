import { useEffect, useState } from 'react';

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
