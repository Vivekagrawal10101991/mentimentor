# Mentor Marketplace - Spring Boot Skeleton

Spring Boot backend scaffold for a mentor marketplace platform.

## Tech Stack

- Spring Boot
- PostgreSQL
- Redis
- JWT-ready security configuration

## Architecture

- Layered module structure: `controller`, `service`, `repository`
- Base package: `com.mentormarketplace`
- Global REST exception handling
- Centralized logging configuration

## Run the whole site locally

**In the browser, nothing to install:** on GitHub, choose **Code > Codespaces > Create codespace on main**. The site builds and opens by itself; if it does not, open the **Ports** tab and click the globe next to 5173. Stop the codespace when finished, because running time counts against your GitHub allowance.

**On your computer** (needs Docker Desktop). The first start takes several minutes.

```bash
docker compose -f docker-compose.local.yml up --build
```

- Site: http://localhost:5173
- Admin: http://localhost:5173/admin/login (`localadmin` / `localadmin123`)
- Log in with any made-up phone number. The code appears in the terminal on the line containing `OTP (dev log)`.

Payments are simulated, and no emails or SMS are sent. Stop with Ctrl+C. To erase the local data as well, run `docker compose -f docker-compose.local.yml down -v`.

## Run the parts separately (for development)

1. Set environment variables as needed (see `.env.example`):
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
   - `REDIS_HOST`, `REDIS_PORT`
   - `JWT_SECRET`, `JWT_ISSUER`
2. Optional local Postgres + Redis (published host ports):

```bash
docker compose -f docker-compose.dev.yml up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=docker
```

3. Or start the API against a local Postgres on `5432`:

```bash
./mvnw spring-boot:run
```

Frontend (Vite): see `mentor-marketplace-web/`.

## Production deployment

Full stack (Nginx + frontend + backend + Postgres + Redis) is documented in [DEPLOYMENT.md](DEPLOYMENT.md).
