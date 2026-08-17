import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { projectApi } from '../services/api';
import { useProjectStore } from '../store/projectStore';
import { useNavigate } from 'react-router-dom';
import { useRole } from '../hooks/useRole';
import {
  FolderKanban, Brain, Rocket,
  AlertTriangle, CheckCircle2, Clock, Loader2, Plus, Trash2
} from 'lucide-react';

interface Project {
  id: string;
  name: string;
  description: string;
  status: string;
  sourceTechnology: string;
  repositoryUrl: string;
  terraformGeneratedAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

const statusConfig: Record<string, { color: string; icon: any; label: string }> = {
  CREATED: { color: 'bg-gray-100 text-gray-700', icon: Clock, label: 'Created' },
  CLONING: { color: 'bg-sky-100 text-sky-700', icon: Loader2, label: 'Cloning' },
  ANALYZING: { color: 'bg-blue-100 text-blue-700', icon: Loader2, label: 'Analyzing' },
  ANALYZED: { color: 'bg-indigo-100 text-indigo-700', icon: FolderKanban, label: 'Analyzed' },
  ASSESSING: { color: 'bg-purple-100 text-purple-700', icon: Brain, label: 'Assessing' },
  ASSESSED: { color: 'bg-green-100 text-green-700', icon: CheckCircle2, label: 'Assessed' },
  FAILED: { color: 'bg-red-100 text-red-700', icon: AlertTriangle, label: 'Failed' },
};

export default function Dashboard() {
  const navigate = useNavigate();
  const { canCreate, canDelete } = useRole();
  const { setSelectedProject, selectedProjectId } = useProjectStore();
  const queryClient = useQueryClient();
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ['projects'],
    queryFn: () => projectApi.getAll(),
  });

  const projects: Project[] = data?.data || [];

  const deleteMutation = useMutation({
    mutationFn: (id: string) => projectApi.delete(id),
    onMutate: (id) => setDeletingId(id),
    onSuccess: (_data, id) => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      if (selectedProjectId === id) setSelectedProject('');
    },
    onSettled: () => setDeletingId(null),
  });

  const handleDelete = (e: React.MouseEvent, project: Project) => {
    e.stopPropagation();
    if (window.confirm(`Delete "${project.name}"? This permanently removes its analysis, assessment, and generated Terraform package. This can't be undone.`)) {
      deleteMutation.mutate(project.id);
    }
  };

  const stats = {
    total: projects.length,
    assessed: projects.filter(p => p.status === 'ASSESSED').length,
    // Real, not simulated: counts projects that have actually generated a
    // Terraform Deployment-Ready Package (see Infrastructure.tsx) - APMA
    // never deploys, so this is never a "deployed" count.
    deploymentReady: projects.filter(p => !!p.terraformGeneratedAt).length,
    failed: projects.filter(p => p.status === 'FAILED').length,
  };

  const handleProjectClick = (project: Project) => {
    setSelectedProject(project.id);
    if (project.status === 'ASSESSED') {
      navigate(`/projects/${project.id}/assessment`);
    } else {
      navigate(`/projects/${project.id}/analysis`);
    }
  };

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-orange" />
      </div>
    );
  }

  return (
    <div>
      {/* Header */}
      <div className="flex justify-between items-center mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Dashboard</h1>
          <p className="text-sm text-gray-600 mt-1">AI-Powered Modernization Platform</p>
        </div>
        {canCreate && <button
          onClick={() => navigate('/projects/new')}
          className="flex items-center gap-2 bg-aws-orange hover:bg-orange-600 text-white px-4 py-2 rounded-lg text-sm font-medium transition"
        >
          <Plus size={16} /> New Project
        </button>}
      </div>

      {/* Stats Cards */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4 mb-8">
        <div className="card p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs text-gray-500 uppercase font-medium">Total Projects</p>
              <p className="text-2xl font-bold text-gray-900 mt-1">{stats.total}</p>
            </div>
            <FolderKanban size={24} className="text-blue-400" />
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs text-gray-500 uppercase font-medium">Assessed</p>
              <p className="text-2xl font-bold text-green-600 mt-1">{stats.assessed}</p>
            </div>
            <Brain size={24} className="text-green-400" />
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs text-gray-500 uppercase font-medium">Deployment-Ready</p>
              <p className="text-2xl font-bold text-emerald-600 mt-1">{stats.deploymentReady}</p>
            </div>
            <Rocket size={24} className="text-emerald-400" />
          </div>
        </div>
        <div className="card p-4">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs text-gray-500 uppercase font-medium">Failed</p>
              <p className="text-2xl font-bold text-red-600 mt-1">{stats.failed}</p>
            </div>
            <AlertTriangle size={24} className="text-red-400" />
          </div>
        </div>
      </div>

      {/* Projects Table */}
      <div className="card overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200">
          <h2 className="text-lg font-semibold text-gray-900">All Projects</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="bg-gray-50">
              <tr>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Project</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Technology</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Status</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase">Updated</th>
                {canDelete && <th className="px-6 py-3 text-right text-xs font-medium text-gray-500 uppercase">Actions</th>}
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {projects.map((project) => {
                const config = statusConfig[project.status] || statusConfig.CREATED;
                const StatusIcon = config.icon;
                return (
                  <tr
                    key={project.id}
                    onClick={() => handleProjectClick(project)}
                    className="hover:bg-gray-50 cursor-pointer transition"
                  >
                    <td className="px-6 py-4">
                      <div>
                        <p className="text-sm font-medium text-gray-900">{project.name}</p>
                        <p className="text-xs text-gray-500 truncate max-w-xs">{project.description}</p>
                      </div>
                    </td>
                    <td className="px-6 py-4">
                      <span className="text-xs bg-gray-100 text-gray-700 px-2 py-1 rounded">
                        {project.sourceTechnology || 'N/A'}
                      </span>
                    </td>
                    <td className="px-6 py-4">
                      <span className={`inline-flex items-center gap-1.5 text-xs font-medium px-2.5 py-1 rounded-full ${config.color}`}>
                        <StatusIcon size={12} />
                        {config.label}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-xs text-gray-500">
                      {new Date(project.updatedAt).toLocaleDateString('en-IN', {
                        day: 'numeric', month: 'short', year: 'numeric'
                      })}
                    </td>
                    {canDelete && (
                      <td className="px-6 py-4 text-right">
                        <button
                          onClick={(e) => handleDelete(e, project)}
                          disabled={deletingId === project.id}
                          className="p-1.5 text-gray-400 hover:text-red-600 hover:bg-red-50 rounded-md transition-colors disabled:opacity-50"
                          title={`Delete ${project.name}`}
                        >
                          {deletingId === project.id
                            ? <Loader2 size={16} className="animate-spin" />
                            : <Trash2 size={16} />}
                        </button>
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}