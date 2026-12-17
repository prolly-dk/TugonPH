# Tugon – Backend handoff for the frontend

Updated: December 15, 2026

The core backend APIs are working. I tested registration, email/phone login, profile, document requests, reports, file access, staff status changes and news through PowerShell with the actual TiDB database. I also added account management, admin resident management, staff news management, the finished document status and removal of completed requests from the resident main page. We decided to keep submitted transaction records and their attachments in the database instead of permanently deleting them. Frontend integration, hosting and final QA are next.

Branch: `backEnd`. The latest revisions, including removal of the permanent request deletion endpoint, have been pushed as reported. Use the latest branch for integration. The exact latest commit hash has not been rechecked in this handoff.

**Note:** The JSON payloads, sample data and JavaScript examples in this handoff are AI-generated for reference. The API details are based on the current backend implementation. The JS examples haven't been tested on the frontend yet.

## 1. Files

All Java files are under `backend/src/main/java/com/barangay/system/`.

| File                                                           | What it handles                                                                   |
| -------------------------------------------------------------- | --------------------------------------------------------------------------------- |
| `AuthController.java`                                          | Signup, login, session/profile retrieval and logout endpoints                     |
| `AuthService.java`                                             | Input validation, resident verification, BCrypt password hashing and login checks |
| `AccountController.java`, `AccountStatusFilter.java`           | Account contact/password updates, logical deactivation and session checks         |
| `Resident.java`, `ResidentRepository.java`                     | Resident records and Barangay ID lookup                                           |
| `AdminResidentController.java`, `AdminResidentRepository.java` | Admin-only resident CRUD                                                          |
| `User.java`, `UserRepository.java`                             | User accounts, account lookup and registration                                    |
| `ServiceRequest.java`, `ServiceRequestRepository.java`         | Request ID generation, request records and status updates                         |
| `DocumentRequest.java`, `DocumentRequestRepository.java`       | Document request details                                                          |
| `Report.java`, `ReportRepository.java`                         | Issue report details                                                              |
| `RequestController.java`, `RequestService.java`                | Resident request list/details, document drafts, report and document submission    |
| `FileStorageService.java`, `FileController.java`               | Private uploads and authorized file access                                        |
| `StaffController.java`, `StaffService.java`                    | Handle dashboard, case details and status changes                                 |
| `News.java`, `NewsRepository.java`, `NewsController.java`      | Public news retrieval and news database operations                                |
| `StaffNewsController.java`                                     | Staff/admin news creation, detail, editing and deletion                           |
| `RequestVisibilityController.java`                             | Hide finished documents and resolved reports from the owner’s main page           |



## 2. Running the backend

Java 21, Spring Boot 4.1.2, Maven and JdbcTemplate. Database: TiDB Cloud (`tugon_database`).

Set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` in the same terminal before running the backend. I'll share the connection details privately if needed. Use the configured TLS database connection. If the database already has the `hiddenFromUser` column, do not run the migration again.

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
| `user_service_requests` | `requestid` (PK, BIGINT), `userid` (FK to users), `servicetype`, `serviceitem`, `datefiled`, `status`, `rejectReason`, `hiddenFromUser` |
| `document_requests` | `requestID` (PK/FK to user_service_requests), `documentType`, `purpose`, `purposeOther`, `nameFirst`, `nameMiddle`, `nameLast`, `address`, `age`, `sex`, `birthDate` |
| `reports` | `requestID` (PK/FK to user_service_requests), `reportTitle`, `reportTitleOther`, `description`, `location` |
| `request_files` | `fileID` (PK, BIGINT AUTO_INCREMENT), `requestID` (FK to document_requests), `fileType`, `fileName`, `storagePath`, `mimeType`, `fileSize`, `uploadedAt` |
| `report_photos` | `photoID` (PK, BIGINT AUTO_INCREMENT), `requestID` (FK to reports), `fileName`, `storagePath`, `mimeType`, `fileSize`, `uploadedAt` |
| `news` | `newsID` (PK, BIGINT AUTO_INCREMENT), `headline`, `summary`, `body`, `imageUrl`, `imageAlt`, `datePublished`, `postedBy` (FK to users) |

Changes to take note of:

- `userID` is numeric now, not a four-digit string. `nameFB` was removed. Passwords are stored as BCrypt hashes.
- `user_service_requests`: all fields except `rejectReason` are required. Default status is `pending`. `rejectReason` is nullable and has a maximum of 500 characters. `hiddenFromUser` is BOOLEAN NOT NULL DEFAULT FALSE (0 = visible, 1 = hidden from the resident list). Hiding never changes the status or deletes the request, document/report details or attachments.
- `finished` is the final document status after collection. `readyForPickup` is no longer final. `resolved` is still final for reports.
- `users.authority` may also be `disabled` for deactivated resident accounts. Disabled accounts retain their IDs, contact details and database relationships but cannot log in. Their existing sessions are rejected on subsequent authenticated API requests.
- `request_id_seq` generates request IDs starting at `10000010`, incrementing by 1. Use the ID returned by the backend instead of generating one in JS. IDs can have gaps.
- `document_requests.nameMiddle` defaults to an empty string. `purpose` and `purposeOther` are nullable. `reports.reportTitleOther` is nullable.
- File metadata now has its own ID, original filename, storage path, MIME type, file size (bytes) and upload timestamp. The actual files are stored separately from the database.
- The old dummy request records were cleared because their user IDs and request IDs didn't match. The residents and users tables were kept. The CSVs weren't imported; we'll generate new test data instead. The old news author IDs `1001` and `1002` don't exist in the current users table.

The visibility migration is in `request_visibility_migration.sql`:

```sql
ALTER TABLE user_service_requests
ADD COLUMN hiddenFromUser BOOLEAN NOT NULL DEFAULT FALSE;
```

This has already been applied to our shared TiDB database. For a fresh installation, include the column in the schema or apply the migration once, not both.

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
| GET | `/api/auth/account` | Current account contact details and authority |
| PUT | `/api/auth/profile` | `{"success":true}` |
| PUT | `/api/auth/password` | `{"success":true,"loginRequired":true}` |
| DELETE | `/api/auth/account` | `{"success":true,"deactivated":true}` |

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

`login` accepts either email or phone number. Invalid credentials or a disabled account return HTTP 401. Successful login returns the profile and sets the session cookie.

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

### Account management

These endpoints are available on the backend. There is no assumption that the corresponding account settings UI already exists.

`GET /api/auth/account`

```json
{
    "userID": 60005,
    "emailAddress": "example@example.com",
    "phoneNumber": "09000000001",
    "authority": "user"
}
```

The password and password hash are never returned. This endpoint uses the current account in the database instead of accepting a user ID from the frontend.

`PUT /api/auth/profile`

```json
{
    "email": "updated@example.com",
    "phone": "09000000002",
    "currentPassword": "ExamplePassword123!"
}
```

Updates email and phone only. The current password is required. Contact details are normalized and checked for duplicates. A duplicate returns 409. This does not change the resident's Barangay ID, official names or address. Email/phone ownership verification is not implemented.

`PUT /api/auth/password`

```json
{
    "currentPassword": "ExamplePassword123!",
    "newPassword": "DifferentExamplePassword456!",
    "confirmPassword": "DifferentExamplePassword456!"
}
```

The new password must match the confirmation, be at least 8 characters and no more than 72 UTF-8 bytes. On success, the current session is invalidated. Redirect to login and do not store either password. Other sessions are not automatically revoked by a password change in the current implementation.

`DELETE /api/auth/account`

```json
{
    "currentPassword": "ExamplePassword123!"
}
```

This is logical account deletion for normal resident accounts, not SQL DELETE. Ask for confirmation before calling this endpoint. On success, the account is set to `authority: "disabled"`, the current session is invalidated and other existing sessions are blocked on their next authenticated API request. The account cannot log in again. Its service requests and database relationships remain. Staff/admin cannot use this self-deactivation endpoint. No reactivation or re-registration flow is available for a disabled account; its unique contact and Barangay ID fields remain reserved.

AI-generated JS example for account deactivation (only call after confirmation and password entry):

```javascript
const response = await fetch('/api/auth/account', {
    method: 'DELETE',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ currentPassword })
});
if (response.ok) location.href = '/pages/login.html';
// Otherwise display the returned error key or a generic error.
```

Tested: account creation/read, contact updates, duplicate email rejection, password change to a different password, old password rejection, session invalidation, deactivation and blocked login/second session. Account test data was fictional.

## 5. Resident request tracking (`main_page.html`)

| Method | Endpoint | Success response |
|---|---|---|
| GET | `/api/requests` | Array of the logged-in user's visible requests, newest first |
| GET | `/api/requests/{id}` | Object with `request` and either `document` or `report` |
| PATCH | `/api/requests/{id}/hide` | `{"success":true,"requestID":10000012,"hiddenFromUser":true}` |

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

### Remove completed items from the main page

Use a Remove button only for a report with `status: "resolved"` or a document request with `status: "finished"`. A document with `readyForPickup` is still waiting for collection and must remain visible.

`PATCH /api/requests/{id}/hide`

No JSON body is required. The backend checks the signed-in owner, current role and request status. A missing request or one owned by another resident returns 404. An ineligible status returns 409. Staff/admin cannot use this resident action (403). Repeating the hide action on an already hidden eligible request succeeds.

AI-generated JS example:

```javascript
async function hideRequest(requestID) {
    const response = await fetch(`/api/requests/${requestID}/hide`, {
        method: 'PATCH', credentials: 'include'
    });
    if (!response.ok) {
        // Display the error and leave the item visible.
        return false;
    }
    return true;
}
// After success, reload GET /api/requests or remove the item from the list.
```

The hidden item is excluded from `GET /api/requests` even after a reload or another login. The owner's direct detail endpoint is unchanged. Staff Handle still returns all requests and can open their details/files. No data or physical files are deleted. There is no cancellation, unhide or permanent request deletion API in the agreed scope. Do not wire the Remove button to DELETE `/api/requests/{id}` (that endpoint was removed).

Tested with the fictional resolved report and finished document: the resident list showed only the remaining rejected report, the staff list still contained all three records, and the attachment metadata remained in TiDB.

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

The list returns the same fields as the resident request list plus `senderName`. Filter locally by `serviceType` and `status`. For the updated filters, Done should include `resolved` and `finished`; `readyForPickup` should remain a separate waiting-for-collection state. Rejected is separate. Keep hidden requests in staff results and counts. No separate statistics dashboard is needed; filter/count the existing list in JS. Use `handle_details.html?id=<requestID>` for the details link.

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
| `readyForPickup` (documents only) | `finished` |
| `resolved`, `finished`, `rejected` | None (final) |

After the resident collects a document, staff/admin send `{"status":"finished"}` to the existing status endpoint. Add `finished` to the status labels/translations, staff action menu, confirmation panel and filters. Do not mark reports as finished. Do not show the finish action to residents.

Rejection requires a nonblank reason up to 500 characters. Invalid transitions return 400. Concurrent stale updates can return 409; reload the current status instead of blindly retrying. The backend checks the old status in the UPDATE. On success reload the details/list. Do not update the UI as successful before the server responds.

Tested the full report and document lifecycles including the new `readyForPickup` to `finished` transition, invalid transitions, rejection with/without reason, and persistence in TiDB. A normal user received 403 on the staff list. Admin is accepted by the code; separate admin request handling still needs browser QA.

### Admin resident records

These endpoints manage the official resident registry, not service requests. They are admin-only, not regular staff endpoints. No resident management page is assumed to exist in the current frontend.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/admin/residents` | Add a resident record |
| GET | `/api/admin/residents?limit=20&offset=0` | List resident records |
| GET | `/api/admin/residents/{brngyID}` | Retrieve a resident |
| PUT | `/api/admin/residents/{brngyID}` | Update an unlinked resident record |
| DELETE | `/api/admin/residents/{brngyID}` | Delete an unlinked resident record |

Example POST/PUT fields (AI-generated):

```json
{
    "brngyID": "DEMO-NEW-001",
    "nameFirst": "Example",
    "nameMiddle": "",
    "nameLast": "Resident",
    "address": "Demo Test Street"
}
```

IDs are normalized to uppercase and limited to 13 characters. First and last names are required; middle name may be blank. Names are limited to 100 characters and address to 255. A PUT must not change the Barangay ID in the URL. List pagination accepts limit 1–100 and nonnegative offset. Duplicate IDs return 409, and records already linked to a user account (including a disabled account) cannot be updated/deleted through these endpoints (409). Missing IDs return 404. Ordinary residents and staff are not authorized (403).

Tested admin create/read/list/update/delete, duplicate ID protection and database preservation using fictional records. Confirm the exact response envelope against the latest Java source/API before building the admin UI.

## Admin Account Management

These endpoints are exclusively accessible to accounts with `admin` authority.

### GET /api/admin/users

Retrieves registered accounts, including users, staff, administrators and disabled accounts.

**Optional query parameters:**

- `limit`: Default 50, maximum 100.
    
- `offset`: Default 0.
    

**Response fields:**

- userID
    
- authority
    
- brngyID
    
- emailAddress
    
- phoneNumber
    
- nameFirst
    
- nameMiddle
    
- nameLast
    
- address
    

Passwords and password hashes are excluded from the response.

### PATCH /api/admin/users/{id}/authority

Changes the authority of an existing user or staff account.

**Request body:**

```
{
    "authority": "staff"
}
```

Supported authority values:

- `staff` — Promote a resident account.
    
- `user` — Demote a staff account.
    

**Restrictions:**

- Only administrators can change account authorities.
    
- Administrator accounts cannot be modified.
    
- Disabled accounts cannot be reactivated.
    
- Promotion to administrator is prohibited.
    
- Affected accounts must log in again when their existing session no longer matches their current authority.
    

**HTTP response codes:**

- 200 — Successful operation
    
- 400 — Invalid authority or parameters
    
- 401 — Unauthorized or invalidated session
    
- 403 — Insufficient permissions or protected account
    
- 404 — Account not found
    
- 409 — Concurrent account modification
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

Use the returned array and a fallback image when imageUrl is null. Empty table returns `[]`. Full article body is already included. The public list already contains the full article body. Tested with zero records and four AI-generated demo articles; latest endpoint returned exactly three.

### Staff/admin news management

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/staff/news` | Create news (201, success and generated newsID) |
| GET | `/api/staff/news/{id}` | Retrieve one article |
| PUT | `/api/staff/news/{id}` | Edit news |
| DELETE | `/api/staff/news/{id}` | Permanently delete news |

Example news input (AI-generated; confirm field names with the latest StaffNewsController before frontend wiring):

```json
{
    "headline": "[DEMO] Barangay announcement",
    "summary": "Sample announcement summary",
    "body": "Sample announcement details.",
    "imageUrl": null,
    "imageAlt": null,
    "datePublished": "2026-12-14"
}
```

The signed-in staff/admin user supplies `postedBy` through the session, not through browser input. Headline and summary are limited to 255 and 500 characters; body is limited to 60,000 UTF-8 bytes. Optional image URLs must be HTTPS or local `/assets/` paths. A publication date is required. News image upload is not implemented. News deletion is actual SQL DELETE and is separate from service request hiding.

Tested news create/read/update/delete, a deleted article returning 404, unauthenticated deletion returning 401 and resident deletion returning 403. The staff news management UI is not assumed to be implemented. Public news pages keep using the existing read endpoints.

## 11. Error handling and frontend notes

Handled errors usually return `{"error":"translation.key"}`. Use the correct `.auth-error` or `.form-error` element. Some framework errors have a different format, so fall back to a generic translated message if parsing fails or the key is missing.

| Status | Meaning |
|---|---|
| 200 | Successful read, signup step, update, hide or deactivation |
| 201 | Document/report or staff news created |
| 400 | Invalid fields, missing draft/requirements, invalid transition or rejection reason |
| 401 | Invalid login or missing/expired session |
| 403 | Account role does not permit this action |
| 404 | Missing resource or resource not owned by the resident |
| 409 | Conflicting update, duplicate contact/ID, linked resident restriction or ineligible hide action |
| 405 | HTTP method not supported (e.g. old permanent request DELETE route) |
| 413 | Multipart size limit exceeded (some file validation paths return 400 instead) |
| 5xx/network failure | Generic server/connection error |

Auth error examples: `signup.errors.invalidEmail`, `signup.errors.invalidPhone`, `signup.errors.emailTaken`, `signup.errors.phoneTaken`, `signup.errors.incomplete`, `signup.errors.consentRequired`, `signup.errors.idNotFound`, `signup.errors.nameMismatch`, `signup.errors.idTaken`, `signup.errors.invalidPassword`, `signup.errors.passwordMismatch`, `signup.errors.incompleteResident`, `signup.errors.accountTaken`, `login.errors.invalid`, `login.errors.unauthorized`. Request/staff errors generally use `common.errors.generic`; large files may use `common.errors.fileTooBig`. Check lang files for missing keys. Use `common.errors.serverDown` for connection failures.

Use relative API URLs and `credentials: 'include'` for session endpoints. Prefer serving the frontend and backend from the same origin. Separate-origin hosting needs deliberate CORS and cookie configuration. Render returned user content with textContent rather than inserting it as HTML. Disable submit buttons during requests and handle failures without losing inputs where possible. The frontend should check `/api/auth/me` on signed-in pages and redirect appropriately; server-side permissions remain authoritative.

## 12. Notification

Notifications are automatically generated whenever barangay staff successfully update a request's status.

### GET /api/notifications

- Authentication: Required

- Authority: `user`

- Returns the latest 50 notifications belonging to the authenticated resident, ordered from newest to oldest.


**Response fields:**

|Field|Description|
|---|---|
|notificationID|Unique notification ID|
|requestID|Associated request ID|
|notificationType|Status that triggered the notification|
|serviceType|Document request or report|
|serviceItem|Name of the requested service|
|createdAt|Notification timestamp in ISO 8601 format|

**Supported notification types:**

- viewed

- inProcess

- readyForPickup

- finished

- resolved

- rejected


The frontend should translate notification messages using the localization files.

Notifications are generated only after successful status changes. Failed status updates do not generate notifications.

No mark-as-read, unread count, or notification deletion functionality is implemented.
