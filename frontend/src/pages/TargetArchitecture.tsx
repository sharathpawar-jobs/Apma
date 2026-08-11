import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { assessmentApi } from '../services/api';
import {
  Loader2, Globe, Zap, GitCommit, Container, Database,
  Gauge, Package, Activity, KeyRound, ArrowDown, Network,
  Inbox, Bell, Share2, GitBranch, Code2, Table2, ShieldCheck, Lock,
  Brain, FileSearch, MessageSquareText, AudioLines,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';

interface Node {
  icon: LucideIcon;
  label: string;
  sublabel?: string;
  color: string;
}

function NodeBadge({ node }: { node: Node }) {
  const Icon = node.icon;
  return (
    <div className="flex flex-col items-center gap-1.5 w-32">
      <div className={`w-14 h-14 rounded-xl ${node.color} flex items-center justify-center shadow-sm`}>
        <Icon size={26} className="text-white" />
      </div>
      <div className="text-center">
        <p className="text-xs font-semibold text-gray-900 leading-tight">{node.label}</p>
        {node.sublabel && <p className="text-[10px] text-gray-500 leading-tight">{node.sublabel}</p>}
      </div>
    </div>
  );
}

const Arrow = () => <ArrowDown size={18} className="text-gray-300" />;

// AWS's own architecture-icon color conventions, by service category.
const CATEGORY_COLORS: Record<string, string> = {
  networking: 'bg-purple-500',
  compute: 'bg-orange-500',
  database: 'bg-blue-600',
  storage: 'bg-green-600',
  management: 'bg-pink-600',
  security: 'bg-red-600',
  integration: 'bg-pink-500',
  ml: 'bg-teal-600',
};

// Beyond the fixed 8-service core (always shown in the main diagram above),
// additional services only appear here when the assessment actually
// recommended them - see AIAssessmentService.KNOWN_AWS_SERVICES on the
// backend for the full enum this is a superset of (the fixed core isn't
// listed here since it already has dedicated nodes in the diagram).
const ADDITIONAL_SERVICE_META: Record<string, { icon: LucideIcon; label: string; sublabel: string; color: string }> = {
  SQS: { icon: Inbox, label: 'SQS', sublabel: 'Message queue', color: CATEGORY_COLORS.integration },
  SNS: { icon: Bell, label: 'SNS', sublabel: 'Notifications', color: CATEGORY_COLORS.integration },
  EVENTBRIDGE: { icon: Share2, label: 'EventBridge', sublabel: 'Event bus', color: CATEGORY_COLORS.integration },
  STEP_FUNCTIONS: { icon: GitBranch, label: 'Step Functions', sublabel: 'Workflow orchestration', color: CATEGORY_COLORS.integration },
  LAMBDA: { icon: Code2, label: 'Lambda', sublabel: 'Serverless compute', color: CATEGORY_COLORS.compute },
  DYNAMODB: { icon: Table2, label: 'DynamoDB', sublabel: 'NoSQL table', color: CATEGORY_COLORS.database },
  WAF: { icon: ShieldCheck, label: 'WAF', sublabel: 'Web app firewall', color: CATEGORY_COLORS.security },
  KMS: { icon: Lock, label: 'KMS', sublabel: 'Encryption keys', color: CATEGORY_COLORS.security },
  BEDROCK: { icon: Brain, label: 'Bedrock', sublabel: 'Generative AI', color: CATEGORY_COLORS.ml },
  TEXTRACT: { icon: FileSearch, label: 'Textract', sublabel: 'Document extraction', color: CATEGORY_COLORS.ml },
  COMPREHEND: { icon: MessageSquareText, label: 'Comprehend', sublabel: 'NLP / sentiment', color: CATEGORY_COLORS.ml },
  TRANSCRIBE: { icon: AudioLines, label: 'Transcribe', sublabel: 'Speech-to-text', color: CATEGORY_COLORS.ml },
};

export default function TargetArchitecture() {
  const { id } = useParams<{ id: string }>();

  const { data, isLoading, error } = useQuery({
    queryKey: ['assessment', id],
    queryFn: () => assessmentApi.get(id!),
    enabled: !!id && id !== 'latest',
    retry: false,
  });

  const assessment = data?.data;
  const ta: Record<string, string> = assessment?.targetArchitecture || {};
  const additionalServices = (assessment?.detailedFindings?.awsServicesRecommended || [])
    .filter((key: string) => ADDITIONAL_SERVICE_META[key]);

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
          The AWS architecture this project's Terraform generates - reflects what's actually provisioned,
          not just what was recommended.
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

      {/* Diagram */}
      <div className="card p-8 mb-6 overflow-x-auto">
        <div className="flex flex-col items-center gap-3 min-w-[560px]">
          <NodeBadge node={{ icon: Globe, label: 'Users', color: 'bg-gray-500' }} />
          <Arrow />
          <NodeBadge node={{ icon: Zap, label: 'CloudFront', sublabel: ta.cdn || 'CDN', color: CATEGORY_COLORS.networking }} />
          <Arrow />
          <NodeBadge node={{ icon: GitCommit, label: 'ALB', sublabel: 'Load Balancer', color: CATEGORY_COLORS.networking }} />
          <Arrow />

          <div className="border-2 border-dashed border-purple-300 rounded-2xl p-6 w-full">
            <p className="text-xs font-semibold text-purple-500 mb-5 text-center uppercase tracking-wider">
              VPC · Multi-AZ Private Subnets
            </p>
            <div className="flex flex-col items-center gap-3">
              <NodeBadge node={{ icon: Container, label: 'ECS Fargate', sublabel: ta.compute || 'Compute', color: CATEGORY_COLORS.compute }} />
              <Arrow />
              <div className="flex items-start justify-center gap-6 flex-wrap">
                <NodeBadge node={{ icon: Database, label: 'Aurora PostgreSQL', sublabel: ta.database || 'Database', color: CATEGORY_COLORS.database }} />
                <NodeBadge node={{ icon: Gauge, label: 'ElastiCache Redis', sublabel: ta.cache || 'Cache', color: 'bg-cyan-600' }} />
                <NodeBadge node={{ icon: Package, label: 'Amazon S3', sublabel: ta.storage || 'Storage', color: CATEGORY_COLORS.storage }} />
              </div>
            </div>
          </div>
        </div>

        {/* Cross-cutting services */}
        <div className="flex justify-center gap-10 mt-8 pt-6 border-t border-gray-100">
          <NodeBadge node={{ icon: Activity, label: 'CloudWatch', sublabel: ta.monitoring || 'Monitoring & alarms', color: CATEGORY_COLORS.management }} />
          <NodeBadge node={{ icon: KeyRound, label: 'Secrets Manager', sublabel: 'DB credentials', color: CATEGORY_COLORS.security }} />
        </div>

        {/* Additional services - only ones this specific assessment recommended
            beyond the fixed core above */}
        {additionalServices.length > 0 && (
          <div className="mt-8 pt-6 border-t border-gray-100">
            <p className="text-xs font-semibold text-gray-500 mb-5 text-center uppercase tracking-wider">
              Additional Services Recommended for This App
            </p>
            <div className="flex justify-center gap-6 flex-wrap">
              {additionalServices.map((key: string) => (
                <NodeBadge key={key} node={ADDITIONAL_SERVICE_META[key]} />
              ))}
            </div>
          </div>
        )}
      </div>

      {/* Legend */}
      <div className="card p-4">
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-3">AWS service categories</p>
        <div className="flex flex-wrap gap-4 text-xs text-gray-600">
          {Object.entries({
            'Networking & Content Delivery': CATEGORY_COLORS.networking,
            Compute: CATEGORY_COLORS.compute,
            Database: CATEGORY_COLORS.database,
            Storage: CATEGORY_COLORS.storage,
            'Management & Governance': CATEGORY_COLORS.management,
            'Security, Identity & Compliance': CATEGORY_COLORS.security,
            'Application Integration': CATEGORY_COLORS.integration,
            'Machine Learning': CATEGORY_COLORS.ml,
          }).map(([label, color]) => (
            <div key={label} className="flex items-center gap-1.5">
              <span className={`w-3 h-3 rounded-sm ${color}`} />
              {label}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
