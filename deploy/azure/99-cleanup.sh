#!/usr/bin/env bash
# Delete EVERYTHING created in the labs (stops all charges). Lesson 46 shows stop/start instead.
set -euo pipefail
source "$(dirname "$0")/00-variables.sh"
read -r -p "Delete resource group $RG and everything in it? (yes/no) " ok
[ "$ok" = "yes" ] && az group delete --name "$RG" --yes --no-wait && echo "Deleting $RG in the background."
