#!/usr/bin/env bash
# Usage : bash scripts/set-pseudo.sh MON_PSEUDO_GITHUB [MON_PSEUDO_DOCKERHUB]
# Remplace ImenSioua partout (Sonar, K8s, ArgoCD, README, scripts).
set -e
GH="$1"; DH="${2:-$1}"
[ -z "$GH" ] && { echo "Donnez votre pseudo GitHub"; exit 1; }
grep -rlE "ImenSioua|imensioua" . --exclude-dir=node_modules --exclude-dir=.git | while read f; do
  sed -i "s#github.com/ImenSioua#github.com/$GH#g; s#imensioua/stokai-#$DH/stokai-#g; s#ImenSioua#$GH#g; s#imensioua#$DH#g" "$f"
done
echo "OK : pseudo GitHub=$GH, Docker Hub=$DH"
