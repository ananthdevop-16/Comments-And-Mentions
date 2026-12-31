# Comments & Mentions

A comments and mentions system for a task tracker.

## Features

- Comments and nested replies
- User mentions
- Asynchronous email notifications
- Notification retry and recovery
- Admin email template management
- Notification history

## Technology Stack

### Backend
- Java 21
- Spring Boot
- Spring Security and JWT
- Spring Data JPA
- MySQL 8
- RabbitMQ

### Frontend
- React
- TypeScript
- Vite

### Infrastructure
- Docker Compose
- Mailpit

### Testing
- JUnit
- Playwright

## Project Structure

- server/ - Spring Boot application
- client/ - React application
- docs/ - Project documentation

## Local Development Setup

### Prerequisites

- Java 21
- Node.js
- Docker Desktop
- Git

### Start Infrastructure

Copy `.env.example` to `.env` and configure
the required development credentials.

```powershell
docker compose up -d
```

### Initialize a fresh development database

Spring Boot validates the schema and does not run the SQL scripts automatically.
For a new, empty `comments_mentions` database, run
`server/src/main/resources/db/schema.sql` followed by
`server/src/main/resources/db/seed.sql` in MySQL. Do not rerun the seed on
an existing database.

To enable a sample account, set its MySQL session variable
`@seed_<username>_hash` to an individually generated BCrypt hash before
running the seed in the same session. For example, use `@seed_admin_hash`
for the administrator. Unset accounts have password login disabled.

### Start Backend

From the repository root, run

```powershell
cd server
.\mvnw.cmd spring-boot:run
```

### Start Frontend

```powershell
cd client
npm install
npm run dev
```

### Local Services

| Service | URL / Address |
|---------|---------------|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| Health | http://localhost:8080/actuator/health |
| MySQL | localhost:3307 |
| RabbitMQ | localhost:5672 |
| RabbitMQ Management | http://localhost:15672 |
| Mailpit SMTP | localhost:1025 |
| Mailpit UI | http://localhost:8025 |
