import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { assessmentApi, infrastructureConfigApi, projectApi } from '../services/api';
import { Loader2, Network } from 'lucide-react';
import ArchitectureDiagram from '../components/ArchitectureDiagram';
import { platformMeta } from '../constants/targetPlatform';
import type { Project } from '../types';

export default function TargetArchitecture() {
  const { id } = useParams<{ id: string }>();

  const { data, isLoading, error } = useQuery({
    queryKey: ['assessment', id],
    queryFn: () => assessmentApi.get(id!),
    enabled: !!id && id !== 'latest',
    retry: false,
  });

  const { data: projectData } = useQuery({
    queryKey: ['project', id],
    queryFn: () => projectApi.getById(id!),
    enabled: !!id && id !== 'latest',
  });
  const project = projectData?.data as Project | undefined;
  const platform = platformMeta(project?.targetPlatform);

  const { data: configData } = useQuery({
    queryKey: ['infrastructure-config', id],
    queryFn: () => infrastructureConfigApi.get(id!),
    enabled: !!id && id !== 'latest',
  });

  const assessment = data?.data;

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
      </div>
    );
  }

  if (error || !assessment) {
    return (
      <div className="card p-12 text-center">
        <Network size={48} className="mx-auto text-gray-300 mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">No Target Architecture Available</h3>
        <p className="text-gray-500">Run AI Assessment first to generate a target architecture.</p>
      </div>
    );
  }

  return (
    <div>
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Target Architecture</h1>
        <p className="text-sm text-gray-600 mt-1">
          {platform.terraformAutomated
            ? "The AWS architecture this project's Terraform generates - reflects what's actually provisioned, not just what was recommended."
            : `The intended ${platform.label} target design for this project. Automated Terraform generation for ${platform.shortLabel} isn't available yet - see Infrastructure for what's actually provisioned today.`}
        </p>
      </div>

      {/* Strategy summary */}
      <div className="card p-6 mb-6">
        <div className="grid grid-cols-3 gap-4 mb-4">
          <div className="p-3 bg-blue-50 rounded-lg">
            <p className="text-sm text-blue-600">Strategy</p>
            <p className="font-bold text-blue-900">{assessment.modernizationStrategy}</p>
          </div>
          <div className="p-3 bg-green-50 rounded-lg">
            <p className="text-sm text-green-600">Readiness</p>
            <p className="font-bold text-green-900">{assessment.readinessScore}%</p>
          </div>
          <div className="p-3 bg-purple-50 rounded-lg">
            <p className="text-sm text-purple-600">Risk Level</p>
            <p className="font-bold text-purple-900">{assessment.riskLevel}</p>
          </div>
        </div>
        <p className="text-sm text-gray-700">{assessment.summary}</p>
      </div>

      <ArchitectureDiagram
        targetArchitecture={assessment.targetArchitecture}
        awsServicesRecommended={assessment.detailedFindings?.awsServicesRecommended}
        targetPlatform={project?.targetPlatform || 'ECS_FARGATE'}
        infrastructureConfig={configData?.data}
      />
    </div>
  );
}
