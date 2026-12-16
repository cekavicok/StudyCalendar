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

## Deployment and HTTPS roadmap

The prototype serves HTTP on localhost only. The optional port argument
defaults to 8080. Keep sign-in local during development. Never expose
passwords or session cookies over plain HTTP on an untrusted network.

### Planned deployment modes

- **Local HTTP** uses the JDK's `HttpServer` on loopback only. This remains
  the default for local use and development.
- **Reverse proxy** uses `HttpServer` with a configurable bind address and
  port. An optional proxy such as Caddy or NGINX terminates HTTPS. Restrict
  backend access to the proxy over loopback or a protected connection.
  Ignore forwarding headers unless the immediate peer is explicitly trusted
  and the proxy strips and replaces client-supplied values.
- **Standalone HTTPS** uses the JDK's `HttpsServer`, `HttpsConfigurator`,
  `SSLContext` and `KeyStore` with no extra Java dependencies or services.
  Prefer TLS 1.3 and support TLS 1.2. If HTTPS initialization fails, stop
  startup without opening an HTTP listener.

### Development milestones

1. **Preserve shared application logic during feature development.** Keep
   browser requests and redirects same-origin. When adding listener options,
   separate server creation and configuration from route registration.
   Both JDK servers can share the same handlers, account checks and sessions.
2. **Before network deployment**, replace direct password comparison with
   password hashing and test proxy trust boundaries. Keep `HttpOnly` and
   `SameSite=Strict` on session cookies. Set `Secure` when issuing and
   clearing cookies for native HTTPS or HTTPS terminated by a trusted proxy.
   Allow cookies without `Secure` only for local HTTP.
3. **One of the final milestones before public release** is to implement
   standalone HTTPS and the certificate lifecycle below. Write failing tests
   first for each behavior, including failed startup, spoofed forwarding
   headers, cookie attributes, certificate persistence and renewal.

### Planned certificate lifecycle

- Use JDK `keytool` to generate a unique key pair and self-signed server
  certificate per installation. Include configured DNS names and IP
  addresses as Subject Alternative Names. Also accept a user-provided
  PKCS12 keystore containing the private key and certificate chain.
- Persist the protected PKCS12 keystore across restarts outside both the
  repository and the static web directory. Run under a dedicated unprivileged
  account. On Linux use mode `0700` for private directories and `0600` for
  key files, keystores and credential files. Supply the password through a
  protected credential file or service credential. Never hardcode or log it.
  Keep certificates, keys, keystores and secrets out of version control.
- Provide initial trust instructions for comparing the SHA-256 certificate
  fingerprint shown by the client with one obtained independently from the
  server console before trusting the self-signed certificate on each device.
- Detect approaching expiration and support renewal while retaining the
  existing key when safe. Document how to verify and trust a renewed
  certificate. Use standard JDK cryptography without building a custom
  certificate authority or cryptographic algorithms.
