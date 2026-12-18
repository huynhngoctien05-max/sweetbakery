#!/usr/bin/env bash
# Disposable MySQL instance. Never read application connection settings.
set -euo pipefail
cd "$(dirname "$0")/.."
export SB_TEST_PASSWORD=$(openssl rand -hex 24)
export SB_TEST_SCHEMA=sb_test_$(openssl rand -hex 8)
container=$(docker run --rm -d --tmpfs /var/lib/mysql -p 127.0.0.1::3306 \
  -e MYSQL_RANDOM_ROOT_PASSWORD=yes -e MYSQL_USER=sb_runner \
  -e MYSQL_PASSWORD="$SB_TEST_PASSWORD" -e MYSQL_DATABASE="$SB_TEST_SCHEMA" mysql:8.4)
trap 'docker stop "$container" >/dev/null' EXIT
export SB_TEST_PORT=$(docker port "$container" 3306/tcp | cut -d: -f2)
for attempt in {1..90}; do
  if docker exec "$container" sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -h127.0.0.1 -usb_runner "$MYSQL_DATABASE" -e "select version()"' 2>/dev/null; then
    ./mvnw -Dtest=FlowTest -Dspring.profiles.active=mysql test
    exit
  fi
  sleep 1
done
echo 'MySQL test chưa sẵn sàng' >&2
exit 1
