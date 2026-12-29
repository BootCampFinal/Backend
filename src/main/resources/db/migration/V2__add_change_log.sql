-- 원본: Docs의 07 데이터 4.6. 회의실, 이용자, 바꾼 것의 번호에는 외래 키를 걸지 않는다.
-- 지워져도 기록이 남아야 하고, 회의실을 지우면 변경 기록이 직접 지운다.

CREATE TABLE change_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    room_id     BIGINT       NOT NULL,
    user_id     BIGINT       NOT NULL,
    action      VARCHAR(10)  NOT NULL,
    target_type VARCHAR(10)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    target_name VARCHAR(200) NOT NULL,
    field       VARCHAR(30)  NULL,
    old_value   VARCHAR(500) NULL,
    new_value   VARCHAR(500) NULL,
    changed_at  DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    INDEX ix_change_logs_room (room_id, id),
    INDEX ix_change_logs_target (room_id, target_type, target_id, id),
    CONSTRAINT ck_change_action CHECK (action IN ('CREATE', 'UPDATE', 'MOVE', 'DELETE', 'UNDO')),
    CONSTRAINT ck_change_type CHECK (target_type IN ('ROOM', 'FOLDER', 'TAG', 'PLACE', 'PLAN_ITEM', 'STAY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
