CREATE TABLE IF NOT EXISTS Users (
    Id INTEGER PRIMARY KEY AUTOINCREMENT,
    Username TEXT NOT NULL UNIQUE,
    Name TEXT NOT NULL CHECK (length(Name) < 50),
    Surname TEXT NOT NULL CHECK (length(Surname) < 50),
    PasswordHash TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS StudyDays (
    IdUser INTEGER NOT NULL REFERENCES Users(Id),
    LocalDate TEXT NOT NULL,
    Description TEXT,
    PRIMARY KEY (IdUser, LocalDate)
);

CREATE TABLE IF NOT EXISTS Session (
    Id INTEGER PRIMARY KEY,
    IdUser INTEGER NOT NULL REFERENCES Users(Id),
    -- Timestamps are Unix seconds in UTC.
    StartedAt INTEGER NOT NULL,
    PlannedEndAt INTEGER NOT NULL CHECK (PlannedEndAt > StartedAt),
    CompletedAt INTEGER CHECK (CompletedAt >= StartedAt),
    Note TEXT CHECK(length(Note) < 500)
);

CREATE UNIQUE INDEX IF NOT EXISTS OneActiveSessionPerUser
    ON Session (IdUser)
    WHERE CompletedAt IS NULL;
