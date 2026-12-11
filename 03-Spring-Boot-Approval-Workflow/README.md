# Approval Workflow API — no-auth

Spring Boot 3.5.7 · Java 21 · MongoDB · springdoc OpenAPI. **No Spring Security, no login, no JWT.**

**Acting user:** every `/api/requests` call sends the id of the user who is acting in the
`X-User-Id` header. `RequestService` loads that user from `users`, rejects unknown (404) or
inactive (403) users, and applies the same role and ownership rules as the secured projects.
This is **not security**: anyone can send any id.

MongoDB uses **only two collections**: `users` and `requests`. SLA, decision, user snapshots and history are embedded inside each request document.

## Run

Requires JDK 21+, Maven 3.9+, and access to MongoDB Atlas (configured in `application.properties`) or a local MongoDB via `MONGODB_URI`.

```bash
# Optional local MongoDB:
docker compose up -d

# Import the sample data once into approval_flow_db:
mongoimport --uri="$MONGODB_URI" --collection=users    --jsonArray --file=sample-data/users.json
mongoimport --uri="$MONGODB_URI" --collection=requests --jsonArray --file=sample-data/requests.json

mvn spring-boot:run
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html` (type the id into the `X-User-Id` field)
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Seeded users (use the id in `X-User-Id`)

| X-User-Id | Name | Role | Active |
|---|---|---|---|
| 6744b0a1f1a2b3c4d5e6f001 | Priya Sharma | ADMIN | yes |
| 6744b0a1f1a2b3c4d5e6f002 | Ravi Kumar | REVIEWER | yes |
| 6744b0a1f1a2b3c4d5e6f003 | Meena Iyer | REVIEWER | yes |
| 6744b0a1f1a2b3c4d5e6f004 | Asha Nair | USER | yes |
| 6744b0a1f1a2b3c4d5e6f005 | Karthik Raj | USER | yes |
| 6744b0a1f1a2b3c4d5e6f006 | Divya Menon | USER | yes |
| 6744b0a1f1a2b3c4d5e6f007 | Suresh Babu | USER | **no** (returns 403) |

## Endpoints

| Method | Endpoint | Who (X-User-Id) | Purpose |
|---|---|---|---|
| POST | `/api/users` | no header | Create a user (name, email, role) |
| GET | `/api/users` | no header | Paginated users |
| GET | `/api/users/{id}` | no header | One user |
| PUT | `/api/users/{id}` | no header | Update name/email |
| PATCH | `/api/users/{id}/active` | no header | Activate/deactivate |
| POST | `/api/requests` | any active user | Create DRAFT request |
| GET | `/api/requests` | any (USER sees own only) | Filter + paginate |
| GET | `/api/requests/by-user/{userId}` | own id, or REVIEWER/ADMIN | Requests by creator |
| GET | `/api/requests/{id}` | creator, REVIEWER, ADMIN | Get one |
| PUT | `/api/requests/{id}` | creator | Update DRAFT |
| POST | `/api/requests/{id}/submit` | creator | DRAFT -> PENDING |
| PATCH | `/api/requests/{id}/assign/{reviewerId}` | ADMIN | Assign reviewer |
| POST | `/api/requests/{id}/approve` | REVIEWER/ADMIN | PENDING/ESCALATED -> APPROVED |
| POST | `/api/requests/{id}/reject` | REVIEWER/ADMIN | PENDING/ESCALATED -> REJECTED |
| POST | `/api/requests/{id}/escalate` | REVIEWER/ADMIN | PENDING -> ESCALATED after SLA due date |
| POST | `/api/requests/{id}/close` | ADMIN | APPROVED/REJECTED -> CLOSED |
| POST | `/api/requests/{id}/archive` | ADMIN | Archive CLOSED |
| DELETE | `/api/requests/{id}` | creator or ADMIN | Soft-delete DRAFT |
