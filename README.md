<div align="center">

# ShopFlow

**An e-commerce backend built as six Spring Boot microservices**

[![CI](https://github.com/Ehab-dev77/shopflow/actions/workflows/ci.yml/badge.svg)](https://github.com/Ehab-dev77/shopflow/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2024.0-6DB33F?logo=spring&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7-DC382D?logo=redis&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3.13-FF6600?logo=rabbitmq&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
![Tests](https://img.shields.io/badge/tests-84%20passing-brightgreen)
![Coverage](https://img.shields.io/badge/coverage-80.3%25-brightgreen)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

[Architecture](#architecture) ·
[Tech stack](#tech-stack) ·
[Running it](#running-it) ·
[API walkthrough](#walking-through-the-api) ·
[Design decisions](#design-decisions) ·
[Known gaps](#known-gaps)

</div>

---

An e-commerce backend built as six Spring Boot microservices, with service discovery, an API
gateway, JWT authentication, Redis caching, event-driven notifications over RabbitMQ, and a
one-command Docker setup.

This is a learning project built to work through the problems that only appear once a system is
split into services: who issues tokens and who trusts them, what happens when one service is
down, and how to keep stock correct when two customers buy the last item at the same time. The
trade-offs are written down in [Design decisions](#design-decisions), including the ones I would
do differently in production.

---

## Architecture

```mermaid
flowchart TB
    client([Client])

    subgraph edge[" "]
        gw["api-gateway :8080<br/>routing · JWT verification · rate limiting"]
    end

    subgraph services[" "]
        auth["auth-service :8081<br/>users · tokens"]
        product["product-service :8082<br/>catalogue · stock"]
        order["order-service :8083<br/>orders"]
        notif["notification-service :8084<br/>notifications"]
    end

    subgraph infra[" "]
        eureka["discovery-service :8761<br/>Eureka registry"]
        pg[("PostgreSQL<br/>4 databases")]
        redis[("Redis<br/>cache")]
        mq{{"RabbitMQ<br/>shopflow.order"}}
    end

    client -->|HTTPS| gw
    gw --> auth
    gw --> product
    gw --> order
    gw --> notif

    order -->|"OpenFeign + circuit breaker"| product
    order -->|"publishes order.placed"| mq
    mq -->|"consumes"| notif

    auth --- pg
    product --- pg
    order --- pg
    notif --- pg
    product --- redis
    gw --- redis

    gw -.->|registers| eureka
    auth -.->|registers| eureka
    product -.->|registers| eureka
    order -.->|registers| eureka
    notif -.->|registers| eureka
```

| Service | Port | Responsibility |
|---|---|---|
| `discovery-service` | 8761 | Eureka registry; every service registers on start-up |
| `api-gateway` | 8080 | The only public entry point: routes by path, verifies the JWT once, rate limits per user |
| `auth-service` | 8081 | Owns the user table, hashes passwords with BCrypt, issues access tokens |
| `product-service` | 8082 | Catalogue, search, and the authoritative stock levels; reads cached in Redis |
| `order-service` | 8083 | Places orders, calls the catalogue over OpenFeign, publishes `order.placed` |
| `notification-service` | 8084 | Consumes `order.placed` and records a confirmation per order |
| `common-lib` | — | Shared JWT provider, event contracts, error shape, gateway header filter |

---

## Tech stack

**Core** — Java 21, Spring Boot 3.4, Spring Cloud 2024.0
**Data** — PostgreSQL 16, Spring Data JPA / Hibernate, Flyway migrations, Redis 7
**Messaging** — RabbitMQ 3.13 with a dead-letter queue
**Service mesh** — Netflix Eureka, Spring Cloud Gateway, OpenFeign, Resilience4j
**Security** — Spring Security, JJWT (HS256), BCrypt
**Testing** — JUnit 5, Mockito, AssertJ, Spring MockMvc, H2, JaCoCo
**Ops** — Docker multi-stage builds, Docker Compose, GitHub Actions

---

## Running it

### With Docker (recommended)

```bash
git clone https://github.com/Ehab-dev77/shopflow.git
cd shopflow
cp .env.example .env     # then change SHOPFLOW_JWT_SECRET
docker compose up --build
```

The first build takes a few minutes. Once the stack is healthy:

| What | Where |
|---|---|
| API | http://localhost:8080 |
| Eureka dashboard | http://localhost:8761 |
| RabbitMQ management | http://localhost:15672 (`shopflow` / `shopflow`) |
| Swagger — auth | http://localhost:8081/swagger-ui.html |
| Swagger — products | http://localhost:8082/swagger-ui.html |
| Swagger — orders | http://localhost:8083/swagger-ui.html |

The catalogue is seeded with ten products and one administrator
(`admin@shopflow.local` / `ChangeMe123!`) so the API is usable immediately.

### Locally without Docker

You need Java 21, Maven, and PostgreSQL, Redis and RabbitMQ running on their default ports.

```bash
psql -U postgres -f infra/init-databases.sql
mvn clean verify                                    # build and run every test
mvn -pl discovery-service spring-boot:run           # then the rest, in any order
```

### Tests

```bash
mvn verify                                          # all modules: 84 tests
mvn -pl order-service test                          # unit tests of one module
open order-service/target/site/jacoco/index.html    # coverage report
```

Unit tests (`*Test`) run under Surefire; integration tests (`*IT`) boot a Spring context against
in-memory H2 and run under Failsafe. JaCoCo instruments both runs and merges them, so the report
reflects the whole suite rather than only the unit tests.

| Module | Tests | Line coverage |
|---|---|---|
| `auth-service` | 14 | 92.8% |
| `product-service` | 23 | 91.0% |
| `api-gateway` | 12 | 82.7% |
| `notification-service` | 6 | 80.9% |
| `common-lib` | 12 | 71.6% |
| `order-service` | 17 | 68.5% |
| **Total** | **84** | **80.3%** |

One test needs a real Redis (`ProductCacheIT`) and skips itself when none is listening; CI starts
one as a service container. It exists because a cache serialization bug is invisible to an
in-memory cache — see [Design decisions](#design-decisions).

Every service has a test that boots its full application context, because unit tests pass
happily while the real wiring is broken — a missing bean or a typo in the route YAML would
otherwise only surface on deployment.

---

## Walking through the API

Everything below goes through the gateway on port 8080.

**1. Register, and keep the token**

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"ahmed@example.com","password":"SecurePass123","fullName":"Ahmed Ehab"}' \
  | jq -r .accessToken)
```

**2. Browse the catalogue** — public, no token needed

```bash
curl 'http://localhost:8080/api/products?category=laptops&page=0&size=5'
curl http://localhost:8080/api/products/LAPTOP-DELL-5420
```

**3. Place an order** — note that no price is sent; the server decides what it costs

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
        "items": [
          {"sku": "LAPTOP-DELL-5420", "quantity": 1},
          {"sku": "MOUSE-LOGI-MX3",   "quantity": 2}
        ],
        "shippingAddress": "12 Fouad Street, Alexandria"
      }'
```

```json
{
  "orderNumber": "SF-20261210-7F3A91",
  "status": "CONFIRMED",
  "totalAmount": 42200.00,
  "currency": "EGP",
  "items": [
    {"sku": "LAPTOP-DELL-5420", "productName": "Dell Latitude 5420", "quantity": 1,
     "unitPrice": 32500.00, "lineTotal": 32500.00},
    {"sku": "MOUSE-LOGI-MX3", "productName": "Logitech MX Master 3S", "quantity": 2,
     "unitPrice": 4850.00, "lineTotal": 9700.00}
  ],
  "cancellable": true
}
```

**4. Watch the event arrive** — the notification was produced by RabbitMQ, not by the order call

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/notifications
docker compose logs notification-service | tail -5
```

**5. Try to buy something out of stock** — `CHAIR-ERGO-01` is seeded with zero stock

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"items":[{"sku":"CHAIR-ERGO-01","quantity":1}],"shippingAddress":"Alexandria"}'
```

```json
{
  "status": 409,
  "error": "OUT_OF_STOCK",
  "message": "Only 0 item(s) of CHAIR-ERGO-01 available, 1 requested",
  "fieldErrors": {"sku": "CHAIR-ERGO-01", "requested": "1", "available": "0"}
}
```

**6. See the circuit breaker work**

```bash
docker compose stop product-service
curl -X POST http://localhost:8080/api/orders -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"sku":"PHONE-SAMS-A54","quantity":1}],"shippingAddress":"Alexandria"}'
# 503 CATALOGUE_UNAVAILABLE — the order is refused rather than accepted on a guess
curl http://localhost:8083/actuator/circuitbreakers
docker compose start product-service
```

---

## Design decisions

**The gateway verifies the token; the services trust its headers.**
`api-gateway` parses the JWT once and forwards `X-User-Id`, `X-User-Name` and `X-User-Roles`.
Downstream services rebuild the principal from those headers
(`GatewayHeaderAuthenticationFilter`) instead of parsing the token again. That keeps one copy of
the verification logic and keeps the per-request cost at the edge. It is only safe because the
gateway strips any `X-User-*` header that arrives from a client, and because the services are not
exposed outside the Docker network. **In production I would verify the token in each service as
well** — trusting the network is exactly the assumption that bites you when something is
misconfigured.

**Prices come from the catalogue, never from the request.**
`PlaceOrderRequest` carries only SKUs and quantities. `order-service` asks `product-service` what
each line costs and writes that price onto the order. A client cannot order a laptop for 1 EGP.
The price is then copied onto `order_items`, so a later catalogue change does not rewrite history.

**Stock is reserved under a row lock, in SKU order.**
`reserveStock` loads each product with `PESSIMISTIC_WRITE` inside one transaction, so two
concurrent orders for the last item are serialised instead of both succeeding. The lines are
sorted by SKU first: without a consistent lock order, two orders containing the same two products
in opposite order can deadlock. If one line is short, the whole transaction rolls back — an order
is never half-reserved. `ProductControllerIT.reservationIsAtomic` is the test for that.

**Duplicate SKUs in one basket are merged before the check.**
Two lines of 1 each would otherwise be checked separately against the stock level and could both
pass while together exceeding it.

**An unavailable catalogue fails the order.**
The Resilience4j fallback throws rather than returning an optimistic answer, because there is no
safe default for "is this in stock?". The customer gets a 503 that says to retry; the alternative
is overselling. The value of the breaker here is failing fast and not hammering a service that is
already struggling.

**The event is published after commit, not inside the transaction.**
Publishing inside would announce an order that a rollback then erases. `publishAfterCommit` hooks
into the transaction synchronisation instead. The remaining gap is honest: if the broker is down
after a successful commit, the order stands and the notification is lost. Fixing that properly
needs a transactional outbox, which is in [Known gaps](#known-gaps).

**The consumer is idempotent by database constraint.**
RabbitMQ delivers at least once, so `notifications.event_key` is `UNIQUE` and a repeat delivery
is skipped. Malformed events are rejected without requeue so they land in the dead-letter queue
instead of being redelivered forever.

**One database per service, one PostgreSQL instance.**
Each service owns its schema and migrations, and no service reads another's tables — that is the
boundary that matters. They share one instance only to keep the compose file small; in production
they would be separate.

**Flyway owns the schema; Hibernate only validates it.**
`ddl-auto: validate` means a mapping that has drifted from the migrations fails at start-up
rather than quietly corrupting data.

**Login does not reveal whether an email exists.**
An unknown email and a wrong password return the identical 401 body, so the endpoint cannot be
used to enumerate accounts. There is a test asserting the two responses match.

**The gateway's public routes are matched on method as well as path.**
`GET /api/products` is open to anyone while `POST /api/products` is not, and both are the same
path — a path-only rule made the whole catalogue require a token, which contradicted what
`product-service` itself allowed. Running the stack is what found it.

**The product cache names the type it stores.**
The generic JSON serializer, handed the application's own ObjectMapper, writes no type
information: the first read cached fine and every read after it came back as a `LinkedHashMap`
and failed with a `ClassCastException`. A record cannot be fixed by polymorphic typing either, so
the `products` cache uses a serializer bound to `ProductResponse`. No unit test could catch this
— the in-memory cache stores the object itself — so `ProductCacheIT` runs against a real Redis.

**Money is `BigDecimal` with an explicit scale, never `double`.**
Order totals are derived from the lines rather than accepted from the caller.

---

## Known gaps

Things I know are missing. They are listed because a project is more useful with an honest edge
than a pretended one.

- **No transactional outbox.** A broker outage after commit loses the notification.
- **No refresh tokens.** Access tokens last 30 minutes and then the user signs in again.
- **No payment step.** Orders go straight to `CONFIRMED`; there is no payment provider.
- **No distributed tracing.** Spring Cloud Sleuth / OpenTelemetry would make a cross-service
  request followable; today each service logs on its own.
- **Reservations are not timed out.** A cancelled order releases stock, but there is no job to
  reclaim stock from an order stuck in a failed state.
- **Tests use H2, not PostgreSQL.** Testcontainers would test against the real engine and the
  real migrations; H2 in PostgreSQL mode is a compromise that keeps CI fast. The migrations
  themselves have been run against PostgreSQL 16 by hand, but nothing stops them drifting.
- **Gateway rate limiting is per user or IP only**, with no per-endpoint tiers.

---

## Project layout

```
shopflow/
├── common-lib/                  JWT provider, event contracts, error shape, header filter
├── discovery-service/           Eureka server
├── api-gateway/                 routes, JWT filter, rate limiter
├── auth-service/                users, registration, login
├── product-service/             catalogue, stock, Redis cache
├── order-service/               orders, Feign client, circuit breaker, event publisher
├── notification-service/        RabbitMQ consumer
├── infra/init-databases.sql     creates the four databases
├── docker-compose.yml           full stack
└── .github/workflows/ci.yml     build, test, and build every image
```

Each service follows the same internal shape: `domain` (entities and repositories, where the
business rules live), `dto` (request and response records, kept separate from the entities),
`service` (orchestration), `web` (controllers and the exception handler), `config`.

---

## License

Released under the [MIT License](LICENSE).

## Author

**Ahmed Ehab Hassan** — [@Ehab-dev77](https://github.com/Ehab-dev77)
