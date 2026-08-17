import { ShieldAlert } from 'lucide-react';
import type { TerraformSecurityFinding } from '../../types';

const SEVERITY_ORDER: TerraformSecurityFinding['severity'][] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW', 'INFORMATIONAL'];

const SEVERITY_COLORS: Record<TerraformSecurityFinding['severity'], string> = {
  CRITICAL: 'text-red-700 bg-red-100 border-red-300',
  HIGH: 'text-red-600 bg-red-50 border-red-200',
  MEDIUM: 'text-yellow-600 bg-yellow-50 border-yellow-200',
  LOW: 'text-gray-600 bg-gray-50 border-gray-200',
  INFORMATIONAL: 'text-blue-600 bg-blue-50 border-blue-200',
};

// Findings from TerraformService.scanTerraformSecurity() - a review of the
// generated Terraform configuration itself, distinct from SecurityFindingsPanel
// (which reviews the customer's source code). Resource-based, not line-based.
export default function TerraformSecurityFindingsPanel({ findings }: { findings: TerraformSecurityFinding[] }) {
  if (!findings || findings.length === 0) {
    return null;
  }

  const sorted = [...findings].sort(
    (a, b) => SEVERITY_ORDER.indexOf(a.severity) - SEVERITY_ORDER.indexOf(b.severity)
  );
  const actionable = findings.filter((f) => f.severity !== 'INFORMATIONAL');

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <ShieldAlert size={18} className={actionable.length > 0 ? 'text-red-500' : 'text-green-600'} />
        Terraform Security Findings ({actionable.length})
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        A review of the Terraform configuration APMA generated for this project - Critical, High, Medium, Low, and Informational.
      </p>
      <div className="space-y-3">
        {sorted.map((f, i) => (
          <div key={i} className={`p-3 rounded-lg border ${SEVERITY_COLORS[f.severity]}`}>
            <div className="flex items-center justify-between mb-1">
              <span className="font-medium text-sm">{f.type.replace(/_/g, ' ')}</span>
              <span className="text-xs font-bold uppercase px-2 py-0.5 rounded-full bg-white/60">{f.severity}</span>
            </div>
            {(f.file || f.resource) && (
              <p className="text-xs font-mono mb-1.5">{[f.file, f.resource].filter(Boolean).join(' – ')}</p>
            )}
            <p className="text-xs">{f.message}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
