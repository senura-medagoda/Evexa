#!/bin/bash
# Runs once, as root, the first time the server boots.
set -euxo pipefail

dnf install -y docker
systemctl enable --now docker
usermod -aG docker ec2-user

# Docker Compose as a Docker plugin (pinned version)
mkdir -p /usr/local/lib/docker/cli-plugins
curl -fsSL "https://github.com/docker/compose/releases/download/v2.29.7/docker-compose-linux-x86_64" \
  -o /usr/local/lib/docker/cli-plugins/docker-compose
chmod +x /usr/local/lib/docker/cli-plugins/docker-compose

# A little swap space as a safety net on a 2 GB machine
if [ ! -f /swapfile ]; then
  fallocate -l 1G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

# The deployment files come from the repo's deploy/ folder. Terraform embeds them here.
mkdir -p /opt/evexa
echo '${compose_b64}' | base64 -d > /opt/evexa/docker-compose.yml
echo '${caddy_b64}' | base64 -d > /opt/evexa/Caddyfile
echo '${deploy_b64}' | base64 -d > /opt/evexa/deploy.sh
sed -i 's/\r$//' /opt/evexa/docker-compose.yml /opt/evexa/Caddyfile /opt/evexa/deploy.sh
chmod +x /opt/evexa/deploy.sh

echo "bootstrap finished" > /opt/evexa/bootstrap.done