#!/bin/bash
# Одноразове налаштування нового сервера Ubuntu. Викликає azuredeploy.json; до того
# вже мають існувати /opt/habitforge/.env і розпакований випуск у /opt/habitforge/current.
set -euo pipefail

# 1 ГБ пам'яті вистачає, але запас на диску вбереже від раптової зупинки.
if [ ! -f /swapfile ]; then
    fallocate -l 1G /swapfile
    chmod 600 /swapfile
    mkswap /swapfile
    echo '/swapfile none swap sw 0 0' >> /etc/fstab
    swapon /swapfile
fi

export DEBIAN_FRONTEND=noninteractive
apt-get -o Acquire::Retries=5 update
apt-get -o Acquire::Retries=5 -o DPkg::Lock::Timeout=600 install -y docker.io docker-compose-v2

install -d -m 700 -o 10001 -g 10001 /opt/habitforge/data

cat > /etc/systemd/system/habitforge-update.service <<'UNIT'
[Unit]
Description=HabitForge: install the latest release
Wants=network-online.target
After=network-online.target docker.service

[Service]
Type=oneshot
ExecStart=/bin/bash /opt/habitforge/current/update.sh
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
systemctl daemon-reload
systemctl enable --now habitforge-update.timer
systemctl start habitforge-update.service
