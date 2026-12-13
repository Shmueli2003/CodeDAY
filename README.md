# Study Rooms — campus study-room booking

Code Day project (Fundamentals of Software Engineering). Students find and book
free study rooms; administrators add rooms and set when they can be booked.

**Stack:** Java 21 · Spring Boot 4 (REST) · Maven wrapper · JSON files (Jackson) ·
JUnit 5 + AssertJ · Playwright for Java (the web UI, end to end).

## Run

Only a JDK 21 is needed; the Maven wrapper downloads Maven.

```bash
./mvnw spring-boot:run          # macOS / Linux
mvnw.cmd spring-boot:run        # Windows
```

The web UI and the API listen on http://localhost:8080. Check the API with `GET /api/health`.

To allow `POST /api/test/reset` while running locally:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--app.test-mode=true
```

### Demo data: the eXlab

`data/seed` is empty on purpose: the tests start from it. `data/demo` holds the
rooms of the eXlab, the innovation space on the ground floor of the Sapir College
library building, with each room's name, type, use, chairs, furniture and
technology as [the college's page](https://www.sapir.ac.il/album/4485) lists
them, and opening hours until 25/02/2027. The building and room numbers
(1-101 to 1-107) are made up for the demo.

Yossi has three bookings in the last week of the opening hours, so they stay
ahead for as long as the demo can be booked: M1 on 22/02/2027 10:00–12:00, M2 the same day 14:00–16:00,
and W1 on 23/02/2027 09:00–12:00. To show a taken room and the waitlist, search
for 16 people on 23/02/2027 from 10:00 to 11:00: only W1 fits, it is taken, and
the search offers its waitlist.

To run with it, in a data folder of its own:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--app.seed-dir=data/demo --app.data-dir=target/exlab-data"
```

Delete `target/exlab-data` to start the demo over.

The "המרחב" tab draws the eXlab as a map in its own materials (amber glass,
oak, charcoal sofas, gray carpet tiles with orange ones) and shows each room's
details and photos. The photos in `src/main/resources/static/img/exlab` are
Sapir Academic College's, from the same page, made smaller for the web; the UI
credits them.

## Test

```bash
./mvnw test       # unit, acceptance and web UI tests
./mvnw verify     # what CI runs
```

The web UI tests (`src/test/java/com/codeday/rooms/ui`) drive a headless Chromium
with Playwright. The first run downloads Chromium (about 150 MB), so it needs
the network. To download it ahead of time:

```bash
./mvnw -q exec:java -e -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
```

CI runs `./mvnw verify` on Ubuntu and Windows for every push to `main` and every
pull request.

## Data

The data lives in JSON files, separate from the code:

| File | Content |
|---|---|
| `data/users.json` | students and administrators (ID number, first and last name, email, role) |
| `data/rooms.json` | rooms (building, number, capacity) |
| `data/availability.json` | windows in which a room can be booked |
| `data/bookings.json` | bookings (active and cancelled) |
| `data/waitlist.json` | waitlist entries |
| `data/notifications.json` | in-system notifications |

`data/seed/` holds the versioned test data. On first start, any missing data
file is copied from the seed. A **reset** makes `data/` equal to `data/seed/`
again: call `POST /api/test/reset` (test mode only), or delete `data/*.json` and
restart. The live files in `data/` are not committed.

Every change runs inside one storage transaction (`StorageLock`), and each file
is replaced in one atomic move. Two requests that arrive together run one after
the other, and a rejected request changes nothing.

## Code layout

```
src/main/java/com/codeday/rooms/
  api/       REST controllers
  config/    settings (app.*) and the shared JSON format
  domain/    records: User, Room, Availability, Booking, WaitlistEntry, Notification
  storage/   JSON file store, repositories, storage lock, reset
src/test/java/com/codeday/rooms/
  ...        unit tests next to the code they test
  acceptance/  acceptance tests through the test bridge (Bridge / ProxyBridge / RealBridge)
```

The API is described in [docs/API.md](docs/API.md). The details the requirements
left open, what we decided for each, and the questions for the lecturer are in
[docs/ASSUMPTIONS.md](docs/ASSUMPTIONS.md).

A full walkthrough of the project in Hebrew (architecture, a request step by step,
the rules, the tests, a demo script and likely questions) is in
[PROJECT_GUIDE.md](PROJECT_GUIDE.md).

## How we work

- **TDD.** Every task starts with a failing test, committed as `test: ...`.
  The code that makes it pass follows as `feat: ...` or `fix: ...`, then any
  refactoring. A pull request shows the test commit before the code commit.
- **Branches and pull requests.** `main` always builds. Work on a branch named
  `<area>/<short-description>` (for example `booking/overlap-check`), open a
  pull request, and have someone from a different role review it.
- **Done** means: unit tests and the story's acceptance test pass, CI is green,
  the pull request is reviewed and merged, and the task board is updated.
- **Commits** carry the names of team members only. CI fails if a commit lists
  anyone else.
