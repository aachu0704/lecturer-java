# Lecturer Availability Management System (`lecturer-java`)

A production-ready **Lecturer Availability & Appointment Management System** built with **Core Java (JDK 21)**, **JDBC**, **MySQL**, and **HTML/CSS/JavaScript**, featuring real-time availability tracking, role-based access (`Admin`, `Lecturer`, `Student`), appointment booking, weekly timetables, notifications, student feedback/ratings, Docker packaging, and Railway deployment support.

---

## 📌 Project Overview

CampusPulse bridges communication between students, faculty, and university administrators:
1. **Public & Student Dashboard (`index.html`):** Real-time faculty status (`AVAILABLE`, `BUSY`, `ABSENT`), search & department/status filtering, 15-second auto-refresh, weekly timetable viewing, appointment booking with double-booking prevention, notification panel, and post-session feedback/ratings.
2. **Lecturer Portal (`dashboard.html`):** Real-time status/room/note updates with live preview, weekly timetable slot management (`AVAILABLE` / `OCCUPIED`), appointment request handling (`Accept`, `Reject`, `Reschedule`, `Complete`), and student feedback viewer.
3. **Admin Dashboard (`admin.html`):** Campus-wide statistics and full CRUD management for lecturer accounts, student/admin/lecturer users, and appointment monitoring.

---

## 🚀 Key Features

- **Role-Based Access Control:** Unified login (`login.html`) with Student self-registration and protected portals for `ADMIN`, `LECTURER`, and `STUDENT`.
- **Appointment Booking:** Students view available/occupied weekly slots and date-specific bookings, submit requests with reasons, and cancel active bookings. Prevents past-date bookings, occupied-slot conflicts, and double bookings.
- **Weekly Timetable:** Lecturers create, edit, and delete weekly `AVAILABLE`/`OCCUPIED` slots (`MONDAY`–`SATURDAY`) with overlap protection.
- **Notifications:** Unread/read notification drawer for appointment confirmations, rejections, rescheduling, and completions.
- **Admin Dashboard:** Add/edit/delete lecturer accounts and system users, plus live statistics.
- **Feedback & Ratings:** Students rate (1–5 stars) and review completed appointments; cards show average lecturer ratings.
- **Production Health Check:** `GET /health` (and `/api/health`) reports server and MySQL connectivity (`?strict=true` returns HTTP `503` if the database is unreachable).

---

## 🛠️ Technology Stack

| Layer | Technology | Details |
|---|---|---|
| **Backend** | Core Java (JDK 21) | Standalone `Server.java` (`0.0.0.0:$PORT`) + Servlet API |
| **Database** | MySQL 8+ | Relational schema with foreign keys & indexes |
| **Connectivity** | JDBC | `mysql-connector-j-8.3.0.jar` using `PreparedStatement` everywhere |
| **Security** | PBKDF2WithHmacSHA256 & SHA-256 | Salted PBKDF2 hashing for new/updated passwords + SHA-256 verification |
| **JSON** | Gson 2.10.1 | JSON API serialization (`lib/gson-2.10.1.jar`) |
| **Container** | Docker (Multi-Stage) | `eclipse-temurin:21-jdk-alpine` builder + `eclipse-temurin:21-jre-alpine` runtime |
| **Frontend** | HTML5, CSS3, Vanilla JS | Responsive college-management UI for desktop & mobile |

---

## ⚙️ Environment Variables

Never commit real database credentials. Configure these environment variables in Railway or in a local `.env` file (copied from `.env.example`):

| Variable | Required | Description |
|---|---|---|
| `PORT` | No (default `8080`) | HTTP listen port injected by Railway or set locally |
| `DB_URL` | Yes* | JDBC URL, e.g. `jdbc:mysql://host:3306/railway?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USER` | Yes* | MySQL username |
| `DB_PASS` | Yes* | MySQL password |
| `AUTO_INIT_DB` | No (default `true`) | Safely executes `CREATE TABLE IF NOT EXISTS` from `database/schema.sql` on startup |
| `SEED_SAMPLE_DATA` | No (default `false`) | Set to `true` on first deploy to seed demo accounts ONLY if the `users` table is empty |

*\*If `DB_URL` is omitted and Railway's MySQL variables (`MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD`) are present, `DBConnection` automatically builds the JDBC URL from them.*

---

## 🗄️ Safe Database Initialization

Both SQL scripts are idempotent and production-safe:
- `database/schema.sql` uses `CREATE TABLE IF NOT EXISTS` (no `DROP TABLE` statements), so running it never deletes existing data.
- `database/sample_data.sql` uses `INSERT IGNORE INTO`, so running it repeatedly never duplicates or overwrites existing records.

### Option A: Automatic Startup Initialization (Recommended on Railway)
Set `AUTO_INIT_DB=true` (enabled by default). To seed demo accounts on a brand-new empty database, set `SEED_SAMPLE_DATA=true` for the first deploy, then switch it back to `false` (or leave it — it only seeds when `users` has `0` rows).

### Option B: Manual MySQL Initialization
```bash
# Local MySQL (create database first if needed)
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS lecturer_availability;"
mysql -u root -p lecturer_availability < database/schema.sql
mysql -u root -p lecturer_availability < database/sample_data.sql
```

---

## ☁️ Deploying to Railway

1. **Push your repository to GitHub** (verify `.env` is ignored and no credentials are committed).
2. **Create a new Railway Project** from your GitHub repository (`lecturer-java`).
3. **Add a MySQL Service** inside the same Railway project (`+ New` → `Database` → `Add MySQL`).
4. **Configure Environment Variables** on the Java app service in Railway:
   - Option 1 (Reference Railway MySQL variables directly):
     - `DB_URL` = `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`
     - `DB_USER` = `${{MySQL.MYSQLUSER}}`
     - `DB_PASS` = `${{MySQL.MYSQLPASSWORD}}`
   - Option 2 (Attach Railway MySQL variables `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD` directly).
   - Optional first-time demo data: `SEED_SAMPLE_DATA=true`
5. **Deploy:** Railway automatically detects `Dockerfile` and `railway.toml`, builds with JDK 21, starts on `0.0.0.0:$PORT`, and monitors `/health`.

---

## 🐳 Running with Docker

```bash
# 1. Build the production JDK 21 image
docker build -t lecturer-java .

# 2. Run the container (pass your MySQL credentials via env vars)
docker run -d \
  -p 8080:8080 \
  -e PORT=8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/lecturer_availability?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" \
  -e DB_USER="your_db_user" \
  -e DB_PASS="your_db_password" \
  -e AUTO_INIT_DB=true \
  -e SEED_SAMPLE_DATA=true \
  --name lecturer-java \
  lecturer-java

# 3. Verify health check
curl http://localhost:8080/health
```

---

## 💻 Running Locally (Without Docker)

```bash
cp .env.example .env
# Edit .env with your local DB_URL, DB_USER, DB_PASS
./run.sh
```
Open [http://localhost:8080/](http://localhost:8080/) and check [http://localhost:8080/health](http://localhost:8080/health).

### Health Check Responses
- `GET /health` → `200 OK`: `{"status":"UP","database":"UP"}` (or `"database":"DOWN"` if MySQL is unreachable)
- `GET /health?strict=true` → `503 Service Unavailable` when MySQL is unreachable

---

## 🔑 Demo Credentials (when `sample_data.sql` is loaded)

| Role | Email | Password | Portal |
|---|---|---|---|
| **Admin** | `admin@university.edu` | `admin123` | `admin.html` |
| **Lecturer** | `alan.turing@university.edu` | `admin123` | `dashboard.html` |
| **Student** | `alice.student@university.edu` | `student123` | `index.html` |
