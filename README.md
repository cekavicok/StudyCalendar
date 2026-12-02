# StudyCalendar
A self-hosted study planner with a calendar, Pomodoro sessions, automatic study logs, session notes, and a GitHub-style activity heatmap. Built with Java’s built-in HttpServer, SQLite, and vanilla HTML, CSS, and JavaScript.

The current prototype serves a browsable month calendar with date selection.
The SQLite schema defines users, study days, and study sessions. The Java
server does not connect to the database yet.

## Project structure

```text
StudyCalendar/
├── src/
│   └── Main.java       # Java entry point and HTTP server
├── front/
│   ├── index.html      # Calendar markup served at /
│   ├── script.js       # Month navigation and date selection
│   └── style.css       # Placeholder for calendar styles
├── db/
│   └── schema.sql      # SQLite tables and session constraints
├── .idea/              # IntelliJ IDEA project settings
├── .gitignore          # Git ignore rules
├── LICENSE
└── README.md
```

Git ignores IntelliJ's generated `out/` directory and local agent skills.
