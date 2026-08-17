// Mirrors the backend's RegionPricingCatalog (java) - the region code list
// the Cost Estimation page offers must match exactly what the backend
// actually prices, or a selected region would silently fall back to the
// default there.
export interface AwsRegionOption {
  code: string;
  displayName: string;
}

export const AWS_REGIONS: AwsRegionOption[] = [
  { code: 'ap-south-1', displayName: 'Asia Pacific (Mumbai)' },
  { code: 'us-east-1', displayName: 'US East (N. Virginia)' },
  { code: 'us-west-2', displayName: 'US West (Oregon)' },
  { code: 'eu-west-1', displayName: 'Europe (Ireland)' },
];

export const DEFAULT_AWS_REGION = 'ap-south-1';
