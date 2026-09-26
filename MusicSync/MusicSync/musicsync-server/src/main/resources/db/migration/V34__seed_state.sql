-- Spells curation design Part 2 (owner-confirmed 2026-09-26): which
-- version of each committed seed file has been applied, so startup
-- seeders skip re-applying and rows don't churn. Shared by every later
-- content seeder (umbrella spec D12).
CREATE TABLE seed_state (
    seed_name varchar(64) PRIMARY KEY,
    version integer NOT NULL
);
