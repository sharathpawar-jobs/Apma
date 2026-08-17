# See the header comment in main.tf - these values match the live,
# manually-provisioned dev environment (ap-south-1, cluster/service/db
# identifier "apma-dev"), not a different, never-applied environment.
aws_region      = "ap-south-1"
project_name    = "apma"
environment     = "dev"
vpc_cidr        = "10.0.0.0/16"
container_image = "REPLACE_WITH_YOUR_ACCOUNT_ID.dkr.ecr.ap-south-1.amazonaws.com/apma-backend:latest"
