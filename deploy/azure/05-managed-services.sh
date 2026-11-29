#!/usr/bin/env bash
# Lesson 11: Azure Managed Redis, Event Hubs (Kafka endpoint), PostgreSQL, Key Vault.
# Note: Azure Cache for Redis is retiring; new labs use Azure Managed Redis (az redisenterprise).
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"
: "${PG_PASSWORD:?Set a strong PG_PASSWORD first, e.g. export PG_PASSWORD='...'}"

echo "== Key Vault (RBAC mode) =="
az keyvault create -g "$RG" -n "$KV" -l "$LOCATION" --enable-rbac-authorization true --tags $TAGS -o none
az role assignment create --assignee "$(az ad signed-in-user show --query id -o tsv)" \
  --role "Key Vault Secrets Officer" --scope "$(az keyvault show -n "$KV" --query id -o tsv)" -o none
sleep 30   # role assignments take a moment to apply

echo "== Event Hubs (Standard tier = Kafka endpoint) =="
az eventhubs namespace create -g "$RG" -n "$EHNS" -l "$LOCATION" --sku Standard --tags $TAGS -o none
az eventhubs eventhub create -g "$RG" --namespace-name "$EHNS" -n etrm.trades.v1 --partition-count 3 -o none
EH_CONN=$(az eventhubs namespace authorization-rule keys list -g "$RG" --namespace-name "$EHNS" \
  -n RootManageSharedAccessKey --query primaryConnectionString -o tsv)

echo "== Azure Managed Redis =="
az redisenterprise create -g "$RG" -n "$REDIS" -l "$LOCATION" --sku Balanced_B1 --tags $TAGS -o none
az redisenterprise database update -g "$RG" --cluster-name "$REDIS" --access-keys-auth Enabled -o none \
  || echo "If this fails, enable access keys in the portal: Redis > Authentication > Access keys."
REDIS_HOST=$(az redisenterprise show -g "$RG" -n "$REDIS" --query hostName -o tsv)
REDIS_KEY=$(az redisenterprise database list-keys -g "$RG" --cluster-name "$REDIS" --query primaryKey -o tsv)

echo "== PostgreSQL flexible server (for the warehouse, Lesson 30) =="
az postgres flexible-server create -g "$RG" -n "$PG" -l "$LOCATION" --tier Burstable --sku-name Standard_B1ms \
  --storage-size 32 --version 16 --admin-user nsadmin --admin-password "$PG_PASSWORD" \
  --public-access 0.0.0.0 --yes --tags $TAGS -o none
az postgres flexible-server db create -g "$RG" -s "$PG" -d warehouse -o none

echo "== Store secrets in Key Vault =="
az keyvault secret set --vault-name "$KV" -n redis-url --value "rediss://:${REDIS_KEY}@${REDIS_HOST}:10000/0" -o none
az keyvault secret set --vault-name "$KV" -n eventhubs-connection --value "$EH_CONN" -o none
az keyvault secret set --vault-name "$KV" -n pg-password --value "$PG_PASSWORD" -o none

echo "== Point the AKS workloads at the managed services =="
kubectl -n northstar create secret generic northstar-secrets \
  --from-literal=REDIS_URL="$(az keyvault secret show --vault-name "$KV" -n redis-url --query value -o tsv)" \
  --from-literal=KAFKA_SASL_PASSWORD="$(az keyvault secret show --vault-name "$KV" -n eventhubs-connection --query value -o tsv)" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n northstar patch configmap northstar-config --type merge \
  -p "{\"data\":{\"NS_BUS\":\"kafka\",\"KAFKA_BOOTSTRAP\":\"${EHNS}.servicebus.windows.net:9093\"}}"
kubectl -n northstar rollout restart deployment/position-api
kubectl -n northstar rollout status deployment/position-api --timeout=180s
echo "Done. Lesson 41 replaces this Kubernetes Secret with the Key Vault CSI driver + workload identity."
