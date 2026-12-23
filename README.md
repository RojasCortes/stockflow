# StockFlow

Inventory and sales management for small and medium businesses that currently track stock by hand.

**[Live demo](https://stockflow-1uk4.onrender.com)**: choose "Enter with the demo account" on the sign-in page. It runs on a free server that sleeps when idle, so the first visit can take a minute or two. The sample data is restored on every start.

![Dashboard with revenue, sales, low stock and recent activity](docs/images/dashboard.png)

## Features

- **Dashboard:** revenue, gross profit, sales and average sale for the last 7, 30 or 90 days, compared with the days before; best-selling products, top categories, low-stock alerts and recent activity.
- **Sales:** several products per sale, with totals calculated by the server. Administrators can cancel a sale, which returns its units to stock.
- **Inventory:** stock in, stock out and adjustments after a count, with a full history of who changed what.
- **Products and categories:** search, filters, minimum stock levels and deactivation.
- **Customers:** contact details, search and purchase history.
- **Users:** administrators and employees with different permissions.
- English and Spanish, light and dark themes, and layouts for phones.

| New sale | Products, dark theme | Inventory on a phone |
|---|---|---|
| ![New sale form](docs/images/new-sale.png) | ![Product list](docs/images/products-dark.png) | ![Stock movements](docs/images/inventory-mobile.png) |

## Stack

| Layer | Technologies |
|---|---|
| Web | React 19, TypeScript, Vite, Once UI, React Router, Axios |
| API | Java 21, Spring Boot 4.2, Spring Security (JWT), Spring Data JPA, Bean Validation, Flyway, OpenAPI |
| Database | PostgreSQL 16 |
| Testing | JUnit 5, Testcontainers, Vitest, Testing Library |
| Delivery | Docker, GitHub Actions |

## Architecture

A modular monolith: the web client talks to a single Spring Boot API over REST. In production, that API also serves the web client.

```mermaid
flowchart LR
  Web[React web client] -->|REST| API[Spring Boot API]
  API --> Services[Services and repositories]
  Services --> DB[(PostgreSQL)]
```

```
backend/    Spring Boot API, one package per business module
frontend/   React client, one folder per feature
```

The data model is documented in [docs/database.md](docs/database.md) and the deployment in [docs/deployment.md](docs/deployment.md).

## Try it with Docker

Copy `.env.example` to `.env`, fill in `POSTGRES_PASSWORD` and `JWT_SECRET`, set `DEMO_ENABLED=true` and uncomment the two `VITE_DEMO_*` lines. Then run:

```
docker compose --profile app up --build
```

Open http://localhost:8080 and use the demo account on the sign-in page. If the port is taken, set `APP_PORT` in `.env`.

On every start, demo mode deletes the products, customers and sales and creates the sample data again. It refuses to run on a database whose data it did not create.

## Run locally

Requires Java 21, Node.js 22.12+ and Docker. Maven is not needed: the repository includes the Maven Wrapper.

1. Copy `.env.example` to `.env` and fill in `POSTGRES_PASSWORD`, `JWT_SECRET` and `ADMIN_PASSWORD`.
2. Start the database:

   ```
   docker compose up -d --wait
   ```

3. Start the API from `backend/` (on Windows PowerShell, use `.\mvnw.cmd`):

   ```
   ./mvnw spring-boot:run
   ```

4. Start the web client from `frontend/`:

   ```
   npm ci
   npm run dev
   ```

Sign in with the `ADMIN_EMAIL` and `ADMIN_PASSWORD` from your `.env`. That account is created on the first start only; changing the values later has no effect on it.

With `DEMO_ENABLED=true`, the demo account works too.

| Service | URL |
|---|---|
| Web client | http://localhost:5173 |
| API documentation | http://localhost:8080/swagger-ui/index.html |
| Health check | http://localhost:8080/actuator/health |

If port 5432 is taken, change `POSTGRES_PORT` in `.env`.

## API

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/api/auth/login` | Public | Sign in and get a token |
| GET | `/api/auth/me` | Signed in | Current user |
| GET | `/api/users` | ADMIN | List users |
| POST | `/api/users` | ADMIN | Create a user |
| PUT | `/api/users/{id}` | ADMIN | Change name, role, access or password |
| GET | `/api/categories` | Signed in | List categories |
| POST | `/api/categories` | ADMIN | Create a category |
| GET | `/api/products` | Signed in | Search products (`search`, `categoryId`, `active`, `lowStock`, `page`, `size`) |
| GET | `/api/products/{id}` | Signed in | Product details |
| POST | `/api/products` | ADMIN | Create a product |
| PUT | `/api/products/{id}` | ADMIN | Update a product |
| DELETE | `/api/products/{id}` | ADMIN | Deactivate a product |
| POST | `/api/products/{id}/activate` | ADMIN | Reactivate a product |
| GET | `/api/stock-movements` | Signed in | Stock history (`productId`, `type`, `page`, `size`) |
| POST | `/api/stock-movements` | Signed in | Record stock in or out; adjustments are ADMIN only |
| GET | `/api/customers` | Signed in | Search customers (`search`, `page`, `size`) |
| GET | `/api/customers/{id}` | Signed in | Customer details |
| POST | `/api/customers` | Signed in | Create a customer |
| PUT | `/api/customers/{id}` | Signed in | Update a customer |
| GET | `/api/sales` | Signed in | List sales (`customerId`, `status`, `page`, `size`) |
| GET | `/api/sales/{id}` | Signed in | Sale with its products |
| POST | `/api/sales` | Signed in | Register a sale |
| POST | `/api/sales/{id}/cancel` | ADMIN | Cancel a sale and return its stock |
| GET | `/api/dashboard` | Signed in | Totals, profit, sales by day, best sellers and recent activity (`days`, `zone`) |

Send the token as `Authorization: Bearer <token>`. In Swagger UI, use the **Authorize** button.

## Checks

Backend tests start their own PostgreSQL container, so Docker must be running.

```
cd backend && ./mvnw verify
cd frontend && npm run lint && npm test && npm run build
```

GitHub Actions runs the same checks and builds the Docker image on every push to `main` and every pull request.

## Technical decisions

- **Modular monolith, not microservices.** One team and one database do not justify the operational cost.
- **Flyway owns the schema.** Hibernate runs with `ddl-auto: validate` and never changes tables.
- **Tests use real PostgreSQL** through Testcontainers rather than an in-memory substitute.
- **Errors follow RFC 9457** (`application/problem+json`).
- **Each sale keeps its price and its cost.** Changing a product later does not rewrite past revenue or profit.
- **Short-lived signed tokens, current permissions.** Tokens last 8 hours and only identify the user. Role and active status are read from the database on every request, so removing access is immediate at the cost of one query.
- **The browser keeps the token in `sessionStorage`.** This avoids CSRF and ends the session with the tab, but a script injected into the page could read it.
- **Stock changes only through movements.** Products start at zero and the product API cannot edit stock, so every unit can be traced to a person, a sale or a count.
- **Two sales cannot sell the same unit.** Registering a sale locks its products, always in the same order so that two sales never block each other. Tests run simultaneous sales to prove it.
- **The server decides prices and totals.** A sale sends only products and quantities, and each line keeps the price it was sold at.
- **Repeated sign-in failures are blocked** for a few minutes per account and address.
- **Product edits write only the changed columns**, so saving a new name cannot overwrite the stock left by a sale made at the same time.
- **One design system.** Once UI provides the layout, forms, tables and light and dark themes. Two animated controls come from React Bits, in its plain CSS version, so there is no second styling system. The theme is warm, with serif headings, and the menu groups pages by the work they belong to: selling, warehouse and management.
- **Two languages, English and Spanish, without a translation library.** The texts are typed objects in `frontend/src/i18n`, so a missing translation does not compile. The client sends the chosen language as `Accept-Language` and the API answers its errors in it.
- **An outage is never reported as an expired session.** The web client signs people out on a 401, so losing the database answers with a 500 instead.

### Known limitations

- Failed sign-ins are counted in memory, so the limit suits a single server and resets when it restarts.
- Sales cannot be edited, only cancelled, and the sales list has no date filter.
- Prices are in US dollars only.
- Signing out discards the token in the browser; the token itself stays valid until it expires.

## Third-party code

`frontend/src/components/reactbits/` contains components from [React Bits](https://reactbits.dev), used under their own [license](frontend/src/components/reactbits/LICENSE.md).
