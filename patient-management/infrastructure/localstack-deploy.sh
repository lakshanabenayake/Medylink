#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export AWS_ACCESS_KEY_ID=test AWS_SECRET_ACCESS_KEY=test AWS_DEFAULT_REGION=us-east-1 AWS_PAGER=""
unset AWS_PROFILE AWS_SESSION_TOKEN
localaws() { aws --region us-east-1 --endpoint-url http://localhost:4566 "$@"; }
localaws cloudformation list-stacks >/dev/null
test -s cdk.out/localstack.template.json
jwt=$(sed -n 's/^JWT_SECRET=//p' ../.env | tr -d '\r')
test -n "$jwt"
params=("JwtKey=$jwt")
if [[ -n "${BROKERS:-}" ]]; then params+=("Brokers=$BROKERS"); fi
localaws cloudformation deploy --stack-name patient-management \
  --template-file cdk.out/localstack.template.json --capabilities CAPABILITY_IAM \
  --no-fail-on-empty-changeset --parameter-overrides "${params[@]}"
localaws cloudformation describe-stacks --stack-name patient-management \
  --query 'Stacks[0].Outputs' --output table
localaws elbv2 describe-load-balancers --query 'LoadBalancers[].DNSName' --output text
