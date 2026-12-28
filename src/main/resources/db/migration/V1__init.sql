-- 원본: Docs의 07 데이터 3장. 다른 기능의 번호를 담는 칸에는 외래 키를 걸지 않는다 (결정 0003).
-- folders, places, plan_items가 deletions를 가리키므로 deletions를 먼저 만든다.

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(255) NULL,
    password_hash VARCHAR(100) NULL,
    nickname      VARCHAR(10)  NOT NULL,
    created_at    DATETIME(3)  NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE social_accounts (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    provider         VARCHAR(10)  NOT NULL,
    provider_user_id VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_accounts_provider UNIQUE (provider, provider_user_id),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_social_provider CHECK (provider IN ('KAKAO', 'GOOGLE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE rooms (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(200) NULL,
    country     CHAR(2)      NOT NULL DEFAULT 'KR',
    start_date  DATE         NULL,
    end_date    DATE         NULL,
    link_role   VARCHAR(10)  NOT NULL DEFAULT 'VIEWER',
    version     BIGINT       NOT NULL DEFAULT 1,
    created_at  DATETIME(3)  NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    updated_at  DATETIME(3)  NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    CONSTRAINT ck_rooms_link_role CHECK (link_role IN ('EDITOR', 'VIEWER')),
    -- 둘 다 없거나, 둘 다 있고 시작일을 포함해 1~30일
    CONSTRAINT ck_rooms_period CHECK (
        (start_date IS NULL AND end_date IS NULL)
        OR (start_date IS NOT NULL AND end_date IS NOT NULL
            AND DATEDIFF(end_date, start_date) BETWEEN 0 AND 29)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE room_members (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    room_id   BIGINT      NOT NULL,
    user_id   BIGINT      NOT NULL,
    role      VARCHAR(10) NOT NULL,
    status    VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
    joined_at DATETIME(3) NOT NULL,
    ended_at  DATETIME(3) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_room_members_room_user UNIQUE (room_id, user_id),
    INDEX ix_room_members_user_status (user_id, status),
    CONSTRAINT fk_room_members_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE CASCADE,
    CONSTRAINT ck_member_role CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER')),
    CONSTRAINT ck_member_status CHECK (status IN ('ACTIVE', 'LEFT', 'REMOVED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE invites (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    room_id    BIGINT      NOT NULL,
    code       VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    CONSTRAINT uk_invites_code UNIQUE (code),
    INDEX ix_invites_room (room_id, id),
    CONSTRAINT fk_invites_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE edit_requests (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    room_id    BIGINT      NOT NULL,
    member_id  BIGINT      NOT NULL,
    status     VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(3) NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    decided_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    INDEX ix_edit_requests_room_status (room_id, status),
    CONSTRAINT fk_edit_requests_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE CASCADE,
    CONSTRAINT fk_edit_requests_member FOREIGN KEY (member_id) REFERENCES room_members (id) ON DELETE CASCADE,
    CONSTRAINT ck_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE deletions (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    room_id     BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    target_type VARCHAR(10) NOT NULL,
    target_id   BIGINT      NOT NULL,
    created_at  DATETIME(3) NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    undone_at   DATETIME(3) NULL,
    PRIMARY KEY (id),
    INDEX ix_deletions_room_user (room_id, user_id, id),
    CONSTRAINT ck_deletion_type CHECK (target_type IN ('PLACE', 'FOLDER', 'PLAN_ITEM', 'STAY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE folders (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    room_id     BIGINT      NOT NULL,
    name        VARCHAR(30) NOT NULL,
    is_default  BOOLEAN     NOT NULL DEFAULT 0,
    deletion_id BIGINT      NULL,
    created_at  DATETIME(3) NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    updated_at  DATETIME(3) NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    INDEX ix_folders_room_deletion (room_id, deletion_id),
    CONSTRAINT fk_folders_deletion FOREIGN KEY (deletion_id) REFERENCES deletions (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE tags (
    id      BIGINT      NOT NULL AUTO_INCREMENT,
    room_id BIGINT      NOT NULL,
    name    VARCHAR(10) NOT NULL,
    code    VARCHAR(10) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_tags_room_name UNIQUE (room_id, name),
    CONSTRAINT ck_tag_code CHECK (code IN ('SIGHT', 'FOOD', 'CAFE', 'SHOP', 'ETC', 'CUSTOM'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE public_places (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    source      VARCHAR(10)    NOT NULL,
    source_key  VARCHAR(60)    NOT NULL,
    name        VARCHAR(200)   NOT NULL,
    search_name VARCHAR(200)   NOT NULL,
    address     VARCHAR(255)   NULL,
    latitude    DECIMAL(10, 7) NOT NULL,
    longitude   DECIMAL(10, 7) NOT NULL,
    tag_code    VARCHAR(10)    NOT NULL DEFAULT 'ETC',
    is_open     BOOLEAN        NOT NULL DEFAULT 1,
    synced_at   DATETIME(3)    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_public_places_source UNIQUE (source, source_key),
    INDEX ix_public_places_search_name (search_name),
    CONSTRAINT ck_public_source CHECK (source IN ('STORE', 'TOUR'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE places (
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    room_id         BIGINT         NOT NULL,
    folder_id       BIGINT         NOT NULL,
    tag_id          BIGINT         NOT NULL,
    name            VARCHAR(200)   NOT NULL,
    address         VARCHAR(255)   NULL,
    latitude        DECIMAL(10, 7) NOT NULL,
    longitude       DECIMAL(10, 7) NOT NULL,
    description     VARCHAR(500)   NULL,
    source          VARCHAR(10)    NOT NULL,
    public_place_id BIGINT         NULL,
    created_by      BIGINT         NOT NULL,
    deletion_id     BIGINT         NULL,
    created_at      DATETIME(3)    NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    updated_at      DATETIME(3)    NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    INDEX ix_places_room_deletion (room_id, deletion_id),
    CONSTRAINT fk_places_folder FOREIGN KEY (folder_id) REFERENCES folders (id) ON DELETE CASCADE,
    CONSTRAINT fk_places_tag FOREIGN KEY (tag_id) REFERENCES tags (id) ON DELETE RESTRICT,
    CONSTRAINT fk_places_deletion FOREIGN KEY (deletion_id) REFERENCES deletions (id) ON DELETE CASCADE,
    CONSTRAINT ck_place_source CHECK (source IN ('PUBLIC', 'PIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE plan_items (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    room_id     BIGINT       NOT NULL,
    place_id    BIGINT       NOT NULL,
    day_number  INT          NULL,
    position    INT          NOT NULL,
    start_time  TIME         NULL,
    memo        VARCHAR(500) NULL,
    created_by  BIGINT       NOT NULL,
    deletion_id BIGINT       NULL,
    created_at  DATETIME(3)  NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    updated_at  DATETIME(3)  NOT NULL DEFAULT (UTC_TIMESTAMP(3)),
    PRIMARY KEY (id),
    INDEX ix_plan_items_room_day (room_id, deletion_id, day_number, position),
    CONSTRAINT fk_plan_items_place FOREIGN KEY (place_id) REFERENCES places (id) ON DELETE CASCADE,
    CONSTRAINT fk_plan_items_deletion FOREIGN KEY (deletion_id) REFERENCES deletions (id) ON DELETE CASCADE,
    -- 비어 있으면 날짜 미정 칸
    CONSTRAINT ck_item_day CHECK (day_number IS NULL OR day_number BETWEEN 1 AND 30)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE deletion_moved_places (
    deletion_id BIGINT NOT NULL,
    place_id    BIGINT NOT NULL,
    PRIMARY KEY (deletion_id, place_id),
    CONSTRAINT fk_moved_places_deletion FOREIGN KEY (deletion_id) REFERENCES deletions (id) ON DELETE CASCADE,
    CONSTRAINT fk_moved_places_place FOREIGN KEY (place_id) REFERENCES places (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 로그인 세션. Spring Session JDBC의 schema-mysql.sql과 같은 모양이다. 이름도 대문자 그대로 둔다.
CREATE TABLE SPRING_SESSION (
    PRIMARY_ID            CHAR(36)     NOT NULL,
    SESSION_ID            CHAR(36)     NOT NULL,
    CREATION_TIME         BIGINT       NOT NULL,
    LAST_ACCESS_TIME      BIGINT       NOT NULL,
    MAX_INACTIVE_INTERVAL INT          NOT NULL,
    EXPIRY_TIME           BIGINT       NOT NULL,
    PRINCIPAL_NAME        VARCHAR(100) NULL,
    CONSTRAINT SPRING_SESSION_PK PRIMARY KEY (PRIMARY_ID),
    UNIQUE INDEX SPRING_SESSION_IX1 (SESSION_ID),
    INDEX SPRING_SESSION_IX2 (EXPIRY_TIME),
    INDEX SPRING_SESSION_IX3 (PRINCIPAL_NAME)
) ENGINE = InnoDB ROW_FORMAT = DYNAMIC DEFAULT CHARSET = utf8mb4;

CREATE TABLE SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36)     NOT NULL,
    ATTRIBUTE_NAME     VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES    BLOB         NOT NULL,
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY (SESSION_PRIMARY_ID)
        REFERENCES SPRING_SESSION (PRIMARY_ID) ON DELETE CASCADE
) ENGINE = InnoDB ROW_FORMAT = DYNAMIC DEFAULT CHARSET = utf8mb4;
