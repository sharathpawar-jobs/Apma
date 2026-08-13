import type { SecurityFinding } from '../types';

export type Severity = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';

export const SEVERITY_COLORS: Record<Severity, string> = {
  CRITICAL: 'text-red-700 bg-red-100 border-red-300',
  HIGH: 'text-red-600 bg-red-50 border-red-200',
  MEDIUM: 'text-yellow-600 bg-yellow-50 border-yellow-200',
  LOW: 'text-gray-600 bg-gray-50 border-gray-200',
};

const TYPE_META: Record<SecurityFinding['type'], { label: string; remediation: string }> = {
  HARDCODED_AWS_KEY: {
    label: 'Hardcoded AWS Access Key',
    remediation: 'Move to AWS Secrets Manager or environment variables, then rotate the exposed key immediately - it must be treated as compromised.',
  },
  HARDCODED_SECRET: {
    label: 'Hardcoded Secret',
    remediation: 'Move the credential to AWS Secrets Manager or an environment variable, and rotate it once removed from source control history.',
  },
  SQL_INJECTION_RISK: {
    label: 'Potential SQL Injection',
    remediation: 'Replace string concatenation/interpolation with parameterized queries or an ORM\'s built-in query builder.',
  },
};

export function findingLabel(type: SecurityFinding['type']): string {
  return TYPE_META[type]?.label ?? type;
}

export function findingRemediation(type: SecurityFinding['type']): string {
  return TYPE_META[type]?.remediation ?? 'Review this finding and remediate according to your organization\'s security policy.';
}

// A leaked AWS key is critical regardless of regex match confidence; the
// other two finding types inherit the existing `confidence` field directly
// rather than introducing a second, parallel severity scale that could drift
// from it.
export function findingSeverity(finding: SecurityFinding): Severity {
  if (finding.type === 'HARDCODED_AWS_KEY') return 'CRITICAL';
  return finding.confidence === 'HIGH' ? 'HIGH' : 'MEDIUM';
}
