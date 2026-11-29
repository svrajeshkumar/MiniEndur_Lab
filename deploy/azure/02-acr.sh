#!/usr/bin/env bash
# Lesson 8: Azure Container Registry + cloud builds (no local Docker needed).
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"

az acr create --resource-group "$RG" --name "$ACR" --sku Basic --tags $TAGS -o table

# az acr build uploads the repo (respecting .dockerignore) and builds in Azure
az acr build --registry "$ACR" --image "northstar/position-api:${TAG}" \
  --file deploy/docker/position-api.Dockerfile .
az acr build --registry "$ACR" --image "northstar/mcp-server:${TAG}" \
  --file deploy/docker/mcp-server.Dockerfile .

az acr repository list --name "$ACR" -o table
az acr repository show-tags --name "$ACR" --repository northstar/position-api -o table
