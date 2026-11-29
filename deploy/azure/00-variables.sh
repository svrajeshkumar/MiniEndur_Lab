#!/usr/bin/env bash
# Shared settings for every Azure lab script. Run the scripts from the repo root in
# Azure Cloud Shell, WSL or Git Bash:   source deploy/azure/00-variables.sh
# Change PREFIX/LOCATION once here; SUFFIX keeps globally-unique names (ACR, Key Vault) unique.
export PREFIX="${PREFIX:-nsetrm}"
export LOCATION="${LOCATION:-centralindia}"            # pick a region close to you
export SUFFIX="${SUFFIX:-$(whoami | tr -cd 'a-z0-9' | cut -c1-6)}"
export RG="rg-${PREFIX}-lab"
export ACR="${PREFIX}acr${SUFFIX}"                      # 5-50 lowercase letters/numbers, global
export AKS="aks-${PREFIX}-lab"
export AKS_VM_SIZE="${AKS_VM_SIZE:-Standard_B2ms}"      # 2 vCPU / 8 GB, budget-friendly for labs
export KV="kv-${PREFIX}-${SUFFIX}"                      # 3-24 chars, global
export EHNS="eh-${PREFIX}-${SUFFIX}"                    # Event Hubs namespace (Kafka endpoint)
export PG="pg-${PREFIX}-${SUFFIX}"                      # PostgreSQL flexible server
export REDIS="redis-${PREFIX}-${SUFFIX}"                # Azure Managed Redis
export TAG="${TAG:-v1}"                                 # image tag
export TAGS="project=etrm-unlocked env=lab owner=${SUFFIX}"
echo "RG=$RG  LOCATION=$LOCATION  ACR=$ACR  AKS=$AKS  KV=$KV"
