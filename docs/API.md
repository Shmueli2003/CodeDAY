# API (draft)

Base URL: `http://localhost:8080/api`. Bodies are JSON. Dates are `"2027-01-10"`,
times are `"10:00"`. A time range is half-open: 10:00–12:00 and 12:00–14:00 do
not overlap.

> Draft from planning. Each story owner updates their endpoints in the same pull
> request that implements them.

## Identification

There are no passwords and no sessions. Every request except `/health`,
`/login` and `/test/reset` sends two headers that must match one user in
`users.json`:

```
X-User-Id: 111111118
X-User-Email: noa.levi@campus.ac.il
```

The role (student or administrator) comes from `users.json` and is enforced by
the API.

## Errors

Every error has the same body:

```json
{ "error": "OVERLAP", "message": "Room 72-101 is already booked at that time" }
```

| HTTP | `error` | When |
|---|---|---|
| 400 | `INVALID` | missing or malformed input, start not before end, date in the past |
| 401 | `UNAUTHORIZED` | headers missing, or ID number and email do not match one user |
| 403 | `FORBIDDEN` | wrong role, or cancelling someone else's booking |
| 404 | `NOT_FOUND` | room or booking does not exist |
| 409 | `OVERLAP` | an active booking for the room overlaps the requested time |
| 409 | `DUPLICATE` | a room with that building and number already exists |
| 422 | `CAPACITY` | participants exceed the room's capacity |
| 422 | `NOT_AVAILABLE` | the time is not inside an availability window |

## Endpoints

| Method and path | Role | Story | Result |
|---|---|---|---|
| `GET /health` | none | — | `200 {"status":"ok"}` |
| `POST /login` `{idNumber, email}` | none | auth | `200` user (without secrets), or `401` |
| `GET /rooms` | any | — | `200` all rooms |
| `GET /rooms/available?date&from&to&participants` | student | 1 | `200` free rooms that fit |
| `POST /bookings` `{building, number, date, from, to, participants}` | student | 2 | `201` booking |
| `GET /bookings/mine` | student | 3 | `200` my bookings, with status |
| `DELETE /bookings/{id}` | student (owner) | 3 | `204` |
| `POST /waitlist` `{building, number, date, from, to}` | student | 4 | `201` entry |
| `GET /notifications` | any | 4 | `200` my notifications |
| `POST /admin/rooms` `{building, number, capacity}` | admin | 5 | `201` room |
| `POST /admin/rooms/{building}/{number}/availability` `{date, from, to}` | admin | 6 | `201` window |
| `POST /test/reset` | none (test mode only) | — | `204`, data equals seed |
