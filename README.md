# Drivio Ride

Drivio Ride is a modular-monolith platform for urban mobility. The initial MVP
focuses on passenger and driver journeys, with business capabilities kept in
independent modules so they can evolve without premature service distribution.

## Repository

- `backend/drivio-core`: Java 21 and Spring Boot backend.
- `frontend`: frontend applications, planned after the backend is complete.
- `infra`: infrastructure assets.
- `docs`: product, architecture, security, delivery decisions, and the planning
  source document.

## Run the backend locally

Start PostgreSQL from the backend project directory:

```powershell
cd backend/drivio-core
docker compose up -d postgres redis
./mvnw.cmd test
```

The Compose credentials are for local development only. Set a strong
`REDIS_PASSWORD` outside a personal workstation; do not reuse development
credentials in staging or production. Inject application secrets through the
deployment environment or a secret manager. Redis must be available for the
driver location endpoints; PostgreSQL-backed features do not use Redis as their
source of truth.

## Delivery

The backend CI runs the Maven verification lifecycle against PostgreSQL on pull
requests targeting `develop` or `main`. See [docs/05-delivery-and-quality.md](docs/05-delivery-and-quality.md)
for Gitflow, commit conventions, and the definition of done.

## Documentation

Start at [docs/README.md](docs/README.md) for the product and architecture
baseline extracted from the project planning document.
