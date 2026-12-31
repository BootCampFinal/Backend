-- 원본: Docs의 07 데이터 3.3. 티켓에 보이는 값이고, 모두 정하지 않아도 된다.

ALTER TABLE rooms
    ADD COLUMN departure   VARCHAR(10) NULL AFTER end_date,
    ADD COLUMN destination VARCHAR(10) NULL AFTER departure,
    ADD COLUMN transport   VARCHAR(10) NULL AFTER destination,
    ADD CONSTRAINT ck_rooms_transport CHECK (transport IN ('PLANE', 'TRAIN', 'BUS', 'CAR', 'SHIP'));
