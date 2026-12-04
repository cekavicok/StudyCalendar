# StudyCalendar
A self-hosted study planner with a calendar, Pomodoro sessions, automatic study logs, session notes, and a GitHub-style activity heatmap. Built with Java’s built-in HttpServer, SQLite, and vanilla HTML, CSS, and JavaScript.

The current prototype runs on localhost. Sign in as the configured test user
to browse the month calendar and read or save a day's description in SQLite.

## Project structure

```text
StudyCalendar/

├── src/
│   ├── Main.java                     # Java entry point and route registration
│   ├── handlers/
│   │   ├── LoginHandler.java         # Sign-in, sign-out, and session cookies
│   │   └── StudyDayHandler.java      # Read and save day descriptions over HTTP
│   └── queries/
│       ├── StudyDayRepository.java   # Read and save day descriptions in SQLite
│       └── UserRepository.java       # SQLite credential lookup for the test user
├── front/
│   ├── index.html      # Calendar markup served at /
│   ├── login.html      # Sign-in form served at /login
│   ├── script.js       # Month navigation, date selection, and description editing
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
