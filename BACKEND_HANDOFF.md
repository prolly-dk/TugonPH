# Tugon – Backend handoff for the frontend

Updated: December 13, 2026 (Day 2)

The core backend APIs are working. I tested registration, email/phone login, profile, document requests, reports, file access, staff status changes and news through PowerShell with the actual TiDB database. Frontend integration and final QA are next.

Branch: `backEnd`. Staff batch pushed in `c8f6ba9`; the news and revised auth files are ready for the next commit.

**Note:** The JSON payloads, sample data and JavaScript examples in this handoff are AI-generated for reference. The API details are based on the current backend implementation. The JS examples haven't been tested on the frontend yet.

## 1. Files

All Java files are under `backend/src/main/java/com/barangay/system/`.

| File | What it handles |
|---|---|
| `AuthController.java` | Signup, login, session/profile retrieval and logout endpoints |
| `AuthService.java` | Input validation, resident verification and BCrypt password hashing |
| `Resident.java`, `ResidentRepository.java` | Resident records and Barangay ID lookup |
| `User.java`, `UserRepository.java` | User accounts, account lookup and registration |
| `ServiceRequest.java`, `ServiceRequestRepository.java` | Request ID generation, request records and status updates |
| `DocumentRequest.java`, `DocumentRequestRepository.java` | Document request details |
| `Report.java`, `ReportRepository.java` | Issue report details |

| `RequestController.java`, `RequestService.java` | Resident request list/details, document drafts, report and document submission |
| `FileStorageService.java`, `FileController.java` | Private uploads and authorized file access |
| `StaffController.java`, `StaffService.java` | Handle dashboard, case details and status changes |
| `News.java`, `NewsRepository.java`, `NewsController.java` | Public news retrieval |

## 2. Running the backend

Java 21, Spring Boot, Maven and JdbcTemplate. Database: TiDB Cloud (`tugon_database`).

Set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` in the terminal before running the backend. I'll share the connection details privately if needed.

```powershell
cd C:\TugonPH\backend
.\mvnw.cmd spring-boot:run
```

Local API: `http://localhost:8080`.

For the frontend, the examples below use relative `/api/...` paths assuming both sides are served on the same origin. If we're using Live Server or a separately hosted frontend, we still need to set up the API URL, CORS and session cookies for that setup. GitHub Pages alone won't host the Java backend.

## 3. Data model

These are the current database tables, including the changes made after the original frontend handoff.

| Table | Fields / notes |
|---|---|
| `residents` | `brngyID` (PK, VARCHAR(13)), `nameFirst`, `nameMiddle`, `nameLast`, `address` |
| `users` | `userID` (PK, BIGINT AUTO_INCREMENT), `authority`, `brngyID` (unique FK to residents), `emailAddress` (unique), `phoneNumber` (unique), `password`, `nameFirst`, `nameMiddle`, `nameLast`, `address` |
| `user_service_requests` | `requestid` (PK, BIGINT), `userid` (FK to users), `servicetype`, `serviceitem`, `datefiled`, `status`, `rejectReason` |
| `document_requests` | `requestID` (PK/FK to user_service_requests), `documentType`, `purpose`, `purposeOther`, `nameFirst`, `nameMiddle`, `nameLast`, `address`, `age`, `sex`, `birthDate` |
| `reports` | `requestID` (PK/FK to user_service_requests), `reportTitle`, `reportTitleOther`, `description`, `location` |
| `request_files` | `fileID` (PK, BIGINT AUTO_INCREMENT), `requestID` (FK to document_requests), `fileType`, `fileName`, `storagePath`, `mimeType`, `fileSize`, `uploadedAt` |
| `report_photos` | `photoID` (PK, BIGINT AUTO_INCREMENT), `requestID` (FK to reports), `fileName`, `storagePath`, `mimeType`, `fileSize`, `uploadedAt` |
| `news` | `newsID` (PK, BIGINT AUTO_INCREMENT), `headline`, `summary`, `body`, `imageUrl`, `imageAlt`, `datePublished`, `postedBy` (FK to users) |

Changes to take note of:

- `userID` is numeric now, not a four-digit string. `nameFB` was removed. Passwords are stored as BCrypt hashes.
- `user_service_requests`: all fields except `rejectReason` are required. Default status is `pending`. `rejectReason` is nullable and has a maximum of 500 characters.
- `request_id_seq` generates request IDs starting at `10000010`, incrementing by 1. Use the ID returned by the backend instead of generating one in JS. IDs can have gaps.
- `document_requests.nameMiddle` defaults to an empty string. `purpose` and `purposeOther` are nullable. `reports.reportTitleOther` is nullable.
- File metadata now has its own ID, original filename, storage path, MIME type, file size (bytes) and upload timestamp. The actual files are stored separately from the database.
- The old dummy request records were cleared because their user IDs and request IDs didn't match. The residents and users tables were kept. The CSVs weren't imported; we'll generate new test data instead. The old news author IDs `1001` and `1002` don't exist in the current users table.

## 4. Authentication

These endpoints are ready for integration. All POST requests below accept JSON (`Content-Type: application/json`). Use `credentials: "include"` in fetch requests and keep the same session cookie throughout the three signup steps. The backend creates a new authenticated session on login.

| Method | Endpoint | Success response |
|---|---|---|
| POST | `/api/auth/signup/contact` | `{"success":true}` |
| POST | `/api/auth/signup/identity` | `{"success":true}` |
| POST | `/api/auth/signup/complete` | `{"success":true,"userID":60005}` (example ID) |
| POST | `/api/auth/login` | Profile object |
| GET | `/api/auth/me` | Profile object |
| POST | `/api/auth/logout` | `{"success":true}` |

### Sign up – step 1 (`pages/signup.html`)

`POST /api/auth/signup/contact`

```json
{
    "email": "new-test@example.com",
    "phone": "09000000002"
}
```

Email confirmation was removed as agreed. The backend checks email format, phone format and whether either is already used. Email/phone ownership is not verified yet. Email is normalized to lowercase and phone numbers to `09XXXXXXXXX` (including supported `+63` input). Contact details are saved in the signup session, not in the users table yet.

On success, go to `signup_id.html`.

### Sign up – step 2 (`pages/signup_id.html`)

`POST /api/auth/signup/identity`

```json
{
    "barangay_id": "EXAMPLE-ID",
    "first_name": "Example",
    "middle_name": "",
    "last_name": "Resident",
    "agree_terms": true,
    "agree_privacy": true
}
```

The Barangay ID must exist in `residents` and the names must match the record (case-insensitive). Middle name can be blank if the resident has none. The resident must not have an existing account. Send the consent fields as booleans, not checkbox strings.

Step 1 must be completed first. On success, go to `signup_password.html`.

### Sign up – step 3 (`pages/signup_password.html`)

`POST /api/auth/signup/complete`

```json
{
    "password": "ExamplePassword123!",
    "password_confirm": "ExamplePassword123!"
}
```

Password must be at least 8 characters, no more than 72 UTF-8 bytes and match the confirmation. The backend rechecks the contact details and identity before saving the account with `authority: "user"`. Names and address are copied from the resident record. The signup session data is cleared after success.

On success, go to `signup_finished.html`. The user needs to log in separately.

### Log in (`pages/login.html`)

`POST /api/auth/login`

```json
{
    "login": "new-test@example.com",
    "password": "ExamplePassword123!"
}
```

`login` accepts either email or phone number. Invalid credentials return HTTP 401. Successful login returns the profile and sets the session cookie.

Example successful response:

```json
{
    "userID": 60005,
    "authority": "user",
    "brngyID": "TEST-2026-001",
    "name": "Test Demo Resident",
    "nameFirst": "Test",
    "nameMiddle": "Demo",
    "nameLast": "Resident",
    "address": "Block 1 Lot 1 Test Street",
    "picture": null
}
```

These are sample values, not login credentials. For a normal resident, go to `main_page.html` after success. Staff/admin page routing still needs to be integrated and tested.

AI-generated JS example for the login form (adjust selectors and translations to the current HTML):

```javascript
const form = document.querySelector('form.Auth_Box_Login');

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const fields = new FormData(form);
    const errorBox = form.querySelector('.auth-error');

    try {
        const response = await fetch('/api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            credentials: 'include',
            body: JSON.stringify({
                login: fields.get('login'),
                password: fields.get('password')
            })
        });

        if (response.ok) {
            location.href = '/pages/main_page.html';
            return;
        }

        if (errorBox) {
            errorBox.textContent = response.status === 401
                ? 'Invalid email, phone number or password.'
                : 'Login failed. Please try again.';
        }
    } catch (error) {
        if (errorBox) errorBox.textContent = 'Unable to connect to the server.';
    }
});
```

Load the script after the form or with `defer`. This example only handles the resident redirect; staff routing and translated errors can be added during integration.

### Main page / session check

`GET /api/auth/me`

Same response fields as login. Use this for signed-in pages instead of the sample profile data in the HTML.

| Frontend element | Response field |
|---|---|
| `data-user="name"` | `name` |
| `data-user="brngyID"` | `brngyID` |
| `data-user="address"` | `address` |
| Separate name elements | `nameFirst`, `nameMiddle`, `nameLast` |
| Profile picture | `picture` (currently null; use default avatar) |
| Staff menu visibility | `authority` (`user`, `staff`, `admin`) |

If the response is 401, redirect to `login.html`. The backend session timeout is configured to 30 minutes of inactivity. The browser doesn't need to store the password or session ID in localStorage. The profile is a snapshot from login; log in again after changing account details or authority. Staff APIs independently check the current database authority.

### Log out

`POST /api/auth/logout`

Send `{}` as JSON. On success, redirect to the landing page. The session is invalidated; another call to `/api/auth/me` returns 401.

## 5. Resident request tracking (`main_page.html`)

| Method | Endpoint | Success response |
|---|---|---|
| GET | `/api/requests` | Array of the logged-in user's requests, newest first |
| GET | `/api/requests/{id}` | Object with `request` and either `document` or `report` |

Example list item (AI-generated example based on the tested response):

```json
{
    "requestID": 10000012,
    "userID": 60005,
    "serviceType": "documentRequest",
    "serviceItem": "Certificate of Residency",
    "dateFiled": "2026-12-12",
    "status": "readyForPickup",
    "rejectReason": null
}
```

Use `serviceType`, `serviceItem`, `dateFiled` and `status` to populate the resident's list. Translate status values in JS if needed. `rejectReason` is available if rejected, even if the current resident UI doesn't display it. IDs are numbers and can have gaps. Dates are `YYYY-MM-DD`; request filing dates use Asia/Manila.

The backend gets the owner from the session, not a submitted user ID. Another resident's request returns 404. Resident detail doesn't currently include file metadata; the staff detail endpoint does. The HTTP response for list endpoints is a JSON array, not a `value`/`Count` wrapper (PowerShell may display it that way).

## 6. Document requests (`document_request.html`, `document_details.html`)

| Method | Endpoint | Success response |
|---|---|---|
| POST | `/api/requests/documents/requirements` | `{"success":true,"documentType":"certificateOfResidency"}` |
| GET | `/api/requests/documents/draft` | `{"documentType":"certificateOfResidency"}` |
| POST | `/api/requests/documents` | HTTP 201, `{"success":true,"requestID":10000012}` |

### Step 1 – requirements

Send multipart/form-data. `document_type` is required. Use these exact values and file field names:

| document_type | Required files | Optional files |
|---|---|---|
| `barangayCertificate` | `valid_id`, `proof_of_residency` | `cedula` |
| `certificateOfResidency` | `valid_id`, `proof_of_residency` | `cedula` |
| `certificateOfIndigency` | `valid_id`, `proof_of_residency` | None |
| `firstTimeJobSeeker` | `valid_id`, `proof_of_education` | `proof_of_residency` |
| `communityTaxCertificate` | `valid_id` | `proof_of_income` |

One file per field. For first-time job seeker, the alternative birth certificate goes in `valid_id`. For indigency, also send `purpose` (`medicalAssistance`, `educationalAssistance`, `financialAid`, `burialAid`, `other`); send `purpose_other` (max 100 characters) if `purpose` is `other`.

AI-generated JS example; adjust the form selector to the actual page:

```javascript
const data = new FormData();
data.append('document_type', 'certificateOfResidency');
data.append('valid_id', validIdFile);
data.append('proof_of_residency', residencyFile);
const response = await fetch('/api/requests/documents/requirements', {
    method: 'POST', credentials: 'include', body: data
});
if (response.ok) location.href = 'document_details.html';
```

Do not manually set Content-Type when sending FormData; the browser sets the multipart boundary. This step saves a private draft, not a request record. Keep the same session for step 2. Replacing a valid draft, logout or session expiration cleans up unsubmitted draft files during normal operation. A process crash may leave orphaned files.

### Step 2 – details and confirmation

Use `/api/auth/me` for name/address prefill and `/api/requests/documents/draft` for the selected type. If the draft is missing or expired, return to step 1. The draft endpoint currently only returns `documentType`.

Send JSON to `POST /api/requests/documents`:

```json
{
    "document_type": "certificateOfResidency",
    "first_name": "Test",
    "middle_name": "Demo",
    "last_name": "Resident",
    "address": "Block 1 Lot 1 Test Street",
    "age": 20,
    "sex": "male",
    "birth_date": "2006-01-01"
}
```

The document type must match the draft. First/last names (max 100 each), address (max 255), age (integer 1–120), sex (`male` or `female`) and birth date are required. Middle name may be blank (max 100). Birth date cannot be in the future. Age/birth date consistency is not enforced yet. The backend uses the signed-in user as owner, regardless of the entered document details.

On successful confirmation, the parent request, document details and requirement file metadata are written in one database transaction; the draft is cleared. Return the generated request ID and show the confirmation UI. No ticket is created at step 1. The current API does not process payments or collect fees.

Tested: Certificate of Residency with two files; missing required file rejected. Other document types and transaction failure paths still need QA.

## 7. Issue reports (`report_issue.html`)

`POST /api/requests/reports` – multipart/form-data.

| Field | Requirement |
|---|---|
| `report_title` | `noiseComplaint`, `potholes`, `brokenStreetlight`, `mishandledTrash`, `other` |
| `report_title_other` | Required for `other`, max 100 characters |
| `description` | Required, max 2000 characters |
| `location` | Required, max 255 characters |
| `photos` | Optional images; repeat the same key for multiple files |

AI-generated JS example:

```javascript
const data = new FormData();
data.append('report_title', 'potholes');
data.append('description', 'Sample report description');
data.append('location', 'Test Street');
for (const photo of selectedPhotos) data.append('photos', photo);
const response = await fetch('/api/requests/reports', {
    method: 'POST', credentials: 'include', body: data
});
const result = await response.json();
// On response.ok, show report.done.body and clear the form.
```

Success is HTTP 201 with `{"success":true,"requestID":10000011}`. The parent `serviceType` is `report`, and `serviceItem` is the display name of the selected category or custom title. The parent, report and photo metadata are inserted in a transaction. Tested report with and without a photo, and rejection of missing description.

### File restrictions for both forms

- 5 MB (5,242,880 bytes) per file; multipart request limit 60 MB.
- Images: JPEG, PNG, GIF, WebP. PDF is also accepted for document requirements, not report photos.
- Report photos: maximum 10 per submission (backend limit chosen for the demo; align frontend with this).
- File signatures are checked; this is not full malware scanning. Avoid real personal documents in the demo.
- Store actual files privately at `${user.home}/.tugon/uploads` by default. Override with `TUGON_UPLOAD_DIR`. Do not serve this directory as static assets or commit it to Git.

## 8. Staff / admin (`handle.html`, `handle_details.html`)

Signup always creates `authority: "user"`. Staff/admin accounts are provisioned separately by an authorized database administrator. The backend checks the current database role for these APIs. Hiding links in the frontend isn't access control.

| Method | Endpoint | Success response |
|---|---|---|
| GET | `/api/staff/requests` | Array of all requests, newest first |
| GET | `/api/staff/requests/{id}` | Request, sender, details and file metadata |
| PATCH | `/api/staff/requests/{id}/status` | `{"success":true,"requestID":10000010,"status":"viewed"}` |

### Handle dashboard

The list returns the same fields as the resident request list plus `senderName`. Filter locally by `serviceType` and `status`. Done includes `resolved` and `readyForPickup`; rejected is separate. Use `handle_details.html?id=<requestID>` for the details link.

### Handle details

Report response example (AI-generated reference based on the tested structure):

```json
{
    "request": {
        "requestID": 10000011,
        "userID": 60005,
        "serviceType": "report",
        "serviceItem": "Potholes",
        "dateFiled": "2026-12-12",
        "status": "pending",
        "rejectReason": null
    },
    "sender": {
        "userID": 60005,
        "brngyID": "TEST-2026-001",
        "name": "Test Demo Resident",
        "nameFirst": "Test",
        "nameMiddle": "Demo",
        "nameLast": "Resident"
    },
    "report": {
        "requestID": 10000011,
        "reportTitle": "potholes",
        "reportTitleOther": null,
        "description": "Testing report photo upload.",
        "location": "Test Street"
    },
    "photos": [
        {"photoID":1,"fileName":"cat.jpg","mimeType":"image/jpeg","fileSize":112076,"fileUrl":"/api/files/photos/1"}
    ]
}
```

For a document, the same `request` and `sender` fields are returned, with `document` and `files` instead of `report` and `photos`. `document` contains `requestID`, `documentType`, `purpose`, `purposeOther`, `nameFirst`, `nameMiddle`, `nameLast`, `address`, `age`, `sex`, `birthDate` (camelCase). Each `files` item has `fileID`, `field`, `fileName`, `mimeType`, `fileSize`, `fileUrl`. Example:

```json
{"fileID":1,"field":"valid_id","fileName":"cat.jpg","mimeType":"image/jpeg","fileSize":112076,"fileUrl":"/api/files/documents/1"}
```

`photos` and `files` are arrays. Use the returned URL, not an internal storage path. Missing request IDs return 404.

### Status updates

Send JSON to `PATCH /api/staff/requests/{id}/status`.

```json
{"request_id":10000010,"status":"viewed"}
```

`request_id` in the body is optional; if sent it must match the URL. For rejection:

```json
{"status":"rejected","reason":"Duplicate report submitted for the same location."}
```

| Current status | Allowed next status |
|---|---|
| `pending` | `viewed`, `rejected` |
| `viewed` | `inProcess`, `rejected` |
| `inProcess` | `resolved` (reports), `readyForPickup` (documents), `rejected` |
| `resolved`, `readyForPickup`, `rejected` | None (final) |

Rejection requires a nonblank reason up to 500 characters. Invalid transitions return 400. Concurrent stale updates can return 409; reload the current status instead of blindly retrying. The backend checks the old status in the UPDATE. On success reload the details/list. Do not update the UI as successful before the server responds.

Tested the full report and document lifecycles, invalid transitions, rejection with/without reason, and persistence in TiDB. A normal user received 403 on the staff list. Admin is accepted by the code but not separately tested yet.

## 9. File retrieval

| Method | Endpoint | Response |
|---|---|---|
| GET | `/api/files/photos/{photoID}` | Image bytes, inline |
| GET | `/api/files/documents/{fileID}` | File bytes, attachment download |

Both require a session and either ownership or staff/admin permission. No session: 401. Missing file or another resident's file: 404. The backend serves a generated safe filename; use the original `fileName` metadata for display. The API does not expose `storagePath`. For same-origin photos use the returned URL in an image element; for document requirements use a link or authenticated fetch/blob. Never expose the private directory.

Both file download commands succeeded during testing; an ordinary user was denied access to another resident's photo. QA should also verify bytes/content, owner access and unauthenticated downloads.

Important for integration: TiDB is shared, but the files are on the computer running the backend. Dan can see metadata in his own backend instance but cannot open yesterday's files unless the actual files exist in that instance's configured upload directory. Use one running backend for the demo or upload new demo files on the host. Persistent private storage and backups are needed for deployment.

## 10. News (`news_page.html`, landing page)

| Method | Endpoint | Success response |
|---|---|---|
| GET | `/api/news` | Array of all news articles |
| GET | `/api/news/latest` | Array of up to 3 newest articles |

Public endpoints, no login required. Sorted by `datePublished` descending, then `newsID` descending. Example:

```json
{
    "newsID":10000004,
    "headline":"[DEMO] TugonPH Online Help Desk",
    "summary":"Introducing the barangay online help desk.",
    "body":"This sample announcement is for system demonstration purposes.",
    "imageUrl":null,
    "imageAlt":null,
    "datePublished":"2026-12-13"
}
```

Use the returned array and a fallback image when imageUrl is null. Empty table returns `[]`. Full article body is already included. No separate news detail endpoint or publishing/edit/delete endpoint yet. Tested with zero records and four AI-generated demo articles; latest endpoint returned exactly three.

## 11. Error handling and frontend notes

Handled errors usually return `{"error":"translation.key"}`. Use the correct `.auth-error` or `.form-error` element. Some framework errors have a different format, so fall back to a generic translated message if parsing fails or the key is missing.

| Status | Meaning |
|---|---|
| 200 | Successful read, signup step or update |
| 201 | Document/report created |
| 400 | Invalid fields, missing draft/requirements, invalid transition or rejection reason |
| 401 | Invalid login or missing/expired session |
| 403 | Staff role required |
| 404 | Missing resource or resource not owned by the resident |
| 409 | Conflicting concurrent status update |
| 413 | Multipart size limit exceeded (some file validation paths return 400 instead) |
| 5xx/network failure | Generic server/connection error |

Auth error examples: `signup.errors.invalidEmail`, `signup.errors.invalidPhone`, `signup.errors.emailTaken`, `signup.errors.phoneTaken`, `signup.errors.incomplete`, `signup.errors.consentRequired`, `signup.errors.idNotFound`, `signup.errors.nameMismatch`, `signup.errors.idTaken`, `signup.errors.invalidPassword`, `signup.errors.passwordMismatch`, `signup.errors.incompleteResident`, `signup.errors.accountTaken`, `login.errors.invalid`, `login.errors.unauthorized`. Request/staff errors generally use `common.errors.generic`; large files may use `common.errors.fileTooBig`. Check lang files for missing keys. Use `common.errors.serverDown` for connection failures.

Use relative API URLs and `credentials: 'include'` for session endpoints. Prefer serving the frontend and backend from the same origin. Separate-origin hosting needs deliberate CORS and cookie configuration. Render returned user content with textContent rather than inserting it as HTML. Disable submit buttons during requests and handle failures without losing inputs where possible. The frontend should check `/api/auth/me` on signed-in pages and redirect appropriately; server-side permissions remain authoritative.

## 12. Remaining work / QA

- Connect all frontend pages and test actual browser signup/login, profile, document/report forms, staff Handle, files and news. Test expiry/logout and confirm error translations.
- Retest complete signup using the new two-field contact payload, and test other document categories, invalid file types, oversized files, file ownership/unauthenticated access, separate admin account, concurrent status updates and database rollback. Current tests are manual API tests, not a complete automated suite.
- Create fresh pending demo requests for a live status demonstration. The existing three test requests are terminal: 10000010 resolved, 10000011 rejected, 10000012 readyForPickup. All are fictional. Use fresh private demo passwords; do not share database credentials in Git or documentation.
- Set up the same-origin hosting environment, persistent private file storage and backups. Remove obsolete prototype endpoints before exposing the application. The temporary DatabaseController has already been removed locally. Review `Agent.java` separately.
- Before public deployment, add appropriate rate limiting, CSRF protection, HTTPS/secure cookies, least-privilege database access and stronger identity verification. Rotate any exposed credentials. Barangay ID/name matching alone is not proof of identity. Do not use real IDs or resident records for public testing.
- Not implemented: email/phone ownership verification, password recovery, profile picture upload, news publishing, separate staff assignment/messaging workflow, SMS, AI assistant and face liveness. No payment processing. Keep these separate from the tested request lifecycle.

The core API contracts above are ready for frontend integration. This handoff is based on the backend source and manual API test results; the JS examples are reference snippets, not a tested frontend implementation.
