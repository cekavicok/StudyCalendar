# StudyCalendar
A self-hosted study planner with a calendar, focus sessions, daily study totals, and session notes. Built with Java’s built-in HttpServer, SQLite, and vanilla HTML, CSS, and JavaScript.

The current prototype runs on localhost and supports separate household
accounts. Sign in with an account already in SQLite to browse the calendar,
save day descriptions, and start or stop a focus session. Sessions default to
40 minutes, accept a custom duration, and resume from their saved deadline
after a refresh or server restart.

Select a calendar date to view its completed sessions, daily study total, and
session notes. You can add or edit notes from the journal. The server's system
time zone determines calendar dates and daily totals.

## Project structure

```text
StudyCalendar/

├── src/
│   ├── Main.java                     # Java entry point and route registration
│   ├── handlers/
│   │   ├── FocusSessionHandler.java   # Start, look up, and stop sessions over HTTP
│   │   ├── LoginHandler.java         # Sign-in, sign-out, and session cookies
│   │   ├── StudyDayHandler.java      # Read and save day descriptions over HTTP
│   │   └── StudyJournalHandler.java  # Daily journal, range totals, and session notes
│   ├── queries/
│   │   ├── FocusSessionRepository.java # Store, complete, and query sessions and notes
│   │   ├── StudyDayRepository.java    # Read and save day descriptions in SQLite
│   │   └── UserRepository.java        # Look up and create accounts in SQLite
│   └── services/
│       ├── FocusSessionService.java  # Session duration, deadlines, and expiry
│       └── StudyJournalService.java  # Day and range totals, plus note validation
├── front/
│   ├── index.html      # Calendar, focus timer, and journal served at /
│   ├── login.html      # Sign-in form served at /login
│   ├── script.js       # Calendar navigation, countdown, and description and note editing
│   └── style.css       # Placeholder for calendar styles
├── db/
│   └── schema.sql      # SQLite tables and session constraints
├── .idea/              # IntelliJ IDEA project settings
├── .gitignore          # Git ignore rules
├── INSTRUCTIONS.md     # Development setup and troubleshooting
├── LICENSE
└── README.md
```

## Development

See [INSTRUCTIONS.md](INSTRUCTIONS.md) for development setup and troubleshooting.
Startup no longer requires `STUDYCALENDAR_USER_ID`. Sign in using an account
that exists in the local database.
