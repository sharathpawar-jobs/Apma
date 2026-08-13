import { Network } from 'lucide-react';
import type { ApiEndpoint } from '../../types';

const METHOD_COLORS: Record<string, string> = {
  GET: 'bg-blue-100 text-blue-700',
  POST: 'bg-green-100 text-green-700',
  PUT: 'bg-yellow-100 text-yellow-700',
  PATCH: 'bg-yellow-100 text-yellow-700',
  DELETE: 'bg-red-100 text-red-700',
};

export default function ApiEndpointsPanel({ endpoints }: { endpoints: ApiEndpoint[] }) {
  if (!endpoints || endpoints.length === 0) {
    return null;
  }

  return (
    <div className="card p-6 mb-6">
      <h2 className="text-lg font-semibold mb-1 flex items-center gap-2">
        <Network size={18} className="text-purple-500" /> API Endpoints ({endpoints.length})
      </h2>
      <p className="text-xs text-gray-500 mb-4">
        Detected from @GetMapping/@PostMapping-style annotations - endpoint detection currently covers Java/Spring
        controllers only; endpoints in other languages/frameworks aren't enumerated individually yet.
      </p>
      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead>
            <tr className="text-left text-xs text-gray-500 uppercase border-b border-gray-100">
              <th className="pb-2 pr-4">Method</th>
              <th className="pb-2 pr-4">Path</th>
              <th className="pb-2">Controller</th>
            </tr>
          </thead>
          <tbody>
            {endpoints.map((ep, i) => (
              <tr key={i} className="border-b border-gray-50 last:border-0">
                <td className="py-1.5 pr-4">
                  <span className={`px-2 py-0.5 rounded text-xs font-bold ${METHOD_COLORS[ep.method] || 'bg-gray-100 text-gray-700'}`}>
                    {ep.method}
                  </span>
                </td>
                <td className="py-1.5 pr-4 font-mono text-xs text-gray-700">{ep.path}</td>
                <td className="py-1.5 text-gray-600">{ep.controller}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
