# Database migrations (Flyway)

Since MUSYNC-187 the schema is managed by **Flyway**, not by Hibernate.
Hibernate only checks that the entities match the database
(`spring.jpa.hibernate.ddl-auto=validate`) and refuses to start if they don't.

## Where things live

- Scripts: `musicsync-server/src/main/resources/db/migration/`
- `V1__baseline.sql` is prod's schema as of 2026-09-17 (taken with
  `pg_dump --schema-only --no-owner --no-privileges` from a Neon branch of prod).
  Prod never executed it; prod was *baselined* at version 1.
- Flyway runs automatically on application startup, in every profile, before
  Hibernate starts. Applied scripts are recorded in the `flyway_schema_history` table.

## Adding a schema change

1. Change the entity **and** add a new script in the same commit.
2. Name it `V<next number>__<snake_case_description>.sql`
   (two underscores), e.g. `V15__add_item_notes.sql`. One concern per script.
3. **Never edit a script that has been committed** — it may already have run
   somewhere, and Flyway rejects changed checksums. Fix mistakes with a new script.
4. Enum columns (`@Enumerated(EnumType.STRING)`) need a check constraint named
   `<table>_<column>_check` with exactly the enum's values:
   ```sql
   ALTER TABLE items ADD CONSTRAINT items_kind_check CHECK (kind IN ('A', 'B'));
   ```
   When an enum gains or loses a value, drop and recreate that constraint in a
   new script. `EnumCheckConstraintDriftTest` fails otherwise.
5. Global reference/seed data (e.g. SRD base armor) is a script too. Demo data
   stays in the Java seeders behind the `seed` profile.
6. Run `mvn -B test`. The migration tests in `org.wolvitor.migrations` run every
   script against a real PostgreSQL 16 in Docker and let Hibernate validate the
   result.

## Tests

- The normal `@DataJpaTest` suites run on H2 with Flyway switched off
  (`musicsync-server/src/test/resources/application.properties`); Hibernate
  builds their schema. H2 can't run the PostgreSQL scripts.
- `org.wolvitor.migrations.*` needs **Docker Desktop running** (Testcontainers
  starts a throwaway `postgres:16-alpine` container). Without Docker those tests
  are skipped, not failed — so run them with Docker before merging a migration.
  - `FlywayMigrationTest`: all scripts apply to an empty database, Hibernate validates.
  - `ProdBaselineUpgradeTest`: prod's path — existing V1 schema, no history table,
    baseline at 1, then every later script.
  - `EnumCheckConstraintDriftTest`: enum check constraints match the entities.
  - Data migrations get their own test that migrates to the version before the
    script (`MigrationTestSupport.flyway(db).target("N")`), inserts rows, migrates
    the rest and checks the result.

## Configuration (gitignored properties files)

`application.properties`, `application-prod.properties` (in
`musicsync-server/src/main/resources/`) and `config/application-local.properties`
are gitignored, so these lines must be set on every machine that builds the jar:

| File | Setting |
|---|---|
| `application.properties` | `spring.jpa.hibernate.ddl-auto=validate` |
| `application.properties` | `spring.flyway.baseline-on-migrate=true` |
| `application-prod.properties` | `spring.jpa.hibernate.ddl-auto=validate` |
| `application-prod.properties` | `spring.flyway.baseline-on-migrate=true` |
| `config/application-local.properties` | `spring.jpa.hibernate.ddl-auto=validate` |

`spring.flyway.locations` (`classpath:db/migration`), `baseline-version` (`1`)
and `clean-disabled` (`true`) are Spring Boot's defaults and need no entry.

**Footgun:** `baseline-on-migrate=true` makes Flyway silently mark *any*
non-empty database without a `flyway_schema_history` table as "already at V1".
That is what prod needs once; for any other database it skips V1 without
checking the schema. Before pointing the app at such a database, reset it (see
"Non-prod database" below).

## Before every deploy that contains a new script

1. In Neon, create a **branch of the prod project** (PostgreSQL 16).
2. Start the app locally (IntelliJ run config) against the branch:
   - `SPRING_PROFILES_ACTIVE=local`
   - `SPRING_DATASOURCE_URL` / `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` → the branch
   - `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`
   - `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` (only needed until prod has a history table)
   - **`MUSICSYNC_STARTUPSYNC_ENABLED=false`** — otherwise the startup music sync
     deletes every track that doesn't exist on your local disk.
3. Check the log: `Successfully applied N migrations` (or `Schema "public" is up to date`),
   no validation errors. Click through the affected pages.
4. Delete the branch.
5. Right before deploying, create a restore point of the prod database in
   Neon (see "Rollback").
6. Build and deploy (`deployscript.sh` → select the image in Render).

Never set `MUSICSYNC_STARTUPSYNC_ENABLED` on Render.

## Rollback

There are no undo scripts. After the item rework (MUSYNC-186, `V2`–`V13`)
redeploying the previous image alone does not work:

- `V2` changed the values of `catalog_items.category` and `rarity`, so the
  previous jar can't read `catalog_items` anymore (catalog, inventory and
  PotionCraft reads fail).
- The inventory routes changed (`docs/contracts/items-inventory-api.md`,
  section 7), so BE and FE are always deployed — and rolled back — together.

To roll back:

1. In Neon, restore prod to the restore point taken right before the deploy.
   Everything written after that point is lost.
2. In Render, select the previous image, and deploy the previous FE build at
   the same time.

During the deploy, Render runs the old and the new instance side by side for
a moment. As soon as the new instance's Flyway has migrated the database, the
old instance's catalog and inventory reads fail until it is stopped. Expect a
few errors in its log.

A script that adds a `SET NOT NULL` column (e.g. `V14`, `actions.name` and
`features.name`) has the same one-way problem in miniature: once it has run,
rolling back to code from before that column existed breaks every
action/feature create on the old jar (it never sends a value for the new
NOT NULL column), and Flyway Community has no scripted undo. If you need the
schema to tolerate the old code again, drop the constraint by hand before
rolling back:

```sql
ALTER TABLE actions ALTER COLUMN name DROP NOT NULL;
ALTER TABLE features ALTER COLUMN name DROP NOT NULL;
```

This only removes the constraint — it doesn't touch `V14`'s own script or
its checksum (never edit a committed script; see "Adding a schema change").

## Backups

```bash
pg_dump "<connection string>" -f backup.sql
```

Use `-f`. In Windows PowerShell, `>` writes UTF-16, which `psql` can't read.
Prod runs PostgreSQL 16, the non-prod project PostgreSQL 17 — `pg_dump` must be
at least the server's version.

## Non-prod database (first switch to Flyway)

The non-prod Neon database (profile `local`, PostgreSQL 17) was created by
`ddl-auto=create-drop`, so its schema is whatever Hibernate last left behind.
Before the first start with Flyway, reset it once so Flyway runs V1 onwards:

```sql
DROP SCHEMA public CASCADE;
CREATE SCHEMA public;
```

This deletes all non-prod data. Then start with the profiles `local,seed` and
check that `InventoryDataSeeder` and `PotionCraftDataSeeder` still run. If
Flyway logs a warning that the PostgreSQL version is newer than it was tested
with, that warning is harmless.
