# CodeMentor AI

A production-ready, AI-powered **Data Structures and Algorithms (DSA)** tutoring platform specializing in **Java**, featuring adaptive structured explanations, secure JWT authentication with refresh token rotation, persistent PostgreSQL chat history, optional browser voice input, and Dark/Light themes.

---

## Architecture

```text
AI_Code_Assistant/
├── backend/                  # Java 17 + Spring Boot 3.4 modular monolith
│   ├── src/main/java/com/codementor/
│   │   ├── ai/               # OpenAI Responses API client, prompt, strict JSON Schema, validator, context window
│   │   ├── config/           # Security, CORS, OpenAPI, RestClient, AppProperties
│   │   ├── controller/       # Auth, Conversation, Chat REST controllers
│   │   ├── dto/              # Request/Response Java records + validation
│   │   ├── entity/           # User, RefreshToken, Conversation, Message
│   │   ├── exception/        # Domain exceptions + sanitized GlobalExceptionHandler
│   │   ├── repository/       # Spring Data JPA user-scoped repositories
│   │   ├── security/         # JWT service/filter, HttpOnly cookie service, Origin CSRF check
│   │   ├── service/          # Auth, RateLimit, Conversation, Chat orchestration
│   │   └── util/             # SHA-256 hashing, CSPRNG tokens, title generator
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── application-dev.yml
│   │   ├── application-prod.yml
│   │   └── db/migration/V1__init_schema.sql
│   ├── src/test/             # JUnit 5, Mockito, MockRestServiceServer, Spring Security integration tests
│   └── Dockerfile
├── frontend/                 # React 18 + Vite 6
│   ├── src/
│   │   ├── components/       # Sidebar, ChatHeader, WelcomeScreen, MessageItem, StructuredResponse, CodeBlock, ChatInput, ConfirmDialog, ThemeToggle
│   │   ├── context/          # ThemeContext, AuthContext, ConversationContext
│   │   ├── hooks/            # useVoiceInput (Web Speech API), useCopyToClipboard
│   │   ├── layouts/          # AuthLayout, AppLayout
│   │   ├── pages/            # LoginPage, RegisterPage, ChatPage
│   │   ├── services/         # apiClient (in-memory JWT + single-flight refresh), auth, conversation, chat
│   │   ├── styles/           # tokens.css (Dark/Light CSS variables), global.css
│   │   ├── utils/            # Markdown export & label formatters
│   │   └── __tests__/        # Vitest + React Testing Library tests
│   ├── Dockerfile
│   └── nginx.conf
└── docker-compose.yml        # Local PostgreSQL 16 service
```

---

## Required Environment Variables

Create a local `.env` file (never commit it) with these values:

```env
SPRING_PROFILES_ACTIVE=dev

# PostgreSQL
POSTGRES_DB=codementordb
POSTGRES_USER=codementor
POSTGRES_PASSWORD=<strong-local-password>
DATABASE_URL=jdbc:postgresql://localhost:5432/codementordb
DATABASE_USERNAME=codementor
DATABASE_PASSWORD=<strong-local-password>

# Server & CORS
SERVER_PORT=8080
FRONTEND_URL=http://localhost:5173

# JWT (Base64-encoded random bytes, minimum 32 bytes / 256 bits)
JWT_SECRET=<base64-secret>
ACCESS_TOKEN_EXPIRATION=900000
REFRESH_TOKEN_EXPIRATION=604800000

# Refresh Token Cookie (set COOKIE_SECURE=true in production over HTTPS)
COOKIE_SECURE=false
COOKIE_SAME_SITE=Lax

# OpenAI Responses API (server-side ONLY)
OPENAI_API_KEY=<your-openai-api-key>
OPENAI_MODEL=gpt-4o-mini
OPENAI_BASE_URL=https://api.openai.com/v1
OPENAI_CONNECT_TIMEOUT_MS=10000
OPENAI_READ_TIMEOUT_MS=60000
OPENAI_MAX_OUTPUT_TOKENS=3000

# Conversation context window
AI_CONTEXT_MAX_MESSAGES=12
AI_CONTEXT_MAX_CHARS=18000

# Frontend public API base path
VITE_API_BASE_URL=/api
```

Generate a strong `JWT_SECRET` locally in PowerShell:

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
```

---

## Local Development Setup

### 1. Start PostgreSQL with Docker Compose

Start **Docker Desktop**, then run from the repo root:

```powershell
docker compose up -d postgres
```

Verify health:

```powershell
docker compose ps
```

### 2. Run the Spring Boot Backend

Load your `.env` variables into the PowerShell session (never paste secrets in chat), then start:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Flyway automatically runs `V1__init_schema.sql` on startup.
- Health check: `http://localhost:8080/actuator/health`
- Swagger UI (dev profile only): `http://localhost:8080/swagger-ui.html`

### 3. Run the React Frontend

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api/*` to `http://localhost:8080`.

---

## Testing

### Backend (JUnit 5 + Mockito + MockMvc + MockRestServiceServer)

```powershell
cd backend
.\mvnw.cmd test
```

### Frontend (Vitest + React Testing Library)

```powershell
cd frontend
npm test
```

---

## API Documentation

### Authentication (`/api/auth`)
- `POST /api/auth/register` — `{ username, email, password }` → `201` `{ accessToken, expiresInMs, user }` + `HttpOnly` refresh cookie
- `POST /api/auth/login` — `{ identifier, password }` → `200` `{ accessToken, expiresInMs, user }` + `HttpOnly` refresh cookie
- `POST /api/auth/refresh` — uses `HttpOnly` cookie → rotates refresh token & returns new `{ accessToken, expiresInMs, user }`
- `POST /api/auth/logout` — revokes refresh token in DB & clears cookie → `204`
- `GET /api/auth/me` — Bearer JWT → `200` `{ id, username, email, createdAt }`

### Conversations (`/api/conversations`) — Authenticated
- `GET /api/conversations?page=0&size=20` — paginated list ordered by `updated_at DESC`
- `POST /api/conversations` — `{ title? }` → `201`
- `GET /api/conversations/{id}` — single conversation (404 if not owned by user)
- `PATCH /api/conversations/{id}` — `{ title }` → rename
- `DELETE /api/conversations/{id}` — delete conversation & cascading messages → `204`
- `GET /api/conversations/{id}/messages?page=0&size=50` — paginated chronological messages

### Chat (`/api/chat`) — Authenticated
- `POST /api/chat` — `{ conversationId?, message }` → calls OpenAI Responses API with strict JSON Schema, validates output, persists both messages atomically, auto-titles new conversations, returns `{ conversation, userMessage, assistantMessage }`

### Health
- `GET /actuator/health` — `{ "status": "UP" }`

---

## Security Checklist

- [x] Passwords hashed with BCrypt (strength 12)
- [x] Short-lived JWT access tokens held in browser memory only (never `localStorage`)
- [x] Refresh tokens are CSPRNG opaque tokens stored SHA-256 hashed in PostgreSQL
- [x] Refresh token rotation on every refresh with replay-detection session revocation
- [x] Refresh tokens delivered via `HttpOnly` + `SameSite` + configurable `Secure` cookies
- [x] Cross-origin CSRF protection via `OriginValidationFilter` on cookie endpoints
- [x] Strict CORS restricted to `FRONTEND_URL`
- [x] Every conversation/message query scoped by authenticated `user_id`
- [x] Sliding-window rate limiting on auth and chat endpoints
- [x] Bean Validation + sanitized error responses (no stack traces or secrets leaked)
- [x] `OPENAI_API_KEY` and `JWT_SECRET` server-side only; OpenAI requests set `store: false`
- [x] Flyway schema migrations with `ddl-auto: validate`
- [x] Swagger UI & dev logging disabled in `prod` profile
- [x] Security headers (`X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, CSP)

---

## Production Deployment Guide

1. **PostgreSQL Hosting:** Provision a managed PostgreSQL 16 instance (e.g., Neon, Supabase, Render PostgreSQL, or AWS RDS). Enable SSL in `DATABASE_URL` (`?sslmode=require`). Take automated daily backups before running migrations.
2. **Backend Hosting:** Deploy `backend/Dockerfile` to Render, Railway, Fly.io, AWS ECS, or Google Cloud Run. Set `SPRING_PROFILES_ACTIVE=prod`, `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `JWT_SECRET`, `OPENAI_API_KEY`, `OPENAI_MODEL`, `FRONTEND_URL=https://your-domain.com`, `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=Lax` (or `None` if frontend and API are on different registrable domains over HTTPS).
3. **Frontend Hosting:** Build `frontend/` (or deploy `frontend/Dockerfile` behind HTTPS). Set `VITE_API_BASE_URL=https://api.your-domain.com/api` if hosted separately, or keep `/api` when reverse-proxied under the same domain (recommended for strictest cookie security).
4. **Migrations:** Flyway runs automatically on backend boot. Always back up PostgreSQL prior to deploying schema updates.
5. **Post-Deploy Verification:** Confirm `GET /actuator/health` returns `UP`, register/login works over HTTPS, refresh cookie has `HttpOnly; Secure`, and OpenAI returns structured DSA responses.

---

## Known Limitations

- Rate limiting is currently in-memory (ideal for a single instance; swap for Redis/Bucket4j when horizontally scaling).
- Voice input relies on the browser Web Speech API (supported primarily in Chromium-based browsers and Safari; unsupported browsers gracefully disable the mic button).
- The legacy project backup is preserved at `d:\indhu\GitHub\AI_Code_Assistant_backup_2026-12-30` and git branch `backup/legacy-implementation`.
