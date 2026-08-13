import { CheckCircle2, XCircle, Box } from 'lucide-react';
import type { RepositoryInventory } from '../../types';

interface ChecklistItem {
  label: string;
  present: boolean;
}

export default function ContainerizationChecklist({ inventory }: { inventory: RepositoryInventory }) {
  const items: ChecklistItem[] = [
    { label: 'Dockerfile present', present: inventory.hasDockerfile },
    { label: 'docker-compose configuration', present: inventory.hasDockerCompose },
    { label: 'Kubernetes manifests', present: inventory.hasKubernetesManifests },
    { label: 'CI/CD pipeline configuration', present: inventory.hasCiCd },
  ];

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
        <Box size={18} className="text-blue-500" /> Containerization Readiness Checklist
      </h2>
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        {items.map((item) => (
          <div key={item.label} className="flex items-center gap-2 text-sm">
            {item.present
              ? <CheckCircle2 size={16} className="text-green-600 flex-shrink-0" />
              : <XCircle size={16} className="text-gray-300 flex-shrink-0" />}
            <span className={item.present ? 'text-gray-900' : 'text-gray-400'}>{item.label}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
