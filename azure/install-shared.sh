#!/bin/bash
# Ставить HabitForge на сервер Ubuntu, де вже працює щось інше: без Docker і з обмеженням
# пам'яті. Чужих служб не чіпає. Запуск від root: bash install-shared.sh <домен>
# Повторний запуск безпечний: код першого входу й дані лишаються.
set -euo pipefail
domain=${1:?Вкажіть домен}

if [ ! -f /etc/habitforge.env ]; then
    if ss -Hltn '( sport = :80 or sport = :443 or sport = :8090 )' | grep -q .; then
        echo "Порт 80, 443 або 8090 уже зайнятий, нічого не змінено." >&2
        exit 1
    fi
    if [ -e /etc/caddy ]; then
        echo "Caddy тут уже налаштований, нічого не змінено." >&2
        exit 1
    fi
fi

# needrestart інакше міг би перезапустити чужі служби.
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
# Код 143 після звичайної зупинки Java не є помилкою.
SuccessExitStatus=143
Restart=always
RestartSec=10
# Якщо серверу забракне пам'яті, першим зупиниться трекер, а не сусіди.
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
# Ставить останній випуск. Якщо новий не запустився, повертає попередній.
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
        echo "Новий випуск не запустився." >&2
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
echo "Готово: https://$domain"
