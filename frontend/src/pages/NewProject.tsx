import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { projectApi } from '../services/api';
import { useProjectStore } from '../store/projectStore';
import { useRole } from '../hooks/useRole';
import { GitBranch, Loader2, AlertCircle, KeyRound, ChevronDown, ChevronUp } from 'lucide-react';
import { PLATFORM_OPTIONS, type ComputePlatform } from '../constants/targetPlatform';

const technologies = [
  { value: '', label: 'Auto-detect' },
  { value: 'JAVA_LEGACY', label: 'Java (Legacy)' },
  { value: 'DOTNET_FRAMEWORK', label: '.NET Framework' },
  { value: 'COBOL', label: 'COBOL' },
  { value: 'PHP', label: 'PHP' },
  { value: 'PYTHON_LEGACY', label: 'Python (Legacy)' },
  { value: 'NODEJS_LEGACY', label: 'Node.js (Legacy)' },
];

export default function NewProject() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const setSelectedProject = useProjectStore((s) => s.setSelectedProject);
  const { isAdmin } = useRole();
  const [name, setName] = useState('');
  const [repositoryUrl, setRepositoryUrl] = useState('');
  const [branch, setBranch] = useState('');
  const [description, setDescription] = useState('');
  const [sourceTechnology, setSourceTechnology] = useState('');
  const [targetPlatform, setTargetPlatform] = useState<ComputePlatform>('ECS_FARGATE');
  const [repositoryToken, setRepositoryToken] = useState('');
  const [showTokenHelp, setShowTokenHelp] = useState(false);

  const createMutation = useMutation({
    mutationFn: () => projectApi.create({
      name,
      repositoryUrl,
      branch: branch.trim() || undefined,
      description,
      sourceTechnology,
      targetPlatform,
      repositoryToken: !isAdmin ? (repositoryToken.trim() || undefined) : undefined,
    }),
    onSuccess: (response) => {
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      setSelectedProject(response.data.id);
      navigate(`/projects/${response.data.id}/analysis`);
    },
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    createMutation.mutate();
  };

  return (
    <div className="max-w-2xl mx-auto">
      {/* Page Header */}
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Create New Project</h1>
        <p className="text-sm text-gray-600 mt-1">
          Provide your repository details to start the modernization assessment
        </p>
      </div>

      <div className="card p-6">
        {createMutation.isError && (
          <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md flex items-center gap-2 text-sm text-red-700">
            <AlertCircle size={16} />
            {(createMutation.error as any)?.response?.data?.message
              || 'Failed to create project. Please check your inputs and try again.'}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-6">
          {/* Project Name */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              Project Name <span className="text-red-500">*</span>
            </label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g., Legacy Bookstore App"
              className="input-field"
              required
            />
          </div>

          {/* Repository URL */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">
              Repository URL <span className="text-red-500">*</span>
            </label>
            <div className="relative">
              <GitBranch size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
              <input
                type="url"
                value={repositoryUrl}
                onChange={(e) => setRepositoryUrl(e.target.value)}
                placeholder="https://github.com/org/repo.git"
                className="input-field pl-9"
                required
              />
            </div>
            <p className="mt-1 text-xs text-gray-500">
              HTTPS or SSH URL to your Git repository. Public and private repositories are supported.
            </p>
          </div>

          {/* GitHub credential - non-admin users supply their own, admins use the
              platform's shared access (internal testing only). Never pre-filled -
              this field is write-only; APMA never displays a stored token back. */}
          {isAdmin ? (
            <p className="text-xs text-gray-500 -mt-2">
              Using the platform's configured GitHub access for this project (admin account).
            </p>
          ) : (
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1 flex items-center gap-1.5">
                <KeyRound size={14} className="text-gray-400" /> GitHub Personal Access Token
              </label>
              <input
                type="password"
                autoComplete="off"
                value={repositoryToken}
                onChange={(e) => setRepositoryToken(e.target.value)}
                placeholder="Required for private repositories - leave blank for public repositories"
                className="input-field"
              />
              <p className="mt-1 text-xs text-gray-500">
                Stored encrypted and used only to clone this repository - never shown again, never shared
                with other projects.
              </p>
              <button
                type="button"
                onClick={() => setShowTokenHelp(!showTokenHelp)}
                className="text-xs text-aws-blue mt-1.5 flex items-center gap-1 hover:underline"
              >
                {showTokenHelp ? <ChevronUp size={12} /> : <ChevronDown size={12} />}
                How do I get a token?
              </button>
              {showTokenHelp && (
                <div className="mt-2 p-3 bg-blue-50 border border-blue-100 rounded-md text-xs text-blue-900 space-y-1">
                  <p>
                    On GitHub: Settings &rarr; Developer settings &rarr; Personal access tokens &rarr;
                    Fine-grained tokens &rarr; Generate new token.
                  </p>
                  <ul className="list-disc list-inside space-y-0.5">
                    <li>Repository access: "Only select repositories" &mdash; choose just this one</li>
                    <li>Permissions: Repository &rarr; Contents &rarr; Read-only</li>
                    <li>Set an expiration date</li>
                  </ul>
                  <p>
                    <a
                      href="https://github.com/settings/personal-access-tokens/new"
                      target="_blank"
                      rel="noopener noreferrer"
                      className="underline"
                    >
                      Create a token on GitHub &rarr;
                    </a>
                  </p>
                </div>
              )}
            </div>
          )}

          {/* Branch */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Branch</label>
            <input
              type="text"
              value={branch}
              onChange={(e) => setBranch(e.target.value)}
              placeholder="Leave blank to use the repository's default branch"
              className="input-field"
            />
          </div>

          {/* Source Technology */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Source Technology</label>
            <select
              value={sourceTechnology}
              onChange={(e) => setSourceTechnology(e.target.value)}
              className="input-field"
            >
              {technologies.map((tech) => (
                <option key={tech.value} value={tech.value}>
                  {tech.label}
                </option>
              ))}
            </select>
            <p className="mt-1 text-xs text-gray-500">
              Select the primary technology or leave as auto-detect
            </p>
          </div>

          {/* Target Platform */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Target AWS Compute Platform</label>
            <select
              value={targetPlatform}
              onChange={(e) => setTargetPlatform(e.target.value as ComputePlatform)}
              className="input-field"
            >
              {PLATFORM_OPTIONS.map((platform) => (
                <option key={platform.value} value={platform.value}>
                  {platform.label}{platform.value === 'ECS_FARGATE' ? ' — recommended default' : ''}
                </option>
              ))}
            </select>
            <p className="mt-1 text-xs text-gray-500">
              Drives the terminology and layout used throughout the assessment, target architecture,
              and modernization map for this project.
            </p>
          </div>

          {/* Description */}
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Description</label>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Brief description of the application..."
              className="input-field h-24 resize-none"
            />
          </div>

          {/* Actions */}
          <div className="flex items-center justify-end gap-3 pt-4 border-t border-gray-200">
            <button
              type="button"
              onClick={() => navigate('/')}
              className="btn-secondary"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createMutation.isPending || !name || !repositoryUrl}
              className="btn-primary flex items-center gap-2"
            >
              {createMutation.isPending && <Loader2 size={16} className="animate-spin" />}
              {createMutation.isPending ? 'Creating...' : 'Create & Analyze'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
