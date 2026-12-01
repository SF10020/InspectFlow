-- =====================================================================
-- InspectFlow - Esquema inicial (PostgreSQL; compatible con H2 modo PG)
-- Todas las tablas sincronizables comparten las columnas:
--   id (UUID generado en el cliente), version (control optimista),
--   deleted (borrado lógico), created_at / updated_at (reloj del servidor),
--   client_updated_at (reloj del dispositivo, usado para resolver conflictos)
-- =====================================================================

CREATE TABLE users (
    id                UUID          PRIMARY KEY,
    full_name         VARCHAR(120)  NOT NULL,
    email             VARCHAR(160)  NOT NULL,
    password_hash     VARCHAR(100)  NOT NULL,
    role              VARCHAR(20)   NOT NULL,
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE categories (
    id                UUID          PRIMARY KEY,
    name              VARCHAR(80)   NOT NULL,
    description       VARCHAR(255),
    color             VARCHAR(9),
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    client_updated_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE TABLE locations (
    id                UUID          PRIMARY KEY,
    name              VARCHAR(120)  NOT NULL,
    address           VARCHAR(200),
    description       VARCHAR(255),
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    client_updated_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE TABLE inspection_templates (
    id                UUID          PRIMARY KEY,
    name              VARCHAR(120)  NOT NULL,
    description       VARCHAR(255),
    category_id       UUID          NOT NULL REFERENCES categories (id),
    estimated_minutes INTEGER       NOT NULL DEFAULT 10,
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    client_updated_at TIMESTAMP(6) WITH TIME ZONE
);

-- Preguntas / puntos de control de una plantilla (parte del agregado plantilla)
CREATE TABLE questions (
    id                UUID          PRIMARY KEY,
    template_id       UUID          NOT NULL REFERENCES inspection_templates (id),
    text              VARCHAR(255)  NOT NULL,
    position          INTEGER       NOT NULL,
    required          BOOLEAN       NOT NULL DEFAULT TRUE,
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE
);
CREATE INDEX ix_questions_template ON questions (template_id);

CREATE TABLE inspections (
    id                UUID          PRIMARY KEY,
    name              VARCHAR(150)  NOT NULL,
    template_id       UUID          NOT NULL REFERENCES inspection_templates (id),
    location_id       UUID          NOT NULL REFERENCES locations (id),
    assigned_to_id    UUID          NOT NULL REFERENCES users (id),
    created_by_id     UUID          NOT NULL REFERENCES users (id),
    scheduled_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    status            VARCHAR(20)   NOT NULL,
    progress          INTEGER       NOT NULL DEFAULT 0,
    compliance        INTEGER       NOT NULL DEFAULT 0,
    general_notes     VARCHAR(1000),
    started_at        TIMESTAMP(6) WITH TIME ZONE,
    completed_at      TIMESTAMP(6) WITH TIME ZONE,
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    client_updated_at TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_inspections_updated ON inspections (updated_at);
CREATE INDEX ix_inspections_assigned ON inspections (assigned_to_id);

-- Respuestas + observaciones por punto de control (parte del agregado inspección)
CREATE TABLE answers (
    id                UUID          PRIMARY KEY,
    inspection_id     UUID          NOT NULL REFERENCES inspections (id),
    question_id       UUID          NOT NULL REFERENCES questions (id),
    result            VARCHAR(20)   NOT NULL,
    observation       VARCHAR(500),
    answered_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_answer_question UNIQUE (inspection_id, question_id)
);

CREATE TABLE incidents (
    id                UUID          PRIMARY KEY,
    inspection_id     UUID          NOT NULL REFERENCES inspections (id),
    question_id       UUID          REFERENCES questions (id),
    description       VARCHAR(500)  NOT NULL,
    priority          VARCHAR(10)   NOT NULL,
    status            VARCHAR(15)   NOT NULL,
    created_by_id     UUID          NOT NULL REFERENCES users (id),
    deleted           BOOLEAN       NOT NULL DEFAULT FALSE,
    version           BIGINT        NOT NULL DEFAULT 1,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    client_updated_at TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_incidents_inspection ON incidents (inspection_id);
CREATE INDEX ix_incidents_updated ON incidents (updated_at);
