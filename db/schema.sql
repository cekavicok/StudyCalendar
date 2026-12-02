CREATE TABLE IF NOT EXISTS Users (
    Id INTEGER PRIMARY KEY AUTOINCREMENT,
    Username TEXT NOT NULL UNIQUE,
    Name TEXT NOT NULL CHECK (length(Name) < 50),
    Surname TEXT NOT NULL CHECK (length(Surname) < 50),
    Password_hash TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS StudyDays (
    User_id INTEGER NOT NULL REFERENCES Users(Id),
    Local_date TEXT NOT NULL,
    Description TEXT,
    PRIMARY KEY (User_id, Local_date)
);

CREATE TABLE IF NOT EXISTS Session (
    Id INTEGER PRIMARY KEY,
    User_id INTEGER NOT NULL REFERENCES Users(Id),
    -- Timestamps are Unix seconds in UTC.
    Started_at INTEGER NOT NULL,
    Planned_end_at INTEGER NOT NULL CHECK (Planned_end_at > Started_at),
    Completed_at INTEGER CHECK (Completed_at >= Started_at),
    Note TEXT CHECK(length(Note) < 500)
);

CREATE UNIQUE INDEX IF NOT EXISTS OneActiveSessionPerUser
    ON Session (User_id)
    WHERE Completed_at IS NULL;
