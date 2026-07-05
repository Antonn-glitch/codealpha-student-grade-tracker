# Gradebook — Student Grade Tracker

A CodeAlpha internship project: a GUI (browser-based) student grade tracker
with a **Java backend** and a **separate HTML/CSS/JS frontend**, backed by
**PostgreSQL**.

```
StudentGradeTracker/
├── backend/                 Java backend (REST API over plain HttpServer + JDBC)
│   └── src/
│       ├── ApiServer.java       main() + HTTP routing + static file server
│       ├── StudentDAO.java      all SQL (CRUD) for students & scores
│       ├── DatabaseConnection.java  JDBC connection helper
│       ├── Student.java         model: name, roll no., list of scores
│       ├── ScoreEntry.java      model: one subject score
│       └── JsonUtil.java        tiny JSON build/parse helper (no external libs)
├── frontend/                 Static frontend, served by the Java backend
│   ├── index.html
│   ├── style.css
│   └── script.js
└── database/
    └── schema.sql            creates the tables (+ 3 sample students)
```

## How it satisfies the brief

- **Input and manage student grades** — "Enrol a student" and "Record a score"
  forms in the UI, backed by `POST /api/students` and `POST /api/students/{id}/scores`.
- **Average, highest, lowest** — computed live in `Student.java` from each
  student's `List<ScoreEntry>`, and again across the whole class in
  `ApiServer.handleSummary()` for the "Highest score" / "Lowest score" /
  "Class average" cards.
- **Arrays/ArrayLists** — `Student` holds its scores in a `List<ScoreEntry>`
  (`ArrayList`), which is what `getAverage()/getHighest()/getLowest()` loop over.
- **Summary report** — the "Class ledger" table (every student, their scores,
  average/high/low) plus the hero summary band at the top of the page.
- **GUI-based** — a browser UI (HTML/CSS/JS) talking to the Java backend over
  HTTP, instead of a console menu.

## 1. Set up PostgreSQL

Install PostgreSQL if you don't already have it, then create the database and
load the schema:

```bash
createdb student_tracker
psql -d student_tracker -f database/schema.sql
```

`schema.sql` creates two tables (`students`, `scores`) and inserts 3 sample
students with scores so the ledger isn't empty on first run. Delete that
`INSERT` block in the file if you'd rather start empty.

By default the backend connects with:

```
URL:      jdbc:postgresql://localhost:5432/student_tracker
USER:     postgres
PASSWORD: postgres
```

Either edit those three constants at the top of
`backend/src/DatabaseConnection.java`, **or** leave the code alone and set
environment variables before running the server:

```bash
export DB_URL="jdbc:postgresql://localhost:5432/student_tracker"
export DB_USER="postgres"
export DB_PASSWORD="your_password"
```

## 2. Get the PostgreSQL JDBC driver

The backend only needs `java.sql.*` (part of the JDK) to **compile** — the
actual PostgreSQL driver jar is loaded by name at runtime, so you need it on
the classpath when you **run** the server. Two easy ways to get it:

- **Debian/Ubuntu:** `sudo apt install libpostgresql-jdbc-java` → jar lands at
  `/usr/share/java/postgresql-jdbc4.jar`
- **Manual download:** grab the latest `postgresql-<version>.jar` from
  https://jdbc.postgresql.org/download/ and drop it into a `backend/lib/` folder
  you create.

## 3. Compile and run the backend

From the `backend/` folder:

```bash
cd backend
mkdir -p bin
javac -d bin src/*.java

# then run it, pointing -cp at wherever your driver jar is, e.g.:
java -cp bin:/usr/share/java/postgresql-jdbc4.jar ApiServer
# (Windows: use a semicolon instead of a colon -> "bin;C:\path\postgresql.jar")
```

You should see:

```
Student Grade Tracker backend running at http://localhost:8080
Frontend served from: .../frontend
```

## 4. Open the app

Visit **http://localhost:8080** in your browser. The Java server serves the
`frontend/` files itself (same origin, so there's nothing else to configure),
but the frontend is still completely separate code — open `frontend/index.html`,
`style.css`, and `script.js` directly if you just want to look at or edit the UI.

If you ever want to run the frontend from somewhere else (e.g. a separate
static file host) the API already sends permissive CORS headers, so
`script.js`'s `fetch()` calls will still reach `http://localhost:8080`.

## REST API reference

| Method | Path                          | Body                              | Description                          |
|--------|-------------------------------|------------------------------------|---------------------------------------|
| GET    | `/api/students`               | —                                  | List all students with their scores   |
| GET    | `/api/students/{id}`          | —                                  | One student with their scores         |
| POST   | `/api/students`               | `{"name":"..","rollNumber":".."}`  | Enrol a student                       |
| DELETE | `/api/students/{id}`          | —                                  | Remove a student (and their scores)   |
| POST   | `/api/students/{id}/scores`   | `{"subject":"..","score":85}`      | Record a score                        |
| DELETE | `/api/scores/{id}`            | —                                  | Remove a single score                 |
| GET    | `/api/summary`                | —                                  | Class average/highest/lowest + roster |

## Notes / things you could extend

- Swap the hand-rolled `JsonUtil` for Gson/Jackson if you add a build tool (Maven/Gradle).
- Add subject-wise filtering or a letter-grade column (A/B/C…) — `Student.getAverage()`
  is the natural place to map a number to a grade.
- The DAO opens a fresh connection per call, which is simple and fine at this
  scale; swap in a connection pool (HikariCP) if this ever needs to handle load.
