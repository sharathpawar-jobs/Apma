import { useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { projectApi } from '../services/api';
import { useProjectStore } from '../store/projectStore';
import { ChevronDown } from 'lucide-react';

interface Project {
  id: string;
  name: string;
  status: string;
  sourceTechnology: string;
  createdAt: string;
}

export default function ProjectSelector() {
  const { selectedProjectId, setSelectedProject } = useProjectStore();

  const { data, isLoading } = useQuery({
    queryKey: ['projects'],
    queryFn: () => projectApi.getAll(),
  });

  const projects: Project[] = data?.data || [];

  useEffect(() => {
    if (projects.length > 0 && !selectedProjectId) {
      setSelectedProject(projects[0].id);
    }
  }, [projects, selectedProjectId, setSelectedProject]);

  const selectedProject = projects.find(p => p.id === selectedProjectId);

  if (isLoading) {
    return (
      <div className="px-3 py-2">
        <div className="animate-pulse h-10 bg-aws-hover rounded-md" />
      </div>
    );
  }

  return (
    <div className="px-3 py-2">
      <label className="text-xs font-semibold text-aws-muted uppercase tracking-wider px-3 mb-1 block">
        Active Project
      </label>
      <div className="relative">
        <select
          value={selectedProjectId || ''}
          onChange={(e) => setSelectedProject(e.target.value)}
          className="w-full appearance-none bg-aws-hover text-white text-sm font-medium rounded-md px-3 py-2.5 pr-8 border border-aws-border focus:outline-none focus:ring-1 focus:ring-aws-orange cursor-pointer"
        >
          {projects.map((project) => (
            <option key={project.id} value={project.id}>
              {project.name}
            </option>
          ))}
        </select>
        <ChevronDown size={14} className="absolute right-2 top-3 text-aws-muted pointer-events-none" />
      </div>
      {selectedProject && (
        <div className="flex items-center gap-1.5 px-3 mt-1.5">
          <span className={`w-2 h-2 rounded-full ${
            selectedProject.status === 'ASSESSED' ? 'bg-green-400' :
            selectedProject.status === 'ANALYZING' ? 'bg-yellow-400' :
            selectedProject.status === 'FAILED' ? 'bg-red-400' :
            'bg-blue-400'
          }`} />
          <span className="text-xs text-aws-muted capitalize">{selectedProject.status?.toLowerCase()}</span>
        </div>
      )}
    </div>
  );
}