// The exact required disclaimer sentence - never paraphrase this, it's a
// compliance/trust statement, not marketing copy.
export const ASSESSMENT_DISCLAIMER =
  'This assessment is based on source-code and repository analysis. Runtime and infrastructure characteristics require separate validation.';

// What this assessment genuinely cannot determine from source code alone -
// listed explicitly rather than silently omitted. Neither Bedrock prompt in
// this system asks for any of these, so there's nothing to fabricate.
export const NOT_DETERMINABLE_FROM_SOURCE = [
  'Runtime resource utilization (CPU, memory, disk I/O)',
  'Infrastructure sizing requirements',
  'Production traffic patterns or load',
  'Actual user counts or concurrency',
  'Database performance characteristics',
  'Network latency between components',
  'Recovery Point/Time Objectives (RPO/RTO)',
  'Existing AWS account configuration',
];

export type EvidenceTier = 'Detected' | 'Inferred';

export const EVIDENCE_TIER_META: Record<EvidenceTier, { label: string; description: string; colorClass: string }> = {
  Detected: {
    label: 'Detected',
    description: 'Evidence found directly in the repository via static analysis',
    colorClass: 'bg-green-100 text-green-700',
  },
  Inferred: {
    label: 'Inferred',
    description: 'Architectural conclusion reasoned from code relationships by AI',
    colorClass: 'bg-blue-100 text-blue-700',
  },
};
