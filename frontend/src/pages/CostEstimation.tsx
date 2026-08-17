import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { reportApi, projectApi, type CostEstimationParams } from '../services/api';
import { DollarSign, Calendar, Loader2, Lightbulb, AlertTriangle, Info } from 'lucide-react';
import { useState } from 'react';
import type { CostEstimation as CostEstimationData, Project } from '../types';
import { AWS_REGIONS, DEFAULT_AWS_REGION } from '../constants/awsRegions';
import { platformMeta, type ComputePlatform } from '../constants/targetPlatform';

// Dynamic, architecture-driven AWS cost estimation (P1-adjacent fix -
// replaces a page that centered on a fabricated "current/on-premise" cost
// baseline with no real user input behind it). Every control below feeds
// into the query key, so any change auto-refetches from the backend - no
// manual refresh, no separate "recalculate" button. See
// CostEstimationService (backend) for the calculation this page renders.
export default function CostEstimation() {
  const { id } = useParams<{ id: string }>();

  const [region, setRegion] = useState(DEFAULT_AWS_REGION);
  const [environment, setEnvironment] = useState('dev');
  const [taskCount, setTaskCount] = useState<number | undefined>(undefined);
  const [instanceType, setInstanceType] = useState<string | undefined>(undefined);
  const [nodeCount, setNodeCount] = useState<number | undefined>(undefined);
  const [dbInstanceClass, setDbInstanceClass] = useState<string | undefined>(undefined);
  const [multiAz, setMultiAz] = useState<boolean | undefined>(undefined);
  const [storageGb, setStorageGb] = useState<number | undefined>(undefined);
  const [natGatewayCount, setNatGatewayCount] = useState<number | undefined>(undefined);
  const [monthlyInvocations, setMonthlyInvocations] = useState<number | undefined>(undefined);
  const [lambdaMemoryMb, setLambdaMemoryMb] = useState<number | undefined>(undefined);

  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
  });
  const project = projectData?.data as Project | undefined;
  const targetPlatform = project?.targetPlatform as ComputePlatform | undefined;
  const platform = platformMeta(targetPlatform);

  const params: CostEstimationParams = {
    region, environment, taskCount, instanceType, nodeCount, dbInstanceClass,
    multiAz, storageGb, natGatewayCount, monthlyInvocations, lambdaMemoryMb,
  };

  const { data, isLoading, error } = useQuery({
    queryKey: ['cost-estimation', id, params],
    queryFn: () => reportApi.getCostEstimation(id!, params),
    enabled: !!id && id !== 'latest' && !!targetPlatform,
    retry: false,
  });

  const cost: CostEstimationData | null = data?.data || null;

  if (!targetPlatform || (isLoading && !cost)) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
        <span className="ml-3 text-gray-600">Loading cost estimation...</span>
      </div>
    );
  }

  if (error || !cost) {
    return (
      <div className="card p-12 text-center">
        <AlertTriangle size={48} className="mx-auto text-yellow-400 mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">No Cost Data Available</h3>
        <p className="text-gray-500">Run AI Assessment first to generate cost estimation.</p>
      </div>
    );
  }

  const numberInput = (value: number | undefined, setter: (v: number | undefined) => void, placeholder: string) => (
    <input
      type="number"
      min={1}
      value={value ?? ''}
      onChange={(e) => setter(e.target.value === '' ? undefined : Number(e.target.value))}
      placeholder={placeholder}
      className="input-field"
    />
  );

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Cost Estimation</h1>
        <p className="text-sm text-gray-600 mt-1">
          Estimated AWS cost for this project's target architecture ({platform.label})
        </p>
      </div>

      {/* Configuration - every change here auto-recalculates below */}
      <div className="card p-6 mb-6">
        <h2 className="text-lg font-semibold mb-4">Configuration</h2>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">AWS Region</label>
            <select value={region} onChange={(e) => setRegion(e.target.value)} className="input-field">
              {AWS_REGIONS.map((r) => (
                <option key={r.code} value={r.code}>{r.displayName} — {r.code}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Environment</label>
            <select value={environment} onChange={(e) => setEnvironment(e.target.value)} className="input-field">
              <option value="dev">Development</option>
              <option value="staging">Staging</option>
              <option value="prod">Production</option>
            </select>
          </div>
        </div>

        {/* Compute - only the fields relevant to the selected platform */}
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-2">Compute — {platform.label}</p>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          {(targetPlatform === 'ECS_FARGATE' || targetPlatform === 'ECS_EC2' || targetPlatform === 'EC2') && (
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">
                {targetPlatform === 'ECS_FARGATE' ? 'ECS Tasks' : 'Instance Count'}
              </label>
              {numberInput(taskCount, setTaskCount, 'Default for environment')}
            </div>
          )}
          {targetPlatform === 'EKS' && (
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Worker Node Count</label>
              {numberInput(nodeCount, setNodeCount, 'Default for environment')}
            </div>
          )}
          {(targetPlatform === 'ECS_EC2' || targetPlatform === 'EKS' || targetPlatform === 'EC2') && (
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Instance Type</label>
              <select value={instanceType ?? ''} onChange={(e) => setInstanceType(e.target.value || undefined)} className="input-field">
                <option value="">Default for environment</option>
                <option value="t3.small">t3.small</option>
                <option value="t3.medium">t3.medium</option>
                <option value="t3.large">t3.large</option>
                <option value="m5.large">m5.large</option>
                <option value="m5.xlarge">m5.xlarge</option>
              </select>
            </div>
          )}
          {targetPlatform === 'LAMBDA' && (
            <>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Monthly Invocations</label>
                {numberInput(monthlyInvocations, setMonthlyInvocations, 'Default: 1,000,000')}
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Function Memory (MB)</label>
                {numberInput(lambdaMemoryMb, setLambdaMemoryMb, 'Default: 512')}
              </div>
            </>
          )}
        </div>

        {/* Database - every platform gets Aurora/RDS + Redis */}
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-2">Database</p>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">DB Instance Class</label>
            <select value={dbInstanceClass ?? ''} onChange={(e) => setDbInstanceClass(e.target.value || undefined)} className="input-field">
              <option value="">Default for environment</option>
              <option value="db.t3.small">db.t3.small</option>
              <option value="db.t3.medium">db.t3.medium</option>
              <option value="db.r6g.large">db.r6g.large</option>
              <option value="db.r6g.xlarge">db.r6g.xlarge</option>
            </select>
          </div>
          <div className="flex items-end pb-2">
            <label className="flex items-center gap-2 text-sm text-gray-700">
              <input
                type="checkbox"
                checked={multiAz ?? false}
                onChange={(e) => setMultiAz(e.target.checked)}
                className="rounded"
              />
              Multi-AZ
            </label>
          </div>
        </div>

        {/* Storage & Network */}
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-2">Storage &amp; Network</p>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">S3 Storage (GB)</label>
            {numberInput(storageGb, setStorageGb, 'Default for environment')}
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">NAT Gateway Count</label>
            {numberInput(natGatewayCount, setNatGatewayCount, 'Default for environment')}
          </div>
        </div>
      </div>

      {isLoading && (
        <div className="flex items-center gap-2 text-sm text-gray-500 mb-4">
          <Loader2 size={14} className="animate-spin" /> Recalculating...
        </div>
      )}

      {/* Headline cost */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mb-8">
        <div className="card p-6 bg-gradient-to-br from-blue-50 to-white border-blue-200">
          <div className="flex items-center gap-3 mb-2">
            <DollarSign size={24} className="text-blue-600" />
            <p className="text-sm font-medium text-blue-700">Estimated AWS Monthly Cost</p>
          </div>
          <p className="text-3xl font-bold text-blue-700">${cost.monthlyCost.toLocaleString()}</p>
          <p className="text-sm text-blue-600 mt-1">{cost.regionDisplayName} ({cost.region})</p>
        </div>

        <div className="card p-6 bg-gradient-to-br from-green-50 to-white border-green-200">
          <div className="flex items-center gap-3 mb-2">
            <Calendar size={24} className="text-green-600" />
            <p className="text-sm font-medium text-green-700">Estimated AWS Annual Cost</p>
          </div>
          <p className="text-3xl font-bold text-green-700">${cost.annualCost.toLocaleString()}</p>
          <p className="text-sm text-green-600 mt-1">{cost.platformLabel}</p>
        </div>
      </div>

      {/* Service breakdown */}
      <div className="card p-6 mb-8">
        <h2 className="text-lg font-semibold mb-4">AWS Service Cost Breakdown</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="text-left text-xs text-gray-500 uppercase border-b border-gray-200">
                <th className="pb-2 pr-4">AWS Service</th>
                <th className="pb-2 pr-4">Configuration</th>
                <th className="pb-2 pr-4">Quantity</th>
                <th className="pb-2 pr-4 text-right">Monthly Cost</th>
                <th className="pb-2 text-right">% of Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {cost.serviceBreakdown.map((item) => (
                <tr key={item.service}>
                  <td className="py-2 pr-4 font-medium text-gray-900">{item.service}</td>
                  <td className="py-2 pr-4 text-gray-600">{item.configuration}</td>
                  <td className="py-2 pr-4 text-gray-600">{item.quantity}</td>
                  <td className="py-2 pr-4 text-right text-gray-900">${item.monthlyCost.toLocaleString()}</td>
                  <td className="py-2 text-right text-gray-500">{item.percentOfTotal}%</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr className="border-t-2 border-gray-300">
                <td className="pt-3 font-bold text-gray-900" colSpan={3}>Total</td>
                <td className="pt-3 text-right font-bold text-blue-700">${cost.monthlyCost.toLocaleString()}/mo</td>
                <td className="pt-3"></td>
              </tr>
            </tfoot>
          </table>
        </div>
      </div>

      {/* Top cost drivers */}
      <div className="card p-6 mb-8">
        <h2 className="text-lg font-semibold mb-4">Top AWS Cost Drivers</h2>
        <div className="space-y-3">
          {cost.topCostDrivers.map((driver) => (
            <div key={driver.service}>
              <div className="flex justify-between text-sm mb-1">
                <span className="text-gray-700">{driver.service}</span>
                <span className="font-medium text-gray-900">${driver.monthlyCost.toLocaleString()}/mo ({driver.percentOfTotal}%)</span>
              </div>
              <div className="w-full bg-gray-200 rounded-full h-2">
                <div className="bg-aws-blue h-2 rounded-full" style={{ width: `${Math.min(100, driver.percentOfTotal)}%` }} />
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Assumptions & Tips */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-6">
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
            <AlertTriangle size={18} className="text-yellow-500" /> Assumptions
          </h2>
          <ul className="space-y-2">
            {cost.assumptions.map((item, idx) => (
              <li key={idx} className="text-sm text-gray-700 flex items-start gap-2">
                <span className="text-yellow-500 mt-1">•</span> {item}
              </li>
            ))}
          </ul>
        </div>

        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4 flex items-center gap-2">
            <Lightbulb size={18} className="text-blue-500" /> Cost Optimization Recommendations
          </h2>
          <ul className="space-y-2">
            {cost.optimizationTips.map((tip, idx) => (
              <li key={idx} className="text-sm text-gray-700 flex items-start gap-2">
                <span className="text-blue-500 mt-1">•</span> {tip}
              </li>
            ))}
          </ul>
        </div>
      </div>

      {/* Disclaimer */}
      <div className="p-4 bg-blue-50 border border-blue-100 rounded-lg flex items-start gap-2.5">
        <Info size={16} className="text-blue-600 flex-shrink-0 mt-0.5" />
        <div>
          <p className="text-sm text-blue-900">{cost.pricingDisclaimer}</p>
          <p className="text-xs text-blue-700 mt-1">Pricing basis: {cost.pricingVersion}</p>
        </div>
      </div>
    </div>
  );
}
