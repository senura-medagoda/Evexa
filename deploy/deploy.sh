#!/bin/bash
# Usage: sudo /opt/evexa/deploy.sh <image-tag>
# Reads settings from Parameter Store, pulls the images, starts them, and rolls back if they don't become healthy.
set -euo pipefail

TAG="${1:?Usage: deploy.sh <image-tag>}"
REGION="ap-south-1"
PREFIX="/evexa/demo"
cd /opt/evexa

PREVIOUS_TAG=""
if [ -f current_tag ]; then PREVIOUS_TAG="$(cat current_tag)"; fi

param()    { aws ssm get-parameter --region "$REGION" --name "$PREFIX/$1" --with-decryption --query Parameter.Value --output text; }
param_or() { param "$1" 2>/dev/null || echo "$2"; }

ACCOUNT_ID="$(aws sts get-caller-identity --query Account --output text)"
REGISTRY="${ACCOUNT_ID}.dkr.ecr.${REGION}.amazonaws.com"

DB_HOST="$(param DB_HOST)"
DB_NAME="$(param DB_NAME)"
DB_USERNAME="$(param DB_USERNAME)"
DB_PASSWORD="$(param DB_PASSWORD)"
JWT_SECRET="$(param JWT_SECRET)"
ADMIN_EMAIL="$(param ADMIN_EMAIL)"
ADMIN_PASSWORD="$(param ADMIN_PASSWORD)"
PUBLIC_HOSTNAME="$(param PUBLIC_HOSTNAME)"
PAYHERE_MERCHANT_ID="$(param_or PAYHERE_MERCHANT_ID not-configured)"
PAYHERE_MERCHANT_SECRET="$(param_or PAYHERE_MERCHANT_SECRET not-configured)"

write_env() {
  umask 077
  {
    echo "REGISTRY=$REGISTRY"
    echo "TAG=$1"
    echo "DB_HOST=$DB_HOST"
    echo "DB_NAME=$DB_NAME"
    echo "DB_USERNAME=$DB_USERNAME"
    echo "DB_PASSWORD=$DB_PASSWORD"
    echo "JWT_SECRET=$JWT_SECRET"
    echo "ADMIN_EMAIL=$ADMIN_EMAIL"
    echo "ADMIN_PASSWORD=$ADMIN_PASSWORD"
    echo "PUBLIC_HOSTNAME=$PUBLIC_HOSTNAME"
    echo "PAYHERE_MERCHANT_ID=$PAYHERE_MERCHANT_ID"
    echo "PAYHERE_MERCHANT_SECRET=$PAYHERE_MERCHANT_SECRET"
  } > .env
  chmod 600 .env
}

wait_healthy() {
  for i in $(seq 1 60); do
    b="$(docker inspect -f '{{.State.Health.Status}}' evexa-backend 2>/dev/null || echo none)"
    f="$(docker inspect -f '{{.State.Health.Status}}' evexa-frontend 2>/dev/null || echo none)"
    echo "  [$i/60] backend=$b frontend=$f"
    if [ "$b" = "healthy" ] && [ "$f" = "healthy" ]; then return 0; fi
    sleep 5
  done
  return 1
}

echo ">> Logging in to ECR"
aws ecr get-login-password --region "$REGION" | docker login --username AWS --password-stdin "$REGISTRY"

echo ">> Deploying tag $TAG"
write_env "$TAG"
docker compose pull

# "compose up" itself fails when a container turns unhealthy, so it is part of the check, not a separate step.
if docker compose up -d --remove-orphans && wait_healthy; then
  echo "$TAG" > current_tag
  docker image prune -af --filter "until=24h" >/dev/null || true
  echo ">> SUCCESS: $TAG is live at https://$PUBLIC_HOSTNAME"
  exit 0
fi

echo ">> FAILED: $TAG did not become healthy"
docker compose logs --tail 40 backend || true
if [ -n "$PREVIOUS_TAG" ] && [ "$PREVIOUS_TAG" != "$TAG" ]; then
  echo ">> Rolling back to $PREVIOUS_TAG"
  write_env "$PREVIOUS_TAG"
  docker compose pull
  docker compose up -d --remove-orphans
  if wait_healthy; then
    echo ">> ROLLED BACK: $PREVIOUS_TAG is live again at https://$PUBLIC_HOSTNAME"
  else
    echo ">> WARNING: the rollback to $PREVIOUS_TAG is not healthy either"
  fi
fi
exit 1