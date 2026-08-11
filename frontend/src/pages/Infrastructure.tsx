import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import { infrastructureApi } from '../services/api';
import { Server, Download, Loader2 } from 'lucide-react';
import JSZip from 'jszip';

export default function Infrastructure() {
  const { id } = useParams<{ id: string }>();
  const [environment, setEnvironment] = useState('dev');
  const [terraformFiles, setTerraformFiles] = useState<Record<string, string> | null>(null);
  const [activeFile, setActiveFile] = useState<string>('main.tf');
  const [isZipping, setIsZipping] = useState(false);

  const generateMutation = useMutation({
    mutationFn: () => infrastructureApi.generate(id!, environment),
    onSuccess: (response) => {
      setTerraformFiles(response.data);
      setActiveFile(Object.keys(response.data)[0]);
    },
  });

  const handleDownloadAll = async () => {
    if (!terraformFiles) return;
    setIsZipping(true);
    try {
      const zip = new JSZip();
      Object.entries(terraformFiles).forEach(([filename, content]) => {
        zip.file(filename, content);
      });
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `terraform-${environment}${id ? `-${id.slice(0, 8)}` : ''}.zip`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } finally {
      setIsZipping(false);
    }
  };

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Infrastructure</h1>
        <p className="text-sm text-gray-600 mt-1">Generate and manage Terraform infrastructure</p>
      </div>

      {/* Controls */}
      <div className="card p-4 mb-6">
        <div className="flex items-center gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Environment</label>
            <select
              value={environment}
              onChange={(e) => setEnvironment(e.target.value)}
              className="input-field w-48"
            >
              <option value="dev">Development</option>
              <option value="staging">Staging</option>
              <option value="prod">Production</option>
            </select>
          </div>

          <div className="pt-6">
            <button
              onClick={() => generateMutation.mutate()}
              disabled={generateMutation.isPending || !id || id === 'latest'}
              className="btn-primary flex items-center gap-2"
            >
              {generateMutation.isPending ? (
                <Loader2 size={16} className="animate-spin" />
              ) : (
                <Server size={16} />
              )}
              Generate Terraform
            </button>
          </div>
        </div>
      </div>

      {/* Generated Files */}
      {terraformFiles ? (
        <div className="card">
          <div className="flex border-b border-gray-200">
            {Object.keys(terraformFiles).map((filename) => (
              <button
                key={filename}
                onClick={() => setActiveFile(filename)}
                className={`px-4 py-3 text-sm font-medium border-b-2 transition-colors ${
                  activeFile === filename
                    ? 'border-aws-blue text-aws-blue'
                    : 'border-transparent text-gray-500 hover:text-gray-700'
                }`}
              >
                {filename}
              </button>
            ))}
          </div>

          <div className="p-4">
            <div className="flex justify-end mb-2">
              <button
                onClick={handleDownloadAll}
                disabled={isZipping}
                className="btn-secondary text-xs flex items-center gap-1 disabled:opacity-50"
              >
                {isZipping ? <Loader2 size={12} className="animate-spin" /> : <Download size={12} />}
                {isZipping ? 'Zipping...' : 'Download All'}
              </button>
            </div>
            <pre className="bg-gray-900 text-green-400 p-4 rounded-lg overflow-x-auto text-sm font-mono leading-relaxed max-h-[600px] overflow-y-auto">
              {terraformFiles[activeFile]}
            </pre>
          </div>
        </div>
      ) : (
        <div className="card p-12 text-center">
          <Server size={48} className="mx-auto text-gray-300 mb-4" />
          <h3 className="text-lg font-medium text-gray-900 mb-2">No Infrastructure Generated</h3>
          <p className="text-gray-500">
            Select an environment and click "Generate Terraform" to create infrastructure code.
          </p>
        </div>
      )}
    </div>
  );
}
