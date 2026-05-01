# BatchFlow — Batch Management System

A backend REST API for managing training batches, sessions, and attendance across institutions.

---

## Live URLs

| Service           | URL |
|-------------------|-----|
| Backend API       | https://batchflow-backend.onrender.com |


---

## Tech Stack

| Layer             | Technology        |
|-------------------|-------------------|
| Framework         | Spring Boot 3.3.5 (Java 21) |
| Database          | PostgreSQL        |
| ORM               | Spring Data JPA / Hibernate |
| Auth              | JWT (HS256) + BCrypt |
| Docs              | SpringDoc OpenAPI (Swagger UI) |
| Build             | Maven             |

---

## Architecture Overview

```
Client (HTTP)
     │
     ▼
┌─────────────────────────────────┐
│         Spring Boot API         │
│                                 │
│  JwtAuthFilter (OncePerRequest) │
│         ↓                       │
│     Controllers                 │
│         ↓                       │
│       Services   ← AuthUtil     │
│         ↓                       │
│    Repositories (JPA)           │
└──────────────┬──────────────────┘
               │
               ▼
        PostgreSQL Database
```

- **Stateless**: No server-side sessions. Every request authenticates via Bearer JWT.
- **Role enforcement**: Done in the service layer, not just at the controller level.
- **Single database**: PostgreSQL with JPA-managed schema (`ddl-auto=update`).

---

## Database Schema

```
users           — id (UUID), email, name, password_hash, role, institution_id, created_at
institutions    — id, name
batches         — id, name, institution_id, created_at
batch_trainer   — batch_id, trainer_id  (join table)
batch_student   — batch_id, student_id  (join table)
batch_invites   — id, batch_id, token, expires_at, is_active
sessions        — id, batch_id, trainer_id, title, date, start_time, end_time, created_at
attendance      — id, session_id, student_id, status, marked_at
```

---

## Roles

| Role                | Description                                                                       |
|---------------------|-----------------------------------------------------------------------------------|
| `STUDENT`           | Joins batches via invite token, marks own attendance during active sessions           |
| `TRAINER`           | Creates sessions, views attendance, manages assigned batches                        |
| `INSTITUTION`       | Creates batches, generates invite tokens, views institution-level summaries         |
| `PROGRAMME_MANAGER` | Cross-institution visibility, creates batches, views all summaries                  |
| `MONITORING_OFFICER` | Read-only access to programme-wide and institution summaries |

---

## Features by Role

### Student
- Register and log in
- Join a batch using an invite token (`POST /api/batches/join`)
- Mark attendance during an active session (time-window enforced, Asia/Kolkata timezone)
- View own session attendance history per batch

### Trainer
- Create sessions for assigned batches
- View attendance records for any session in their batch
- Join batches via invite token (added as trainer, not student)

### Institution
- Create batches under their institution
- Generate time-limited invite tokens for batches
- Assign trainers to batches
- View batch-level and institution-level summaries

### Programme Manager
- Full visibility across all institutions and batches
- Create batches for any institution
- Generate invite tokens for any batch
- View programme-wide aggregated summaries

### Monitoring Officer
- Read-only access to programme summary and institution summaries
- Cannot create or modify any data

---

## API Summary

All endpoints are prefixed with `/api`. Full interactive docs available at `/swagger-ui.html`.

### Auth
| Method | Path | Access |
|--------|------|--------|
| POST | `/auth/register` | Public |
| POST | `/auth/login` | Public |
| GET | `/users/me` | Any authenticated |

### Batches
| Method | Path | Access |
|--------|------|--------|
| POST | `/batches/` | Institution, Programme Manager |
| GET | `/batches/` | Role-filtered |
| GET | `/batches/{id}` | Role-filtered |
| POST | `/batches/invites` | Institution, Trainer, Programme Manager |
| POST | `/batches/join` | Student, Trainer |
| POST | `/batches/{batchId}/assign-trainer` | Institution, Programme Manager |
| GET | `/batches/{id}/summary` | Institution, Programme Manager, Monitoring Officer |

### Sessions
| Method | Path | Access |
|--------|------|--------|
| POST | `/sessions/` | Trainer |
| GET | `/sessions/?batchId={id}` | Role-filtered |
| GET | `/sessions/{id}` | Role-filtered |

### Attendance
| Method | Path | Access |
|--------|------|--------|
| POST | `/attendance/` | Student, Trainer |
| GET | `/attendance/session/{sessionId}` | Trainer |
| GET | `/attendance/my-sessions/{batchId}` | Student |

### Summaries
| Method | Path | Access |
|--------|------|--------|
| GET | `/institutions/{id}/summary` | Institution (own), Programme Manager, Monitoring Officer |
| GET | `/programme/summary` | Programme Manager, Monitoring Officer |

### Institutions
| Method | Path | Access |
|--------|------|--------|
| GET | `/institutions/` | Public |
| GET | `/institutions/{id}/trainers` | Institution (own), Programme Manager |

---

## Authentication & Security

- **Registration**: Email + password. Role declared at registration time.
- **Passwords**: Hashed with BCrypt before storage.
- **Tokens**: JWT (HS256), 24-hour expiry. Passed as `Authorization: Bearer <token>`.
- **Role enforcement**: Each service method checks the authenticated user's role independently of the controller. Unauthorized access returns `HTTP 403`.
- **CORS**: Configured for `localhost:5173` and `localhost:3000` in local profile; environment-variable-driven in production.

---

## Local Development Setup

### Prerequisites
- Java 21
- Maven 3.8+
- PostgreSQL (running on port `5433` locally)

### 1. Clone and configure

```bash
git clone <repo-url>

```

Create a local database:

```sql
CREATE DATABASE batchflow;
```

`src/main/resources/application-local.properties` is pre-configured for local use:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5433/batchflow
spring.datasource.username=postgres
spring.datasource.password=<your-password>
jwt.secret=batchflow-dev-secret-key-min-32-chars-required
jwt.expiration-ms=86400000
```

> Update `spring.datasource.password` to match your local Postgres password.

### 2. Run

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

API starts at `http://localhost:8080`.  
Swagger UI: `http://localhost:8080/swagger-ui.html`

### 3. Register a user

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test User",
    "email": "test@example.com",
    "password": "password123",
    "role": "STUDENT",
    "institutionId": 1
  }'
```

Use the returned `token` as `Authorization: Bearer <token>` on subsequent requests.

---

## What Is Fully Working

- JWT-based registration and login for all 5 roles
- Batch creation, invite token generation, and invite-based joining
- Trainer assignment to batches
- Session creation (trainer-only, assigned batch enforced)
- Attendance marking with active session time-window check (Asia/Kolkata)
- Duplicate attendance prevention
- Student-only own-attendance enforcement
- Batch-level, institution-level, and programme-level summary aggregations
- Role-filtered data visibility (trainers see only their batches, students see only enrolled batches, etc.)
- Structured error responses with correct HTTP status codes (400 / 403 / 404 / 500)
- Swagger UI with full endpoint documentation

---

## Known Limitations

These are honest gaps relative to the original assignment spec. None break the core flow, but they are deviations.

### Endpoint path mismatches vs spec
The spec defines these paths; the implementation uses different shapes:

| Spec Path | Actual Path | Impact |
|-----------|-------------|--------|
| `POST /batches/:id/invite` | `POST /api/batches/invites` (batchId in body) | Batch ID not in URL path |
| `POST /batches/:id/join` | `POST /api/batches/join` (token in body) | Batch ID not in URL path |
| `POST /attendance/mark` | `POST /api/attendance/` | No `/mark` suffix |
| `GET /sessions/:id/attendance` | `GET /api/attendance/session/{id}` | Attendance under different resource path |

### Role gap
- `POST /batches` is restricted to `INSTITUTION` and `PROGRAMME_MANAGER`. The spec also lists `TRAINER` as allowed to create batches — this role was not included.

### No database-level unique constraint on attendance
Duplicate attendance is prevented at the application layer only. Under concurrent requests for the same student + session, a race condition could theoretically create duplicates. A `UNIQUE(session_id, student_id)` DB constraint is absent.

### No `clerk_user_id` field
The spec mentions `clerk_user_id (optional)` on the users table. The field does not exist. The system uses its own local auth (email + password + JWT) rather than Clerk.

### No rate limiting
Auth endpoints (`/api/auth/**`) have no request throttling. Brute-force login attempts are not blocked.

### Timezone hardcoded
`Asia/Kolkata` is hardcoded in two service classes rather than being a configurable property.

---

## Design Decisions

**Why service-layer role enforcement?**  
Controller-level `@PreAuthorize` annotations only check the role. Business rules like "trainer can only access their assigned batch" require data lookups — those belong in the service, not the controller.

**Why local auth instead of Clerk?**  
The spec lists `clerk_user_id` as optional. A self-contained JWT implementation avoids a third-party dependency and makes the system fully runnable without external accounts.

**Why invite tokens instead of direct batch assignment?**  
Invite tokens decouple the join flow from admin intervention. Students and trainers can self-onboard using a time-limited token, which is more realistic for a training platform.

**Why `ddl-auto=update`?**  
Acceptable for an assignment context. A production system would use Flyway or Liquibase migrations.

---

## Error Response Format

All errors return a consistent JSON shape:

```json
{
  "timestamp": "2025-01-15T10:30:45.123Z",
  "status": 403,
  "error": "Forbidden",
  "message": "Access denied for this resource",
  "path": "/api/batches/5/summary"
}
```

---

## Author

**Md Aqueeb**  
GitHub: [@MdAqueeb](https://github.com/MdAqueeb)
