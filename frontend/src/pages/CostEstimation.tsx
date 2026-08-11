import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { reportApi } from '../services/api';
import { DollarSign, TrendingDown, Calendar, Loader2, Lightbulb, AlertTriangle } from 'lucide-react';

interface CostData {
  environment: string;
  projectedMonthlyCost: Record<string, number>;
  currentEstimatedCost: Record<string, number>;
  savings: { monthly: number; annual: number; percent: number; breakEvenMonths: number | null };
  assumptions: string[];
  optimizationTips: string[];
}

export default function CostEstimation() {
  const { id } = useParams<{ id: string }>();

  const { data, isLoading, error } = useQuery({
    queryKey: ['cost-estimation', id],
    queryFn: () => reportApi.getCostEstimation(id!, 'prod'),
    enabled: !!id && id !== 'latest',
    retry: false,
  });

  const cost: CostData | null = data?.data || null;

  if (isLoading) {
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

  const currentTotal = cost.currentEstimatedCost.total || Object.values(cost.currentEstimatedCost).reduce((a, b) => a + b, 0);
  const projectedTotal = cost.projectedMonthlyCost.total || Object.values(cost.projectedMonthlyCost).reduce((a, b) => a + b, 0);

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Cost Estimation</h1>
        <p className="text-sm text-gray-600 mt-1">Compare current vs. projected AWS costs ({cost.environment} environment)</p>
      </div>

      {/* Savings Overview */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-8">
        <div className="card p-6 bg-gradient-to-br from-green-50 to-white border-green-200">
          <div className="flex items-center gap-3 mb-2">
            <TrendingDown size={24} className="text-green-600" />
            <p className="text-sm font-medium text-green-700">Monthly Savings</p>
          </div>
          <p className="text-3xl font-bold text-green-700">${cost.savings.monthly.toLocaleString()}</p>
          <p className="text-sm text-green-600 mt-1">{cost.savings.percent}% reduction</p>
        </div>

        <div className="card p-6 bg-gradient-to-br from-blue-50 to-white border-blue-200">
          <div className="flex items-center gap-3 mb-2">
            <DollarSign size={24} className="text-blue-600" />
            <p className="text-sm font-medium text-blue-700">Annual Savings</p>
          </div>
          <p className="text-3xl font-bold text-blue-700">${cost.savings.annual.toLocaleString()}</p>
          <p className="text-sm text-blue-600 mt-1">Projected first year</p>
        </div>

        <div className="card p-6 bg-gradient-to-br from-purple-50 to-white border-purple-200">
          <div className="flex items-center gap-3 mb-2">
            <Calendar size={24} className="text-purple-600" />
            <p className="text-sm font-medium text-purple-700">Break Even</p>
          </div>
          {cost.savings.breakEvenMonths != null ? (
            <>
              <p className="text-3xl font-bold text-purple-700">
                {cost.savings.breakEvenMonths} month{cost.savings.breakEvenMonths > 1 ? 's' : ''}
              </p>
              <p className="text-sm text-purple-600 mt-1">Including migration costs</p>
            </>
          ) : (
            <>
              <p className="text-3xl font-bold text-purple-700">N/A</p>
              <p className="text-sm text-purple-600 mt-1">Projected AWS cost isn't lower than current - no break-even</p>
            </>
          )}
        </div>
      </div>

      {/* Cost Comparison */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
        {/* Current Costs */}
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4 text-red-700">Current Monthly Costs</h2>
          <div className="space-y-3">
            {Object.entries(cost.currentEstimatedCost)
              .filter(([key]) => key !== 'total')
              .map(([key, value]) => (
                <div key={key} className="flex items-center justify-between py-2 border-b border-gray-100 last:border-0">
                  <span className="text-sm capitalize text-gray-700">{key.replace(/_/g, ' ')}</span>
                  <span className="font-medium text-gray-900">${value.toLocaleString()}</span>
                </div>
              ))}
            <div className="flex items-center justify-between pt-3 border-t-2 border-gray-300">
              <span className="font-bold text-gray-900">Total</span>
              <span className="text-xl font-bold text-red-600">${currentTotal.toLocaleString()}/mo</span>
            </div>
          </div>
        </div>

        {/* Projected Costs */}
        <div className="card p-6">
          <h2 className="text-lg font-semibold mb-4 text-green-700">Projected AWS Costs</h2>
          <div className="space-y-3">
            {Object.entries(cost.projectedMonthlyCost)
              .filter(([key]) => key !== 'total')
              .map(([key, value]) => (
                <div key={key} className="flex items-center justify-between py-2 border-b border-gray-100 last:border-0">
                  <span className="text-sm text-gray-700">{key.replace(/_/g, ' ')}</span>
                  <span className="font-medium text-gray-900">${value.toLocaleString()}</span>
                </div>
              ))}
            <div className="flex items-center justify-between pt-3 border-t-2 border-gray-300">
              <span className="font-bold text-gray-900">Total</span>
              <span className="text-xl font-bold text-green-600">${projectedTotal.toLocaleString()}/mo</span>
            </div>
          </div>
        </div>
      </div>

      {/* Visual Comparison Bar */}
      <div className="card p-6 mb-8">
        <h2 className="text-lg font-semibold mb-4">Visual Comparison</h2>
        <div className="space-y-4">
          <div>
            <div className="flex justify-between text-sm mb-1">
              <span className="text-gray-600">Current (On-Premise/Legacy)</span>
              <span className="font-medium">${currentTotal.toLocaleString()}/mo</span>
            </div>
            <div className="w-full bg-gray-200 rounded-full h-6">
              <div className="bg-red-400 h-6 rounded-full flex items-center justify-end pr-2" style={{ width: '100%' }}>
                <span className="text-xs text-white font-medium">100%</span>
              </div>
            </div>
          </div>
          <div>
            <div className="flex justify-between text-sm mb-1">
              <span className="text-gray-600">Projected (AWS Cloud-Native)</span>
              <span className="font-medium">${projectedTotal.toLocaleString()}/mo</span>
            </div>
            <div className="w-full bg-gray-200 rounded-full h-6">
              <div
                className={`h-6 rounded-full flex items-center justify-end pr-2 ${
                  projectedTotal > currentTotal ? 'bg-red-400' : 'bg-green-500'
                }`}
                style={{ width: `${Math.min(100, (projectedTotal / currentTotal) * 100)}%` }}
              >
                <span className="text-xs text-white font-medium">
                  {((projectedTotal / currentTotal) * 100).toFixed(0)}%
                </span>
              </div>
            </div>
            {projectedTotal > currentTotal && (
              <p className="text-xs text-red-600 mt-1">
                Projected cost exceeds current cost at this size/environment.
              </p>
            )}
          </div>
        </div>
      </div>

      {/* Assumptions & Tips */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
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
            <Lightbulb size={18} className="text-blue-500" /> Optimization Tips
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
    </div>
  );
}