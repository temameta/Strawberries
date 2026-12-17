#!/usr/bin/env bash
set -euo pipefail

JENKINS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
HOST_WORKSPACE="$JENKINS_DIR/workspace"
mkdir -p "$HOST_WORKSPACE"
HOST_PATH="$(cd "$HOST_WORKSPACE" && pwd)"

# The workspace must be mounted into Jenkins at the same path the Docker daemon
# sees, so that relative bind mounts in docker-compose.yml resolve correctly.
# Docker Desktop (macOS) and Docker Engine (Linux) both see the host path as-is.
# Under WSL with Docker Desktop the path is exposed via /run/desktop/mnt/host.
CONTAINER_PATH="$HOST_PATH"
if [[ "$HOST_PATH" =~ ^/mnt/([a-z])/(.*)$ ]]; then
    CONTAINER_PATH="/run/desktop/mnt/host/${BASH_REMATCH[1]}/${BASH_REMATCH[2]}"
fi

export JENKINS_WORKSPACE_HOST_PATH="${JENKINS_WORKSPACE_HOST_PATH:-$HOST_PATH}"
export JENKINS_WORKSPACE_CONTAINER_PATH="${JENKINS_WORKSPACE_CONTAINER_PATH:-$CONTAINER_PATH}"

echo "Workspace (host):      $JENKINS_WORKSPACE_HOST_PATH"
echo "Workspace (container): $JENKINS_WORKSPACE_CONTAINER_PATH"

docker compose -f "$JENKINS_DIR/docker-compose.yml" up -d --build

echo
echo "Jenkins URL: http://localhost:8088"
echo "Login:       ${JENKINS_ADMIN_ID:-admin} / ${JENKINS_ADMIN_PASSWORD:-strawberries}"
echo "Open the 'strawberries-deploy' job and press 'Build Now'."
