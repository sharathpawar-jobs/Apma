import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { infrastructureApi, projectApi } from '../services/api';
import {
  Server, Download, Loader2, AlertTriangle, CheckCircle2, Circle,
  ShieldCheck, Network, ListChecks, Info, PackageCheck,
} from 'lucide-react';
import JSZip from 'jszip';
import type { Project, TerraformGenerationResult } from '../types';
import { PLATFORM_OPTIONS, platformMeta, type ComputePlatform } from '../constants/targetPlatform';
import TerraformSecurityFindingsPanel from '../components/assessment/TerraformSecurityFindingsPanel';
import { titleCase } from '../utils/format';

const TERRAFORM_ONLY_PATTERN = /\.(tf|tfvars\.example)$/;

export default function Infrastructure() {
  const { id } = useParams<{ id: string }>();
  const queryClient = useQueryClient();
  const [environment, setEnvironment] = useState('dev');
  const [result, setResult] = useState<TerraformGenerationResult | null>(null);
  const [activeFile, setActiveFile] = useState<string>('main.tf');
  const [isZipping, setIsZipping] = useState<'tf' | 'package' | null>(null);

  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
  });
  const project = projectData?.data as Project | undefined;
  const platform = platformMeta(project?.targetPlatform);

  const updatePlatformMutation = useMutation({
    mutationFn: (targetPlatform: ComputePlatform) =>
      projectApi.update(id!, {
        name: project!.name,
        repositoryUrl: project!.repositoryUrl,
        branch: project!.branch,
        description: project!.description,
        sourceTechnology: project!.sourceTechnology,
        targetPlatform,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['project', id] });
    },
  });

  const generateMutation = useMutation({
    mutationFn: () => infrastructureApi.generate(id!, environment),
    onSuccess: (response) => {
      const data: TerraformGenerationResult = response.data;
      setResult(data);
      setActiveFile(Object.keys(data.files)[0]);
      // The Dashboard's "Deployment-Ready" count and this project's own
      // record of package generation both read Project.terraformGeneratedAt -
      // refetch so they reflect this generation immediately.
      queryClient.invalidateQueries({ queryKey: ['project', id] });
    },
  });

  const downloadZip = async (kind: 'tf' | 'package') => {
    if (!result) return;
    setIsZipping(kind);
    try {
      const zip = new JSZip();
      const entries = kind === 'tf'
        ? Object.entries(result.files).filter(([name]) => TERRAFORM_ONLY_PATTERN.test(name))
        : Object.entries(result.files);
      entries.forEach(([filename, content]) => zip.file(filename, content));
      const blob = await zip.generateAsync({ type: 'blob' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      const suffix = kind === 'tf' ? 'terraform' : 'deployment-package';
      link.download = `${suffix}-${environment}${id ? `-${id.slice(0, 8)}` : ''}.zip`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } finally {
      setIsZipping(null);
    }
  };

  const scrollTo = (elementId: string) => document.getElementById(elementId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });

  const actionableFindings = result?.securityFindings.filter((f) => f.severity !== 'INFORMATIONAL') ?? [];

  const statusSteps = [
    { label: 'Generating Terraform', done: !!result },
    { label: 'Validating Configuration', done: !!result, warn: result ? result.validation.status !== 'PASS' : false },
    { label: 'Security Analysis', done: !!result, warn: actionableFindings.length > 0 },
    { label: 'Architecture Validation', done: !!result, warn: result ? !result.architectureConsistent : false },
    { label: 'Package Ready', done: !!result },
  ];

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Deployment-Ready Package</h1>
        <p className="text-sm text-gray-600 mt-1 max-w-2xl">
          APMA prepares everything required for AWS deployment. The customer retains control of deployment and
          executes the generated Infrastructure as Code within their own AWS account.
        </p>
      </div>

      {/* Controls */}
      <div className="card p-4 mb-6">
        <div className="flex items-center gap-4 flex-wrap">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Environment</label>
            <select
              value={environment}
              onChange={(e) => setEnvironment(e.target.value)}
              className="input-field w-48"
            >
              <option value="dev">Development</option>
              <option value="uat">UAT</option>
              <option value="prod">Production</option>
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Target Compute Platform</label>
            <select
              value={project?.targetPlatform || 'ECS_FARGATE'}
              onChange={(e) => updatePlatformMutation.mutate(e.target.value as ComputePlatform)}
              disabled={!project || updatePlatformMutation.isPending}
              className="input-field w-56"
            >
              {PLATFORM_OPTIONS.map((p) => (
                <option key={p.value} value={p.value}>{p.label}</option>
              ))}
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

        {!platform.terraformAutomated && (
          <div className="mt-4 p-3 bg-amber-50 border border-amber-200 rounded-md flex items-start gap-2 text-sm text-amber-800">
            <AlertTriangle size={16} className="flex-shrink-0 mt-0.5" />
            <span>
              Automated Terraform generation for {platform.label} isn't available yet — "Generate Terraform"
              produces the ECS/Fargate baseline stack. The target architecture and assessment pages already
              reflect {platform.label} terminology and layout; full {platform.shortLabel} infrastructure
              generation is a planned follow-up.
            </span>
          </div>
        )}
      </div>

      {(generateMutation.isPending || result) && (
        <div className="card p-4 mb-6">
          <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-3">Terraform Generation Status</p>
          <div className="flex flex-col gap-2">
            {statusSteps.map((step) => (
              <div key={step.label} className="flex items-center gap-2 text-sm">
                {step.done ? (
                  step.warn
                    ? <AlertTriangle size={16} className="text-amber-500 flex-shrink-0" />
                    : <CheckCircle2 size={16} className="text-green-600 flex-shrink-0" />
                ) : generateMutation.isPending ? (
                  <Loader2 size={16} className="animate-spin text-aws-blue flex-shrink-0" />
                ) : (
                  <Circle size={16} className="text-gray-300 flex-shrink-0" />
                )}
                <span className={step.done ? 'text-gray-900' : 'text-gray-400'}>{step.label}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {result && (
        <>
          {/* Quick actions */}
          <div className="flex flex-wrap gap-2 mb-6">
            <button onClick={() => downloadZip('tf')} disabled={isZipping !== null} className="btn-secondary text-sm flex items-center gap-1.5 disabled:opacity-50">
              {isZipping === 'tf' ? <Loader2 size={14} className="animate-spin" /> : <Download size={14} />} Download Terraform
            </button>
            <button onClick={() => downloadZip('package')} disabled={isZipping !== null} className="btn-primary text-sm flex items-center gap-1.5 disabled:opacity-50">
              {isZipping === 'package' ? <Loader2 size={14} className="animate-spin" /> : <PackageCheck size={14} />} Download Deployment Package
            </button>
            {id && (
              <Link to={`/projects/${id}/architecture`} className="btn-secondary text-sm flex items-center gap-1.5">
                <Network size={14} /> View Architecture
              </Link>
            )}
            <button onClick={() => scrollTo('service-mapping-section')} className="btn-secondary text-sm flex items-center gap-1.5">
              <ListChecks size={14} /> View AWS Service Mapping
            </button>
            <button onClick={() => scrollTo('security-findings-section')} className="btn-secondary text-sm flex items-center gap-1.5">
              <ShieldCheck size={14} /> View Security Findings
            </button>
            <button onClick={() => scrollTo('assumptions-section')} className="btn-secondary text-sm flex items-center gap-1.5">
              <Info size={14} /> View Assumptions
            </button>
          </div>

          {/* Architecture-to-Terraform traceability - for every component this
              platform's target architecture shows, whether Terraform was
              actually required and actually generated to back it. A
              REVIEW_REQUIRED row means this package is not deployment-ready,
              regardless of what Static Validation below reports on its own. */}
          <div id="architecture-validation-section" className={`card p-4 mb-6 border ${result.architectureConsistent ? 'border-green-200 bg-green-50' : 'border-amber-200 bg-amber-50'}`}>
            <div className="flex items-start gap-2 mb-3">
              {result.architectureConsistent
                ? <CheckCircle2 size={16} className="text-green-600 flex-shrink-0 mt-0.5" />
                : <AlertTriangle size={16} className="text-amber-600 flex-shrink-0 mt-0.5" />}
              <div>
                <p className="text-sm font-medium text-gray-900">Architecture-to-Terraform Traceability</p>
                <p className={`text-sm mt-0.5 ${result.architectureConsistent ? 'text-green-800' : 'text-amber-800'}`}>{result.architectureNote}</p>
              </div>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-xs text-gray-500 uppercase border-b border-gray-200">
                    <th className="pb-2 pr-4">Component</th>
                    <th className="pb-2 pr-4">Architecture</th>
                    <th className="pb-2 pr-4">Terraform Required</th>
                    <th className="pb-2 pr-4">Terraform Generated</th>
                    <th className="pb-2">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {(result.traceabilityMatrix || []).map((row) => (
                    <tr key={row.component}>
                      <td className="py-2 pr-4 font-medium text-gray-900">{row.component}</td>
                      <td className="py-2 pr-4 text-gray-600">{row.architectureShown ? 'Yes' : 'No'}</td>
                      <td className="py-2 pr-4 text-gray-600">{row.terraformRequired ? 'Yes' : 'No'}</td>
                      <td className="py-2 pr-4 text-gray-600">{row.terraformGenerated ? 'Yes' : 'No'}</td>
                      <td className="py-2">
                        {row.status === 'OK' ? (
                          <span className="inline-flex items-center gap-1 text-green-700 text-xs font-semibold">
                            <CheckCircle2 size={12} /> OK
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 text-amber-700 text-xs font-semibold">
                            <AlertTriangle size={12} /> Review Required
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Validation status */}
          <div className="card p-6 mb-6">
            <div className="flex items-center justify-between mb-1">
              <h2 className="text-lg font-semibold">Static Validation</h2>
              <span className={`text-xs font-bold uppercase px-2.5 py-1 rounded-full ${result.validation.status === 'PASS' ? 'bg-green-100 text-green-700' : 'bg-red-100 text-red-700'}`}>
                {result.validation.status}
              </span>
            </div>
            <p className="text-xs text-gray-500 mb-4">{result.validation.disclaimer}</p>
            <div className="space-y-2">
              {result.validation.checks.map((check) => (
                <div key={check.name} className="flex items-start gap-2 text-sm">
                  {check.status === 'PASS'
                    ? <CheckCircle2 size={14} className="text-green-600 flex-shrink-0 mt-0.5" />
                    : <AlertTriangle size={14} className="text-red-500 flex-shrink-0 mt-0.5" />}
                  <div>
                    <span className="font-medium text-gray-900">{check.name}</span>
                    <span className="text-gray-500"> — {check.message}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div id="security-findings-section">
            <TerraformSecurityFindingsPanel findings={result.securityFindings} />
          </div>

          {/* AWS Service Mapping */}
          <div id="service-mapping-section" className="card p-6 mb-6">
            <h2 className="text-lg font-semibold mb-4">AWS Service Mapping</h2>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-xs text-gray-500 uppercase border-b border-gray-200">
                    <th className="pb-2 pr-4">AWS Service</th>
                    <th className="pb-2">Role</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {result.recommendedServices.map((service) => (
                    <tr key={service}>
                      <td className="py-2 pr-4 font-medium text-gray-900">{titleCase(service)}</td>
                      <td className="py-2 text-gray-600">
                        {result.fixedCoreServices.includes(service) ? 'Core (always provisioned)' : 'Recommended for this app'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="text-xs text-gray-500 mt-3">{result.resourceCount} Terraform resources/modules generated for this package.</p>
          </div>

          {/* Assumptions */}
          <div id="assumptions-section" className="mb-6 p-4 bg-blue-50 border border-blue-100 rounded-lg">
            <div className="flex items-start gap-2.5">
              <Info size={16} className="text-blue-600 flex-shrink-0 mt-0.5" />
              <p className="text-sm text-blue-900">
                This package is generated from static repository analysis and AI-assisted reasoning about the
                assessed application. It does not know your production traffic patterns, actual infrastructure
                sizing needs, existing AWS account configuration, or compliance requirements. Review and adjust
                the sizing in <code className="font-mono text-xs">terraform.tfvars.example</code> before applying.
                Full details are in the package's <code className="font-mono text-xs">README.md</code>.
              </p>
            </div>
          </div>

          {/* File viewer */}
          <div className="card mb-6">
            <div className="flex border-b border-gray-200 overflow-x-auto">
              {Object.keys(result.files).map((filename) => (
                <button
                  key={filename}
                  onClick={() => setActiveFile(filename)}
                  className={`px-4 py-3 text-sm font-medium border-b-2 transition-colors whitespace-nowrap ${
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
              <pre className="bg-gray-900 text-green-400 p-4 rounded-lg overflow-x-auto text-sm font-mono leading-relaxed max-h-[600px] overflow-y-auto">
                {result.files[activeFile]}
              </pre>
            </div>
          </div>

          {/* Customer deployment model */}
          <div className="card p-6 bg-gray-50">
            <h2 className="text-lg font-semibold mb-2">Your AWS deployment package is ready.</h2>
            <p className="text-sm text-gray-700 mb-2">
              APMA does not deploy resources into your AWS account. Review the generated architecture and
              Terraform configuration, then deploy the infrastructure within your AWS environment using your
              organization's approved AWS credentials and deployment process.
            </p>
            <p className="text-xs text-gray-500">
              APMA never requests or stores your AWS deployment credentials, and never runs <code className="font-mono">terraform apply</code> on your behalf.
            </p>
          </div>
        </>
      )}

      {!result && !generateMutation.isPending && (
        <div className="card p-12 text-center">
          <Server size={48} className="mx-auto text-gray-300 mb-4" />
          <h3 className="text-lg font-medium text-gray-900 mb-2">No Deployment-Ready Package Yet</h3>
          <p className="text-gray-500">
            Select an environment and click "Generate Terraform" to produce a validated, review-ready Terraform package.
          </p>
        </div>
      )}
    </div>
  );
}
