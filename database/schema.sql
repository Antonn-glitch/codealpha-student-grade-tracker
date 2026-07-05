-- ============================================================
-- Student Grade Tracker - PostgreSQL Schema
-- ============================================================
-- Run this once, after creating the database, e.g.:
--   createdb student_tracker
--   psql -d student_tracker -f schema.sql
-- ============================================================

DROP TABLE IF EXISTS scores;
DROP TABLE IF EXISTS students;

CREATE TABLE students (
    id          SERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    roll_number VARCHAR(50) UNIQUE NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE scores (
    id          SERIAL PRIMARY KEY,
    student_id  INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    subject     VARCHAR(100) NOT NULL,
    score       NUMERIC(5,2) NOT NULL CHECK (score >= 0 AND score <= 100),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_scores_student_id ON scores(student_id);

-- ============================================================
-- Optional sample data (safe to delete / comment out)
-- ============================================================