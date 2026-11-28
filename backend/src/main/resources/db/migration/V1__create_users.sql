CREATE TABLE users
(
    id                 bigint PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    email              varchar(255) NOT NULL UNIQUE,
    password_hash      varchar(100) NOT NULL,
    first_name         varchar(100) NOT NULL,
    last_name          varchar(100) NOT NULL,
    role               varchar(10)  NOT NULL CHECK (role IN ('USER', 'ADMIN') ),
    status             varchar(10)  NOT NULL CHECK ( status IN ('ACTIVE', 'BLOCKED') ),
    preferred_language varchar(50),
    created_at         timestamptz  NOT NULL,
    updated_at         timestamptz  NOT NULL
);