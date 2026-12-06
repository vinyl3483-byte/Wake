# Telefam backend deployment (Railway)

The backend is a Kotlin/Ktor service in this directory. The root `railway.json` selects `server/Dockerfile`; Railway builds only the standalone server Gradle project, not the Android app. The app and backend remain in the same Git repository. The deployed service is `Wake-Backend` in Railway project `exciting-consideration`.

## Deploy sequence

1. The Railway service is connected to `vinyl3483-byte/Wake` on `main`. The repository root is its build context; Railway uses `server/Dockerfile`.
2. The `Postgres` service is the backend database, and `DATABASE_URL` on `Wake-Backend` references `${{Postgres.DATABASE_URL}}`.
3. The `V1` and `V2` SQL migrations have been applied to PostgreSQL as its database owner. `V1` creates the schema; `V2` grants the service runtime roles to the database login.
4. Railway health-checks `/healthz`. The current API base URL is `https://wake-backend-production-1d2b9ba8.up.railway.app`.
5. Build the Android app with that API URL. Gradle reads `TELEFAM_API_BASE_URL`, `TELEFAM_GOOGLE_WEB_CLIENT_ID`, and `TELEFAM_CERT_PIN_SHA256` from environment variables or same-named `-P` properties. For example:

   ```sh
   TELEFAM_API_BASE_URL=https://wake-backend-production-1d2b9ba8.up.railway.app ./gradlew :app:assembleDebug
   ```

   Google sign-in also requires the matching web OAuth client ID in both the app build (`TELEFAM_GOOGLE_WEB_CLIENT_ID`) and Railway backend (`TELEFAM_GOOGLE_CLIENT_ID`). The backend now rejects Google tokens until its audience is explicitly configured.

## Required backend variables

- `DATABASE_URL`: Railway PostgreSQL connection URL (`postgresql://...` is supported).
- `TELEFAM_JWT_SECRET`: random, stable secret of at least 32 characters. Rotating it invalidates existing JWTs.
- `TELEFAM_HMAC_PEPPER`: random, stable secret of at least 32 characters. Losing/changing it makes existing blind-indexed identifiers unmatchable.
- `TELEFAM_AT_REST_MASTER_KEY_HEX`: exactly 64 hex characters (32 bytes). Losing/changing it makes encrypted stored identifiers unreadable.
- `TELEFAM_ALLOWED_ORIGINS`: comma-separated browser origins, for example `https://telefam.company` (not the API URL unless that origin hosts a browser client).
- `TELEFAM_PUBLIC_BASE_URL`: public app/web base URL used in generated links.
- `TELEFAM_GOOGLE_CLIENT_ID`: required for Google sign-in; use the same OAuth web client ID as `TELEFAM_GOOGLE_WEB_CLIENT_ID` in the Android build.
- Optional: `TELEFAM_JWT_ISSUER`, `TELEFAM_JWT_AUDIENCE`, `TELEFAM_REQUIRE_SIGNATURE`.

Never commit real values. Generate secrets securely, save them in a password manager, and keep them stable across deploys. Railway injects `PORT`; the service binds to `0.0.0.0` and reads it automatically.

## Local backend checks

Run from the repository root:

```sh
./gradlew -p server test
./gradlew -p server installDist
```

For local PostgreSQL setup, use `DATABASE_URL` and run `./server/migrate-db.sh` with `psql` installed. The application can fall back to in-memory storage when no database URL is supplied; that mode is only for local/test use and is not durable.
