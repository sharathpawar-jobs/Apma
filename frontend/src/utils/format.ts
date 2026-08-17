// Converts an UPPER_SNAKE_CASE or lower_snake_case token (e.g. an AWS
// service key like "ELASTICACHE_REDIS") into a human-readable title-cased
// label ("Elasticache Redis"). Shared so Infrastructure.tsx and
// ModernizationMap.tsx never drift on how they format the same service keys.
export function titleCase(token: string): string {
  return token.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());
}
