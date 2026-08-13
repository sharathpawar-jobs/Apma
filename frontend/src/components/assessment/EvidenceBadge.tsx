import { EVIDENCE_TIER_META, type EvidenceTier } from '../../constants/evidenceLabels';

export default function EvidenceBadge({ tier }: { tier: EvidenceTier }) {
  const meta = EVIDENCE_TIER_META[tier];
  return (
    <span
      title={meta.description}
      className={`inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-bold uppercase tracking-wide ${meta.colorClass}`}
    >
      {meta.label}
    </span>
  );
}
