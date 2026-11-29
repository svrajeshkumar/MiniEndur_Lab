#!/usr/bin/env bash
# Lesson 7: subscription, providers, resource group, budget alert.
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"

az account show --query "{subscription:name, id:id, user:user.name}" -o table || az login
# az account set --subscription "<your subscription name or id>"   # if you have more than one

echo "Registering resource providers used in this course (first time only, takes a few minutes)..."
for p in Microsoft.ContainerService Microsoft.ContainerRegistry Microsoft.OperationalInsights \
         Microsoft.Cache Microsoft.EventHub Microsoft.DBforPostgreSQL Microsoft.KeyVault; do
  az provider register --namespace "$p" --output none
done

az group create --name "$RG" --location "$LOCATION" --tags $TAGS -o table

# Monthly budget on the lab resource group. Add the email alert in the portal:
# Cost Management > Budgets > budget-etrm-lab > Alert conditions.
START=$(date +%Y-%m-01)
az consumption budget create --budget-name budget-etrm-lab --resource-group "$RG" \
  --amount "${BUDGET:-50}" --category cost --time-grain monthly \
  --start-date "$START" --end-date "$(date -d "$START +1 year" +%Y-%m-%d 2>/dev/null || echo 2027-12-01)" \
  -o none && echo "Budget created: ${BUDGET:-50} (billing currency) per month" \
  || echo "Budget not created from CLI on this subscription type: create it in Cost Management > Budgets."
