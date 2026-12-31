# HabitForge

[![Release](https://github.com/Dankokotik/habitforge/actions/workflows/release.yml/badge.svg)](https://github.com/Dankokotik/habitforge/actions/workflows/release.yml)

A self-hosted habit tracker for you and a few people you invite. Your last month is a night skyline:
every building is a day, and every lit window is a habit you completed. The interface is in Ukrainian.

![Main page: the skyline, this week's habits and the activity calendar](docs/dashboard.png)

## Features

- **Daily marks** on any set of weekdays, for today or for days you forgot to mark
- **Streaks** that ignore days off schedule; today does not count as a miss until it is over
- **Activity calendar** for the past year
- **Statistics** by week and month, compared with the previous period
- **Goals**: a streak or a total number of marks, with an optional deadline
- **Private accounts**: no open sign-up, people join through one-time invitation links
- **Light on resources**: a single SQLite file, nightly backups, about 200 MB of memory on a small server

| Statistics | Phone |
| --- | --- |
| <img src="docs/statistics.png" alt="Monthly statistics with a daily bar chart" width="560"> | <img src="docs/phone.png" alt="Main page on a phone" width="220"> |

## Built with

Java 21, Spring Boot, Spring Security, Thymeleaf, SQLite with Flyway migrations, plain CSS and JavaScript.
Caddy provides HTTPS.

## Quick start

You need Java 21.

### Try it with sample data

    ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo

Open http://localhost:8080 and sign in as `demo` with the password `demo12345`. The sample data is kept
separately, in `data-demo`. Do not use the `demo` profile on a server: everyone knows its password.

### Run it for yourself

    ./mvnw spring-boot:run

The log shows an address like `/setup?code=…`. Open it to create the administrator account.
The administrator invites other people in the settings.

## Deployment

### New Azure server

You need an Azure subscription (Azure for Students works). You do not need a domain or Docker.

[Create the server in Azure](https://portal.azure.com/#create/Microsoft.Template/uri/https%3A%2F%2Fraw.githubusercontent.com%2Fdankokotik%2Fhabitforge%2Fmain%2Fazure%2Fazuredeploy.json)

1. Create a new resource group named `habitforge` and choose a region your subscription allows
   (in the portal: Policy → Assignments → Allowed resource deployment regions).
2. Leave the other fields as they are. If the server size is unavailable, pick another size or region.
3. When the deployment finishes, open Outputs. It has the site address (`siteUrl`) and the link
   for creating the first account (`setupUrl`). The site comes up a few minutes later.

SSH is closed. To run commands on the server, use Virtual machine → Run command → RunShellScript
in the portal:

    systemctl start habitforge-update                          # update now
    docker logs --tail 100 habitforge-app-1                    # site logs
    docker logs --tail 100 habitforge-caddy-1                  # HTTPS certificate logs
    tail -50 /var/log/cloud-init-output.log                    # installation log

The data is in `/opt/habitforge/data` on the server's disk. Deleting the resource group deletes it too.

### Ubuntu server shared with other apps

This option uses no Docker. Ports 80 and 443 must be free and open, and a domain must point to the server.
Run as root:

    curl -fsSL https://raw.githubusercontent.com/dankokotik/habitforge/main/azure/install-shared.sh -o install-shared.sh
    bash install-shared.sh habits.example.com

The data is in `/var/lib/habitforge`, and the setup code for the first account is in `/etc/habitforge.env`.

    systemctl start habitforge-update             # update now
    journalctl -u habitforge -n 100               # site logs
    journalctl -u caddy -n 100                    # HTTPS certificate logs

### Any server with Docker

You need a domain pointing to the server and open ports 80 and 443.

    echo "DOMAIN=habits.example.com" > .env
    docker compose up -d --build
    docker compose logs app | grep setup

### Updates

Every push to `main` that passes the tests becomes a release. Servers set up in either of the first two ways
install the latest release daily at 02:00 UTC. The shared-server install also returns to the previous release
if the new one does not start. With Docker Compose you update by hand.

## Data and backups

The whole database is one file, `habitforge.db`, in the data directory (`HABITFORGE_DATA`, `./data` by default).
Every night the site saves a copy to `backups` and keeps the last 14. They are on the same disk,
so copy them to another device from time to time.

## Tests

    ./mvnw test
