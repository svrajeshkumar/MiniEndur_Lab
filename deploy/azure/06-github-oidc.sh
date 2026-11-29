#!/usr/bin/env bash
# Lesson 12: let GitHub Actions deploy to Azure with OIDC (no stored passwords).
# Usage: GITHUB_REPO=<owner>/<repo> bash deploy/azure/06-github-oidc.sh
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"
: "${GITHUB_REPO:?Set GITHUB_REPO=<owner>/<repo>}"

APP_ID=$(az ad app create --display-name "gh-${PREFIX}-deployer" --query appId -o tsv)
az ad sp create --id "$APP_ID" -o none || true
az ad app federated-credential create --id "$APP_ID" --parameters "{
  \"name\": \"github-main\",
  \"issuer\": \"https://token.actions.githubusercontent.com\",
  \"subject\": \"repo:${GITHUB_REPO}:ref:refs/heads/main\",
  \"audiences\": [\"api://AzureADTokenExchange\"]
}" -o none

# least privilege for the pipeline: build in ACR + get AKS credentials
az role assignment create --assignee "$APP_ID" --role Contributor \
  --scope "$(az acr show -n "$ACR" --query id -o tsv)" -o none
az role assignment create --assignee "$APP_ID" --role "Azure Kubernetes Service Cluster User Role" \
  --scope "$(az aks show -g "$RG" -n "$AKS" --query id -o tsv)" -o none

echo "Add these GitHub repository secrets (Settings > Secrets and variables > Actions):"
echo "  AZURE_CLIENT_ID=$APP_ID"
echo "  AZURE_TENANT_ID=$(az account show --query tenantId -o tsv)"
echo "  AZURE_SUBSCRIPTION_ID=$(az account show --query id -o tsv)"
echo "And repository variables: ACR_NAME=$ACR  AKS_NAME=$AKS  AKS_RG=$RG  EHNS=$EHNS"
echo "(The workflow uses values-managed.yaml, so run 05-managed-services.sh first.)"
