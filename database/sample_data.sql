-- ==========================================================
-- Lecturer Availability Management System
-- Idempotent Sample Seed Data for MySQL (INSERT IGNORE)
-- Admin & Lecturer demo password: admin123
--   SHA-256: 240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9
-- Student demo password: student123
--   SHA-256: 703b0a3d6ad75b649a28adde7d83c6251da457549263bc7ff45ec709b0a8448b
-- ==========================================================

-- 1. Seed Users (id 1 = Admin, 2..9 = Lecturers, 10..12 = Students)
INSERT IGNORE INTO users (id, name, email, password, role, department, is_active) VALUES
(1, 'System Administrator', 'admin@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'ADMIN', 'Administration', 1),
(2, 'Dr. Alan Turing', 'alan.turing@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Computer Science', 1),
(3, 'Prof. Ada Lovelace', 'ada.lovelace@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Computer Science', 1),
(4, 'Dr. Richard Feynman', 'richard.feynman@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Physics', 1),
(5, 'Dr. Marie Curie', 'marie.curie@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Chemistry', 1),
(6, 'Prof. Claude Shannon', 'claude.shannon@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Electrical Engineering', 1),
(7, 'Dr. Katherine Johnson', 'katherine.johnson@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Mathematics', 1),
(8, 'Prof. Nikola Tesla', 'nikola.tesla@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Electrical Engineering', 1),
(9, 'Dr. Grace Hopper', 'grace.hopper@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'LECTURER', 'Computer Science', 1),
(10, 'Alice Johnson', 'alice.student@university.edu', '703b0a3d6ad75b649a28adde7d83c6251da457549263bc7ff45ec709b0a8448b', 'STUDENT', 'Computer Science', 1),
(11, 'Bob Martinez', 'bob.student@university.edu', '703b0a3d6ad75b649a28adde7d83c6251da457549263bc7ff45ec709b0a8448b', 'STUDENT', 'Physics', 1),
(12, 'Carol Lee', 'carol.student@university.edu', '703b0a3d6ad75b649a28adde7d83c6251da457549263bc7ff45ec709b0a8448b', 'STUDENT', 'Mathematics', 1);

-- 2. Seed Lecturers (id 1..8 linked to users 2..9)
INSERT IGNORE INTO lecturers (id, user_id, name, email, password, department, subject, room_number, status, message, updated_at) VALUES
(1, 2, 'Dr. Alan Turing', 'alan.turing@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Theory of Computation', 'CS-201', 'AVAILABLE', 'Available for consultation until 4:00 PM', NOW()),
(2, 3, 'Prof. Ada Lovelace', 'ada.lovelace@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Data Structures & Algorithms', 'CS-204', 'BUSY', 'Conducting Lab Session in CS Lab 2', NOW() - INTERVAL 15 MINUTE),
(3, 4, 'Dr. Richard Feynman', 'richard.feynman@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Physics', 'Quantum Mechanics', 'PH-105', 'AVAILABLE', 'Free to discuss project doubts', NOW() - INTERVAL 5 MINUTE),
(4, 5, 'Dr. Marie Curie', 'marie.curie@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Chemistry', 'Nuclear Chemistry', 'CH-302', 'ABSENT', 'Attending National Science Conference', NOW() - INTERVAL 2 HOUR),
(5, 6, 'Prof. Claude Shannon', 'claude.shannon@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Electrical Engineering', 'Information Theory & Signals', 'EE-110', 'AVAILABLE', 'In office for student hours', NOW() - INTERVAL 30 MINUTE),
(6, 7, 'Dr. Katherine Johnson', 'katherine.johnson@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Mathematics', 'Applied Calculus & Orbital Mechanics', 'MA-208', 'BUSY', 'Department Curriculum Meeting until 3 PM', NOW() - INTERVAL 45 MINUTE),
(7, 8, 'Prof. Nikola Tesla', 'nikola.tesla@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Electrical Engineering', 'AC Power Systems', 'EE-205', 'ABSENT', 'Off campus - Field visit at substation', NOW() - INTERVAL 3 HOUR),
(8, 9, 'Dr. Grace Hopper', 'grace.hopper@university.edu', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Computer Science', 'Compiler Design & Architecture', 'CS-301', 'AVAILABLE', 'Drop in for project guidance', NOW() - INTERVAL 10 MINUTE);

-- 3. Seed Weekly Timetable Slots (AVAILABLE office hours & OCCUPIED classes)
INSERT IGNORE INTO timetable_slots (id, lecturer_id, day_of_week, start_time, end_time, slot_status, title, room_number) VALUES
(1, 1, 'MONDAY', '09:00:00', '10:30:00', 'OCCUPIED', 'CS301 Automata Lecture', 'LH-101'),
(2, 1, 'MONDAY', '11:00:00', '12:00:00', 'AVAILABLE', 'Student Office Hours', 'CS-201'),
(3, 1, 'TUESDAY', '14:00:00', '15:00:00', 'AVAILABLE', 'Thesis & Project Guidance', 'CS-201'),
(4, 1, 'WEDNESDAY', '10:00:00', '11:00:00', 'AVAILABLE', 'Doubt Clearing Session', 'CS-201'),
(5, 1, 'THURSDAY', '15:00:00', '16:30:00', 'OCCUPIED', 'Faculty Research Seminar', 'Conf-B'),
(6, 1, 'FRIDAY', '11:00:00', '12:30:00', 'AVAILABLE', 'Open Consultation', 'CS-201'),
(7, 2, 'MONDAY', '10:00:00', '12:00:00', 'OCCUPIED', 'Algorithms Lab Session', 'CS-Lab 2'),
(8, 2, 'TUESDAY', '11:00:00', '12:00:00', 'AVAILABLE', 'DSA Office Hours', 'CS-204'),
(9, 2, 'THURSDAY', '14:00:00', '15:00:00', 'AVAILABLE', 'Student Mentoring', 'CS-204'),
(10, 3, 'MONDAY', '14:00:00', '15:00:00', 'AVAILABLE', 'Quantum Mechanics Q&A', 'PH-105'),
(11, 3, 'WEDNESDAY', '11:00:00', '12:00:00', 'AVAILABLE', 'Lab Project Discussion', 'PH-105'),
(12, 3, 'FRIDAY', '09:30:00', '11:00:00', 'OCCUPIED', 'Physics 201 Lecture', 'PH-Hall'),
(13, 4, 'TUESDAY', '10:00:00', '11:00:00', 'AVAILABLE', 'Chemistry Consultation', 'CH-302'),
(14, 4, 'THURSDAY', '13:00:00', '14:00:00', 'OCCUPIED', 'Radiation Lab Supervision', 'CH-Lab 1'),
(15, 5, 'MONDAY', '15:00:00', '16:00:00', 'AVAILABLE', 'Signal Processing Hours', 'EE-110'),
(16, 5, 'WEDNESDAY', '14:00:00', '15:00:00', 'AVAILABLE', 'Student Consultation', 'EE-110'),
(17, 6, 'TUESDAY', '15:00:00', '16:00:00', 'AVAILABLE', 'Calculus Office Hours', 'MA-208'),
(18, 6, 'FRIDAY', '10:00:00', '11:00:00', 'AVAILABLE', 'Research Advising', 'MA-208'),
(19, 7, 'THURSDAY', '11:00:00', '12:00:00', 'AVAILABLE', 'Power Systems Mentoring', 'EE-205'),
(20, 8, 'MONDAY', '13:00:00', '14:00:00', 'AVAILABLE', 'Compiler Design Office Hours', 'CS-301'),
(21, 8, 'WEDNESDAY', '15:00:00', '16:00:00', 'AVAILABLE', 'Open Consultation', 'CS-301'),
(22, 8, 'FRIDAY', '14:00:00', '15:30:00', 'OCCUPIED', 'Systems Architecture Lecture', 'LH-202');

-- 4. Seed Appointments (Completed, Accepted, Pending, Rescheduled)
INSERT IGNORE INTO appointments (id, student_id, lecturer_id, slot_id, appointment_date, start_time, end_time, reason, status, lecturer_note) VALUES
(1, 10, 1, 2, DATE_SUB(CURDATE(), INTERVAL 4 DAY), '11:00:00', '11:30:00', 'Discuss Turing machine assignment proof', 'COMPLETED', 'Great progress on the proof.'),
(2, 11, 3, 10, DATE_SUB(CURDATE(), INTERVAL 3 DAY), '14:00:00', '14:30:00', 'Clarify wave-particle duality lab report', 'COMPLETED', 'Reviewed lab calculations.'),
(3, 12, 6, 17, DATE_SUB(CURDATE(), INTERVAL 2 DAY), '15:00:00', '15:30:00', 'Review numerical integration project', 'COMPLETED', 'Approved project proposal.'),
(4, 10, 8, 20, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '13:00:00', '13:30:00', 'Compiler AST optimization doubt', 'ACCEPTED', 'Confirmed, see you in CS-301.'),
(5, 10, 2, 8, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '11:00:00', '11:30:00', 'Graph traversal complexity review', 'PENDING', ''),
(6, 11, 1, 3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '14:00:00', '14:30:00', 'Final year project topic discussion', 'RESCHEDULED', 'Moved to 2:00 PM due to morning lecture.');

-- 5. Seed Notifications for Students
INSERT IGNORE INTO notifications (id, user_id, appointment_id, title, message, type, is_read) VALUES
(1, 10, 4, 'Appointment Confirmed', 'Dr. Grace Hopper accepted your appointment for tomorrow at 13:00.', 'CONFIRMED', 0),
(2, 10, 1, 'Appointment Completed', 'Your appointment with Dr. Alan Turing was marked completed. Share your feedback!', 'INFO', 1),
(3, 11, 6, 'Appointment Rescheduled', 'Dr. Alan Turing rescheduled your appointment to 14:00 - 14:30.', 'RESCHEDULED', 0),
(4, 12, 3, 'Appointment Completed', 'Your appointment with Dr. Katherine Johnson is complete. Rate your session!', 'INFO', 0);

-- 6. Seed Feedback & Ratings for Completed Appointments
INSERT IGNORE INTO feedback (id, appointment_id, lecturer_id, student_id, rating, comment) VALUES
(1, 1, 1, 10, 5, 'Dr. Turing explained decidability concepts crystal clearly and helped debug my proof.'),
(2, 2, 3, 11, 5, 'Very approachable and enthusiastic! Answered all my quantum lab questions patiently.'),
(3, 3, 6, 12, 4, 'Insightful feedback on numerical stability and clear guidance on next milestones.');
