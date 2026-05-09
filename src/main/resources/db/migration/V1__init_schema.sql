-- Users
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64)   NOT NULL UNIQUE,
    password_hash VARCHAR(120)  NOT NULL,
    role          VARCHAR(16)   NOT NULL,
    total_score   INTEGER       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role  CHECK (role IN ('USER','ADMIN')),
    CONSTRAINT chk_users_score CHECK (total_score >= 0)
);

-- Тренажёры (учебные курсы)
CREATE TABLE trainers (
    id           BIGSERIAL PRIMARY KEY,
    slug         VARCHAR(64)  NOT NULL UNIQUE,
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    position     INTEGER      NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Задания (3 типа)
CREATE TABLE tasks (
    id                     BIGSERIAL PRIMARY KEY,
    trainer_id             BIGINT       NOT NULL REFERENCES trainers(id) ON DELETE CASCADE,
    type                   VARCHAR(16)  NOT NULL,
    title                  VARCHAR(255) NOT NULL,
    statement              TEXT         NOT NULL,
    points                 INTEGER      NOT NULL DEFAULT 10,
    position               INTEGER      NOT NULL DEFAULT 0,
    -- для OPEN: эталонный ответ для автопроверки (если NULL → задание уходит на ручную проверку)
    expected_open_answer   TEXT,
    -- для BUG_HUNT: список ожидаемых маркеров ошибок
    expected_markers       TEXT[],
    -- штраф за каждый ложный найденный маркер (0..1), применяется к BUG_HUNT
    bug_penalty            NUMERIC(3,2) NOT NULL DEFAULT 0.25,
    CONSTRAINT chk_tasks_type   CHECK (type IN ('TEST','BUG_HUNT','OPEN')),
    CONSTRAINT chk_tasks_points CHECK (points > 0 AND points <= 1000),
    CONSTRAINT chk_tasks_penalty CHECK (bug_penalty >= 0 AND bug_penalty <= 1)
);

-- Варианты ответа для TEST
CREATE TABLE task_options (
    id          BIGSERIAL PRIMARY KEY,
    task_id     BIGINT       NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    label       TEXT         NOT NULL,
    is_correct  BOOLEAN      NOT NULL DEFAULT FALSE,
    position    INTEGER      NOT NULL DEFAULT 0
);

-- Попытки пользователя
CREATE TABLE attempts (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users(id),
    task_id       BIGINT       NOT NULL REFERENCES tasks(id),
    status        VARCHAR(16)  NOT NULL,
    score         INTEGER      NOT NULL DEFAULT 0,
    -- Полезная нагрузка ответа: JSONB, форма зависит от типа задания
    --   TEST:     {"selectedOptionIds": [1,3]}
    --   BUG_HUNT: {"foundMarkers": ["wrong_join","missing_where"]}
    --   OPEN:     {"text": "..."}
    payload       JSONB        NOT NULL,
    feedback      TEXT,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    evaluated_at  TIMESTAMPTZ,
    CONSTRAINT chk_attempts_status CHECK (status IN ('CORRECT','INCORRECT','PARTIAL','PENDING_REVIEW')),
    CONSTRAINT chk_attempts_score  CHECK (score >= 0)
);

-- Прогресс по каждому заданию (best score)
CREATE TABLE user_task_progress (
    user_id          BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id          BIGINT       NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    best_score       INTEGER      NOT NULL DEFAULT 0,
    best_attempt_id  BIGINT       REFERENCES attempts(id),
    attempts_count   INTEGER      NOT NULL DEFAULT 0,
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, task_id),
    CONSTRAINT chk_progress_best CHECK (best_score >= 0)
);
