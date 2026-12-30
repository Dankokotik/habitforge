CREATE TABLE app_user (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    admin         INTEGER NOT NULL DEFAULT 0,
    time_zone     TEXT NOT NULL
);

-- Одноразові посилання: запрошення (user_id порожній) або скидання пароля.
CREATE TABLE access_link (
    token_hash TEXT PRIMARY KEY,
    user_id    INTEGER REFERENCES app_user(id) ON DELETE CASCADE,
    expires_at INTEGER NOT NULL
);

CREATE TABLE app_setting (
    name  TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE habit (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name       TEXT NOT NULL,
    icon       TEXT NOT NULL,
    start_date TEXT NOT NULL,
    archived   INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX habit_user ON habit(user_id);

-- Розклад зберігається з датою, тож зміна днів не переписує минуле.
-- days: бітова маска, біт 0 = понеділок. 0 = звичка на паузі.
CREATE TABLE habit_schedule (
    habit_id  INTEGER NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    from_date TEXT NOT NULL,
    days      INTEGER NOT NULL,
    PRIMARY KEY (habit_id, from_date)
) WITHOUT ROWID;

CREATE TABLE habit_check (
    habit_id INTEGER NOT NULL REFERENCES habit(id) ON DELETE CASCADE,
    day      TEXT NOT NULL,
    PRIMARY KEY (habit_id, day)
) WITHOUT ROWID;

CREATE TABLE goal (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    habit_id   INTEGER REFERENCES habit(id) ON DELETE CASCADE,
    title      TEXT NOT NULL,
    kind       TEXT NOT NULL CHECK (kind IN ('COUNT', 'STREAK')),
    target     INTEGER NOT NULL,
    start_date TEXT NOT NULL,
    deadline   TEXT
);
CREATE INDEX goal_user ON goal(user_id);
