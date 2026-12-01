-- Published Bandra Terminus timetable snapshot for train 12903.
INSERT INTO stations (code, name)
VALUES ('BDTS', 'Bandra Terminus')
ON CONFLICT (code) DO NOTHING;

UPDATE trains
SET from_station = 'BDTS', distance_km = 1882
WHERE number = '12903' AND from_station = 'MMCT';
