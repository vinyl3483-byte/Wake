# Telefam backend deployment (Railway)

The backend is a Kotlin/Ktor service in this directory. The root `railway.json` selects `server/Dockerfile`; Railway builds only the standalone server Gradle project, not the Android app. The app and backend remain in the same Git repository.

## Deploy sequence

1. Create a Railway project and deploy this GitHub repository as a service. Set the service's **Root Directory** to `/` (repository root); `railway.json` points to the server Dockerfile.
2. Add a Railway PostgreSQL service. Reference its `DATABASE_URL` in the backend service as `DATABASE_URL=${{Postgres.DATABASE_URL}}` (use the actual Railway database service name).
3. Set the secrets listed below on the backend service before first deploy.
4. Run the SQL migrations once as the PostgreSQL database owner. From a local shell with `psql` installed and Railway DB credentials available, set `DATABASE_URL` and run `./server/migrate-db.sh`. `V1` creates the schema; `V2` grants the service's runtime roles to the database login. Do not run the schema as the unprivileged app role.
5. Deploy the backend. Railway health-checks `/healthz`. The API base URL is the HTTPS domain Railway assigns to the service.
6. Set the Android build's `TELEFAM_API_BASE_URL` to that HTTPS backend URL (currently `app/build.gradle.kts` defines this BuildConfig value as empty and does not yet consume `.env.example` for it). Rebuild the Android app after configuring it.

## Required backend variables

- `DATABASE_URL`: Railway PostgreSQL connection URL (`postgresql://...` is supported).
- `TELEFAM_JWT_SECRET`: random, stable secret of at least 32 characters. Rotating it invalidates existing JWTs.
- `TELEFAM_HMAC_PEPPER`: random, stable secret of at least 32 characters. Losing/changing it makes existing blind-indexed identifiers unmatchable.
- `TELEFAM_AT_REST_MASTER_KEY_HEX`: exactly 64 hex characters (32 bytes). Losing/changing it makes encrypted stored identifiers unreadable.
- `TELEFAM_ALLOWED_ORIGINS`: comma-separated browser origins, for example `https://telefam.company` (not the API URL unless that origin hosts a browser client).
- `TELEFAM_PUBLIC_BASE_URL`: public app/web base URL used in generated links.
- `TELEFAM_GOOGLE_CLIENT_ID`: required for Google sign-in; use the matching OAuth web client ID.
- Optional: `TELEFAM_JWT_ISSUER`, `TELEFAM_JWT_AUDIENCE`, `TELEFAM_REQUIRE_SIGNATURE`.

Never commit real values. Generate secrets securely, save them in a password manager, and keep them stable across deploys. Railway injects `PORT`; the service binds to `0.0.0.0` and reads it automatically.

## Local backend checks

Run from the repository root:

```sh
./gradlew -p server test
./gradlew -p server installDist
```

For local PostgreSQL setup, use `DATABASE_URL` and run `./server/migrate-db.sh` with `psql` installed. The application can fall back to in-memory storage when no database URL is supplied; that mode is only for local/test use and is not durable.
