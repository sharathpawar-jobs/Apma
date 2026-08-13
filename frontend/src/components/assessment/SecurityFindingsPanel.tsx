import { ShieldAlert } from 'lucide-react';
import type { SecurityFinding } from '../../types';
import { SEVERITY_COLORS, findingLabel, findingRemediation, findingSeverity, type Severity } from '../../constants/securityFindings';

const SEVERITY_ORDER: Severity[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

export default function SecurityFindingsPanel({ findings }: { findings: SecurityFinding[] }) {
  if (!findings || findings.length === 0) {
    return (
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-2 flex items-center gap-2">
          <ShieldAlert size={18} className="text-green-600" /> Security Findings
        </h2>
        <p className="text-sm text-gray-600">
          Static scan found no hardcoded credentials, AWS keys, or SQL-injection-risk patterns in the repository.
        </p>
      </div>
    );
  }

  const sorted = [...findings].sort(
    (a, b) => SEVERITY_ORDER.indexOf(findingSeverity(a)) - SEVERITY_ORDER.indexOf(findingSeverity(b))
  );

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <ShieldAlert size={18} className="text-red-500" /> Security Findings ({findings.length})
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        Detected by static regex scan across the repository - file and line evidence only, secret values are never captured.
      </p>
      <div className="space-y-3">
        {sorted.map((f, i) => {
          const severity = findingSeverity(f);
          return (
            <div key={i} className={`p-3 rounded-lg border ${SEVERITY_COLORS[severity]}`}>
              <div className="flex items-center justify-between mb-1">
                <span className="font-medium text-sm">{findingLabel(f.type)}</span>
                <span className="text-xs font-bold uppercase px-2 py-0.5 rounded-full bg-white/60">{severity}</span>
              </div>
              <p className="text-xs font-mono mb-1.5">{f.file}:{f.line}</p>
              <p className="text-xs">{findingRemediation(f.type)}</p>
            </div>
          );
        })}
      </div>
    </div>
  );
}
