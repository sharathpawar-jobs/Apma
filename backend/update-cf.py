import json

with open('cf-config.json', 'r') as f:
    config = json.load(f)

dist_config = config['DistributionConfig']

# Add ALB as a second origin
alb_origin = {
    "Id": "apma-dev-alb",
    "DomainName": "apma-dev-1543321500.ap-south-1.elb.amazonaws.com",
    "CustomOriginConfig": {
        "HTTPPort": 80,
        "HTTPSPort": 443,
        "OriginProtocolPolicy": "http-only",
        "OriginSslProtocols": {"Quantity": 1, "Items": ["TLSv1.2"]},
        "OriginReadTimeout": 60,
        "OriginKeepaliveTimeout": 5
    },
    "OriginPath": "",
    "CustomHeaders": {"Quantity": 0},
    "ConnectionAttempts": 3,
    "ConnectionTimeout": 10,
    "OriginShield": {"Enabled": False},
    "OriginAccessControlId": ""
}

dist_config['Origins']['Items'].append(alb_origin)
dist_config['Origins']['Quantity'] = len(dist_config['Origins']['Items'])

# Add cache behavior for /api/* - NO ForwardedValues when using CachePolicyId
api_behavior = {
    "PathPattern": "/api/*",
    "TargetOriginId": "apma-dev-alb",
    "ViewerProtocolPolicy": "allow-all",
    "AllowedMethods": {
        "Quantity": 7,
        "Items": ["GET", "HEAD", "OPTIONS", "PUT", "POST", "PATCH", "DELETE"],
        "CachedMethods": {"Quantity": 2, "Items": ["GET", "HEAD"]}
    },
    "Compress": True,
    "CachePolicyId": "4135ea2d-6df8-44a3-9df3-4b5a84be39ad",
    "OriginRequestPolicyId": "216adef6-5c7f-47e4-b989-5492eafa07d3",
    "SmoothStreaming": False,
    "FieldLevelEncryptionId": "",
    "LambdaFunctionAssociations": {"Quantity": 0},
    "FunctionAssociations": {"Quantity": 0},
    "TrustedSigners": {"Enabled": False, "Quantity": 0},
    "TrustedKeyGroups": {"Enabled": False, "Quantity": 0}
}

if 'CacheBehaviors' not in dist_config or dist_config['CacheBehaviors']['Quantity'] == 0:
    dist_config['CacheBehaviors'] = {"Quantity": 1, "Items": [api_behavior]}
else:
    dist_config['CacheBehaviors']['Items'] = [api_behavior]
    dist_config['CacheBehaviors']['Quantity'] = 1

with open('cf-config-updated.json', 'w') as f:
    json.dump(dist_config, f, indent=2)

print("Done! Fixed config written")
