-- ==========================================================
-- Lecturer Availability Management System
-- Database Schema for MySQL
-- Database: lecturer_availability
-- ==========================================================

CREATE DATABASE IF NOT EXISTS lecturer_availability;
USE lecturer_availability;

DROP TABLE IF EXISTS lecturers;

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
