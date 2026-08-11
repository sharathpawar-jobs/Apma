import { NavLink } from 'react-router-dom';
import ProjectSelector from './ProjectSelector';
import { useProjectStore } from '../store/projectStore';
import {
  LayoutDashboard, FolderPlus, GitBranch, Brain,
  Server, Network, FileText, DollarSign, Heart, Compass
} from 'lucide-react';

export default function Sidebar() {
  const { selectedProjectId } = useProjectStore();

  const pid = selectedProjectId || 'latest';

  const navigation = [
    { name: 'Dashboard', href: '/', icon: LayoutDashboard },
    { name: 'New Project', href: '/projects/new', icon: FolderPlus },
    { divider: true, label: 'WORKFLOW' },
    { name: 'Repository Analysis', href: `/projects/${pid}/analysis`, icon: GitBranch },
    { name: 'AI Assessment', href: `/projects/${pid}/assessment`, icon: Brain },
    { name: 'Infrastructure', href: `/projects/${pid}/infrastructure`, icon: Server },
    { name: 'Target Architecture', href: `/projects/${pid}/architecture`, icon: Network },
    { divider: true, label: 'REPORTS' },
    { name: 'Reports', href: `/projects/${pid}/reports`, icon: FileText },
    { name: 'Cost Estimation', href: `/projects/${pid}/cost-estimation`, icon: DollarSign },
    { name: 'Migration Guide', href: `/projects/${pid}/migration-guide`, icon: Compass },
    { divider: true, label: 'OPERATIONS' },
    { name: 'Service Health', href: '/health', icon: Heart },
  ];

  return (
    <aside className="w-64 bg-aws-dark border-r border-aws-border flex flex-col h-screen fixed inset-y-0 left-0 z-40">
      {/* Logo */}
      <div className="p-4 border-b border-aws-border">
        <div className="flex items-center gap-2">
          <div className="w-8 h-8 bg-aws-orange rounded-md flex items-center justify-center">
            <span className="text-white font-bold text-sm">M</span>
          </div>
          <div>
            <h1 className="text-white font-semibold text-sm">Modernize Platform</h1>
            <p className="text-aws-muted text-xs">AI-Powered Migration</p>
          </div>
        </div>
      </div>

      {/* Project Selector */}
      <ProjectSelector />

      {/* Navigation */}
      <nav className="flex-1 p-3 space-y-1 overflow-y-auto">
        {navigation.map((item, idx) => {
          if ('divider' in item && item.divider) {
            return (
              <div key={idx} className="pt-4 pb-1">
                <p className="text-xs font-semibold text-aws-muted uppercase tracking-wider px-3">
                  {item.label}
                </p>
              </div>
            );
          }
          const Icon = item.icon!;
          return (
            <NavLink
              key={idx}
              to={item.href!}
              className={({ isActive }) =>
                `flex items-center gap-3 px-3 py-2 rounded-md text-sm transition ${
                  isActive
                    ? 'bg-aws-orange/10 text-aws-orange font-medium'
                    : 'text-gray-300 hover:bg-aws-hover hover:text-white'
                }`
              }
            >
              <Icon size={16} />
              {item.name}
            </NavLink>
          );
        })}
      </nav>
    </aside>
  );
}