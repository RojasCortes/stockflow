# Deploying the demo

The root `Dockerfile` builds one image in which the API also serves the web client. It runs on any host that accepts a container and needs a PostgreSQL database. These steps use free plans of [Neon](https://neon.com) for the database and [Render](https://render.com) for the image. Check their current limits before relying on them.

1. In Neon, create a project and copy the host, database, user and password of its connection string.
2. In Render, choose **New > Blueprint** and select this repository. Render reads `render.yaml` and asks for:

   | Variable | Value |
   |---|---|
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/DATABASE?sslmode=require` |
   | `SPRING_DATASOURCE_USERNAME` | Neon user |
   | `SPRING_DATASOURCE_PASSWORD` | Neon password |

3. When the deploy finishes, open the service URL and use the demo account.

A free server sleeps when nobody uses it, so the first visit waits while it starts.

## Demo mode

`DEMO_ENABLED=true` prepares the application for public visitors:

- Every start deletes the products, customers, sales and stock history, creates 90 days of sample data and restores the demo accounts, so whatever visitors change is temporary.
- User accounts cannot be created or changed, so nobody can lock the others out.
- It refuses to start on a database that holds data it did not create.

The demo password is public by design. Never enable this mode for a real business.

## Running it for a real business

Leave `DEMO_ENABLED` and the `VITE_DEMO_*` variables unset. Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` (12 characters or more) to create the first administrator, and set `JWT_SECRET` to the output of `openssl rand -base64 32`. Use a plan with database backups.
