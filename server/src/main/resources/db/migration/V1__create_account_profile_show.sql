-- V1: core schema for households, profiles, and the show catalog.
-- Never edit this file after it has run anywhere; add V2, V3, ... instead.

create table account (
    id          bigint generated always as identity primary key,
    name        text        not null,
    created_at  timestamptz not null default now()
);

-- Maturity ratings (US TV Parental Guidelines). Order lives in the Java enum,
-- the database only guarantees the value is one we know.
create table profile (
    id            bigint generated always as identity primary key,
    account_id    bigint      not null references account (id) on delete cascade,
    display_name  text        not null,
    profile_type  text        not null check (profile_type in ('ADULT', 'CHILD')),
    max_rating    text        check (max_rating in ('TV_Y', 'TV_Y7', 'TV_G', 'TV_PG', 'TV_14', 'TV_MA')),
    avatar_key    text        not null default 'default',
    created_at    timestamptz not null default now(),
    constraint profile_display_name_unique_per_account unique (account_id, display_name)
);

-- Postgres does not index foreign keys automatically.
create index profile_account_id_idx on profile (account_id);

create table show (
    id            bigint generated always as identity primary key,
    title         text not null unique,
    release_year  int  not null check (release_year between 1900 and 2100),
    genre         text not null,
    rating        text not null check (rating in ('TV_Y', 'TV_Y7', 'TV_G', 'TV_PG', 'TV_14', 'TV_MA')),
    description   text not null default ''
);

create index show_rating_idx on show (rating);

-- Shows a parent has hidden for a specific profile.
create table profile_hidden_show (
    profile_id  bigint      not null references profile (id) on delete cascade,
    show_id     bigint      not null references show (id) on delete cascade,
    created_at  timestamptz not null default now(),
    primary key (profile_id, show_id)
);

create index profile_hidden_show_show_id_idx on profile_hidden_show (show_id);
