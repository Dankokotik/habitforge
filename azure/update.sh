#!/bin/bash
# Встановлює на сервер останній випуск із GitHub і свіжі образи Java та Caddy.
# Запускається під час створення сервера, а потім щодня після нічної копії бази.
set -euo pipefail
cd /opt/habitforge
release=${HABITFORGE_RELEASE:-https://github.com/dankokotik/habitforge/releases/latest/download/habitforge-server.tar.gz}

exec 9>.lock
flock 9

rm -rf next
mkdir next
curl -fsSL --retry 5 --retry-all-errors "$release" | tar -xz --no-same-owner -C next
recreate=
if ! diff -rq next current >/dev/null 2>&1; then
    rm -rf previous
    if [ -d current ]; then mv current previous; fi
    mv next current
    recreate=--force-recreate
fi
rm -rf next

compose=(docker compose --project-directory /opt/habitforge -f current/compose.yml)
"${compose[@]}" pull -q
"${compose[@]}" up -d --remove-orphans $recreate
docker image prune -f >/dev/null
