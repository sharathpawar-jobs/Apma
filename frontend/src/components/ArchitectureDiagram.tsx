import { Globe, ArrowDown, DoorOpen, Shuffle, Boxes, Waypoints, KeyRound, AlertTriangle, Layers, Server } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import type { ComputePlatform } from '../constants/targetPlatform';
import { platformMeta } from '../constants/targetPlatform';
import type { InfrastructureConfig } from '../types';

import cloudfrontIcon from '../assets/aws-icons/CloudFront.svg';
import albIcon from '../assets/aws-icons/ALB.svg';
import fargateIcon from '../assets/aws-icons/Fargate.svg';
import auroraIcon from '../assets/aws-icons/Aurora.svg';
import elastiCacheIcon from '../assets/aws-icons/ElastiCache.svg';
import s3Icon from '../assets/aws-icons/S3.svg';
import cloudwatchIcon from '../assets/aws-icons/CloudWatch.svg';
import secretsManagerIcon from '../assets/aws-icons/SecretsManager.svg';
import sqsIcon from '../assets/aws-icons/SQS.svg';
import snsIcon from '../assets/aws-icons/SNS.svg';
import eventBridgeIcon from '../assets/aws-icons/EventBridge.svg';
import stepFunctionsIcon from '../assets/aws-icons/StepFunctions.svg';
import lambdaIcon from '../assets/aws-icons/Lambda.svg';
import dynamoDbIcon from '../assets/aws-icons/DynamoDB.svg';
import wafIcon from '../assets/aws-icons/WAF.svg';
import kmsIcon from '../assets/aws-icons/KMS.svg';
import bedrockIcon from '../assets/aws-icons/Bedrock.svg';
import textractIcon from '../assets/aws-icons/Textract.svg';
import comprehendIcon from '../assets/aws-icons/Comprehend.svg';
import transcribeIcon from '../assets/aws-icons/Transcribe.svg';
import regionIcon from '../assets/aws-icons/Region.svg';
import vpcIcon from '../assets/aws-icons/VPC.svg';
import publicSubnetIcon from '../assets/aws-icons/PublicSubnet.svg';
import privateSubnetIcon from '../assets/aws-icons/PrivateSubnet.svg';

interface Node {
  icon?: LucideIcon;
  img?: string;
  label: string;
  sublabel?: string;
  bg?: string;
}

function NodeBadge({ node }: { node: Node }) {
  const Icon = node.icon;
  return (
    <div className="flex flex-col items-center gap-1.5 w-32">
      {node.img ? (
        <img src={node.img} alt={node.label} className="w-14 h-14 rounded-xl shadow-sm" />
      ) : (
        <div className={`w-14 h-14 rounded-xl ${node.bg} flex items-center justify-center shadow-sm`}>
          {Icon && <Icon size={26} className="text-white" />}
        </div>
      )}
      <div className="text-center">
        <p className="text-xs font-semibold text-gray-900 leading-tight">{node.label}</p>
        {node.sublabel && <p className="text-[10px] text-gray-500 leading-tight">{node.sublabel}</p>}
      </div>
    </div>
  );
}

function BoundaryLabel({ img, text, colorClass, annotation }: { img: string; text: string; colorClass: string; annotation?: string }) {
  return (
    <div className="flex items-center gap-2 mb-4">
      <img src={img} alt="" className="w-6 h-6 rounded" />
      <span className={`text-xs font-semibold uppercase tracking-wider ${colorClass}`}>{text}</span>
      {annotation && <span className="text-[10px] text-gray-400 normal-case">· {annotation}</span>}
    </div>
  );
}

const Arrow = () => <ArrowDown size={18} className="text-gray-300" />;

// Beyond the fixed service set (always shown in the main diagram above),
// additional services only appear here when the assessment actually
// recommended them - see AIAssessmentService.KNOWN_AWS_SERVICES on the
// backend for the full enum this is a superset of (the fixed core isn't
// listed here since it already has dedicated nodes in the diagram).
const ADDITIONAL_SERVICE_META: Record<string, { img?: string; icon?: LucideIcon; label: string; sublabel: string }> = {
  SQS: { img: sqsIcon, label: 'SQS', sublabel: 'Message queue' },
  SNS: { img: snsIcon, label: 'SNS', sublabel: 'Notifications' },
  EVENTBRIDGE: { img: eventBridgeIcon, label: 'EventBridge', sublabel: 'Event bus' },
  STEP_FUNCTIONS: { img: stepFunctionsIcon, label: 'Step Functions', sublabel: 'Workflow orchestration' },
  LAMBDA: { img: lambdaIcon, label: 'Lambda', sublabel: 'Serverless compute' },
  DYNAMODB: { img: dynamoDbIcon, label: 'DynamoDB', sublabel: 'NoSQL table' },
  WAF: { img: wafIcon, label: 'AWS WAF', sublabel: 'Web app firewall' },
  KMS: { img: kmsIcon, label: 'KMS', sublabel: 'Encryption keys' },
  BEDROCK: { img: bedrockIcon, label: 'Bedrock', sublabel: 'Generative AI' },
  TEXTRACT: { img: textractIcon, label: 'Textract', sublabel: 'Document extraction' },
  COMPREHEND: { img: comprehendIcon, label: 'Comprehend', sublabel: 'NLP / sentiment' },
  TRANSCRIBE: { img: transcribeIcon, label: 'Transcribe', sublabel: 'Speech-to-text' },
};

export interface ArchitectureDiagramProps {
  targetArchitecture?: Record<string, string>;
  awsServicesRecommended?: string[];
  targetPlatform: ComputePlatform;
  // The persisted, authoritative InfrastructureConfig this diagram must
  // render (see InfrastructureConfigService on the backend) - CloudFront/
  // WAF/Route 53 visibility below is driven by this, not by the AI
  // assessment's free-text targetArchitecture, so removing e.g. CloudFront
  // in the Infrastructure Configuration editor actually removes it here too.
  infrastructureConfig?: InfrastructureConfig;
}

// Shared between the Target Architecture page and the Reports PDF export
// (captured off-screen via html2canvas) - single source of truth so the two
// never drift. Platform-driven: the compute node, entry point (ALB vs API
// Gateway), and orchestration terminology all branch off targetPlatform
// (constants/targetPlatform.ts) rather than being hardcoded to ECS, which is
// what previously leaked "ECS Fargate" into every diagram regardless of the
// project's actual selected platform.
export default function ArchitectureDiagram({ targetArchitecture, awsServicesRecommended, targetPlatform, infrastructureConfig }: ArchitectureDiagramProps) {
  const ta = targetArchitecture || {};
  const platform = platformMeta(targetPlatform);
  // Matches the default in TerraformService (aws.region, default ap-south-1) unless
  // this specific assessment's target architecture overrides it.
  const region = ta.region || 'ap-south-1';
  const azA = `${region}a`;
  const azB = `${region}b`;

  const additionalServices = (awsServicesRecommended || [])
    .filter((key) => ADDITIONAL_SERVICE_META[key]);
  // WAF: shown if the AI recommended it OR the user explicitly enabled it -
  // union, matching TerraformService's own "recommended services are
  // additive" gating, so a user-enabled WAF is never hidden just because
  // the assessment didn't happen to flag it.
  const hasWaf = additionalServices.includes('WAF') || infrastructureConfig?.wafEnabled === true;
  const otherAdditionalServices = additionalServices.filter((key) => key !== 'WAF');
  // CloudFront defaults to true (see InfrastructureConfig.defaultsFor on the
  // backend - it's actually provisioned by TerraformService by default), so
  // an absent config still shows it; only an explicit false hides it.
  const hasCloudfront = infrastructureConfig?.cloudfrontEnabled !== false;
  // Route 53 defaults to false - unlike CloudFront/WAF, no terraform-modules/route53
  // exists at all, so it was never actually backed by generated Terraform.
  // Only show it once a user explicitly turns it on, rather than always
  // claiming a DNS layer that isn't really provisioned.
  const hasRoute53 = infrastructureConfig?.route53Enabled === true;

  // The platform-derived label/sublabel pair is always authoritative here -
  // never overridden by ta.compute (the AI assessment's free-text
  // description). That AI string used to win, which is what let an
  // EKS/Lambda-targeted project's compute node show the right icon but a
  // sublabel that still read "ECS Fargate" (the assessment's targetArchitecture
  // was, until this fix, hardcoded to always describe ECS Fargate regardless
  // of the selected platform - see AIAssessmentService.normalizeTargetArchitecture
  // on the backend for the other half of this fix). Icon/label/sublabel can
  // no longer disagree with each other by construction.
  const computeNode: Node = (() => {
    switch (targetPlatform) {
      case 'EKS':
        return { icon: Boxes, bg: 'bg-blue-600', label: platform.computeLabel, sublabel: platform.computeSublabel };
      case 'ECS_EC2':
        return { icon: Layers, bg: 'bg-orange-600', label: platform.computeLabel, sublabel: platform.computeSublabel };
      case 'EC2':
        return { icon: Server, bg: 'bg-amber-600', label: platform.computeLabel, sublabel: platform.computeSublabel };
      case 'LAMBDA':
        return { img: lambdaIcon, label: platform.computeLabel, sublabel: platform.computeSublabel };
      case 'ECS_FARGATE':
      default:
        return { img: fargateIcon, label: platform.computeLabel, sublabel: platform.computeSublabel };
    }
  })();

  return (
    <div>
      {!platform.terraformAutomated && (
        <div className="mb-4 p-3 bg-amber-50 border border-amber-200 rounded-md flex items-start gap-2 text-sm text-amber-800">
          <AlertTriangle size={16} className="flex-shrink-0 mt-0.5" />
          <span>
            This diagram shows the intended {platform.label} target design. Automated Terraform generation
            for {platform.shortLabel} isn't available yet - see the Infrastructure page for what's actually
            provisioned today.
          </span>
        </div>
      )}

      {/* Diagram */}
      <div className="card p-8 mb-6 overflow-x-auto">
        <div className="flex flex-col items-center gap-3 min-w-[820px]">
          <NodeBadge node={{ icon: Globe, label: 'Users', bg: 'bg-gray-500' }} />
          <Arrow />
          {hasRoute53 && (
            <>
              <NodeBadge node={{ icon: Globe, bg: 'bg-indigo-500', label: 'Route 53', sublabel: 'DNS' }} />
              <Arrow />
            </>
          )}
          {hasCloudfront && (
            <>
              <NodeBadge node={{ img: cloudfrontIcon, label: 'CloudFront', sublabel: ta.cdn || 'Global edge CDN' }} />
              <Arrow />
            </>
          )}
          {hasWaf && (
            <>
              <NodeBadge node={ADDITIONAL_SERVICE_META.WAF} />
              <Arrow />
            </>
          )}

          {/* Region boundary */}
          <div className="border-2 border-dashed border-teal-600 rounded-2xl p-6 w-full">
            <BoundaryLabel img={regionIcon} text={`AWS Region · ${region}`} colorClass="text-teal-700" />

            {/* VPC boundary */}
            <div className="border-2 border-dashed border-purple-400 rounded-2xl p-5 w-full">
              <BoundaryLabel img={vpcIcon} text="Virtual Private Cloud" colorClass="text-purple-700" />

              {/* Public subnet - entry point (ALB or API Gateway), IGW, NAT Gateway */}
              <div className="border-2 border-dashed border-emerald-400 rounded-xl p-4 mb-4">
                <div className="flex items-center gap-1.5 mb-3">
                  <img src={publicSubnetIcon} alt="" className="w-5 h-5 rounded" />
                  <span className="text-[10px] font-semibold text-emerald-700 uppercase tracking-wider">
                    Public Subnets · Multi-AZ
                  </span>
                </div>
                <div className="flex items-center justify-center gap-8 flex-wrap">
                  <NodeBadge node={{ icon: DoorOpen, bg: 'bg-emerald-600', label: 'Internet Gateway', sublabel: 'Public route' }} />
                  {platform.usesAlb ? (
                    <NodeBadge node={{ img: albIcon, label: 'Application Load Balancer', sublabel: 'HTTP/HTTPS ingress' }} />
                  ) : (
                    <NodeBadge node={{ icon: Waypoints, bg: 'bg-purple-600', label: 'API Gateway', sublabel: 'HTTP API' }} />
                  )}
                  <NodeBadge node={{ icon: Shuffle, bg: 'bg-emerald-600', label: 'NAT Gateway', sublabel: 'Private egress' }} />
                </div>
              </div>

              {/* EKS control plane - AWS-managed, shown distinctly from the
                  customer-managed worker/data-plane node groups below (per
                  AZ) so it's never mistaken for customer-managed EC2. */}
              {targetPlatform === 'EKS' && (
                <>
                  <Arrow />
                  <div className="border-2 border-dashed border-blue-300 bg-blue-50 rounded-xl p-4 w-full flex flex-col items-center">
                    <p className="text-[10px] font-semibold text-blue-700 uppercase tracking-wider mb-2">
                      Amazon EKS
                    </p>
                    <NodeBadge node={{ icon: Boxes, bg: 'bg-blue-600', label: 'EKS Control Plane', sublabel: 'AWS Managed' }} />
                    <p className="text-[10px] text-gray-400 mt-2 text-center">
                      Worker / data plane is customer-managed - shown per Availability Zone below
                    </p>
                  </div>
                </>
              )}

              <Arrow />

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-3">
                {[azA, azB].map((az) => (
                  <div key={az} className="border-2 border-dashed border-gray-300 rounded-xl p-4">
                    <p className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider text-center mb-3">
                      Availability Zone · {az}
                    </p>

                    {/* Private app subnet - compute only. EKS/ECS-on-EC2 get a
                        richer, platform-specific rendering (worker node group
                        + pods; ECS tasks + EC2 capacity) instead of the
                        single generic badge every other platform uses. */}
                    <div className="border-2 border-dashed border-blue-400 rounded-lg p-4 mb-3">
                      <BoundaryLabel img={privateSubnetIcon} text="Private App Subnet" colorClass="text-blue-700" annotation="SG: app-sg" />
                      <div className="flex flex-col items-center gap-2">
                        {targetPlatform === 'EKS' ? (
                          <>
                            <NodeBadge node={{ icon: Boxes, bg: 'bg-blue-600', label: 'Worker Node Group', sublabel: `Node Group · ${az}` }} />
                            <p className="text-[10px] text-gray-500 flex items-center gap-1">
                              <Layers size={11} /> Application Pods
                            </p>
                          </>
                        ) : targetPlatform === 'ECS_EC2' ? (
                          <>
                            <NodeBadge node={{ icon: Layers, bg: 'bg-orange-600', label: 'ECS Service / Tasks', sublabel: 'Bridge networking' }} />
                            <ArrowDown size={14} className="text-gray-300" />
                            <NodeBadge node={{ icon: Server, bg: 'bg-amber-600', label: 'EC2 Capacity', sublabel: 'Auto Scaling Group' }} />
                          </>
                        ) : (
                          <NodeBadge node={computeNode} />
                        )}
                      </div>
                    </div>

                    {/* Private data subnet - database + cache only, never internet-facing */}
                    <div className="border-2 border-dashed border-orange-400 rounded-lg p-4">
                      <BoundaryLabel img={privateSubnetIcon} text="Private Data Subnet" colorClass="text-orange-700" annotation="SG: data-sg" />
                      <div className="flex flex-col items-center gap-3">
                        <NodeBadge node={{
                          img: auroraIcon,
                          label: 'Aurora PostgreSQL',
                          sublabel: az === azA ? (ta.database || 'Primary') : 'Standby replica',
                        }} />
                        <NodeBadge node={{ img: elastiCacheIcon, label: 'ElastiCache Redis', sublabel: ta.cache || 'Cache' }} />
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Regional managed services (outside the VPC) - always present
                regardless of platform/recommendations, since every deployment
                already uses these (unlike the gated "additional services"
                below, which only appear when this specific assessment
                actually recommended them). */}
            <div className="flex justify-center gap-6 flex-wrap mt-6 pt-6 border-t border-teal-100">
              <NodeBadge node={{ img: s3Icon, label: 'Amazon S3', sublabel: ta.storage || 'Storage' }} />
              <NodeBadge node={{ img: cloudwatchIcon, label: 'CloudWatch', sublabel: ta.monitoring || 'Monitoring & alarms' }} />
              <NodeBadge node={{ img: secretsManagerIcon, label: 'Secrets Manager', sublabel: 'DB credentials' }} />
              <NodeBadge node={{ icon: KeyRound, bg: 'bg-slate-600', label: 'IAM Roles', sublabel: 'Least-privilege access' }} />
            </div>
          </div>
        </div>

        {/* Additional services - only ones this specific assessment recommended
            beyond the fixed core above */}
        {otherAdditionalServices.length > 0 && (
          <div className="mt-8 pt-6 border-t border-gray-100">
            <p className="text-xs font-semibold text-gray-500 mb-5 text-center uppercase tracking-wider">
              Additional Services Recommended for This App
            </p>
            <div className="flex justify-center gap-6 flex-wrap">
              {otherAdditionalServices.map((key) => (
                <NodeBadge key={key} node={ADDITIONAL_SERVICE_META[key]} />
              ))}
            </div>
          </div>
        )}
      </div>

      {/* Legend */}
      <div className="card p-4">
        <p className="text-xs font-semibold text-gray-500 uppercase tracking-wide mb-3">Diagram legend</p>
        <div className="flex flex-wrap gap-5 text-xs text-gray-600">
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-teal-600" /> AWS Region boundary
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-purple-400" /> VPC boundary
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-emerald-400" /> Public subnet
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-gray-300" /> Availability Zone boundary
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-blue-400" /> Private app subnet
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-4 h-4 rounded border-2 border-dashed border-orange-400" /> Private data subnet
          </div>
        </div>
      </div>
    </div>
  );
}
