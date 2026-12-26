# SettleCore — Payment Processing & Reconciliation Platform

A professional, industry-style payments backend built with **Java 21 + Spring Boot**, with a React dashboard.
Merchants create payment links, customers pay through a **simulated gateway** (no real money, no real
payment credentials), every rupee moves through a **double-entry ledger**, webhooks notify merchant systems
with signed, retried, replayable deliveries, and settlement files are **reconciled** against the ledger to
surface discrepancies.

Built as a portfolio/internship project that mirrors how real payment companies (Razorpay, Stripe, Cashfree)
structure their core systems — in a stack its author can explain line by line in an interview.

![Stack](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-green)
![React](https://img.shields.io/badge/React-18-blue) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)

## Demo login

| Role | Email | Password |
|---|---|---|
| Admin merchant | `demo@settlecore.dev` | `Demo@12345` |
| Viewer (read-only) | `viewer@settlecore.dev` | `Demo@12345` |

The database is seeded on first run with a demo merchant, 8 realistic payments (succeeded, failed,
partially refunded, pending checkout), ledger entries, webhook deliveries and an audit trail — the
dashboard looks alive immediately.

## Features

- **Merchant auth** — register/login with BCrypt-hashed passwords and JWT (7-day expiry); `admin`/`viewer`
  roles enforced on every write endpoint.
- **API keys** — created from the dashboard, **shown once**, stored only as SHA-256 hashes, usable via the
  `X-Api-Key` header for server-to-server calls.
- **Payments** — create payment orders/links; simulated checkout that can succeed or fail; a strict status
  state machine (`created → pending → succeeded/failed`, `succeeded → partially_refunded → refunded`)
  that rejects every illegal transition with `409`.
- **Idempotency** — `Idempotency-Key` header on payment creation: replaying the same key + payload returns
  the original payment (`idempotent_replay: true`); the same key with a different payload is rejected
  with `409 idempotency_conflict`. Backed by a unique DB constraint on `(merchant_id, idempotency_key)`.
- **Double-entry ledger** — every successful payment, fee (2%) and refund writes balanced debit/credit
  entries across `gateway_clearing`, `merchant_balance`, `fee_revenue` and `refund_clearing` accounts.
  Merchant balance is **derived from the ledger**, never stored as a mutable number. All amounts are
  **integer paise** — no floating-point money anywhere.
- **Refunds** — partial and full refunds with validation against the remaining refundable amount;
  over-refunds and refunds of failed/created payments are rejected.
- **Webhooks** — register endpoint URLs; `payment.succeeded`, `payment.failed` and `refund.created`
  events are delivered with an **HMAC-SHA256 signature** (`x-settlecore-signature`), recorded attempts,
  **retry with backoff** (5 attempts), graceful failure for unreachable URLs, and a **replay** action.
  A broken merchant endpoint can never break the payment flow.
- **Reconciliation** — paste or upload a settlement CSV (`reference,amount_paise`; sample in
  `docs/sample-settlement.csv`), matched against the ledger and reported as matched /
  amount-mismatched / missing-in-ledger / missing-in-settlement, with totals.
- **Dashboard** — overview stats (balance, volume, success rate), payments table with status filters,
  create-payment flow, payment detail with ledger entries + timeline, refund action, reconciliation page,
  webhooks page with delivery attempts, API key management, and an audit log page.
- **Audit log** — every key action recorded with actor and timestamp.
- **Validation & errors** — Bean Validation on all inputs; one consistent error shape:
  `{"error":{"code":"...","message":"..."}}`.
- **Tests** — JUnit 5 + MockMvc covering ledger balancing, idempotency replay/conflict, invalid state
  transitions, refund limits, reconciliation matching, webhook failure/replay, and role enforcement.

## Architecture

```mermaid
flowchart LR
    subgraph Client
        UI[React Dashboard<br/>Vite + TypeScript]
        API_CLIENT[Merchant server<br/>X-Api-Key]
    end
    subgraph Backend["Spring Boot API (Java 21)"]
        SEC[Spring Security<br/>JWT + API-key filter]
        CTRL[REST Controllers<br/>validation, error format]
        SVC[Services<br/>Ledger · Webhooks · Reconciliation · Audit]
        SM[Payment state machine]
    end
    DB[(PostgreSQL in Docker<br/>H2 embedded for local dev)]
    GW[Simulated gateway<br/>checkout success/failure]
    WH[Merchant webhook endpoints<br/>HMAC-signed, retried]

    UI -->|Bearer JWT| SEC
    API_CLIENT -->|X-Api-Key| SEC
    SEC --> CTRL --> SVC
    CTRL --> SM
    SVC --> DB
    CTRL --> GW
    SVC -->|signed POST + retries| WH
```

**Layering:** `controller` (HTTP, DTO validation, JSON views that never leak hashes/secrets) →
`service` (ledger, webhooks, reconciliation, audit — the business rules) →
`repository` (Spring Data JPA) → `domain` (entities + payment state machine).
Security is a stateless Spring Security filter chain with a custom filter accepting JWT or API keys.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3 (Web, Data JPA, Security, Validation), JJWT |
| Database | PostgreSQL 16 (Docker Compose) · H2 embedded file DB for zero-setup local dev/tests |
| Frontend | React 18, TypeScript, Vite |
| Tests | JUnit 5, Spring Boot Test, MockMvc |
| Tooling | Maven Wrapper (pinned Maven 3.9.9, no install needed), Docker + Docker Compose |

## Run it

### Option A — Docker Compose (app + PostgreSQL, one command)

```bash
docker compose up --build
# open http://localhost:4000  (dashboard + API on the same port)
```

### Option B — Windows, one file (no Maven install needed)

Prerequisites: **JDK 21** and **Node 20+**. Maven itself does **not** need to be
installed — the project ships the Maven Wrapper (`backend/mvnw.cmd`), which
downloads the pinned Maven 3.9.9 on first run.

Double-click **`run-windows.bat`** in the project root. It installs frontend
dependencies on first run, builds the dashboard, and starts the backend with
the dashboard served from the same port. When you see
`Started SettleCoreApplication`, open **http://localhost:4000** and log in with
the demo account above. Press Ctrl+C in that window to stop.

### Option C — Local dev (H2, no database setup)

Prerequisites: **JDK 21** for the backend (Maven comes via the wrapper);
**Node 20+** for the frontend.

```bash
# terminal 1 — backend on :4000
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run

# terminal 2 — frontend on :5173 (proxies /api to :4000)
npm install
npm run dev
# open http://localhost:5173
```

### Tests

```bash
cd backend && ./mvnw test   # JUnit: ledger, idempotency, refunds, reconciliation, webhooks, roles
npm run build               # frontend production build check
```

### Try the API by hand

```bash
# login as the demo merchant
TOKEN=$(curl -s localhost:4000/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"demo@settlecore.dev","password":"Demo@12345"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')

# create a payment (idempotent)
curl -s localhost:4000/api/payments -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-1042-attempt-1' \
  -d '{"amount_paise":499900,"description":"Order #1042","customer_email":"priya@example.com"}'
```

## API overview

Full spec: [`docs/openapi.yaml`](docs/openapi.yaml). All amounts are integer **paise**.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Health check |
| POST | `/api/auth/register` · `/api/auth/login` | Merchant auth (JWT) |
| GET | `/api/me` · `/api/overview` | Profile + derived balance; volume/success-rate stats |
| POST/GET | `/api/api-keys` | Create (shown once, hashed) / list API keys |
| POST | `/api/payments` | Create payment — send `Idempotency-Key` |
| GET | `/api/payments?status=` | List payments with status filter |
| GET | `/api/payments/{id}` | Detail: ledger entries, refunds, timeline |
| POST | `/api/payments/{id}/checkout` | Simulated checkout `{outcome: success\|failure}` |
| POST | `/api/payments/{id}/refunds` | Partial/full refund |
| GET | `/api/ledger` | Ledger entries + derived balance |
| POST/GET | `/api/webhooks` | Register endpoint / list events + delivery attempts |
| POST | `/api/webhooks/events/{id}/replay` | Replay a webhook event |
| POST | `/api/reconciliation` | Reconcile settlement CSV `{csv}` |
| GET | `/api/audit-logs` | Audit trail |

## Key design decisions (and why)

1. **Integer paise, never floats.** `0.1 + 0.2 != 0.3` in floating point; money bugs from rounding are a
   classic interview trap. Every amount is a `long` of paise end-to-end (DB, API, ledger).
2. **Double-entry ledger, derived balance.** A payment of ₹1,000 writes: debit `gateway_clearing` 100000,
   credit `merchant_balance` 98000, credit `fee_revenue` 2000. Debits always equal credits (asserted in
   code and tests), so money can never silently appear or vanish, and the balance is a `SUM` over the
   ledger — auditable forever. This is how real fintechs model money.
3. **Idempotency keys.** Networks retry; payments must not duplicate. The client sends an
   `Idempotency-Key`; the server stores it with a hash of the payload under a unique constraint.
   Same key + same payload → original response. Same key + different payload → `409`. This is exactly
   Stripe's model.
4. **Strict state machine.** Payment status transitions are an explicit allow-list in one enum.
   `failed → succeeded` or refunding a `created` payment is impossible by construction, not by scattered
   `if` checks.
5. **Webhooks as a reliability problem.** Events are persisted first, delivered asynchronously with
   HMAC signatures (so merchants can verify authenticity), retried with backoff, every attempt recorded,
   and replayable from the dashboard. Delivery failure never rolls back a payment.
6. **Reconciliation as a first-class feature.** Gateways settle in batches; the settlement file and your
   ledger *will* disagree sometimes. Matching by reference + amount and categorising the four discrepancy
   types is the daily reality of payments operations.
7. **Secrets are hashed, shown once.** Passwords use BCrypt; API keys use SHA-256 (they're high-entropy
   random tokens, so a fast hash is fine and lookup stays O(1)). Neither is ever returned by the API again.
8. **H2 locally, PostgreSQL in Docker.** Zero-setup dev and fast tests, production-grade database when
   deployed — same JPA code, switched by one environment variable.

## Résumé bullet points

- Built **SettleCore**, a payment processing & reconciliation platform (Java 21, Spring Boot, Spring
  Security/JWT, Spring Data JPA, PostgreSQL, React) simulating a payment gateway end-to-end: payment
  links, checkout, refunds, merchant dashboard and audit logging.
- Implemented a **double-entry ledger** with integer-paise accounting; merchant balances are derived from
  balanced debit/credit entries, with automated tests asserting debits always equal credits.
- Added **Stripe-style idempotency keys** (unique DB constraint + payload hashing) so retried payment
  requests can never create duplicates, and a strict payment **state machine** rejecting illegal transitions.
- Built a **webhook delivery system** with HMAC-SHA256 signing, persisted events, exponential-backoff
  retries, delivery-attempt tracking and manual replay.
- Implemented **settlement reconciliation** matching CSV settlement files against the ledger and reporting
  matched, missing and amount-mismatched transactions.
- Wrote **JUnit/MockMvc tests** covering ledger balancing, idempotency conflicts, refund limits, webhook
  failure/replay and role-based access control; containerised the full stack with Docker Compose.

## Interview talking points

- **"Why integer paise?"** Floating point can't represent most decimal fractions exactly; over millions of
  transactions rounding drift becomes real money. Integers are exact; convert only at display time.
- **"How does your ledger work?"** Every money movement is a set of balanced debit/credit lines in one
  transaction. Balance = `SUM(credit - debit)` for the merchant account. If debits ≠ credits, the write
  is rejected — money is conserved by construction.
- **"What if the client retries a payment request?"** Idempotency-Key: first request creates the payment
  and stores key + payload hash; a retry returns the stored payment instead of creating a second charge.
  Same key, different amount → 409, because that signals a client bug.
- **"What if a merchant's webhook endpoint is down?"** The event is already persisted; delivery retries
  with backoff (5 attempts), each attempt is recorded with status/error, and the merchant can replay from
  the dashboard. The payment itself is unaffected — webhooks are notifications, not part of the transaction.
- **"How do you verify webhook authenticity?"** HMAC-SHA256 over the raw payload with a per-endpoint
  secret, sent as `x-settlecore-signature`. The merchant recomputes and compares in constant time.
- **"How is reconciliation done?"** Parse the settlement CSV, index ledger payments by reference, then
  classify each row: matched, amount-mismatched, in-settlement-not-ledger, in-ledger-not-settlement.
  Those four buckets are what an ops team actually investigates.
- **"How do you stop a viewer from creating payments?"** Roles are claims in the JWT (or resolved from the
  API key), and every write endpoint checks `admin` server-side — the UI hiding buttons is not security.
- **"What would you do at scale?"** Move webhook delivery and reconciliation to a queue (Kafka/SQS) with
  worker services, add DB indexes/partitioning on ledger entries, use Redis for idempotency-key lookups,
  add rate limiting per API key, and split checkout into its own service. The current design keeps those
  seams clean (services are already separate).

## Project structure

```
settlecore/
├── backend/                 # Java 21 / Spring Boot
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/settlecore/
│       │   ├── controller/  # REST API, JSON views, error handling
│       │   ├── service/     # Ledger, webhooks, reconciliation, audit
│       │   ├── domain/      # JPA entities + payment state machine
│       │   ├── repository/  # Spring Data JPA repositories
│       │   ├── security/    # JWT service, auth filter (JWT + API keys)
│       │   └── config/      # Security config, demo seed data
│       └── test/java/       # JUnit 5 + MockMvc tests
├── client/                  # React + TypeScript dashboard (Vite)
├── docs/
│   ├── openapi.yaml         # API specification
│   └── sample-settlement.csv
├── Dockerfile               # frontend build → backend jar → slim JRE runtime
└── docker-compose.yml       # app + PostgreSQL
```

## Limitations & v2 ideas

- Simulated gateway only — no real PSP integration (by design; the checkout outcome is chosen explicitly).
- Webhook retries run in-process on a scheduler; at scale they'd move to a durable queue.
- No pagination on list endpoints yet (capped at 100–200 rows), no rate limiting, no email verification.
- v2: Kafka-based event pipeline, Redis idempotency store, payout/settlement batches, dispute/chargeback
  flow, merchant onboarding KYC states, and a Webhook Flight Recorder module for debugging deliveries.
