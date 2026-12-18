#!/usr/bin/env bash
# Run the collection and browser against a fresh, loopback-only H2 shop.
set -euo pipefail
cd "$(dirname "$0")/.."
jar=$(find target -maxdepth 1 -name 'sweetbakery-*.jar' -print -quit)
test -n "$jar" || { echo 'Chạy ./mvnw clean verify trước'; exit 1; }
command -v newman >/dev/null
node -e 'require("playwright")'
unset SPRING_PROFILES_ACTIVE SPRING_MAIL_HOST OPENAI_API_KEY SPRING_APPLICATION_JSON
export ADMIN_EMAIL=admin@example.invalid
export ADMIN_PASSWORD=$(openssl rand -hex 18)
log=$(mktemp)
java -jar "$jar" --server.address=127.0.0.1 --server.port=0 \
  --spring.datasource.url=jdbc:h2:mem:browser --spring.datasource.driver-class-name=org.h2.Driver \
  --spring.jpa.hibernate.ddl-auto=create --spring.datasource.username=sa \
  --spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration >"$log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; rm -f "$log"' EXIT
for attempt in {1..90};do
  if grep -q "Started SweetbakeryApplication" "$log";then
    export SB_WEB_PORT=$(sed -n 's/.*Tomcat started on port \([0-9]*\).*/\1/p' "$log" | head -1)
    test -n "$SB_WEB_PORT"
    newman run docs/SweetBakery.postman_collection.json --env-var "base=http://127.0.0.1:$SB_WEB_PORT" \
      --env-var "email=$ADMIN_EMAIL" --env-var "password=$ADMIN_PASSWORD"
    node scripts/browser.cjs
    exit
  fi
  kill -0 "$pid" || break
  sleep 1
done
echo 'Không thể khởi động website thử nghiệm' >&2
exit 1
