# Development instructions

## Quick start

1. Open the `StudyCalendar` directory in IntelliJ IDEA and select a JDK.
2. Add SQLite JDBC to the Java module's dependencies. The project can run
   directly from IntelliJ without a Maven build.
3. Use DB Browser for SQLite or IntelliJ's built-in **Database** or any other tool you prefer to create
   or inspect `db/studycalendar.sqlite`. The table definitions are in
   [db/schema.sql](db/schema.sql).
4. Run `Main` from the folder containing `front/` and `db/`, with
   `STUDYCALENDAR_USER_ID` set to an existing `Users.Id`.
5. Open `http://localhost:8080` and click a date with a saved description.

## IntelliJ IDEA

### Open the project and select a JDK

Open the folder containing `src/`, `front/`, and `db/`. In **File → Project
Structure → Project**, select an installed JDK. Under **Modules → Sources**,
check that `src/` is marked as a **Sources** root so IntelliJ can find `Main`
and the `handlers` and `queries` packages.

### Add SQLite JDBC to the module

Open **File → Project Structure → Modules → StudyCalendar → Dependencies**.
If SQLite JDBC is missing, click **+ → JARs or Directories** and select the
Xerial `sqlite-jdbc-3.54.1.0.jar` file. If the JAR is already in your local
Maven cache, its path is usually:

```text
~/.m2/repository/org/xerial/sqlite-jdbc/3.54.1.0/sqlite-jdbc-3.54.1.0.jar
```

Choose **Runtime** or **Compile** as its scope. IntelliJ's Database tool
manages its own connections. The Java application uses the driver from the
module's runtime classpath.
[IntelliJ module dependencies](https://www.jetbrains.com/help/idea/working-with-module-dependencies.html)

### Create the run configuration

1. Open **Run → Edit Configurations**, click **+**, and choose **Application**.
2. Set **Name** and **Main class** to `Main`. Select the **StudyCalendar**
   module for the classpath.
3. Set **Working directory** to the folder that directly contains `front/` and
   `db/`. You can enter that folder's absolute path. Use `$PROJECT_DIR$` if
   IntelliJ opened that folder as the project root. If IntelliJ opened the
   parent folder, use the `StudyCalendar` subfolder.
4. In **Environment variables**, enter `STUDYCALENDAR_USER_ID=1` if the test
   user's ID is `1`. Use the actual `Users.Id` if it differs. If the field is
   hidden, open **Modify options**.
5. Apply the settings and run **Main**. Open the localhost URL printed in the
   Run console. The default is `http://localhost:8080`.

Java reads the environment variable with `System.getenv()`. The local
prototype uses that ID to select the user's study-day rows.
[IntelliJ Application run configuration](https://www.jetbrains.com/help/idea/run-debug-configuration-java-application.html)

### Troubleshoot the local run

- **`Set STUDYCALENDAR_USER_ID to a positive Users.Id.`** Check **Environment
  variables** in the configuration you launched. Restart `Main` after changing
  it.
- **`SQLite database not found: db/studycalendar.sqlite`** Check that the file
  exists and that the working directory contains `db/`.
- **Could not load the description.** Open browser DevTools → **Network** and
  click a date to inspect the `studyday` request. For a `500` response, check
  that the SQLite JDBC JAR is on the module's runtime classpath and that the
  database contains the current schema. Restart `Main` after adding the JAR.
- **No description for this day.** The request succeeded. Check that the
  date and configured user ID match a row with a description in `StudyDays`.

