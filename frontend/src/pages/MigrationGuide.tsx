import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { reportApi } from '../services/api';
import { Loader2, AlertTriangle, Clock, CheckCircle2, ClipboardCopy, BookOpen, HelpCircle, Trash2, DollarSign } from 'lucide-react';
import { useState } from 'react';

type OS = 'linux' | 'windows';

interface Step {
  step: number;
  title: string;
  description: string;
  commandsLinux: string[];
  commandsWindows: string[];
  estimatedTime: string;
  note?: string;
}

interface Prerequisite {
  tool: string;
  purpose: string;
  installLinux: string[];
  installWindows: string[];
  verifyCommand: string;
}

interface TroubleshootingRow {
  issue: string;
  solution: string;
}

interface CleanupAction {
  description: string;
  commandsLinux: string[];
  commandsWindows: string[];
}

interface CostSummary {
  monthlyEstimate: number;
  note: string;
}

interface MigrationData {
  projectName: string;
  primaryLanguage: string;
  generatedAt: string;
  totalEstimatedTime: string;
  prerequisites: Prerequisite[];
  steps: Step[];
  postDeployment: string[];
  troubleshooting?: TroubleshootingRow[];
  cleanup?: { stopCompute: CleanupAction; destroyEverything: CleanupAction };
  costSummary?: CostSummary;
}

export default function MigrationGuide() {
  const { id } = useParams<{ id: string }>();
  const [copiedIdx, setCopiedIdx] = useState<string | null>(null);
  const [os, setOs] = useState<OS>('linux');

  const { data, isLoading, error } = useQuery({
    queryKey: ['migration-guide', id],
    queryFn: () => reportApi.getMigrationGuide(id!),
    enabled: !!id && id !== 'latest',
    retry: false,
  });

  const guide: MigrationData | null = data?.data || null;

  const copyToClipboard = (text: string, idx: string) => {
    navigator.clipboard.writeText(text);
    setCopiedIdx(idx);
    setTimeout(() => setCopiedIdx(null), 2000);
  };

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="ml-3 text-gray-600">Generating migration guide...</span>
      </div>
    );
  }

  if (error || !guide) {
    return (
      <div className="card p-12 text-center">
        <AlertTriangle size={48} className="mx-auto text-yellow-400 mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">No Migration Guide Available</h3>
        <p className="text-gray-500">Run AI Assessment first to generate the migration guide.</p>
      </div>
    );
  }

  return (
    <div>
      <div className="flex justify-between items-center mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Migration Guide</h1>
          <p className="text-sm text-gray-600 mt-1">
            Step-by-step deployment guide for <span className="font-medium">{guide.projectName}</span>
          </p>
        </div>
        <div className="flex items-center gap-4">
          <div className="flex items-center gap-2 text-sm text-gray-500">
            <Clock size={14} />
            <span>Total: {guide.totalEstimatedTime}</span>
          </div>
          <div className="flex rounded-md border border-gray-300 overflow-hidden text-sm">
            <button
              onClick={() => setOs('linux')}
              className={`px-3 py-1.5 font-medium transition-colors ${
                os === 'linux' ? 'bg-aws-blue text-white' : 'bg-white text-gray-600 hover:bg-gray-50'
              }`}
            >
              Linux / macOS
            </button>
            <button
              onClick={() => setOs('windows')}
              className={`px-3 py-1.5 font-medium transition-colors border-l border-gray-300 ${
                os === 'windows' ? 'bg-aws-blue text-white' : 'bg-white text-gray-600 hover:bg-gray-50'
              }`}
            >
              Windows (PowerShell)
            </button>
          </div>
        </div>
      </div>

      {/* Prerequisites */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
          <BookOpen size={18} className="text-blue-500" /> Prerequisites
        </h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {guide.prerequisites.map((prereq, idx) => (
            <div key={idx} className="border border-gray-200 rounded-lg p-3">
              <p className="font-medium text-gray-900 text-sm">{prereq.tool}</p>
              <p className="text-xs text-gray-600 mb-2">{prereq.purpose}</p>
              <div className="bg-gray-900 rounded-md p-2 space-y-1">
                {(os === 'linux' ? prereq.installLinux : prereq.installWindows).map((cmd, cmdIdx) => (
                  <div key={cmdIdx} className="flex items-center justify-between group">
                    <code className="text-xs text-green-400 font-mono break-all">
                      {os === 'linux' ? '$' : 'PS>'} {cmd}
                    </code>
                    <button
                      onClick={() => copyToClipboard(cmd, `prereq-${idx}-${os}-${cmdIdx}`)}
                      className="opacity-0 group-hover:opacity-100 transition-opacity text-gray-400 hover:text-white flex-shrink-0 ml-2"
                      title="Copy command"
                    >
                      {copiedIdx === `prereq-${idx}-${os}-${cmdIdx}` ? (
                        <CheckCircle2 size={12} className="text-green-400" />
                      ) : (
                        <ClipboardCopy size={12} />
                      )}
                    </button>
                  </div>
                ))}
              </div>
              <p className="text-xs text-gray-500 mt-2">
                Verify: <code className="font-mono">{prereq.verifyCommand}</code>
              </p>
            </div>
          ))}
        </div>
      </div>

      {/* Steps */}
      <div className="space-y-4 mb-8">
        {guide.steps.map((step) => (
          <div key={step.step} className="card p-6">
            <div className="flex items-start gap-4">
              <div className="flex-shrink-0 w-8 h-8 bg-blue-100 text-blue-700 rounded-full flex items-center justify-center font-bold text-sm">
                {step.step}
              </div>
              <div className="flex-1">
                <div className="flex items-center justify-between mb-1">
                  <h3 className="font-semibold text-gray-900">{step.title}</h3>
                  <span className="text-xs text-gray-500 flex items-center gap-1">
                    <Clock size={12} /> {step.estimatedTime}
                  </span>
                </div>
                <p className="text-sm text-gray-600 mb-3">{step.description}</p>
                {step.note && (
                  <div className="bg-yellow-50 border border-yellow-200 rounded-md p-2 mb-3">
                    <p className="text-xs text-yellow-800">&#9888; {step.note}</p>
                  </div>
                )}
                <div className="bg-gray-900 rounded-lg p-4">
                  {(os === 'linux' ? step.commandsLinux : step.commandsWindows).map((cmd, cmdIdx) => (
                    <div key={cmdIdx} className="flex items-center justify-between group mb-1 last:mb-0">
                      <code className="text-sm text-green-400 font-mono">
                        {os === 'linux' ? '$' : 'PS>'} {cmd}
                      </code>
                      <button
                        onClick={() => copyToClipboard(cmd, `${step.step}-${os}-${cmdIdx}`)}
                        className="opacity-0 group-hover:opacity-100 transition-opacity text-gray-400 hover:text-white"
                        title="Copy command"
                      >
                        {copiedIdx === `${step.step}-${os}-${cmdIdx}` ? (
                          <CheckCircle2 size={14} className="text-green-400" />
                        ) : (
                          <ClipboardCopy size={14} />
                        )}
                      </button>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>

      {/* Post Deployment */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
          <CheckCircle2 size={18} className="text-green-500" /> Post-Deployment Checklist
        </h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
          {guide.postDeployment.map((item, idx) => (
            <label key={idx} className="flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
              <input type="checkbox" className="rounded border-gray-300 text-blue-600 focus:ring-blue-500" />
              {item}
            </label>
          ))}
        </div>
      </div>

      {/* Troubleshooting */}
      {guide.troubleshooting && guide.troubleshooting.length > 0 && (
        <div className="card p-6 mb-6">
          <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
            <HelpCircle size={18} className="text-orange-500" /> Troubleshooting
          </h2>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-gray-500 border-b border-gray-200">
                  <th className="pb-2 pr-4 font-medium">Issue</th>
                  <th className="pb-2 font-medium">Solution</th>
                </tr>
              </thead>
              <tbody>
                {guide.troubleshooting.map((row, idx) => (
                  <tr key={idx} className="border-b border-gray-100 last:border-0">
                    <td className="py-3 pr-4 font-medium text-gray-900 align-top whitespace-nowrap">{row.issue}</td>
                    <td className="py-3 text-gray-600 align-top">{row.solution}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Cost Summary */}
      {guide.costSummary && (
        <div className="card p-6 mb-6 bg-blue-50 border-blue-200">
          <h2 className="text-lg font-semibold mb-2 flex items-center gap-2">
            <DollarSign size={18} className="text-blue-600" /> Estimated Cost
          </h2>
          <p className="text-2xl font-bold text-blue-900">${guide.costSummary.monthlyEstimate}/month</p>
          <p className="text-xs text-gray-600 mt-2">{guide.costSummary.note}</p>
        </div>
      )}

      {/* Cleanup */}
      {guide.cleanup && (
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
            <Trash2 size={18} className="text-red-500" /> Cleanup (When Done Testing)
          </h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {([
              ['Stop Compute (keep infrastructure)', guide.cleanup.stopCompute],
              ['Destroy Everything', guide.cleanup.destroyEverything],
            ] as const).map(([label, action], idx) => (
              <div key={idx} className="border border-gray-200 rounded-lg p-3">
                <p className="font-medium text-gray-900 text-sm mb-1">{label}</p>
                <p className="text-xs text-gray-600 mb-2">{action.description}</p>
                <div className="bg-gray-900 rounded-md p-2 space-y-1">
                  {(os === 'linux' ? action.commandsLinux : action.commandsWindows).map((cmd, cmdIdx) => (
                    <div key={cmdIdx} className="flex items-center justify-between group">
                      <code className="text-xs text-green-400 font-mono break-all">
                        {os === 'linux' ? '$' : 'PS>'} {cmd}
                      </code>
                      <button
                        onClick={() => copyToClipboard(cmd, `cleanup-${idx}-${os}-${cmdIdx}`)}
                        className="opacity-0 group-hover:opacity-100 transition-opacity text-gray-400 hover:text-white flex-shrink-0 ml-2"
                        title="Copy command"
                      >
                        {copiedIdx === `cleanup-${idx}-${os}-${cmdIdx}` ? (
                          <CheckCircle2 size={12} className="text-green-400" />
                        ) : (
                          <ClipboardCopy size={12} />
                        )}
                      </button>
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}