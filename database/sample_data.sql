-- ==========================================================
-- Lecturer Availability Management System
-- Sample Seed Data for MySQL
-- Default password for all lecturers: admin123
-- SHA-256 Hash: 240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9
-- ==========================================================

USE lecturer_availability;

INSERT INTO lecturers (name, email, password, department, subject, room_number, status, message, updated_at) VALUES
('Dr. Alan Turing', 'alan.turing@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Theory of Computation', 'CS-201', 'AVAILABLE', 'Available for consultation until 4:00 PM', NOW()),
('Prof. Ada Lovelace', 'ada.lovelace@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Data Structures & Algorithms', 'CS-204', 'BUSY', 'Conducting Lab Session in CS Lab 2', NOW() - INTERVAL 15 MINUTE),
('Dr. Richard Feynman', 'richard.feynman@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Physics', 'Quantum Mechanics', 'PH-105', 'AVAILABLE', 'Free to discuss project doubts', NOW() - INTERVAL 5 MINUTE),
('Dr. Marie Curie', 'marie.curie@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Chemistry', 'Nuclear Chemistry', 'CH-302', 'ABSENT', 'Attending National Science Conference', NOW() - INTERVAL 2 HOUR),
('Prof. Claude Shannon', 'claude.shannon@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Electrical Engineering', 'Information Theory & Signals', 'EE-110', 'AVAILABLE', 'In office for student hours', NOW() - INTERVAL 30 MINUTE),
('Dr. Katherine Johnson', 'katherine.johnson@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Mathematics', 'Applied Calculus & Orbital Mechanics', 'MA-208', 'BUSY', 'Department Curriculum Meeting until 3 PM', NOW() - INTERVAL 45 MINUTE),
('Prof. Nikola Tesla', 'nikola.tesla@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Electrical Engineering', 'AC Power Systems', 'EE-205', 'ABSENT', 'Off campus - Field visit at substation', NOW() - INTERVAL 3 HOUR),
('Dr. Grace Hopper', 'grace.hopper@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Compiler Design & Architecture', 'CS-301', 'AVAILABLE', 'Drop in for project guidance', NOW() - INTERVAL 10 MINUTE);
