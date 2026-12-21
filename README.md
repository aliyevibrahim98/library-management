# Library Management System

A REST API with a server-rendered web UI for managing a library: books, members and loans, with JWT authentication and role-based access control. The focus of the project is **correctness under concurrency**: when many users borrow the same book at the same time, stock and loan limits are never violated.

## Features

- **Books**: CRUD, unique ISBN, total and available copies.
- **Members**: CRUD, unique e-mail (case-insensitive).
- **Loans**: borrow and return books, filter loans, max **3 active loans per member**, one copy of a given book per member at a time.
- **Authentication**: self-registration, login, JWT (HS256, 60 min), BCrypt password hashing.
- **Roles**:
  - `ADMIN`: full access to everything.
  - `USER`: browses books, borrows and returns only for their own member profile, sees only their own loans (otherwise `403`).
- **Web UI** (Thymeleaf, Azerbaijani): login, registration, book catalogue, "my loans", admin panel for books, members and loans.
- **Localized errors** (`az`, `en`, `ru` via `Accept-Language`) in a single unified error format.
- **API docs** with Swagger UI and ready-made Postman collections.

## Tech stack

Java 21, Spring Boot 3.5, Spring Data JPA (Hibernate), PostgreSQL 16, Liquibase, Spring Security, JWT (jjwt), Thymeleaf, springdoc-openapi, Lombok, JUnit 5, Mockito, AssertJ, Testcontainers, Docker / Docker Compose, Gradle.

## Quick start (Docker)

Requires Docker with Docker Compose.

```bash
git clone https://github.com/aliyevibrahim98/library-management.git
cd library-management
docker compose up --build
```

The application starts on <http://localhost:8080>. PostgreSQL is exposed on host port `5433`.

| What | Where |
|------|-------|
| Web UI | <http://localhost:8080/login> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| REST API | `http://localhost:8080/api/v1/...` |

### Default admin account

An admin is created on first start:

| E-mail | Password |
|--------|----------|
| `admin@library.az` | `Admin12345` |

Regular users register themselves at `/register` (or `POST /api/auth/register`). Registration always creates a `USER`.

> These are **demo credentials**. Override them with the `JWT_SECRET`, `ADMIN_EMAIL` and `ADMIN_PASSWORD` environment variables for anything beyond local use.

## Running locally (without Docker for the app)

Requires JDK 21 and a PostgreSQL instance.

1. Create a database named `library_management`.
2. Check the datasource settings in `src/main/resources/application.yaml` (defaults: `localhost:5432`, user `postgres`, password `12345`) and adjust them or override with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`.
3. Start the app:

```bash
./gradlew bootRun
```

Liquibase creates and migrates the schema automatically on startup.

### Configuration

| Variable | Purpose | Default |
|----------|---------|---------|
| `JWT_SECRET` | JWT signing key (min. 32 characters) | dev-only value |
| `ADMIN_EMAIL` | Seeded admin e-mail | `admin@library.az` |
| `ADMIN_PASSWORD` | Seeded admin password | `Admin12345` |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Database connection | see `application.yaml` |

## Using the API

1. Log in:

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@library.az","password":"Admin12345"}'
```

2. Send the returned token on every request:

```bash
curl -s http://localhost:8080/api/v1/books \
  -H 'Authorization: Bearer <token>'
```

In Swagger UI, click **Authorize** and paste the token.

### Access rules

| Action | ADMIN | USER |
|--------|:-----:|:----:|
| List / view books | yes | yes |
| Create / update / delete books | yes | no (403) |
| Manage members | yes | no (403) |
| Borrow a book | for any member | only for self |
| Return a book | any loan | only own loans |
| List loans | all | only own |

### Error format

```json
{
  "timestamp": "2026-12-21T10:00:00Z",
  "status": 409,
  "code": "NO_COPIES_AVAILABLE",
  "message": "No copies available",
  "fieldErrors": []
}
```

Typical codes: `LOAN_LIMIT_REACHED`, `ALREADY_BORROWED`, `NO_COPIES_AVAILABLE`, `INVALID_CREDENTIALS`, `UNAUTHORIZED`, `ACCESS_DENIED`.

## Postman

Import the collections from the `postman/` folder:

- `library-management.postman_collection.json`: full API collection including the Auth folder.
- `library-demo-scenario.postman_collection.json`: step-by-step demo scenario.

Run the **Login (admin)** request first; the token is stored in the `{{token}}` variable.

## Architecture

A modular monolith with feature-based packages and a layered structure.

```
Browser / Postman
      |
 Security filter (JWT, roles)
      |
 Controller  ->  Service  ->  Repository  ->  PostgreSQL
```

```
org.example.librarymanagement
├── book      books: CRUD, stock
├── member    members
├── loan      borrow / return logic
├── user      accounts and roles
├── auth      JWT, security config, login / register, access policy
├── web       Thymeleaf controllers, forms, view helpers
└── common    error handling, localization, shared config
```

Each feature package is split into `controller`, `service`, `repository`, `entity`, `dto`, `mapper` and `enums`.

Two security filter chains are used:

- **API** (`/api/**`, Swagger): stateless, `Authorization: Bearer` header, CSRF disabled, JSON `401` / `403`.
- **Web** (pages): the JWT is stored in an HttpOnly, `SameSite=Strict` cookie, CSRF protection is on, unauthenticated users are redirected to `/login`, `/admin/**` requires `ADMIN`.

### Concurrency control

Borrowing and returning run in a single `@Transactional` method and lock rows in a fixed order to avoid deadlocks:

1. **Member** with `PESSIMISTIC_WRITE` (guards the 3-loan limit)
2. **Book** with `PESSIMISTIC_WRITE` (guards stock)
3. **Loan** is created or updated

Further safeguards at the database level:

- `CHECK (0 <= available_copies AND available_copies <= total_copies)`
- partial unique index on `(member_id, book_id) WHERE status = 'ACTIVE'`
- unique `lower(email)` indexes
- foreign keys with `ON DELETE RESTRICT`
- `lock_timeout = 5s` (Hikari `connection-init-sql`) so waiting never blocks forever

### Database schema

Managed by Liquibase (`src/main/resources/db/changelog`): `books`, `members`, `loans`, `users`.

## Tests

```bash
./gradlew test
```

**119 tests**, including concurrency tests (last copy, loan limit, deadlock stress) and security tests (roles, 401 / 403, JWT, web pages). Integration tests use **Testcontainers** with a real PostgreSQL, so **Docker must be running**.

| Type | Count |
|------|------:|
| Unit (services, JWT, error handler) | 42 |
| Controller integration | 70 |
| Concurrency | 6 |
| Context | 1 |

## Roadmap

- Waiting list and notifications
- Due dates and fines
- Refresh tokens and password reset
- Separate front end (React) and CI/CD

## License

This project was created for educational purposes.
