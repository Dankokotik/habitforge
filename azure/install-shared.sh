#!/bin/bash
# Installs HabitForge on an Ubuntu server that already runs something else: no Docker, capped
# memory, other services left alone. Run as root: bash install-shared.sh <domain>
# Safe to run again: the setup code and the data are kept.
set -euo pipefail
domain=${1:?Pass the domain}

if [ ! -f /etc/habitforge.env ]; then
    if ss -Hltn '( sport = :80 or sport = :443 or sport = :8090 )' | grep -q .; then
        echo "Port 80, 443 or 8090 is already in use, nothing was changed." >&2
        exit 1
    fi
    if [ -e /etc/caddy ]; then
        echo "Caddy is already configured here, nothing was changed." >&2
        exit 1
    fi
fi

# Otherwise needrestart could restart unrelated services.
export DEBIAN_FRONTEND=noninteractive NEEDRESTART_SUSPEND=1
apt-get -q -o Acquire::Retries=5 update
apt-get -q -o Acquire::Retries=5 -o DPkg::Lock::Timeout=600 install -y --no-upgrade --no-install-recommends \
    openjdk-21-jre-headless caddy curl

id habitforge >/dev/null 2>&1 || useradd --system --home-dir /var/lib/habitforge --shell /usr/sbin/nologin habitforge
install -d /opt/habitforge
if [ ! -f /etc/habitforge.env ]; then
    (umask 077; echo "HABITFORGE_SETUP_CODE=$(od -An -N20 -tx1 /dev/urandom | tr -d ' \n')" > /etc/habitforge.env)
fi

cat > /etc/systemd/system/habitforge.service <<'UNIT'
[Unit]
Description=HabitForge
Wants=network-online.target
After=network-online.target

[Service]
User=habitforge
StateDirectory=habitforge
StateDirectoryMode=0700
EnvironmentFile=/etc/habitforge.env
Environment=HABITFORGE_DATA=/var/lib/habitforge PORT=8090 SERVER_ADDRESS=127.0.0.1
ExecStart=/usr/bin/java -Xmx96m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -XX:+ExitOnOutOfMemoryError -jar /opt/habitforge/habitforge.jar
# Java exits with 143 after a normal stop, that is not an error.
SuccessExitStatus=143
Restart=always
RestartSec=10
# If the server runs out of memory, the tracker goes first, not its neighbours.
MemoryMax=320M
OOMScoreAdjust=700
CPUWeight=50
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true

[Install]
WantedBy=multi-user.target
UNIT

cat > /opt/habitforge/update.sh <<'UPDATE'
#!/bin/bash
# Installs the latest release. If the new one does not start, brings the previous one back.
set -euo pipefail
cd /opt/habitforge
release=${HABITFORGE_RELEASE:-https://github.com/dankokotik/habitforge/releases/latest/download/habitforge-server.tar.gz}
exec 9>.lock
flock 9
rm -rf next
mkdir next
curl -fsSL --retry 5 --retry-all-errors "$release" | tar -xz --no-same-owner -C next habitforge.jar
chmod 644 next/habitforge.jar

ready() {
    for _ in $(seq 60); do
        if curl -fsS -o /dev/null http://127.0.0.1:8090/login 2>/dev/null; then return 0; fi
        sleep 2
    done
    return 1
}
if ! cmp -s next/habitforge.jar habitforge.jar; then
    if [ -f habitforge.jar ]; then mv habitforge.jar previous.jar; fi
    mv next/habitforge.jar habitforge.jar
    systemctl restart habitforge
    if ! ready; then
        echo "The new release did not start." >&2
        if [ -f previous.jar ]; then
            mv previous.jar habitforge.jar
            systemctl restart habitforge
        fi
        rm -rf next
        exit 1
    fi
else
    systemctl start habitforge
    ready
fi
rm -rf next
UPDATE

cat > /etc/systemd/system/habitforge-update.service <<'UNIT'
[Unit]
Description=HabitForge: install the latest release
Wants=network-online.target
After=network-online.target

[Service]
Type=oneshot
ExecStart=/bin/bash /opt/habitforge/update.sh
UNIT
cat > /etc/systemd/system/habitforge-update.timer <<'UNIT'
[Unit]
Description=HabitForge: daily update, after the 01:30 UTC database backup

[Timer]
OnCalendar=*-*-* 02:00:00 UTC
Persistent=true

[Install]
WantedBy=timers.target
UNIT

cat > /etc/caddy/Caddyfile <<CADDY
$domain {
	encode gzip
	header Strict-Transport-Security "max-age=31536000"
	reverse_proxy 127.0.0.1:8090
}
CADDY
install -d /etc/systemd/system/caddy.service.d
cat > /etc/systemd/system/caddy.service.d/habitforge.conf <<'UNIT'
[Service]
Environment=GOMEMLIMIT=40MiB
MemoryMax=120M
OOMScoreAdjust=600
Restart=always
RestartSec=10
UNIT

systemctl daemon-reload
systemctl enable habitforge caddy
systemctl start habitforge-update.service
systemctl restart caddy
systemctl enable --now habitforge-update.timer
echo "Done: https://$domain"
