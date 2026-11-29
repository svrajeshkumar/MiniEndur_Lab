#!/usr/bin/env bash
# Lesson 9: create the AKS cluster, attach ACR, connect kubectl.
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"

az aks create --resource-group "$RG" --name "$AKS" --location "$LOCATION" \
  --tier free \
  --node-count 2 --node-vm-size "$AKS_VM_SIZE" \
  --enable-cluster-autoscaler --min-count 1 --max-count 3 \
  --network-plugin azure --network-plugin-mode overlay \
  --enable-managed-identity --enable-oidc-issuer --enable-workload-identity \
  --attach-acr "$ACR" \
  --generate-ssh-keys --tags $TAGS -o table

az aks get-credentials --resource-group "$RG" --name "$AKS" --overwrite-existing
kubectl get nodes -o wide
kubectl get pods -n kube-system
