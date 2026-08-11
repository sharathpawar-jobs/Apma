import { CheckCircle2, AlertTriangle, XCircle, Activity, RefreshCw } from 'lucide-react';
import { useState } from 'react';

interface ServiceStatus {
  name: string;
  status: 'healthy' | 'degraded' | 'down';
  latency: number;
  uptime: number;
  lastCheck: string;
}

const mockServices: ServiceStatus[] = [
  { name: 'Backend API', status: 'healthy', latency: 45, uptime: 99.99, lastCheck: '2s ago' },
  { name: 'PostgreSQL', status: 'healthy', latency: 12, uptime: 99.95, lastCheck: '5s ago' },
  { name: 'Redis Cache', status: 'healthy', latency: 3, uptime: 99.99, lastCheck: '3s ago' },
  { name: 'Amazon Bedrock', status: 'healthy', latency: 890, uptime: 99.90, lastCheck: '10s ago' },
  { name: 'Amazon S3', status: 'healthy', latency: 67, uptime: 99.99, lastCheck: '4s ago' },
  { name: 'Amazon SQS', status: 'healthy', latency: 34, uptime: 99.99, lastCheck: '6s ago' },
  { name: 'LocalStack (Dev)', status: 'healthy', latency: 23, uptime: 98.50, lastCheck: '2s ago' },
];

const statusIcon = {
  healthy: <CheckCircle2 size={20} className="text-green-500" />,
  degraded: <AlertTriangle size={20} className="text-yellow-500" />,
  down: <XCircle size={20} className="text-red-500" />,
};

const statusBadge = {
  healthy: 'badge-success',
  degraded: 'badge-warning',
  down: 'badge-error',
};

export default function Health() {
  const [services] = useState<ServiceStatus[]>(mockServices);

  const healthySvc = services.filter(s => s.status === 'healthy').length;
  const totalSvc = services.length;

  return (
    <div>
      <div className="flex justify-between items-center mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Service Health</h1>
          <p className="text-sm text-gray-600 mt-1">Platform component status</p>
        </div>
        <button className="btn-secondary flex items-center gap-2 text-sm">
          <RefreshCw size={14} /> Refresh
        </button>
      </div>

      {/* Overall Status */}
      <div className="card p-6 mb-6">
        <div className="flex items-center gap-4">
          <div className={`w-16 h-16 rounded-full flex items-center justify-center ${
            healthySvc === totalSvc ? 'bg-green-100' : 'bg-yellow-100'
          }`}>
            <Activity size={32} className={healthySvc === totalSvc ? 'text-green-600' : 'text-yellow-600'} />
          </div>
          <div>
            <h2 className="text-xl font-bold text-gray-900">
              {healthySvc === totalSvc ? 'All Systems Operational' : 'Degraded Performance'}
            </h2>
            <p className="text-gray-500">
              {healthySvc}/{totalSvc} services healthy
            </p>
          </div>
        </div>
      </div>

      {/* Service List */}
      <div className="card">
        <div className="px-6 py-4 border-b border-gray-200">
          <h2 className="text-lg font-semibold">Services</h2>
        </div>
        <div className="divide-y divide-gray-200">
          {services.map((service) => (
            <div key={service.name} className="px-6 py-4 flex items-center justify-between hover:bg-gray-50">
              <div className="flex items-center gap-3">
                {statusIcon[service.status]}
                <div>
                  <p className="font-medium text-gray-900">{service.name}</p>
                  <p className="text-xs text-gray-500">Last check: {service.lastCheck}</p>
                </div>
              </div>

              <div className="flex items-center gap-6">
                <div className="text-right">
                  <p className="text-sm font-medium text-gray-900">{service.latency}ms</p>
                  <p className="text-xs text-gray-500">Latency</p>
                </div>
                <div className="text-right">
                  <p className="text-sm font-medium text-gray-900">{service.uptime}%</p>
                  <p className="text-xs text-gray-500">Uptime</p>
                </div>
                <span className={statusBadge[service.status]}>
                  {service.status}
                </span>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
