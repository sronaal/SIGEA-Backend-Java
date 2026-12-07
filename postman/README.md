# SIGEA API — Postman collection

Postman Collection v2.1 covering the 34 frozen routes of the SIGEA REST API (Java 21 / Spring Boot 4.1.1).

## Files

| File | Purpose |
| --- | --- |
| `SIGEA-API.postman_collection.json` | The 34 requests, grouped in five folders |
| `SIGEA-Local.postman_environment.json` | `baseUrl` = `http://localhost:8080` |
| `SIGEA-Render.postman_environment.json` | `baseUrl` = `https://sigea-backend-java.onrender.com` |

## Import

1. In Postman, choose **Import** and select the collection plus the environment you want to use.
2. Select **SIGEA — Local** or **SIGEA — Render** in the environment selector.
3. Open `1. Auth` → **Login** and send it first. The test script stores `accessToken` in `{{token}}`, so every request that inherits the collection auth is authenticated afterwards.

The default login body uses the local seed teacher account (`andres.rodriguez@sigea.local` / `Sigea#2026`). To exercise the student folder, change the body to `juan.perez@sigea.local` / `Sigea#2026` and send **Login** again; the collection stores the new token in the same `{{token}}` variable. The API scopes routes by role, so a teacher token cannot call student routes and vice versa.

The guardian profile uses its own `{{guardianToken}}`, filled by **Verify guardian OTP**; it is not the teacher/student `{{token}}`.

## Folder order

1. **1. Auth** — login and session identity.
2. **2. Teacher workspace** — assignments, students, attendance, activities, submissions, assessments and grades. Requires the teacher scope.
3. **3. Student portal** — profile, dashboard, grades, activities, submissions and attendance. Requires the student scope.
4. **4. Guardian access** — public OTP request and verification, then the guardian read-only profile.
5. **5. Files** — activity materials (teacher), delivery attachments (student), and binary download/preview (student or teacher).

Run the folders in that order when you want the scripts to populate `{{assignmentId}}`, `{{activityId}}`, `{{assessmentId}}`, `{{submissionId}}` and `{{fileId}}` automatically. If a list is empty the corresponding variable is left untouched, so set it manually before calling a route that needs it.

## Render note

Render free instances suspend after inactivity. The first request after a suspension can take about **90 seconds**; a timeout on the first call does not necessarily mean the API is down. Send a warm-up request such as `GET /actuator/health` and retry.

## Uploads

The two upload routes (`POST /api/v1/activities/{activityId}/files` and `POST /api/v1/students/me/deliveries/{submissionId}/files`) use `multipart/form-data` with a `file` part. The API accepts up to **10 MB per file** and **60 MB per request**. Select a real file in Postman before sending.

## Routes

| # | Method | Path | Role |
| --- | --- | --- | --- |
| 1 | POST | `/api/v1/auth/login` | Public |
| 2 | GET | `/api/v1/auth/me` | Student or teacher |
| 3 | GET | `/api/v1/teachers/me/assignments` | Teacher |
| 4 | GET | `/api/v1/assignments/{id}/students` | Teacher |
| 5 | GET | `/api/v1/assignments/{id}/attendance` | Teacher |
| 6 | POST | `/api/v1/assignments/{id}/attendance` | Teacher |
| 7 | GET | `/api/v1/assignments/{id}/activities` | Teacher |
| 8 | POST | `/api/v1/assignments/{id}/activities` | Teacher |
| 9 | PATCH | `/api/v1/activities/{id}/publish` | Teacher |
| 10 | GET | `/api/v1/activities/{id}/submissions` | Teacher |
| 11 | PATCH | `/api/v1/submissions/{id}/grade` | Teacher |
| 12 | GET | `/api/v1/assignments/{id}/assessments` | Teacher |
| 13 | POST | `/api/v1/assignments/{id}/assessments` | Teacher |
| 14 | GET | `/api/v1/assessments/{id}/grades` | Teacher |
| 15 | POST | `/api/v1/assessments/{id}/grades` | Teacher |
| 16 | GET | `/api/v1/students/me` | Student |
| 17 | GET | `/api/v1/students/me/dashboard` | Student |
| 18 | GET | `/api/v1/students/me/grades` | Student |
| 19 | GET | `/api/v1/students/me/activities` | Student |
| 20 | GET | `/api/v1/students/me/submissions` | Student |
| 21 | GET | `/api/v1/students/me/attendance` | Student |
| 22 | POST | `/api/v1/activities/{id}/submissions` | Student |
| 23 | PATCH | `/api/v1/students/me/deliveries/{submissionId}` | Student |
| 24 | POST | `/api/v1/guardian-access/request` | Public |
| 25 | POST | `/api/v1/guardian-access/verify` | Public |
| 26 | GET | `/api/v1/guardian-access/profile` | Guardian (`GUARDIAN_READONLY`) |
| 27 | GET | `/api/v1/activities/{activityId}/files` | Teacher |
| 28 | POST | `/api/v1/activities/{activityId}/files` | Teacher |
| 29 | DELETE | `/api/v1/activities/{activityId}/files/{fileId}` | Teacher |
| 30 | GET | `/api/v1/students/me/deliveries/{submissionId}/files` | Student |
| 31 | POST | `/api/v1/students/me/deliveries/{submissionId}/files` | Student |
| 32 | DELETE | `/api/v1/students/me/deliveries/{submissionId}/files/{fileId}` | Student |
| 33 | GET | `/api/v1/files/{fileId}` | Student or teacher |
| 34 | GET | `/api/v1/files/{fileId}/preview` | Student or teacher |

## Error contract

Handled failures return `ApiError`: `{ timestamp, status, error, message, path }`. A request without a valid bearer token returns `401 AUTHENTICATION_REQUIRED`; a valid token without the required scope returns `403 ACCESS_DENIED`. Validation failures return `400 VALIDATION_ERROR`.
