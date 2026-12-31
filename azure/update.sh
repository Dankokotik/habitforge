#!/bin/bash
# Installs the latest GitHub release and fresh Java and Caddy images.
# Runs when the server is created, then daily after the nightly database backup.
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
