#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../suicheng-community-admin"
export VITE_DEMO=true
exec node node_modules/vite/bin/vite.js --host 127.0.0.1 --port 15137 --strictPort
