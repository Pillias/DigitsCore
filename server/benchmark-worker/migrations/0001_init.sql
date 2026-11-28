-- DigitsCore v1.1 benchmark: one row per participant ID and local date.
-- No IP address, no receive timestamp, no app names or per-app time. Only the
-- whitelisted fields of docs/BENCHMARK.md schema 1 are stored.
CREATE TABLE daily (
  pid              TEXT    NOT NULL,              -- random UUID v4, rotated by the app every 30 days
  date             TEXT    NOT NULL,              -- device-local date YYYY-MM-DD
  day_type         TEXT    NOT NULL CHECK (day_type IN ('weekday', 'weekend')),
  age_band         TEXT    NOT NULL,
  gender           TEXT    NOT NULL,
  lifestyle        TEXT    NOT NULL,
  final            INTEGER NOT NULL,
  avg              INTEGER NOT NULL,
  min              INTEGER NOT NULL,
  max              INTEGER NOT NULL,
  h0  INTEGER, h1  INTEGER, h2  INTEGER, h3  INTEGER, h4  INTEGER, h5  INTEGER,
  h6  INTEGER, h7  INTEGER, h8  INTEGER, h9  INTEGER, h10 INTEGER, h11 INTEGER,
  h12 INTEGER, h13 INTEGER, h14 INTEGER, h15 INTEGER, h16 INTEGER, h17 INTEGER,
  h18 INTEGER, h19 INTEGER, h20 INTEGER, h21 INTEGER, h22 INTEGER, h23 INTEGER,
  managed_min      INTEGER NOT NULL,
  screen_min       INTEGER NOT NULL,
  unlocks          INTEGER NOT NULL,
  unlock_effect    REAL    NOT NULL,
  longest_rest_min INTEGER NOT NULL,
  goal_set         INTEGER NOT NULL,
  goals_met        INTEGER NOT NULL,
  streak_bucket    TEXT    NOT NULL,
  usage_period     TEXT    NOT NULL,
  coverage_pct     INTEGER NOT NULL,
  imported         INTEGER NOT NULL,
  maker            TEXT    NOT NULL,
  android          INTEGER NOT NULL,
  model_version    INTEGER NOT NULL,
  app_version      TEXT    NOT NULL,
  PRIMARY KEY (pid, date)
) WITHOUT ROWID;

CREATE INDEX daily_by_date ON daily (date);

-- The published averages table. One row per file name.
CREATE TABLE snapshot (
  name         TEXT PRIMARY KEY,
  body         TEXT NOT NULL,
  etag         TEXT NOT NULL,
  generated_at TEXT NOT NULL
);
