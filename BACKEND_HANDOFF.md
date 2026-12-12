# Tugon – Backend handoff for the frontend

Updated: December 12, 2026

Registration, email login, profile retrieval and logout are working. I tested them through PowerShell using the actual TiDB database. The database structure is also done. Request submission, file uploads, staff actions and news APIs are still in progress.

Branch: `backEnd` (authentication commit: `4556873`).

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

The request repositories still need to be tested through the request APIs.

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
- File metadata now has its own ID, original filename, storage path, MIME type, file size (bytes) and upload timestamp. The actual files will be stored separately from the database.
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
    "email_confirm": "new-test@example.com",
    "phone": "09000000002"
}
```

The backend checks the email confirmation, email format, phone format and whether either is already used. Email is normalized to lowercase and phone numbers to `09XXXXXXXXX` (including supported `+63` input). Contact details are saved in the signup session, not in the users table yet.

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
    "address": "Block 1 Lot 1 Test Street"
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

If the response is 401, redirect to `login.html`. The backend session timeout is configured to 30 minutes of inactivity. The browser doesn't need to store the password or session ID in localStorage.

### Log out

`POST /api/auth/logout`

Send `{}` as JSON. On success, redirect to the landing page. The session is invalidated; another call to `/api/auth/me` returns 401.

## 5. Document requests (in progress)

The model and repository are already written. The submission and tracking endpoints aren't ready yet.

A document request will use the same `requestID` in `user_service_requests` and `document_requests`, with `serviceType` set to `documentRequest`. Both records will be inserted in one transaction. The backend will get `userID` from the authenticated session.

File requirement keys from your CSV: `valid_id`, `proof_of_residency`, `proof_of_education`, `proof_of_income`, `cedula`.

The CSV field `field` maps to `request_files.fileType`. `fileUrl` will be returned as a download endpoint, not the internal `storagePath`. Local private storage is the current plan, with a proposed 5 MB limit per file. I'll add the exact multipart format and download URLs after testing.

## 6. Issue reports (in progress)

The report model and repository match the current reports table. The parent request will use `serviceType: "report"`.

Report details use `reportTitle`, `reportTitleOther`, `description` and `location`. Photos are stored separately under `report_photos` so multiple photos can belong to one report.

The report submission, tracking and photo upload endpoints will be added here when tested. Document and report details will only be accessible to their owner or authorized staff/admin.

## 7. Staff / admin (pending)

Account authority values are `user`, `staff` and `admin`. Signup always creates a normal user. Staff permissions will be checked in the backend, not just by hiding the Handle page.

Request statuses based on the updated frontend handoff:

| Current status | Next status |
|---|---|
| `pending` | `viewed`, `rejected` |
| `viewed` | `inProcess`, `rejected` |
| `inProcess` | `readyForPickup` (documents), `resolved` (reports), `rejected` |
| `readyForPickup`, `resolved`, `rejected` | Final status |

If rejected, a rejection reason is required. The status transition rules and staff APIs still need implementation. We also need separate staff/admin test accounts.

## 8. News (pending)

The news table matches the fields in your CSV. `postedBy` now references an existing `users.userID`.

The news list, detail and publishing APIs aren't implemented yet. Publishing will require an authorized staff/admin account.

## 9. Error handling

For handled authentication errors, the backend returns an error key that can be mapped to `lang/en_lang.json`.

```json
{
    "error": "login.errors.invalid"
}
```

| Status | Meaning for the frontend |
|---|---|
| 400 | Invalid signup input or incomplete signup steps |
| 401 | Invalid login credentials or missing/expired authenticated session |
| 5xx / network failure | Show a generic server or connection error |

Other framework errors may return a different response format. Check whether the returned translation key exists in the language file before displaying it; some additional keys may need to be added.

## 10. Not built yet / remaining tests

- Phone login, invalid password and duplicate signup tests; browser integration for all auth endpoints.
- Document/report submission, request list and detail APIs.
- File and photo upload/download, file validation and access checks.
- Staff request management and status changes; news APIs.
- Hosting configuration and final frontend integration.

Before public deployment, I still need to remove the temporary database and old in-memory resident endpoints, add rate limiting and appropriate CSRF protection, and configure HTTPS/session security. Barangay ID and name matching isn't strong identity verification on its own. Uploaded IDs and other private documents must stay outside the public assets folder.

I'll update this handoff once the remaining endpoints are implemented and tested.
