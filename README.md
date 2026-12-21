# Volunteer Shift Hub

Spring Boot Lab 02: a REST API for organizers and the volunteer shifts they list.
Java 21, Spring Boot 4.1, Spring Data JPA, H2.

## Setup

You need JDK 21 or newer. Maven is not required; the included wrapper downloads it.

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd`. The API runs at `http://localhost:8080`.

Run the tests (they use a separate in-memory database):

```bash
./mvnw test
```

## Database

The app uses H2, a relational database that runs inside the application, so there is no server to install.
Data is saved in `data/` under the directory the app is started from, and survives a restart.
Hibernate creates the tables on first start. To start empty, stop the app and delete `data/`.

| Table | Contents |
|---|---|
| `organizer_profiles` | Profile fields, with a unique `email` |
| `organizer_profile_causes` | One row per profile cause |
| `volunteer_shifts` | Shift fields, with `owner_id` as a foreign key to `organizer_profiles` |
| `volunteer_shift_cause_tags` | One row per shift tag |

## Endpoints

| Method | Path | Success |
|---|---|---|
| POST | `/api/profiles` | 201 |
| GET | `/api/profiles` | 200 |
| GET | `/api/profiles/{id}` | 200 |
| PUT | `/api/profiles/{id}` | 200 |
| PATCH | `/api/profiles/{id}` | 200 |
| GET | `/api/profiles/search?tag=` | 200 |
| POST | `/api/listings` | 201 |
| GET | `/api/listings` | 200 |
| GET | `/api/listings/{id}` | 200 |
| PUT | `/api/listings/{id}` | 200 |
| PATCH | `/api/listings/{id}` | 200 |
| GET | `/api/listings/search?tag=` | 200 |
| GET | `/api/listings/by-owner/{ownerId}` | 200 |

Errors: 400 for invalid input, 404 for a missing record or owner, 409 for an email already in use.

### Examples

```bash
curl -X POST http://localhost:8080/api/profiles -H 'Content-Type: application/json' -d '{
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "causes": ["environment"]
}'
```

```json
{"id":1,"organizationName":"River Cleanup Collective","email":"river-team@example.test","mission":"Organizes riverside cleanups","causes":["environment"]}
```

```bash
curl -X POST http://localhost:8080/api/listings -H 'Content-Type: application/json' -d '{
  "title": "Riverside sorting shift",
  "description": "Saturday 09:00 at the east entrance",
  "causeTags": ["cleanup"],
  "ownerId": 1
}'
curl 'http://localhost:8080/api/listings/search?tag=CleanUp'
curl http://localhost:8080/api/listings/by-owner/1
curl -X PATCH http://localhost:8080/api/listings/1 -H 'Content-Type: application/json' -d '{"title": "New title"}'
```

## DTO decisions

- Every field is required on create and replace, including at least one tag. PUT with a missing field returns 400.
- **PATCH and null:** an explicit `null` means the same as leaving the field out, so the stored value is kept.
  Every field is required, so there is nothing a null could validly clear. Blank text and empty tag lists return 400.
- Requests have no `id` field. An `id` sent in a body is ignored, so generated IDs never change.
- A shift refers to its organizer by `ownerId`. PUT and PATCH may move a shift to another existing organizer.
- Emails are stored in lowercase, so the database's unique constraint also catches emails that differ only by case.
- Tags keep the case they were sent in. Search ignores case and matches the whole tag: `clean` does not find `cleanup`.

## Verification

Checked on 21 December 2026:

- `./mvnw test`: 14 tests passed, 0 failed.
- All 25 requests in `volunteer-shift-hub.postman_collection.json` returned the expected status and body from the
  running app. They were sent by a script that read the collection, not by Postman itself.
- Restart: after stopping and starting the app, the profile and listing were returned unchanged.
- 12 simultaneous creates with the same email: one 201 and eleven 409s.

| Check | Result |
|---|---|
| Create, list, retrieve, replace, patch, search (both modules) | 201 / 200 |
| Patching one field keeps the others | Confirmed |
| Mixed-case tag search | Match found |
| Search with no match | `[]` |
| Blank, missing or malformed input | 400 |
| Missing record; unknown owner | 404 |
| Duplicate email, including different case | 409 |
| Listings for an existing owner | 200 |

To repeat it in Postman, import the collection and run it in order against an empty database.
