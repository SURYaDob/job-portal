<div align="center">

# JobPortal — Full Stack Job Portal

**Spring Boot 3 · Spring Security · JWT · JPA/Hibernate · H2 & MySQL · Vanilla JavaScript · Docker**

A full-stack job portal where candidates search jobs and apply with a resume, and recruiters post jobs and manage applicants through a status pipeline.

### [Live Demo](https://job-portal-suraj.onrender.com)

The demo runs on Render with the free plan and H2 database. The first request after 15 minutes of inactivity can take about 1-2 minutes to wake the service. Demo accounts: `candidate@demo.com` / `Password@123`, `recruiter@demo.com` / `Password@123`.

[![Java](https://img.shields.io/badge/Java-17-orange?style=for-the-badge&logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Testing](https://img.shields.io/badge/Tests-7%20passing-brightgreen?style=for-the-badge&logo=junit5)](https://junit.org/junit5/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)](Dockerfile)
[![Swagger](https://img.shields.io/badge/API%20Docs-Swagger-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](http://localhost:8080/swagger-ui.html)

</div>

---

## Screenshot

![JobPortal home page](screenshots/home.png)

---

## Features

### Candidate
- Register and login with a candidate account
- Search open jobs by keyword (title, company, skill), location and employment type
- Paginated job listing with salary range and skill tags
- View full job details
- Apply with an optional cover letter and a **PDF or DOCX resume (max 5 MB)**
- Track all applications and their status: `APPLIED`, `SHORTLISTED`, `REJECTED`, `HIRED`
- Download your own uploaded resume

### Recruiter
- Register and login with a recruiter account
- Post a job with title, company, location, type, salary range, skills and description
- Edit or close own job posts (closed jobs disappear from public search)
- Dashboard listing all own jobs with active/closed state
- View applicants for own jobs with candidate details and cover letter
- Download applicant resumes (only the job owner and the applicant can download)
- Update application status; the API logs an email notification for the candidate

### Security and platform
- Stateless **JWT authentication** (HS256, 24-hour expiry) with a custom `OncePerRequestFilter`
- Passwords hashed with **BCrypt**
- Role-based access control with `@PreAuthorize` (`ROLE_CANDIDATE`, `ROLE_RECRUITER`)
- Ownership checks: recruiters can only manage their own jobs and applications
- Request validation with Jakarta Bean Validation and a global exception handler with field errors
- Consistent JSON error responses (`timestamp`, `status`, `error`, `message`, `fieldErrors`)
- Swagger/OpenAPI docs at `/swagger-ui.html`
- H2 in-memory database for local demo, MySQL profile for production
- Demo data seeder for quick testing
- Dockerfile and Docker Compose (app + MySQL 8)

---

## Tech Stack

| Layer | Technology |
|-------|------------|
| Language | Java 17 |
| Backend | Spring Boot 3.2.5, Spring MVC, Spring Security, Spring Data JPA, Hibernate |
| Auth | JWT (jjwt 0.11.5), BCrypt, method security |
| Database | H2 (local/test), MySQL 8 (production profile) |
| API docs | springdoc-openapi / Swagger UI |
| Frontend | HTML5, CSS3, Vanilla JavaScript (single-page app served by Spring Boot) |
| Testing | JUnit 5, MockMvc, MockMultipartFile, AssertJ/Hamcrest |
| Build & run | Maven wrapper, Docker, Docker Compose |

---

## Architecture

```
Browser (HTML/CSS/JS SPA)
        │  fetch + Bearer JWT
        ▼
JwtAuthenticationFilter ──► SecurityFilterChain (@PreAuthorize roles)
        ▼
REST Controllers (Auth, Job, Application)
        ▼
Services (Auth, Job, Application, FileStorage, Notification)
        ▼
Repositories (Spring Data JPA) ──► H2 / MySQL
        │
        └──► Local resume storage (uploads/resumes, UUID file names)
```

### Project structure

```
src/main/java/com/jobportal
├── config/        SecurityConfig, OpenApiConfig, DataSeeder
├── controller/    AuthController, JobController, ApplicationController
├── dto/           Request/response records and ApiError
├── exception/     GlobalExceptionHandler and custom exceptions
├── model/         User, Job, JobApplication, enums
├── repository/    Spring Data JPA repositories
├── security/      JwtService, JwtAuthenticationFilter, CustomUserDetailsService
└── service/       AuthService, JobService, ApplicationService, FileStorageService, NotificationService
src/main/resources
├── application.yml          H2 + local demo profile
├── application-mysql.yml    MySQL production profile
└── static/                  index.html, css/style.css, js/app.js
```

---

## API Endpoints

| Method | Endpoint | Access | Purpose |
|--------|----------|--------|---------|
| POST | `/api/auth/register` | Public | Register candidate or recruiter |
| POST | `/api/auth/login` | Public | Login and get JWT |
| GET | `/api/auth/me` | Authenticated | Current user profile |
| GET | `/api/jobs` | Public | Search active jobs (`keyword`, `location`, `type`, `page`, `size`) |
| GET | `/api/jobs/{id}` | Public | Active job details |
| POST | `/api/jobs` | Recruiter | Create a job |
| PUT | `/api/jobs/{id}` | Recruiter (owner) | Update a job |
| DELETE | `/api/jobs/{id}` | Recruiter (owner) | Close a job |
| GET | `/api/recruiter/jobs` | Recruiter | List own jobs (active and closed) |
| POST | `/api/jobs/{id}/apply` | Candidate | Apply with cover letter + optional resume (multipart) |
| GET | `/api/jobs/{id}/applications` | Recruiter (owner) | List applicants for a job |
| GET | `/api/applications/me` | Candidate | List own applications |
| PATCH | `/api/applications/{id}/status` | Recruiter (owner) | Update application status |
| GET | `/api/applications/{id}/resume` | Applicant or job owner | Download resume file |

Error codes: `400` validation or bad file, `401` missing/invalid token, `403` wrong role or not owner, `404` not found, `409` duplicate email or duplicate application, `413` file too large.

---

## Run Locally

**Requirements:** Java 17+ (Maven wrapper is included).

```bash
# Windows
mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

Open **http://localhost:8080** and **http://localhost:8080/swagger-ui.html** for API docs.

### Demo accounts (H2, seeded on first start)

| Role | Email | Password |
|------|-------|----------|
| Candidate | `candidate@demo.com` | `Password@123` |
| Recruiter | `recruiter@demo.com` | `Password@123` |
| Recruiter | `recruiter2@demo.com` | `Password@123` |

The login page has one-click buttons to fill the candidate or recruiter demo account.

---

## Run Tests

```bash
./mvnw test
```

The suite has **7 tests**:
- `AuthFlowIntegrationTest` (4 tests): register, duplicate email, validation errors, login, `/me`, missing token
- `JobPortalFlowIntegrationTest` (2 tests): job CRUD, search and filters, pagination, ownership rules, apply with resume, duplicate apply, invalid file type, status updates, resume download permissions
- `JobPortalApplicationTests` (1 test): application context loads

Tests use an isolated H2 database (`application-test.yml`) and write test uploads to `target/test-uploads`.

---

## Run with Docker (App + MySQL)

```bash
docker compose up --build
```

The app starts on **http://localhost:8080** with the `mysql` profile. Uploaded resumes are kept in a Docker volume. Set a strong `JWT_SECRET` in your environment before deploying.

### Environment variables

| Variable | Default | Description |
|----------|---------|-------------|
| `JWT_SECRET` | dev-only value in `application.yml` | HMAC secret, at least 32 bytes |
| `APP_JWT_EXPIRATION_MS` | `86400000` | Token lifetime |
| `RESUME_DIR` | `uploads/resumes` | Folder for uploaded resumes |
| `CORS_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Extra allowed origins for a separate frontend |
| `APP_SEED` | `true` (H2), `false` (MySQL) | Load demo users and jobs |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local MySQL defaults | MySQL connection for the `mysql` profile |

---

## Security Notes

- Passwords are stored with BCrypt; the API never returns password hashes.
- Resume uploads accept only `.pdf` and `.docx`, limit size to 5 MB, and store files with random UUID names outside the static web folder.
- Resume download checks that the caller is the applicant or the owner of the job.
- Recruiters can only view or change applications for jobs they own.
- The dev JWT secret and demo passwords are for local use only. Use environment variables in production.

## Limitations and Next Steps

- Email notifications are written to the application log (`NotificationService`). The next step is to connect an SMTP provider or an async queue.
- Resumes are stored on local disk. The next step is object storage such as AWS S3 or Cloudinary.
- Access tokens only. Refresh tokens and logout revocation are planned.
- The live demo runs on Render with the free plan and an in-memory H2 database. Data resets on each deploy or restart, and uploaded resumes are lost because the disk is temporary. The next step is a persistent database (MySQL) and object storage for resumes.
- Render setup: the `render.yaml` Blueprint deploys the Dockerfile as a free web service with `APP_SEED=true` and a generated `JWT_SECRET`.

---

## Author

**Suraj Dobale** — Full Stack Java Developer
[Portfolio](https://SURYaDob.github.io/resume-portfolio) · [GitHub](https://github.com/SURYaDob) · [LinkedIn](https://www.linkedin.com/in/suraj-dobale-b713b91a6/)
