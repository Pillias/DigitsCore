-- 1.1.6: optional use of DigitsCore itself on that day, to see whether people keep coming back.
-- NULL when an older app version sent the row. Counts only; no times of day.
ALTER TABLE daily ADD COLUMN app_opens   INTEGER;  -- times DigitsCore was opened
ALTER TABLE daily ADD COLUMN app_min     INTEGER;  -- minutes in DigitsCore, whole minutes
ALTER TABLE daily ADD COLUMN widget      INTEGER;  -- 1 if a DigitsCore widget is on the home screen
ALTER TABLE daily ADD COLUMN widget_taps INTEGER;  -- times the widget was tapped to open the app
