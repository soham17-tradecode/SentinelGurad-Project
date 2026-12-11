# Sentinel Guard

**Secure API Gateway with Real-Time Threat Monitoring**

Sentinel Guard is a Java/Spring Boot microservices project designed to place a security-focused API gateway in front of backend services. It combines JWT-based access control, request routing, rate limiting and IP blocking with event-driven security monitoring and operational observability.

> **Project status:** This README documents the modules and Docker Compose configuration present in this repository archive. Review the configuration notes below before running the complete stack.

## Key capabilities

- **API gateway:** Central entry point for routing requests to the authentication and user services.
- **Authentication and authorization:** JWT-based authentication using RSA public/private key configuration.
- **Traffic protection:** Gateway-side rate limiting and IP-blocking components, with Redis used for supporting state.
- **Security event pipeline:** Kafka-based publication and consumption of security events.
- **Threat monitoring:** A dedicated service processes security events and persists monitoring/audit data in PostgreSQL.
- **Web console:** A Spring Boot + Thymeleaf application containing login, dashboard, audit-history, IP-management and security-event pages.
- **Observability:** Spring Boot Actuator/Prometheus metrics, Prometheus scraping and Grafana dashboards.
- **Load testing:** A Locust test module is provided for exercising the gateway.

## Architecture

```mermaid
flowchart TD
    Client[Client / Browser] --> Gateway[API Gateway :8080]
    Gateway --> Auth[Auth Service :8082]
    Gateway --> User[User Service :8083]
    Gateway --> Redis[(Redis)]
    Gateway --> Kafka[(Kafka)]
    Kafka --> Threat[Threat Monitoring Service :8084]
    Auth --> AuthDB[(PostgreSQL: sentinel_auth)]
    User --> UserDB[(PostgreSQL: sentinel_user)]
    Threat --> ThreatDB[(PostgreSQL: sentinel_threat_monitoring)]
    Prom[Prometheus :9090] --> Gateway
    Grafana[Grafana :3000] --> Prom
    Web[Thymeleaf Web App :8085] --> Gateway
    Web --> Threat
```

The `sentinel-guard-web` module is present in the repository, but it is **not currently declared as a service in the supplied `docker-compose.yml`**. Run it separately unless you add it to Compose.

## Technology stack

| Area | Technologies |
|---|---|
| Language / runtime | Java 21 |
| Backend | Spring Boot, Spring Security, Spring Cloud Gateway |
| Authentication | JWT, RSA key pair |
| Data stores | PostgreSQL 16, Redis 7 |
| Event streaming | Apache Kafka |
| Monitoring | Spring Boot Actuator, Micrometer Prometheus, Prometheus, Grafana |
| Web interface | Spring Boot MVC, Thymeleaf, HTML, CSS, JavaScript |
| Containers | Docker, Docker Compose |
| Load testing | Locust |
| Build | Maven |

## Repository layout

```text
Sentinel Guard/
├── api-gateway/                 # Gateway, routing, security controls and metrics
├── auth-service/                # Authentication, JWT and refresh-token handling
├── user-service/                # User-related REST API
├── threat-monitoring-service/   # Kafka consumer and security-event persistence
├── sentinel-guard-web/          # Thymeleaf web console
├── postgres/
│   └── init.sql                 # PostgreSQL database initialization
├── monitoring/
│   └── prometheus/
│       └── prometheus.yml       # Prometheus scrape configuration
├── load-test/
│   └── locustfile.py            # Locust load-test scenario
├── docker-compose.yml
└── README.md
```

## Prerequisites

Install the following before running the project:

- Java 21
- Docker Desktop (or Docker Engine) with the Docker Compose plugin
- Git
- Maven, if building/running individual services outside Docker

Check the installations:

```bash
java -version
docker --version
docker compose version
git --version
```

## Configuration and secrets

The root `docker-compose.yml` expects these variables:

| Variable | Purpose |
|---|---|
| `POSTGRES_PASSWORD` | PostgreSQL password used by the services |
| `AUDIT_INTERNAL_SECRET` | Shared secret for internal audit-related service communication |
| `APP_BOOTSTRAP_ADMIN_SECRET` | Secret used by the initial administrator setup flow |

Create a root `.env` file beside `docker-compose.yml`:

```dotenv
POSTGRES_PASSWORD=replace_with_a_strong_password
AUDIT_INTERNAL_SECRET=replace_with_a_long_random_secret
APP_BOOTSTRAP_ADMIN_SECRET=replace_with_a_different_long_random_secret
```

Use your own strong values. Do not commit `.env` files, passwords, tokens, private keys or production credentials. Keep private RSA keys out of public repositories. If a real secret or private key has already been pushed to a remote repository, rotate/revoke it and remove it from repository history as appropriate; deleting the file in a later commit alone does not invalidate an exposed secret.

The application modules also contain local-development configuration in their `src/main/resources/application.properties` files. Check those settings before running modules directly on your host.

## Run with Docker Compose

Run commands from the repository root (the directory containing `docker-compose.yml`).

### 1. Configure environment variables

Create the root `.env` file using the template above.

### 2. Start the infrastructure dependencies

```bash
docker compose up -d postgres redis kafka
```

### 3. Create the threat-monitoring database

The supplied `postgres/init.sql` initializes `sentinel_auth` and `sentinel_user`. The threat-monitoring service is configured to use a third database, `sentinel_threat_monitoring`. Create it before starting that service:

```bash
docker compose exec postgres psql -U postgres -c "CREATE DATABASE sentinel_threat_monitoring;"
```

If the database already exists, PostgreSQL will report that; do not create it again. PostgreSQL initialization scripts run automatically only when the data volume is first initialized.

### 4. Build and start the Compose services

```bash
docker compose up -d --build
```

This starts the services declared in the Compose file: PostgreSQL, Redis, Kafka, the gateway, authentication service, user service, threat-monitoring service, Prometheus and Grafana.

### 5. Check container status and logs

```bash
docker compose ps
docker compose logs -f api-gateway
docker compose logs -f auth-service
docker compose logs -f user-service
docker compose logs -f threat-monitoring-service
```

To stop the stack:

```bash
docker compose down
```

To stop the stack and also delete persisted database, Redis, Kafka, Prometheus and Grafana volumes:

```bash
docker compose down -v
```

**Warning:** `down -v` permanently removes the named data volumes. Use it only when you intentionally want to reset the stored data.

## Service endpoints and ports

The following host ports are mapped in the supplied `docker-compose.yml`:

| Component | Local address |
|---|---|
| API Gateway | `http://localhost:8080` |
| Authentication Service | `http://localhost:8082` |
| User Service | `http://localhost:8083` |
| Threat Monitoring Service | `http://localhost:8084` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |
| PostgreSQL | `localhost:5435` |
| Redis | `localhost:6382` |
| Kafka | `localhost:9092` |
| Locust (optional profile) | `http://localhost:8089` |
| Sentinel Guard Web (run separately) | `http://localhost:8085` |

The gateway exposes Actuator/Prometheus metrics at:

```text
http://localhost:8080/actuator/prometheus
```

The supplied Prometheus configuration scrapes the gateway at the internal Docker address `api-gateway:8080`.

## Run the web console separately

The `sentinel-guard-web` module uses Spring Boot and Thymeleaf. Its configured port is `8085`, and it uses the gateway at `http://localhost:8080` by default.

With the backend stack running, open a separate terminal:

```bash
cd sentinel-guard-web
```

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Then open:

```text
http://localhost:8085
```

If you change the gateway or threat-monitoring address, set the corresponding environment variables (`SENTINEL_GATEWAY_URL` and `THREAT_MONITORING_SERVICE_URL`) for the web application.

## Optional load testing with Locust

The Compose file defines Locust under the `loadtest` profile. Start it with:

```bash
docker compose --profile loadtest up -d locust
```

Open the Locust interface:

```text
http://localhost:8089
```

Use a controlled test environment. Start with a small number of users and a gradual ramp-up, and avoid running load tests against systems you do not own or have permission to test.

## Development and testing

Each backend module has its own Maven project. For example, to run tests for a module:

```bash
cd api-gateway
./mvnw test
```

On Windows, use `mvnw.cmd` instead of `./mvnw`. Repeat from the relevant module directory (`auth-service`, `user-service`, `threat-monitoring-service` or `sentinel-guard-web`).

The Dockerfiles currently build application JARs with tests skipped (`mvn clean package -DskipTests`). Run tests separately when validating changes.

## Troubleshooting notes

- **Missing environment-variable error:** Check that the root `.env` exists beside `docker-compose.yml` and contains all three required variables.
- **Database connection failure:** Confirm PostgreSQL is healthy and that the target database exists. The threat-monitoring database is not included in the supplied `postgres/init.sql`.
- **Service cannot reach another service:** From inside Compose, use the Docker service name and container port (for example, `postgres:5432`, `redis:6379`, `kafka:9092`), not the host-mapped port.
- **Port already in use:** Stop the process using the host port or change the corresponding port mapping in `docker-compose.yml`.
- **Web console does not start with Compose:** The web module is not currently included in the supplied Compose services; start it separately as described above.
- **Configuration changes do not take effect:** Rebuild the affected service with `docker compose up -d --build <service-name>`.

## Security notes

- Never publish real `.env` files or private RSA keys.
- Use distinct, strong secrets for database access and internal service authentication.
- Restrict management and monitoring endpoints appropriately before exposing the system outside a trusted development environment.
- Use TLS and secure network configuration for any non-local deployment.
- Review default credentials and access controls for infrastructure tools before deployment.

## License

No license file was identified in the supplied project archive. Add a `LICENSE` file before declaring the project open source.
