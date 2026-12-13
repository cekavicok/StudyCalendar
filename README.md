# StudyCalendar
A self-hosted study planner with a calendar, Pomodoro sessions, automatic study logs, session notes, and a GitHub-style activity heatmap. Built with Java’s built-in HttpServer, SQLite, and vanilla HTML, CSS, and JavaScript.

The current prototype runs on localhost. Sign in as the configured test user
to browse the month calendar, save day descriptions, and start or stop a focus
session. Sessions default to 40 minutes, accept a custom duration, and resume
from their saved deadline after a refresh or server restart.

## Project structure

```text
StudyCalendar/

├── src/
│   ├── Main.java                     # Java entry point and route registration
│   ├── handlers/
│   │   ├── FocusSessionHandler.java   # Start, look up, and stop sessions over HTTP
│   │   ├── LoginHandler.java         # Sign-in, sign-out, and session cookies
│   │   └── StudyDayHandler.java      # Read and save day descriptions over HTTP
│   ├── queries/
│   │   ├── FocusSessionRepository.java # Store and complete sessions in SQLite
│   │   ├── StudyDayRepository.java    # Read and save day descriptions in SQLite
│   │   └── UserRepository.java        # SQLite credential lookup for the test user
│   └── services/
│       └── FocusSessionService.java  # Session duration, deadlines, and expiry
├── front/
│   ├── index.html      # Calendar and focus timer served at /
│   ├── login.html      # Sign-in form served at /login
│   ├── script.js       # Calendar navigation, description editing, and countdown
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
