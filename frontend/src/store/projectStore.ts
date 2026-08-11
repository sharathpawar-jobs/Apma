import { create } from 'zustand';
import { persist } from 'zustand/middleware';

interface ProjectState {
  selectedProjectId: string | null;
  setSelectedProject: (id: string) => void;
}

export const useProjectStore = create<ProjectState>()(
  persist(
    (set) => ({
      selectedProjectId: null,
      setSelectedProject: (id: string) => set({ selectedProjectId: id }),
    }),
    {
      name: 'apma-project-storage',
    }
  )
);