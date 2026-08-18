# Car Maintenance System (Multi-Access)

A Spring Boot REST API for managing vehicle maintenance with four access levels:
**Admin, Manager, Mechanic, Customer**. Authentication is stateless via JWT;
data is stored in an in-memory H2 database (seeded on startup).

## Stack

- Java 17, Spring Boot 3.3.5 (Maven)
- Spring Security + JWT access tokens with rotating refresh tokens (jjwt 0.12)
- Spring Data JPA + H2 (in-memory) for dev; PostgreSQL + Flyway for real deployments
- OpenPDF for invoice/quotation PDFs, Spring Mail for email, pluggable SMS/WhatsApp
- ZXing for QR labels and authenticator enrolment; TOTP two-factor implemented in-repo
- Installable PWA with an offline job sheet for the workshop floor
- springdoc-openapi — interactive API docs at `/swagger-ui.html`

## Running

```bash
mvn spring-boot:run
```

App starts on `http://localhost:10010`. On first boot it seeds one demo user per
role (see below), a sample vehicle, and a sample job.

H2 web console: `http://localhost:10010/h2-console`
(JDBC URL `jdbc:h2:mem:carmaintenance`, user `sa`, empty password).

Interactive API docs: `http://localhost:10010/swagger-ui.html` — sign in via
`POST /api/auth/login`, then click **Authorize** and paste the token.

### Tests

```bash
mvn test
```

The suite runs against the `test` profile (in-memory H2, email disabled, uploads
under `target/`). It pins the role matrix, the payment ledger, purchase-order
receiving, warranty/SLA on completion, and the auth lifecycle.

### Persistent database

H2 is in-memory and dropped on every restart. For a real database run with the
`postgres` profile:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/carmaintenance
export DB_USERNAME=carmaintenance
export DB_PASSWORD=...
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Flyway owns the schema there (`src/main/resources/db/migration`) and Hibernate
runs with `ddl-auto=validate`, so entity/schema drift fails at startup instead
of being applied silently. Every schema change ships as a new migration.

## Demo accounts

| Username   | Role     |
|------------|----------|
| `admin`    | ADMIN    |
| `manager`  | MANAGER  |
| `mechanic` | MECHANIC |
| `customer` | CUSTOMER |

**There is no built-in password.** On first startup a one-time password is
generated and printed to the console in a block you can't miss:

```
=============================================================
 A one-time password was generated for the demo accounts:

     8fK2mQ7xR4pL9vTnB1cD3wYz

 It is not stored in the source and will differ on the next
 boot. Each account must choose its own password at first
 sign-in. Set app.seed.password to pin it instead.
=============================================================
```

Each seeded account is flagged `mustChangePassword`, so the first sign-in lands
on the profile screen and the rest of the API stays closed until a real password
is chosen. Set `APP_SEED_PASSWORD` to pin one (useful for scripted demos), and
`APP_SEED_MUST_CHANGE_PASSWORD=false` to skip the gate.

## Auth

```bash
# Log in -> returns { token, refreshToken, expiresInSeconds, ... }
curl -X POST http://localhost:10010/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"customer","password":"<THE_ONE_TIME_PASSWORD>"}'

# Use the access token on every other call:
curl http://localhost:10010/api/vehicles -H "Authorization: Bearer <TOKEN>"

# When it expires, trade the refresh token for a new pair:
curl -X POST http://localhost:10010/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<REFRESH_TOKEN>"}'
```

Refresh tokens rotate on every use: the presented token is revoked and linked to
its replacement, so replaying an old one is detected and every session for that
user is cut.

Five consecutive bad passwords lock an account for 15 minutes (both configurable).
An admin can clear it with `POST /api/users/{id}/unlock`.

## Passwords

**Nobody ever sets someone else's password.** There are exactly two ways a
password comes into existence, and the account holder chooses it both times.

**1. Self-registration** — the user picks their own. Always a CUSTOMER; the
endpoint has no role field, so it cannot mint a privileged account.

```bash
curl -X POST http://localhost:10010/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"jane","email":"jane@example.com","password":"her-own-choice","fullName":"Jane Doe"}'
```

**2. Invitation** — an **Admin** creates the account with `POST /api/users`,
supplying no password at all. The account is stored with an unguessable
placeholder that authenticates nothing, and the new user is emailed a link to
choose their own:

```bash
curl -X POST http://localhost:10010/api/users \
  -H "Authorization: Bearer <ADMIN_TOKEN>" -H 'Content-Type: application/json' \
  -d '{"username":"mike","email":"mike@example.com","fullName":"Mike Mechanic","role":"MECHANIC"}'
```

The response is the created user — deliberately **not** a token, so the admin
doesn't walk away holding a session for an account they don't own. The invited
user lands on `/set-password?token=…`, where `GET /api/auth/token-info` tells the
screen whether it is an invitation or a reset before they type anything.

`POST /api/users/{id}/reset-password` works the same way: it invalidates the
current password immediately and emails a link. No temporary password is ever
generated or shown to an administrator.

Until a password is set, the account carries `mustChangePassword` and the
`PasswordChangeInterceptor` refuses every endpoint except `/api/auth/**` and
`GET /api/users/me`, returning `403` with `code: PASSWORD_CHANGE_REQUIRED`. The
flag is enforced server-side, so a client cannot skip it.

Minimum length is 8 characters, on every path.

## Access model

| Resource / action                     | Customer          | Mechanic              | Manager        | Admin |
|---------------------------------------|-------------------|-----------------------|----------------|-------|
| Register / view own vehicles          | ✅ own            | –                     | view all       | all   |
| Create maintenance request            | ✅ own vehicles   | –                     | ✅             | ✅    |
| View jobs                             | own vehicles' jobs| jobs assigned to them | all            | all   |
| Assign a mechanic to a job            | –                 | –                     | ✅             | ✅    |
| Update job status / notes / cost      | –                 | ✅ assigned jobs      | ✅ any         | ✅    |
| List mechanics                        | –                 | –                     | ✅             | ✅    |
| Manage users (list, create, enable)   | –                 | –                     | list only      | ✅    |
| Accept / decline a quotation          | ✅ own            | –                     | ✅ on behalf   | ✅    |
| Record a payment against an invoice   | –                 | –                     | ✅             | ✅    |
| Void a payment                        | –                 | –                     | –              | ✅    |
| Suppliers and purchase orders         | –                 | –                     | ✅             | ✅    |
| Attach files                          | own vehicles/jobs | assigned jobs, equipment | ✅          | ✅    |
| Read the audit trail                  | –                 | –                     | –              | ✅    |

Rules are enforced two ways: coarse role checks with `@PreAuthorize` on
controllers, and fine-grained ownership checks in the service layer
(e.g. a customer can only touch *their own* vehicles and jobs). Paged `/search`
endpoints force the caller's own facet onto the query, so page parameters can
never widen what a customer or mechanic sees.

`AuthorizationMatrixTest` pins this table.

## Endpoints

**Auth** — `/api/auth`
- `POST /register` — public, creates a CUSTOMER
- `POST /login` — returns `{ token, refreshToken, expiresInSeconds, username, fullName, roles, mustChangePassword }`
- `POST /refresh` — rotate the token pair
- `POST /logout` — revoke a refresh token
- `GET /token-info?token=` — describe a set-password link before the user types
- `POST /forgot-password` / `POST /reset-password` — emailed, single-use link; `reset-password`
  serves both account activation and password recovery
- `POST /change-password` — authenticated; revokes every session
- `POST /2fa/setup` / `/2fa/enable` / `/2fa/disable` — authenticator enrolment
- `POST /2fa/verify` — public; completes a sign-in held for a second factor

**Vehicles** — `/api/vehicles`
- `GET /` — list (scoped to caller)
- `GET /{id}` — one vehicle
- `POST /` — create (CUSTOMER/ADMIN)
- `PUT /{id}` — update (owner, or MANAGER/ADMIN)
- `DELETE /{id}` — delete (owner or ADMIN)

**Jobs** — `/api/jobs`
- `GET /` — list (scoped to caller)
- `GET /{id}` — one job
- `POST /` — create request (CUSTOMER/MANAGER/ADMIN)
- `PUT /{id}/assign` — assign mechanic (MANAGER/ADMIN)
- `PUT /{id}/status` — update status/notes/cost (assigned MECHANIC, or MANAGER/ADMIN)

**Users** — `/api/users`
- `GET /me` — caller's profile
- `GET /` — all users (ADMIN)
- `GET /mechanics` — mechanic roster (MANAGER/ADMIN)
- `POST /` — create user with any role (ADMIN)
- `PUT /{id}/enabled?value=true|false` — enable/disable (ADMIN)

## Configuration

`src/main/resources/application.yml`. For production, override the JWT secret
with the `APP_JWT_SECRET` environment variable (Base64-encoded 256-bit key) and
point the datasource at a real database.

## Job lifecycle

`REQUESTED` → `ASSIGNED` → `IN_PROGRESS` → `COMPLETED` (or `CANCELLED`).

The first transition into `COMPLETED` stamps `completedAt`, which fixes three
things at once: the turnaround time, the on-time verdict against the promised
due date, and the start of warranty cover — labour for the configured months and
mileage, each fitted part for its own period.

## Document lifecycle

Quotation `DRAFT` → `SENT` (emailed as a PDF) → `ACCEPTED` / `REJECTED` → `CONVERTED`.
Accepting a quotation that names a vehicle raises a work order immediately.

Invoice `UNPAID` → `PARTIALLY_PAID` → `PAID`, or `CANCELLED`. Status is derived
from the payment ledger rather than set directly, so it can never disagree with
the money recorded. An invoice with payments against it cannot be cancelled until
they are voided.

## Purchasing lifecycle

Purchase order `DRAFT` → `SENT` → `PARTIALLY_RECEIVED` → `RECEIVED`, or `CANCELLED`
from `DRAFT`/`SENT`. Receiving is the only way stock arrives from outside the
workshop, and it goes through the same `SparePartService` movement API as every
other change, so the inventory ledger stays complete.

## Full module map (API)

All endpoints are under `/api` and require a Bearer token unless noted. Role
gates are enforced with `@PreAuthorize` on controllers plus ownership checks in
services.

**Operations**
- Work Orders — `/jobs` (list/get/create; `/search` paged+filtered, `/{id}` edit,
  `/{id}/assign`, `/{id}/status`, `/{id}/parts`). Completing a work order stamps
  `completedAt`, fixes the SLA verdict against its due date, and starts warranty cover.
- Time Clock — `/time/clock-in`, `/clock-out`, `/current`, `/work-orders/{id}`, `/open` —
  measured labour. A technician can only be on one job at a time, so totals never
  double-count; completing a job bills the clocked hours when none were typed in.
- Inspections / job cards — `/inspections/templates`, `/inspections`, `/{id}/results`,
  `/{id}/complete`, `/{id}/quote` — a job card snapshots its template's checks, and
  everything flagged ATTENTION or FAIL turns into a priced quotation
- Service Packages — `/service-packages` (`/{id}/apply` to a work order, `/{id}/quote`) —
  named bundles of labour and parts
- Bookings — `/appointments` (`/{id}/confirm`, `/{id}/cancel`, `/capacity`) — confirming
  is the single point a request becomes a work order; capacity is derived from
  technician availability rather than a second calendar
- Maintenance Schedule — `/maintenance-schedules` (CRUD; `POST /run-due`) — preventive plans by time/mileage/run-hours; a daily job auto-generates due work orders
- Schedule Calendar — `/calendar?from=&to=` (work orders + availability, scoped to caller)
- Availability — `/availability` (technician shifts / time-off)
- Notifications — `/notifications` (`/unread-count`, `/{id}/read`, `/read-all`); auto-created on assignment & status changes
- Team Chat — `/chat/channels`, `/chat/channels/{id}/messages`; live over STOMP at `/ws`, topic `/topic/channels/{id}`

**Assets & Equipment**
- Vehicles — `/vehicles` (`/search` paged, `/{id}/history` full service logbook)
- Equipment — `/equipment`
- Spare Parts — `/spare-parts` (`/reorder`, `/{id}/stock` receive/issue/adjust, `/{id}/history`)
- Warranty — `/warranty/vehicles/{id}`, `/warranty/active`, `POST /warranty/claims` — labour and
  parts cover derived from completed work orders, never stored separately

**Purchasing**
- Suppliers — `/suppliers`
- Supplier Claims — `/supplier-claims` (`/{id}/submit`, `/{id}/settle`) — recovering the
  cost of a part that failed under warranty from the vendor that sold it
- Purchase Orders — `/purchase-orders` (`/from-reorder`, `/{id}/send`, `/{id}/receive`, `/{id}/cancel`)
  — receiving posts a RECEIVE inventory transaction, so purchased stock enters through
  the same audited path as every other movement

**Labels & scanning**
- `/labels/spare-parts/{id}.png`, `/labels/work-orders/{id}.png` — printable QR codes
- `/labels/scan/spare-part?code=` — resolve a scanned bin label back to the part

**Files**
- Attachments — `/attachments?ownerType=&ownerId=`, `POST` multipart, `/{id}/download` —
  photos and documents on work orders, vehicles, equipment, invoices and quotations

**Intelligence**
- Reports — `/reports/work-orders`, `/reports/inventory-valuation`, `/reports/revenue`
- Predictive Maintenance — `/predictive/alerts` (rule-based, from schedules + stock + equipment status)
- Equipment Timeline — `/timeline/equipment/{id}`, `/timeline/vehicle/{id}`
- Power BI feed — `/powerbi/work-orders`, `/powerbi/invoices` (flat JSON for BI tools)
- Charts — `/charts/work-orders-by-status`, `/charts/work-orders-by-priority`, `/charts/revenue-by-status`
- GPS Tracking — `/gps/pings` (device ingest), `/gps/vehicles/{id}/latest`, `/history`, `/gps/latest`
- Digital Twin — `/twin/readings` (ingest), `/twin/{assetType}/{assetId}/snapshot`, `/metrics/{metric}/history`
- Mobile Workflow — `/mobile/my-tasks`, `/mobile/summary`, `/mobile/tasks/{id}/status`

**Management**
- Quotations — `/quotations` (CRUD; `/{id}/status`, `/{id}/send`, `/{id}/pdf`,
  `/{id}/accept`, `/{id}/reject`) — accepting a quote that names a vehicle raises a
  work order automatically
- Invoices — `/invoices` (`/search` paged, `/generate` from work order, `/from-quotation/{id}`,
  `/{id}/pdf`, `/{id}/email`, `/{id}/payments`, `/{id}/pay`, `/{id}/cancel`)
- Payments — `/invoices/{id}/payments` — partial payments allowed; the ledger, not the
  status flag, is what the income figures are built from
- Performance Analysis — `/performance` — throughput, revenue, and delivery against
  promised dates (on-time rate, average turnaround, warranty claims)
- Currencies — `/exchange-rates` (`/currencies`) — dual pricing. Documents store the
  amount **and** the rate at issue, so historical totals never move when the rate does
  and reporting still adds up in one currency
- Fiscalisation — `/fiscal/receipts`, `/fiscal/invoices/{id}`, `/fiscal/retry-failed` —
  tax-compliance receipts through a pluggable device client
- Recurring billing — `/premium/run-billing` — one invoice per active subscription per
  month; re-running a billed month is a no-op rather than a double charge

**User Management**
- Branches — `/branches` (`/{id}/staff/{userId}`) — workshop locations for multi-site operations
- Audit Trail — `/audit` (paged/filtered), `/audit/{entityType}/{entityId}` — append-only,
  ADMIN only
- Technicians — `/technicians` (`/{userId}`, `/{userId}/profile`)
- Groups — `/groups` (members via `/{id}/members/{userId}`)
- Premium Maintenance — `/premium/plans`, `/premium/subscriptions`
- Client Reports — `/client-reports/me`, `/client-reports/{customerId}`
- Users / Managers — `/users` (`/me` GET+PUT, `/mechanics`, `/managers`, `/{id}/roles`,
  `/{id}/enabled`, `/{id}/reset-password`, `/{id}/resend-invitation`, `/{id}/unlock`).
  `POST /users` creates an account **without** a password and emails an invitation.

**General**
- Dashboards — `/dashboard/home` (role-aware), `/dashboard` (staff), `/dashboard/income` (staff)

## Configuration additions

| Setting | Env var | Purpose |
|---|---|---|
| `app.billing.labor-rate` | `APP_LABOR_RATE` | Hourly rate used when invoicing work orders |
| `app.billing.currency` | `APP_CURRENCY` | Currency printed on PDFs |
| `app.jwt.refresh-expiration-ms` | `APP_REFRESH_EXPIRATION_MS` | Refresh token lifetime (default 30 days) |
| `app.security.max-failed-logins` | `APP_MAX_FAILED_LOGINS` | Failures before lockout (default 5) |
| `app.security.lockout-minutes` | `APP_LOCKOUT_MINUTES` | Lockout duration (default 15) |
| `app.security.reset-token-minutes` | `APP_RESET_TOKEN_MINUTES` | Reset-link lifetime (default 30) |
| `app.security.invitation-days` | `APP_INVITATION_DAYS` | Invitation-link lifetime (default 7) |
| `app.seed.password` | `APP_SEED_PASSWORD` | Pin the demo password; unset ⇒ random per boot |
| `app.seed.must-change-password` | `APP_SEED_MUST_CHANGE_PASSWORD` | Force demo accounts to choose their own (default true) |
| `app.frontend.base-url` | `APP_FRONTEND_URL` | Used to build reset links in email |
| `app.warranty.labour-months` | `APP_WARRANTY_MONTHS` | Labour cover after completion (default 3) |
| `app.warranty.labour-mileage` | `APP_WARRANTY_MILEAGE` | Labour cover in km (default 5000) |
| `app.storage.path` | `APP_STORAGE_PATH` | Root directory for uploaded attachments |
| `app.mail.enabled` / `app.mail.from` | `APP_MAIL_ENABLED` / `APP_MAIL_FROM` | Outbound email |
| `spring.mail.host` | `SMTP_HOST` | SMTP server; **unset means email is logged, not sent** |
| `app.company.name` / `.address` / `.contact` | `APP_COMPANY_*` | Printed on invoice and quotation PDFs |
| `app.billing.supported-currencies` | `APP_SUPPORTED_CURRENCIES` | Currencies documents may be written in (default `USD,ZWL`) |
| `app.billing.subscription-term-days` | `APP_SUBSCRIPTION_TERM_DAYS` | Payment terms on a subscription invoice |
| `app.scheduling.working-minutes-per-day` | `APP_WORKING_MINUTES` | Bookable minutes per technician, for the capacity board |
| `app.security.rate-limit.*` | `APP_RATE_LIMIT_*` | Sliding-window throttle on the auth endpoints |
| `app.security.totp.require-for-admins` | `APP_TOTP_REQUIRE_FOR_ADMINS` | Refuse admin sign-in without two-factor |
| `app.fiscal.*` | `APP_FISCAL_*` | Fiscal device id and verification URL |
| `app.sms.*` | `APP_SMS_*` | SMS/WhatsApp gateway; **off by default** |

Team Chat requires `spring-boot-starter-websocket` (already in `pom.xml`).

### Email

Without `SMTP_HOST`, no `JavaMailSender` bean exists and `MailService` logs each
message instead of sending it — the app runs unchanged in development. Delivery is
always best-effort: a mail failure is logged and never fails the operation that
triggered it. Users can opt out per account (`PUT /api/users/me`).

### Scheduled work

- 02:00 daily — generate due preventive work orders
- 08:00 weekdays — email reminders for overdue invoices
- 03:30 daily — purge expired refresh and password-reset tokens
- 01:00 on the 1st — raise subscription invoices for the month
- every 15 minutes — retry fiscal submissions that failed while a device was down
- every 10 minutes — evict idle rate-limit windows

### Two-factor authentication

TOTP (RFC 6238) is implemented in `TotpService` rather than pulled in as a
dependency — the algorithm is small and stable, and this way the only code
touching the shared secret is in this repository. Enrolment returns the secret
once with a QR to scan; two-factor is only switched **on** after a code proves
the app holds it, so a half-finished enrolment can never lock anyone out.

At sign-in, a correct password with two-factor enrolled returns
`mfaRequired: true` and a short-lived `mfaToken` instead of a session. That token
is refused by `/api/auth/refresh`, so a half-finished sign-in cannot be traded up.

### Rate limiting

Per-account lockout stops someone grinding one password; it does nothing about
spraying one password across many usernames, or flooding a mailbox through the
reset endpoint. `RateLimitFilter` adds a per-caller sliding window over the
anonymous auth endpoints, returning `429` with `code: RATE_LIMITED`. State is
in-memory and therefore per-instance: behind several replicas this is a speed
bump, not a guarantee, and a shared store would be the next step.

### Offline use

The frontend is an installable PWA. The service worker caches the app shell and
API `GET` responses, so a mechanic in a bay with no signal can still open the app
and read their task list. Writes are deliberately **not** cached by the worker:
`src/offline.ts` queues them in `localStorage`, shows what is pending, and
replays them in order when the connection returns — a request the server actually
rejected is dropped rather than retried forever.

## Note on external integrations

Three things need something outside this system to be complete, and each is built
as a seam with a working local stand-in rather than a stub:

| Integration | Seam | Default |
|---|---|---|
| Fiscalisation | `FiscalDeviceClient` | `LocalFiscalDeviceClient` records receipts locally with deterministic numbering and a verification hash |
| SMS / WhatsApp | `SmsGateway` | `LoggingSmsGateway` writes messages to the log; `HttpSmsGateway` fits most providers from configuration alone |
| Email | `spring.mail.host` | Unset means `MailService` logs instead of sending |

Both gateway interfaces resolve by bean order with the stand-in ordered last, so
supplying a real implementation takes precedence with no further configuration.
Fiscalisation in particular is jurisdiction-specific and needs credentials and a
certified device; everything on this side of the seam — the durable receipt
record, retries, the verification code — is complete.

The same applies to GPS Tracking, Digital Twin and Power BI: each is the full
**server side** — real ingestion and query APIs, and flat BI feeds. Point actual
tracking hardware, telemetry sources or Power BI Desktop at these endpoints to
close the loop. Predictive Maintenance is a real rule engine over your live data.
