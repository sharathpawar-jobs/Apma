import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { reportApi, infrastructureConfigApi, projectApi } from '../services/api';
import { DollarSign, Calendar, Loader2, Lightbulb, AlertTriangle, Info, Settings } from 'lucide-react';
import type { CostEstimation as CostEstimationData, InfrastructureConfig, Project } from '../types';
import { AWS_REGIONS } from '../constants/awsRegions';
import { platformMeta, type ComputePlatform } from '../constants/targetPlatform';

// AWS cost, computed entirely from the project's persisted Infrastructure
// Configuration (see InfrastructureConfigService on the backend) - this page
// no longer collects any sizing input itself. It's a read-only view of what
// the Infrastructure page's editor has saved, and picks up any change there
// automatically (see the queryKey below) the next time this page is viewed -
// no manual refresh, no separate "recalculate" step.
export default function CostEstimation() {
  const { id } = useParams<{ id: string }>();

  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
  });
  const project = projectData?.data as Project | undefined;
  const targetPlatform = project?.targetPlatform as ComputePlatform | undefined;
  const platform = platformMeta(targetPlatform);

  const { data: configData } = useQuery({
    queryKey: ['infrastructure-config', id],
    queryFn: () => infrastructureConfigApi.get(id!),
    enabled: !!id && id !== 'latest',
  });
  const config: InfrastructureConfig | null = configData?.data || null;

  const { data, isLoading, error } = useQuery({
    queryKey: ['cost-estimation', id],
    queryFn: () => reportApi.getCostEstimation(id!),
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

  const regionLabel = AWS_REGIONS.find((r) => r.code === config?.region)?.displayName ?? cost.regionDisplayName;
  const configSummary = [
    `Region: ${regionLabel}`,
    targetPlatform === 'LAMBDA'
      ? config?.monthlyInvocations != null ? `${config.monthlyInvocations.toLocaleString()} invocations/mo` : null
      : targetPlatform === 'EKS'
        ? config?.nodeCount != null ? `${config.nodeCount} node(s)` : null
        : config?.taskCount != null ? `${config.taskCount} task(s)/instance(s)` : null,
    config?.dbMinCapacityAcu != null && config?.dbMaxCapacityAcu != null
      ? `Aurora ${config.dbMinCapacityAcu}-${config.dbMaxCapacityAcu} ACU` : null,
    config?.natGatewayCount != null ? `NAT×${config.natGatewayCount}` : null,
    config ? `CloudFront ${config.cloudfrontEnabled !== false ? 'on' : 'off'}` : null,
  ].filter(Boolean);

  return (
    <div>
      <div className="mb-6 flex items-start justify-between flex-wrap gap-3">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Cost Estimation</h1>
          <p className="text-sm text-gray-600 mt-1">
            Estimated AWS cost for this project's target architecture ({platform.label})
          </p>
        </div>
        {id && (
          <Link to={`/projects/${id}/infrastructure`} className="btn-secondary text-sm flex items-center gap-1.5">
            <Settings size={14} /> Edit Infrastructure Configuration
          </Link>
        )}
      </div>

      {/* Read-only summary of the active Infrastructure Configuration - all
          editing happens on the Infrastructure page; changing anything there
          updates the numbers below automatically, no refresh needed here. */}
      <div className="card p-4 mb-6 bg-gray-50">
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-2">Active Configuration</p>
        <div className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-gray-700">
          {configSummary.map((item, idx) => (
            <span key={idx}>{item}</span>
          ))}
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
