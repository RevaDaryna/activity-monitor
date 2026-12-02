-- Схема бази даних монітора активності.
-- Час усюди зберігається як кількість мілісекунд від 1970-01-01 UTC (INTEGER):
-- так його легко порівнювати, групувати по годинах і днях та обчислювати тривалість.
-- IF NOT EXISTS дозволяє виконувати скрипт під час кожного запуску без помилок.

-- Застосунки (програми), з вікнами яких працює користувач.
CREATE TABLE IF NOT EXISTS application (
    id           INTEGER PRIMARY KEY,
    process_name TEXT    NOT NULL UNIQUE,
    is_browser   INTEGER NOT NULL DEFAULT 0
);

-- Знімки ресурсів: один рядок кожні N секунд.
CREATE TABLE IF NOT EXISTS resource_sample (
    id          INTEGER PRIMARY KEY,
    ts          INTEGER NOT NULL,
    cpu_percent REAL    NOT NULL,
    ram_used_mb INTEGER NOT NULL,
    ram_percent REAL    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_resource_sample_ts ON resource_sample (ts);

-- Знімки вводу: лише КІЛЬКІСТЬ дій за інтервал (НФВ-1). Поля для коду клавіші немає.
CREATE TABLE IF NOT EXISTS input_sample (
    id                INTEGER PRIMARY KEY,
    ts                INTEGER NOT NULL,
    key_presses       INTEGER NOT NULL,
    mouse_clicks      INTEGER NOT NULL,
    mouse_distance_px INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_input_sample_ts ON input_sample (ts);

-- Сесії вікон: безперервний час роботи з одним вікном, поки користувач присутній.
-- end_ts порожній (NULL), поки сесія триває.
CREATE TABLE IF NOT EXISTS window_session (
    id       INTEGER PRIMARY KEY,
    app_id   INTEGER NOT NULL REFERENCES application (id),
    title    TEXT    NOT NULL,
    start_ts INTEGER NOT NULL,
    end_ts   INTEGER
);
CREATE INDEX IF NOT EXISTS idx_window_session_start ON window_session (start_ts);

-- Події відкриття нових вікон верхнього рівня.
CREATE TABLE IF NOT EXISTS window_opened (
    id     INTEGER PRIMARY KEY,
    app_id INTEGER NOT NULL REFERENCES application (id),
    title  TEXT    NOT NULL,
    ts     INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_window_opened_ts ON window_opened (ts);

-- Періоди простою (відсутності користувача). end_ts порожній, поки простій триває.
CREATE TABLE IF NOT EXISTS idle_period (
    id       INTEGER PRIMARY KEY,
    start_ts INTEGER NOT NULL,
    end_ts   INTEGER
);
CREATE INDEX IF NOT EXISTS idx_idle_period_start ON idle_period (start_ts);

-- Налаштування у вигляді пар "ключ - значення".
CREATE TABLE IF NOT EXISTS setting (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
