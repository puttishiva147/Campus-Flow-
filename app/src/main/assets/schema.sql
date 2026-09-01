-- ====================================================================
-- CampusFlow SQLite Schema Definition & Initialization Script
-- Designed for Local Storage, Offline Synchronization, and Alarms
-- ====================================================================

PRAGMA foreign_keys = ON;

-- 1. Classes / Timetable Table
-- Represents the student's weekly recurring class schedules
CREATE TABLE IF NOT EXISTS classes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject TEXT NOT NULL,
    day_of_week INTEGER NOT NULL CHECK (day_of_week BETWEEN 1 AND 7), -- 1 = Monday, ..., 7 = Sunday
    start_time TEXT NOT NULL,                                         -- HH:mm format (e.g., "09:00")
    end_time TEXT NOT NULL,                                           -- HH:mm format (e.g., "09:50")
    classroom TEXT NOT NULL,
    teacher TEXT,
    type TEXT DEFAULT 'Lecture' CHECK (type IN ('Lecture', 'Practical', 'Seminar', 'Break'))
);

-- Index for speedy lookups during real-time dashboard calculations (by current day and hour)
CREATE INDEX IF NOT EXISTS idx_classes_schedule 
ON classes (day_of_week, start_time);


-- 2. Reminders Table
-- Stores upcoming notification alarms generated automatically by the engine
CREATE TABLE IF NOT EXISTS reminders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    type TEXT NOT NULL CHECK (type IN ('lecture', 'exam', 'assignment', 'general')),
    trigger_time INTEGER NOT NULL,                                    -- Epoch Milliseconds timestamp
    is_active INTEGER DEFAULT 1 CHECK (is_active IN (0, 1)),          -- 1 = Active / Scheduled, 0 = Inactive / Fired / Cancelled
    associated_ref_id INTEGER                                         -- Links back to foreign source item ID (e.g. classes.id, exams.id)
);

CREATE INDEX IF NOT EXISTS idx_reminders_trigger 
ON reminders (trigger_time) WHERE is_active = 1;


-- 3. Attendance Table
-- Manages attendance state across the registered course subjects
CREATE TABLE IF NOT EXISTS attendance (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject TEXT NOT NULL UNIQUE,                                     -- Enforces single entry per subject
    total_lectures INTEGER DEFAULT 0 CHECK (total_lectures >= 0),
    attended INTEGER DEFAULT 0 CHECK (attended >= 0),
    missed INTEGER DEFAULT 0 CHECK (missed >= 0),
    CONSTRAINT chk_total_ lectures CHECK (total_lectures = attended + missed)
);


-- 4. Assignments Table
-- Tracks student academic assignments and due dates
CREATE TABLE IF NOT EXISTS assignments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    subject TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    due_date TEXT NOT NULL,                                           -- YYYY-MM-DD format
    is_completed INTEGER DEFAULT 0 CHECK (is_completed IN (0, 1)),    -- 0 = Pending, 1 = Completed
    priority TEXT DEFAULT 'Medium' CHECK (priority IN ('High', 'Medium', 'Low'))
);

CREATE INDEX IF NOT EXISTS idx_assignments_duedate 
ON assignments (due_date) WHERE is_completed = 0;


-- ====================================================================
-- Initial Seed & Local Storage Initialization Scripts
-- ====================================================================

-- Seed Initial Classes for a balanced CS/Engineering schedule
INSERT INTO classes (subject, day_of_week, start_time, end_time, classroom, teacher, type) VALUES
('Computer Networks', 1, '09:00', '09:50', 'Lab 3', 'Dr. Aris Thorne', 'Practical'),
('Database Management', 1, '10:00', '10:50', 'Room 402', 'Prof. Sarah Vance', 'Lecture'),
('Software Engineering', 1, '11:00', '11:50', 'Auditorium A', 'Dr. Emily Brooks', 'Lecture'),
('Algorithms & Complexity', 2, '09:00', '09:50', 'Room 301', 'Prof. Sarah Vance', 'Lecture'),
('Computer Networks', 2, '13:00', '13:50', 'Room 402', 'Dr. Aris Thorne', 'Lecture'),
('Database Management', 3, '10:00', '10:50', 'Lab 1', 'Prof. Sarah Vance', 'Practical'),
('Software Engineering', 3, '14:00', '14:50', 'Room 402', 'Dr. Emily Brooks', 'Lecture'),
('Algorithms & Complexity', 4, '11:00', '11:50', 'Room 301', 'Prof. Sarah Vance', 'Lecture'),
('Operating Systems', 5, '09:00', '10:50', 'Lab 2', 'Dr. Keith Stern', 'Practical'),
('Cybersecurity Seminar', 5, '11:00', '11:50', 'Auditorium B', 'Guest Speaker', 'Seminar');

-- Initialize Attendance Tracker with corresponding subjects
INSERT INTO attendance (subject, total_lectures, attended, missed) VALUES
('Computer Networks', 12, 10, 2),
('Database Management', 15, 14, 1),
('Software Engineering', 10, 8, 2),
('Algorithms & Complexity', 14, 13, 1),
('Operating Systems', 8, 8, 0),
('Cybersecurity Seminar', 2, 2, 0);

-- Populate Sample Impending Assignments
INSERT INTO assignments (subject, title, description, due_date, is_completed, priority) VALUES
('Database Management', 'Term Project Phase 1', 'Design SQL schema & execute relational normalization diagrams.', '2026-07-25', 0, 'High'),
('Computer Networks', 'Socket Programming Lab', 'Implement a reliable multi-threaded client-server TCP file transfer utility.', '2026-07-28', 0, 'Medium'),
('Software Engineering', 'Weekly Sprint Retrospective', 'Submit the individual team contribution report on GitHub Projects board.', '2026-07-20', 1, 'Low');
