#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${SC_DEMO_HOME:?Run mysql.sh first}"
root=$(cd "$(dirname "$0")/../.." && pwd)
source "$SC_DEMO_HOME/demo.env"
export SC_DEMO_UPLOADS="$SC_DEMO_HOME/uploads"
export SC_DEMO_SQL="$root/doc/sql"
for folder in banners care goods services; do
  if [[ -d "$root/uploads/$folder" ]];then cp -R "$root/uploads/$folder" "$SC_DEMO_UPLOADS/";fi
done
cd "$root/suicheng-community-server"
exec "${MVN:-./mvnw}" ${MVN_FLAGS:-} spring-boot:run -DskipTests -Dspring-boot.run.profiles=dev,demo
