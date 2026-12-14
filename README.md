# Lecturer Availability Management System (`lecturer-java`)

A full-stack **Lecturer Availability & Appointment Management System** built with **Core Java**, **JDBC**, **MySQL**, and **HTML/CSS/JavaScript**, featuring real-time availability tracking, role-based access (`Admin`, `Lecturer`, `Student`), appointment booking, weekly timetables, notifications, and student feedback/ratings.

---

## 📌 Project Overview

CampusPulse bridges communication between students, faculty, and university administrators by providing:
1. **Public & Student Dashboard (`index.html`):** Real-time faculty status (`AVAILABLE`, `BUSY`, `ABSENT`), search & department/status filtering, 15-second auto-refresh, weekly timetable viewing, appointment booking with double-booking prevention, notification panel, and post-session feedback/ratings.
2. **Lecturer Portal (`dashboard.html`):** Real-time status/room/note updates with live preview, weekly timetable slot management (`AVAILABLE` / `OCCUPIED`), appointment request handling (`Accept`, `Reject`, `Reschedule`, `Complete`), and student feedback viewer.
3. **Admin Dashboard (`admin.html`):** Campus-wide statistics and full CRUD management for lecturer accounts, student/admin/lecturer users, and appointment monitoring.

---

## 🚀 Key Features

### 👨‍🎓 For Students & Public Visitors
- **Live Availability Board:** Color-coded status badges (`AVAILABLE`, `BUSY`, `ABSENT`), room numbers, subject, custom notes, average star ratings, and 15-second auto-refresh.
- **Search & Filters:** Filter by lecturer name/subject, department, and status.
- **Student Sign Up & Login:** Secure authentication and self-registration.
- **Appointment Booking:** View a lecturer's weekly timetable and date-specific booked slots, book appointments by date/time with a reason, and cancel active requests. Automatically prevents past-date bookings, occupied-slot conflicts, and double bookings.
- **Notifications Panel:** Bell badge with unread count and read/unread notifications for confirmations, rejections, rescheduling, and completed sessions.
- **Feedback & Ratings:** Submit 1–5 star ratings and comments after `COMPLETED` appointments; view lecturer ratings and student reviews.

### 👨‍🏫 For Lecturers
- **Live Status Management:** Update `AVAILABLE`, `BUSY`, or `ABSENT` status, room number, and status message with a live student card preview.
- **Weekly Timetable Manager:** Create, edit, and delete weekly `AVAILABLE` or `OCCUPIED` slots (Monday–Saturday) with overlap validation.
- **Appointment Request Management:** Accept, reject, reschedule (with new date/time and double-booking check), or mark accepted appointments as completed.
- **Feedback Viewer:** View average rating and verified student comments.

### 🛡️ For Administrators
- **Campus Statistics:** Total lecturers (Available/Busy/Absent breakdown), total students, total appointments (Pending/Completed breakdown), and overall campus rating.
- **Lecturer Management:** Add, edit, and delete lecturer accounts (atomically synced with `users`).
- **User Management:** Filter users by role (`ADMIN`, `LECTURER`, `STUDENT`), create/edit accounts, activate/disable access, and delete users.
- **Appointment Monitor:** View all campus appointments across departments.

---

## 🛠️ Technology Stack

| Layer | Technology | Details |
|---|---|---|
| **Backend** | Core Java (Java SE 27) | Zero Spring Boot; standalone `Server.java` + Servlet API |
| **Database** | MySQL | Relational schema (`lecturer_availability`) with foreign keys & indexes |
| **Connectivity** | JDBC | `mysql-connector-j-8.3.0.jar` using `PreparedStatement` everywhere |
| **Security** | PBKDF2WithHmacSHA256 & SHA-256 | Salted PBKDF2 hashing for new/updated passwords + SHA-256 verification; session-based RBAC |
| **JSON** | Gson 2.10.1 | JSON API serialization |
| **Frontend** | HTML5, CSS3, Vanilla JS | Responsive college-management UI for desktop & mobile |

---

## 📂 Java Source Files (`src/*.java`)

| File | Lines | Purpose |
|---|---:|---|
| `src/DBConnection.java` | 118 | MySQL JDBC connections, prepared statement query helpers, PBKDF2/SHA-256 password security |
| `src/LecturerDAO.java` | 111 | Lecturer queries, status updates, weekly timetable CRUD, ratings & feedback queries |
| `src/PortalDAO.java` | 300 | Role auth, student registration, appointments, conflict checks, notifications, feedback, admin CRUD |
| `src/AuthServlet.java` | 113 | Login, student signup, logout, and session verification (`/api/auth/*`) |
| `src/LecturerServlet.java` | 102 | Public lecturer listing/details and lecturer status updates (`/api/lecturers/*`) |
| `src/PortalServlet.java` | 146 | Role-protected APIs for `/api/timetable`, `/api/appointments`, `/api/notifications`, `/api/feedback`, `/api/admin` |
| `src/Server.java` | 150 | Embedded HTTP server routing servlets and static assets |
| **Total** | **1040** | All 7 `.java` files combined |

---

## 🗄️ Database Setup (MySQL)

1. **Create database & tables** (`users`, `lecturers`, `timetable_slots`, `appointments`, `notifications`, `feedback`):
   ```bash
   mysql -u root -p < database/schema.sql
   ```

2. **Load sample seed data:**
   ```bash
   mysql -u root -p < database/sample_data.sql
   ```
   *(If your local MySQL root user has no password, omit `-p`.)*

---

## 🔑 Demo Credentials

| Role | Email | Password | Portal |
|---|---|---|---|
| **Admin** | `admin@university.edu` | `admin123` | `admin.html` |
| **Lecturer** | `alan.turing@university.edu` | `admin123` | `dashboard.html` |
| **Lecturer** | `ada.lovelace@university.edu` | `admin123` | `dashboard.html` |
| **Student** | `alice.student@university.edu` | `student123` | `index.html` |
| **Student** | `bob.student@university.edu` | `student123` | `index.html` |

---

## 💻 How to Run

### Method 1: Standalone Java Server (Recommended)
1. Optional environment variables (defaults: `127.0.0.1:3306`, user `root`, empty password):
   ```bash
   export DB_URL="jdbc:mysql://127.0.0.1:3306/lecturer_availability?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
   export DB_USER="root"
   export DB_PASS="your_mysql_password"
   ```
2. Compile and run:
   ```bash
   ./run.sh
   ```
3. Open [http://localhost:8080/](http://localhost:8080/) in your browser.

### Method 2: Deploy WAR to Apache Tomcat
```bash
./build-war.sh
cp target/lecturer-java.war $CATALINA_HOME/webapps/
```
Then open `http://localhost:8080/lecturer-java/`.
