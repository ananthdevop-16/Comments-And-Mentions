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

- backend/ - Spring Boot application
- frontend/ - React application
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

### Start Backend

Navigate to the backend application directory.

```powershell
.\mvnw.cmd spring-boot:run
```

### Start Frontend

```powershell
cd frontend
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
