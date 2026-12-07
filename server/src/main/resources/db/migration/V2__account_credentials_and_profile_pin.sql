-- V2: login credentials for households, and an optional PIN for profiles.
--
-- Columns are nullable on purpose: V2 can run against a database that already has
-- accounts, and adding a NOT NULL column would fail on those rows. An account with
-- no email/password simply can't log in. A later migration could backfill and
-- tighten these to NOT NULL.

alter table account add column email text;
alter table account add column password_hash text;

-- One account per email, ignoring case (Maria@Example.com = maria@example.com).
create unique index account_email_unique on account (lower(email));

-- Adult profiles can be PIN-protected, so a child can't just pick a parent's profile.
alter table profile add column pin_hash text;
