import { useState } from 'react';
import { Info, ChevronDown, ChevronUp } from 'lucide-react';
import { ASSESSMENT_DISCLAIMER, NOT_DETERMINABLE_FROM_SOURCE } from '../../constants/evidenceLabels';

export default function DisclaimerBanner() {
  const [expanded, setExpanded] = useState(false);

  return (
    <div className="mb-6 p-4 bg-blue-50 border border-blue-100 rounded-lg">
      <div className="flex items-start gap-2.5">
        <Info size={16} className="text-blue-600 flex-shrink-0 mt-0.5" />
        <div className="flex-1">
          <p className="text-sm text-blue-900">{ASSESSMENT_DISCLAIMER}</p>
          <button
            onClick={() => setExpanded(!expanded)}
            className="text-xs text-blue-600 mt-1.5 flex items-center gap-1 hover:underline"
          >
            {expanded ? <ChevronUp size={12} /> : <ChevronDown size={12} />}
            What this assessment can't determine
          </button>
          {expanded && (
            <ul className="mt-2 text-xs text-blue-800 list-disc list-inside space-y-0.5">
              {NOT_DETERMINABLE_FROM_SOURCE.map((item) => <li key={item}>{item}</li>)}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
