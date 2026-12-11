# cohort-10-java-17222-azan
Cohort 10 — JAVA Fullstack (JAVA+ReactJS) assignment for Azan Latif

## Configuration

### Backend (`backend`)
- `VITE_REACT_URL`: Allowed frontend origin for CORS (e.g. `http://localhost:5173` for the Vite dev server).
- `DB_USERNAME` / `DB_PASSWORD`: MySQL credentials (used when running outside the `local` profile).
- `JWT_SECRET`: Base64-encoded HMAC-SHA256 signing key (at least 256 bits / 32 bytes).
- `JWT_EXPIRATION_MS`: Optional token TTL in milliseconds (defaults to `86400000` / 24 hours).

### Frontend (`frontend`)
- `VITE_API_URL`: Backend base URL (e.g. `http://localhost:8080`).
