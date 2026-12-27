#!/usr/bin/env bash
# Local only. Never load business schemas or a system my.cnf.
set -euo pipefail
umask 077
: "${SC_DEMO_HOME:?Set SC_DEMO_HOME to a private local directory outside the repository}"
MYSQL_BIN=${MYSQL_BIN:-/usr/local/mysql/bin}
dir="$SC_DEMO_HOME"
mkdir -p "$dir"
cd "$dir"
if [[ ! -e demo.env ]]; then
  if [[ -e db ]]; then echo "Unknown database directory" >&2; exit 1; fi
  mkdir -m 700 db uploads
  "$MYSQL_BIN/mysqld" --no-defaults --initialize-insecure --datadir="$PWD/db" --log-error="$PWD/init.log"
  password=$(openssl rand -hex 24)
  rootpw=$(openssl rand -hex 24)
  cat > demo.env <<EOF
export SC_DEMO_DATABASE=jdbc:mysql://127.0.0.1:33136/sc_demo_control
export SC_DEMO_DB_USER=sc_demo
export SC_DEMO_DB_PASSWORD=$password
export SC_DEMO_OPERATOR_PASSWORD=$(openssl rand -hex 16)
export SC_DEMO_SECRET=$(openssl rand -hex 48)
EOF
  cat > mysql.cnf <<EOF
[client]
socket=$PWD/mysql.sock
user=root
password=$rootpw
EOF
  cat > first.sql <<EOF
ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootpw';
CREATE DATABASE sc_demo_control CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'sc_demo'@'127.0.0.1' IDENTIFIED BY '$password';
GRANT ALL ON \`sc\\_demo\\_%\`.* TO 'sc_demo'@'127.0.0.1';
EOF
fi
args=()
if [[ -f first.sql && ! -d db/sc_demo_control ]];then args+=("--init-file=$PWD/first.sql"); fi
exec "$MYSQL_BIN/mysqld" --no-defaults --datadir="$PWD/db" --socket="$PWD/mysql.sock" --pid-file="$PWD/mysql.pid" --log-error="$PWD/mysql.log" --mysqlx=OFF --skip-name-resolve --bind-address=127.0.0.1 --port=33136 "${args[@]}"
