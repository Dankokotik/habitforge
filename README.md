# HabitForge

Приватний трекер звичок для кількох людей: щоденні відмітки, серії, календар активності,
статистика за тиждень і місяць, цілі. Java 21, Spring Boot, SQLite.

## Подивитися з вигаданими даними

    ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo

Відкрийте http://localhost:8080, ім'я `demo`, пароль `demo12345`. Дані лежать окремо, у `data-demo`.
Не запускайте профіль `demo` на сервері: його пароль відомий усім.

## Запустити для себе

    ./mvnw spring-boot:run

У логах з'явиться адреса `/setup?code=…`. За нею створюється акаунт адміністратора.
Інших людей запрошує адміністратор: Налаштування → Люди → Запросити людину.

## На сервері в Azure

Потрібна підписка Azure (підійде Azure for Students). Домен і Docker не потрібні.

[Створити сервер в Azure](https://portal.azure.com/#create/Microsoft.Template/uri/https%3A%2F%2Fraw.githubusercontent.com%2Fdankokotik%2Fhabitforge%2Fmain%2Fazure%2Fazuredeploy.json)

1. Створіть нову групу ресурсів `habitforge` і виберіть регіон, дозволений для вашої підписки
   (портал: Policy → Assignments → Allowed resource deployment regions).
2. Решту полів лишіть як є. Якщо розмір сервера недоступний, виберіть інший розмір або регіон.
3. Коли розгортання завершиться, відкрийте Outputs: там адреса сайту (`siteUrl`)
   і посилання для створення першого акаунта (`setupUrl`). Сайт з'являється ще за кілька хвилин.

Сервер щодня о 02:00 UTC сам ставить останній випуск із GitHub, а випуск збирається з кожної зміни в `main`,
якщо тести пройшли. Входу через SSH немає: порт закрито. Команди на сервері виконують у порталі,
Virtual machine → Run command → RunShellScript:

    systemctl start habitforge-update                          # оновити зараз
    docker logs --tail 100 habitforge-app-1                    # логи сайту
    docker logs --tail 100 habitforge-caddy-1                  # логи HTTPS-сертифіката
    tail -50 /var/log/cloud-init-output.log                    # як пройшло встановлення

Дані лежать у `/opt/habitforge/data` на диску сервера. Видалення групи ресурсів видаляє і їх.

## На сервері Ubuntu, де вже працює щось інше

Без Docker, трекер і Caddy беруть близько 200 МБ пам'яті. Порти 80 та 443 мають бути вільні й відкриті,
а домен — спрямований на сервер. Від root:

    curl -fsSL https://raw.githubusercontent.com/dankokotik/habitforge/main/azure/install-shared.sh -o install-shared.sh
    bash install-shared.sh habits.example.com

Оновлюється так само щодня о 02:00 UTC; якщо новий випуск не запустився, повертається попередній.
Дані лежать у `/var/lib/habitforge`, код першого входу — у `/etc/habitforge.env`.

    systemctl start habitforge-update             # оновити зараз
    journalctl -u habitforge -n 100               # логи сайту
    journalctl -u caddy -n 100                    # логи HTTPS-сертифіката

## На іншому сервері (ARM або x86)

Потрібні Docker, домен, спрямований на сервер, і відкриті порти 80 та 443.

    echo "DOMAIN=habits.example.com" > .env
    docker compose up -d --build
    docker compose logs app | grep setup

HTTPS-сертифікат Caddy отримує сам.

## Дані й копії

Уся база — один файл `habitforge.db` у теці даних (`HABITFORGE_DATA`, типово `./data`).
Щоночі сайт кладе копію в `backups` і зберігає 14 останніх. Вони лежать на тому ж диску,
тож час від часу забирайте їх на інший пристрій.

## Тести

    ./mvnw test
