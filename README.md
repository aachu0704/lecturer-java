# Lecturer Availability Management System (`lecturer-java`)

A web-based **Lecturer Availability Management System** built with **Core Java**, **JDBC**, and **MySQL**, featuring a modern college-management dashboard with real-time status indicators, auto-refresh, department filtering, and secure lecturer authentication.

---

## 📌 Project Overview

In busy college and university campuses, students often spend valuable time walking between faculty offices only to discover that a professor is busy in a meeting, in a laboratory session, or absent from campus. 

The **Lecturer Availability System** solves this problem by providing:
1. **A Public Student Dashboard:** Allows students to instantly check any lecturer's current availability (`AVAILABLE`, `BUSY`, or `ABSENT`), room number, subject, and status notes with automatic real-time updates every 15 seconds.
2. **A Secure Lecturer Portal:** Allows faculty members to log in securely, update their real-time availability status, specify their current room/office, and publish quick explanatory notes (e.g., *"Available for project doubts until 4:00 PM"*).

---

## 🚀 Key Features

### 👨‍🎓 For Students (Public Access)
- **Live Availability Cards:** View individual cards for each lecturer with distinct color-coded status badges:
  - 🟢 **AVAILABLE** – Free to meet students.
  - 🔴 **BUSY** – Occupied in class, meeting, or lab.
  - ⚪ **ABSENT** – Not present on campus today.
- **Search Functionality:** Instant real-time search across lecturer names and subjects.
- **Department Filtering:** Filter faculty members by department (e.g., Computer Science, Electrical Engineering, Mathematics, Physics, Chemistry).
- **Status Filtering:** Filter by availability state (All, Available, Busy, Absent).
- **Auto-Refresh:** Dashboard automatically synchronizes availability status every **15 seconds** with an animated countdown indicator.
- **Manual Refresh:** Instant manual refresh button.
- **Status Notes & Timestamps:** View room location, custom message, and human-readable last updated time (*"Just now"*, *"15 mins ago"*).

### 👨‍🏫 For Lecturers (Authenticated Access)
- **Secure Authentication:** Protected login using SHA-256 hashed password verification and session cookies (`JSESSIONID`).
- **Dashboard Profile:** View name, email, department, and assigned subject.
- **Status Management:** Single-click toggle between `AVAILABLE`, `BUSY`, and `ABSENT`.
- **Custom Status Message:** Post explanatory notes for students (*"Holding office hours in Lab 2"*).
- **Room Number Updates:** Update current office or room location dynamically.
- **Live Student View Preview:** Preview exactly how your card appears to students in real time.
- **Secure Logout:** Terminate session with one click.

---

## 🛠️ Technology Stack

| Layer | Technology | Details |
|---|---|---|
| **Backend** | Java (Core Java) | Java SE 8+ / OpenJDK 21/27 (Zero Spring Boot) |
| **Servlet API** | `javax.servlet` | Servlets for auth and availability management |
| **Database** | MySQL | Relational database (`lecturer_availability`) |
| **Connectivity** | JDBC | `mysql-connector-j` with `PreparedStatement` |
| **Security** | SHA-256 | Cryptographic password hashing (`MessageDigest`) |
| **JSON** | Gson | Fast, reliable JSON serialization |
| **Frontend** | HTML5, CSS3, JavaScript | Pure vanilla ES6, modern responsive flex/grid |
| **Server** | Built-in / Apache Tomcat | Standalone embedded runner + WAR packaging |

---

## 📏 Strict Java Code Line Count Verification

In strict compliance with project requirements:
- **Total Java source code must be below 600 lines.**
- **Target range: 400–550 lines of Java code.**

### Exact Line Counts (`src/*.java`)

| File | Path | Lines | Purpose |
|---|---|---|---|
| `DBConnection.java` | `src/DBConnection.java` | **40** | MySQL JDBC connection & error handling |
| `Lecturer.java` | `src/Lecturer.java` | **51** | Model entity POJO with fields & accessors |
| `LecturerDAO.java` | `src/LecturerDAO.java` | **126** | Prepared statements, queries, SHA-256 hashing |
| `AuthServlet.java` | `src/AuthServlet.java` | **93** | Login, logout, session verification servlet |
| `LecturerServlet.java` | `src/LecturerServlet.java` | **78** | Lecturer listing, filters, status update servlet |
| `Server.java` | `src/Server.java` | **143** | Embedded standalone HTTP server & router |
| **TOTAL** | All `.java` files combined | **531** | **Strictly under 600 (Target: 400–550)** |

---

## 📂 Project Structure

```
lecturer-java/
├── compile.sh              # One-step compilation script
├── run.sh                  # One-step execution script (runs built-in server)
├── build-war.sh            # Packages standard WAR file for Apache Tomcat
├── .gitignore              # Ignores compiled classes and binaries
├── README.md               # Documentation and guides
├── database/
│   ├── schema.sql          # MySQL database schema (tables, constraints, indices)
│   └── sample_data.sql     # Seed data with 8 realistic lecturers (SHA-256 passwords)
├── lib/
│   ├── mysql-connector-j-8.3.0.jar  # MySQL JDBC Driver
│   ├── javax.servlet-api-4.0.1.jar  # Standard Servlet API
│   └── gson-2.10.1.jar              # JSON parser
├── src/
│   ├── DBConnection.java   # Database connection manager
│   ├── Lecturer.java       # Entity model
│   ├── LecturerDAO.java    # Data access object with PreparedStatements
│   ├── AuthServlet.java    # Authentication controller
│   ├── LecturerServlet.java# Availability & filtering controller
│   └── Server.java         # Standalone HTTP server runner
└── web/
    ├── index.html          # Public student availability dashboard
    ├── login.html          # Lecturer sign-in portal
    ├── dashboard.html      # Lecturer status update management portal
    ├── css/
    │   └── style.css       # Clean college-management styling
    ├── js/
    │   └── script.js       # Live search, filters, auto-refresh, API calls
    └── WEB-INF/
        └── web.xml         # Deployment descriptor for Apache Tomcat
```

---

## 🗄️ Database Setup (MySQL)

### 1. Create the Database & Tables
Log in to your MySQL terminal or MySQL Workbench:

```bash
mysql -u root -p < database/schema.sql
```

Or execute the SQL manually:
```sql
CREATE DATABASE IF NOT EXISTS lecturer_availability;
USE lecturer_availability;

CREATE TABLE lecturers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    department VARCHAR(100) NOT NULL,
    subject VARCHAR(100) NOT NULL,
    room_number VARCHAR(50) NOT NULL,
    status ENUM('AVAILABLE', 'BUSY', 'ABSENT') NOT NULL DEFAULT 'AVAILABLE',
    message VARCHAR(255) DEFAULT '',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_department (department),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

### 2. Insert Sample Seed Data
Load realistic test faculty members:

```bash
mysql -u root -p < database/sample_data.sql
```

> **Default Password:** All sample accounts have the password set to `admin123`.

---

## 🔑 Demo Lecturer Accounts

Use any of the following accounts to log into the Lecturer Portal (`/login.html`):

| Name | Department | Email | Password | Initial Status |
|---|---|---|---|---|
| **Dr. Alan Turing** | Computer Science | `alan.turing@university.edu` | `admin123` | AVAILABLE |
| **Prof. Ada Lovelace** | Computer Science | `ada.lovelace@university.edu` | `admin123` | BUSY |
| **Dr. Richard Feynman**| Physics | `richard.feynman@university.edu` | `admin123` | AVAILABLE |
| **Dr. Marie Curie** | Chemistry | `marie.curie@university.edu` | `admin123` | ABSENT |
| **Prof. Claude Shannon**| Electrical Eng. | `claude.shannon@university.edu` | `admin123` | AVAILABLE |
| **Dr. Katherine Johnson**| Mathematics | `katherine.johnson@university.edu` | `admin123` | BUSY |

---

## 💻 How to Run the Application

You can run the application in two different ways depending on your environment:

### Method 1: Standalone Runner (Beginner-Friendly, 0 Setup!)

No external server installation (Tomcat) is required. The project includes `Server.java`, which uses Java's built-in `com.sun.net.httpserver`:

1. **Configure MySQL Credentials (if different from default `root` / `password`):**
   ```bash
   export DB_URL="jdbc:mysql://localhost:3306/lecturer_availability?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
   export DB_USER="root"
   export DB_PASS="your_password"
   ```

2. **Run with one command:**
   ```bash
   ./run.sh
   ```
   Or manually:
   ```bash
   javac -cp "lib/*" -d bin src/*.java
   java -cp "bin:lib/*" Server
   ```

3. **Open in your browser:**
   ```
   http://localhost:8080/
   ```

---

### Method 2: Deploy to Apache Tomcat (Standard Servlet Container)

If you prefer deploying to Apache Tomcat (Tomcat 9, 10, or 11):

1. **Package the WAR file:**
   ```bash
   ./build-war.sh
   ```
   This creates `target/lecturer-java.war`.

2. **Deploy to Tomcat:**
   - Copy `target/lecturer-java.war` into Tomcat's `webapps/` folder:
     ```bash
     cp target/lecturer-java.war $CATALINA_HOME/webapps/
     ```
   - Start Tomcat:
     ```bash
     $CATALINA_HOME/bin/startup.sh
     ```

3. **Access the Application:**
   ```
   http://localhost:8080/lecturer-java/
   ```

---

## 🧪 Tested Scenarios

All core user flows and edge cases have been rigorously tested:

1. **Student opens the dashboard:** Renders all lecturer cards, calculates live counts (Total, Available, Busy, Absent), starts 15-second countdown timer.
2. **Student searches for a lecturer:** Real-time debounced query filters matching cards by name or subject.
3. **Student filters lecturers by department:** Dropdown dynamically populated from database; filters cards by chosen department.
4. **Lecturer logs in successfully:** Valid email/password verifies against SHA-256 hash, creates HTTP session cookie, redirects to portal.
5. **Lecturer changes status:** Updates status from `AVAILABLE` to `BUSY`, adds explanation note, updates room number.
6. **Student sees updated status:** Student dashboard displays updated color badge, room, and note within 15 seconds (or immediately on refresh).
7. **Invalid login credentials:** Rejects incorrect password with HTTP 401 and displays clear red warning alert.
8. **Empty field validation:** Form prevents submission of empty email or password with client and server-side checks.
9. **Database connection failure handled gracefully:** When MySQL server is stopped, backend returns structured HTTP 500 error and frontend displays a clear non-crashing alert banner.
10. **Lecturer logs out:** Session cookie invalidated, redirects back to public dashboard.

---

## 🎨 UI Design & Visual Indicators

- **Color Palette:**
  - Primary Theme: Deep Collegiate Blue (`#1e40af`, `#2563eb`)
  - Background: Crisp Slate Light-Grey (`#f8fafc`, `#f1f5f9`)
  - Cards: Pure White (`#ffffff`) with subtle rounded borders (`12px`) and elevation
- **Status Indicators:**
  - 🟢 **Available:** Soft green background (`#dcfce7`), emerald text (`#15803d`), pulsing dot (`#16a34a`)
  - 🔴 **Busy:** Soft red background (`#fee2e2`), crimson text (`#b91c1c`), dot (`#dc2626`)
  - ⚪ **Absent:** Neutral slate background (`#f1f5f9`), slate text (`#475569`), dot (`#64748b`)
- **Responsive Layout:**
  - Desktop: Multi-column responsive grid (3-4 columns).
  - Tablet & Mobile: Auto-wrapping single/dual column with full touch support.

---

## 🔮 Future Improvements

1. **Email/SMS Notifications:** Enable students to subscribe to a specific lecturer's availability and receive push notifications when they become available.
2. **Office Hours Schedule:** Add a weekly scheduled timetable alongside real-time availability.
3. **Queue / Appointment Booking:** Allow students to request a 10-minute slot during available hours.
4. **SSO Integration:** Connect with university Google Workspace / LDAP Single Sign-On.
