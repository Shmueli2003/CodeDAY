# API (draft)

Base URL: `http://localhost:8080/api`. Bodies are JSON. Dates are `"2027-01-10"`,
times are `"10:00"`. A time range is half-open: 10:00–12:00 and 12:00–14:00 do
not overlap.

> Draft from planning. Each story owner updates their endpoints in the same pull
> request that implements them.

## Identification

There are no passwords and no sessions. Every request except `/health`,
`/login` and `/test/reset` sends two headers that must match one user in
`users.json` (email compared ignoring case):

```
X-User-Id: 111111118
X-User-Email: dana.levi@campus.ac.il
```

The role (student or administrator) comes from `users.json` and is enforced by
the API. In a controller, declare a `CurrentUser` parameter: a request without
a matching user never reaches the method (401), and
`current.require(Role.ADMIN)` rejects other roles (403).

Seed accounts:

| Role | ID number | Email |
|---|---|---|
| STUDENT | 111111118 | dana.levi@campus.ac.il |
| STUDENT | 222222226 | yossi.cohen@campus.ac.il |
| ADMIN | 333333334 | admin@campus.ac.il |

## Time

Services take "today" and "now" from the injected `Clock` (Israel time), never
from `LocalDate.now()`. Tests freeze it with `app.fixed-time=2026-12-14T08:00`.

## Errors

Every error has the same body:

```json
{ "error": "OVERLAP", "message": "Room 72-101 is already booked at that time" }
```

Throw `new AppException(ErrorCode.X, "message")` before anything is saved;
`ApiExceptionHandler` turns it into this response.

| HTTP | `error` | When |
|---|---|---|
| 400 | `INVALID` | missing or malformed input (also bad JSON, missing or malformed parameters), start not before end, date in the past |
| 400 | `CAPACITY` | participants exceed the room's capacity |
| 401 | `UNAUTHENTICATED` | headers missing, or ID number and email do not match one user |
| 403 | `FORBIDDEN` | wrong role, or cancelling someone else's booking |
| 404 | `NOT_FOUND` | room or booking does not exist |
| 409 | `NOT_AVAILABLE` | the time is not inside an availability window |
| 409 | `OVERLAP` | an active booking for the room overlaps the requested time |
| 409 | `ALREADY_CANCELLED` | cancelling a booking that is already cancelled |
| 409 | `DUPLICATE` | a room with that building and number already exists |
| 500 | `INTERNAL` | a bug on the server (details only in the server log) |

## Endpoints

| Method and path | Role | Story | Result |
|---|---|---|---|
| `GET /health` | none | — | `200 {"status":"ok"}` |
| `POST /login` `{idNumber, email}` | none | auth | `200 {idNumber, firstName, lastName, email, role}`, or `401` |
| `GET /me` | any | auth | `200` the user named by the headers |
| `GET /rooms` | any | 5 | `200` all rooms by building, then number |
| `GET /rooms/available?date&from&to&participants` | student | 1 | `200` free rooms that fit |
| `POST /bookings` `{building, number, date, from, to, participants}` | student | 2 | `201` booking |
| `GET /bookings/mine` | student | 3 | `200` my bookings, with status |
| `DELETE /bookings/{id}` | student (owner) | 3 | `204` |
| `POST /waitlist` `{building, number, date, from, to}` | student | 4 | `201` entry |
| `GET /notifications` | any | 4 | `200` my notifications |
| `POST /admin/rooms` `{building, number, capacity}` | admin | 5 | `201` room; `409 DUPLICATE`; `400 INVALID` if a value is missing or not positive |
| `POST /admin/rooms/{building}/{number}/availability` `{date, from, to}` | admin | 6 | `201` the stored window (after merging); `404` room; `400 INVALID` if from is not before to or the date is past |
| `GET /rooms/{building}/{number}/availability` | any | 6 | `200` the room's windows by date and time |
| `POST /test/reset` | none (test mode only) | — | `204`, data equals seed |

## Rules decided so far

- **Rooms (story 5):** building, number and capacity are positive integers.
  Building and number together identify a room; adding it again is `DUPLICATE`.
- **Availability (story 6):** a window is one room, one date, and a time range
  with from before to. Today is allowed, an earlier date is not. A window that
  overlaps or touches an existing window of the same room on the same day is
  merged into it (08:00–12:00 plus 10:00–14:00 is stored as 08:00–14:00), so
  stored windows never overlap and a booking must fit inside one window.

## Story 4: waitlist and notifications

`POST /waitlist` `{building, number, date, from, to}` (student) puts the caller on
the waitlist for a time that an active booking of that room already takes (fully
or in part). It returns `201` with the entry
`{id, userId, building, number, date, from, to, createdAt}`. Checks, in order:

| HTTP | `error` | When |
|---|---|---|
| 403 | `FORBIDDEN` | the caller is not a student |
| 400 | `INVALID` | a field is missing or malformed, start not before end, a start (date and time) that already passed |
| 404 | `NOT_FOUND` | the room does not exist |
| 409 | `NOT_AVAILABLE` | the time is not inside one availability window of the room |
| 400 | `INVALID` | the time is free: book it instead of waiting |
| 409 | `DUPLICATE` | the caller already waits for that room, day and exact time |

`GET /notifications` (any role) returns the caller's notifications, newest first:
`[{id, userId, message, createdAt, read}]`.

**When a booking is cancelled.** The cancel (story 3) publishes
`booking.BookingCancelled(Booking booking)` inside its storage transaction.
`WaitlistService` listens: every student waiting for the same room and day,
whose time overlaps the cancelled one and has no other active booking left in
it, gets a notification (in Hebrew, naming the room, day and time) and leaves
the waitlist. Everyone who qualifies is told; whoever books first gets the room.
