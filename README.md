# StudyCalendar
A self-hosted study planner with a calendar, Pomodoro sessions, automatic study logs, session notes, and a GitHub-style activity heatmap. Built with Java’s built-in HttpServer, SQLite, and vanilla HTML, CSS, and JavaScript.

The current prototype serves a browsable month calendar and reads the selected
day's description from SQLite. It runs on localhost and uses a configured test
user. Login and focus sessions are planned.

## Project structure

```text
StudyCalendar/

├── src/
│   ├── Main.java                     # Java entry point and route registration
│   ├── handlers/
│   │   └── StudyDayHandler.java      # Day-description HTTP endpoint
│   └── queries/
│       └── StudyDayRepository.java   # SQLite lookup for a day's description
├── front/
│   ├── index.html      # Calendar markup served at /
│   ├── script.js       # Month navigation, date selection, and description display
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
