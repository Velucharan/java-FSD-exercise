# Approval Workflow API — HttpOnly Cookie + CSRF

Spring Boot 3.5.7 · Java 21 · MongoDB · Spring Security · JJWT 0.12.6 · springdoc OpenAPI.

**Authentication:** `POST /api/auth/login` puts the JWT in an **HttpOnly cookie** named `accessToken`.
JavaScript cannot read it and the browser sends it automatically. Because cookies are sent automatically,
**CSRF protection is on**: the server issues a readable `XSRF-TOKEN` cookie, and every
POST / PUT / PATCH / DELETE must send the same value in the `X-XSRF-TOKEN` header.

MongoDB uses **only two collections**: `users` and `requests`. SLA, decision, user snapshots and history are embedded inside each request document.

## Run

Requires JDK 21+, Maven 3.9+, and MongoDB Atlas (configured in `application.properties`) or local MongoDB via `MONGODB_URI`.

```bash
# Optional local MongoDB:
docker compose up -d

# Import the sample data once into approval_flow_db:
mongoimport --uri="$MONGODB_URI" --collection=users    --jsonArray --file=sample-data/users.json
mongoimport --uri="$MONGODB_URI" --collection=requests --jsonArray --file=sample-data/requests.json

mvn spring-boot:run
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

`COOKIE_SECURE=false` (the default) is for local `http://localhost` only. Set `COOKIE_SECURE=true` behind HTTPS.
For real deployments set a strong secret: `export JWT_SECRET="$(openssl rand -base64 48)"`.

## Sample logins

Every seeded user in `sample-data/users.json` has the password **`Password@123`**.

| Email | Role | Active |
|---|---|---|
| admin@approvalflow.test | ADMIN | yes |
| ravi.reviewer@approvalflow.test | REVIEWER | yes |
| meena.reviewer@approvalflow.test | REVIEWER | yes |
| asha@approvalflow.test | USER | yes |
| karthik@approvalflow.test | USER | yes |
| divya@approvalflow.test | USER | yes |
| suresh@approvalflow.test | USER | **no** (login returns 401) |

## Swagger UI
Swagger is configured with `springdoc.swagger-ui.csrf.enabled=true`, so it reads the `XSRF-TOKEN` cookie and sends
`X-XSRF-TOKEN` for you. Open Swagger UI, run `POST /api/auth/login`, then call any endpoint. No Authorize step is needed.
