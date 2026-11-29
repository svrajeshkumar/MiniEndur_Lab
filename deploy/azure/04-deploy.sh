#!/usr/bin/env bash
# Lesson 10: deploy NorthStar to AKS with Kustomize (images from your ACR).
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"

WORK=$(mktemp -d)
cp -r deploy/k8s "$WORK/"
sed -i "s/ACR_NAME/${ACR}/g; s/IMAGE_TAG/${TAG}/g" "$WORK/k8s/overlays/aks/kustomization.yaml"

kubectl apply -k "$WORK/k8s/overlays/aks"
kubectl -n northstar rollout status deployment/position-api --timeout=180s
kubectl -n northstar get deploy,pods,svc,hpa

echo "Waiting for the public IP of the position-api Service..."
for i in $(seq 1 30); do
  IP=$(kubectl -n northstar get svc position-api -o jsonpath='{.status.loadBalancer.ingress[0].ip}' 2>/dev/null || true)
  [ -n "$IP" ] && break; sleep 10
done
echo "Open: http://${IP:-<pending>}/docs   and   http://${IP:-<pending>}/positions"
