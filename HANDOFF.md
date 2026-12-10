# Tugon – Frontend handoff for the backend

> For errors, return a **key** from `lang/en_lang.json` rather than English text, e.g.
> `{"error": "signup.errors.idNotFound"}`, so the page can show it in the user's language. Send
> statuses and types as names (`pending`, `report`) and dates as `YYYY-MM-DD`.

## 1. Files

| Path | What it is | Who can open it |
|---|---|---|
| `index.html` | Landing page | Everyone |
| `pages/news_page.html` | All news | Everyone |
| `pages/login.html` | Log in | Everyone |
| `pages/signup.html` | Sign up, step 1: e-mail and phone | Everyone |
| `pages/signup_id.html` | Sign up, step 2: Barangay ID, name, Terms + Data Privacy consent | Everyone (after step 1) |
| `pages/signup_password.html` | Sign up, step 3: password (creates the account) | Everyone (after step 2) |
| `pages/signup_finished.html` | Sign up done → Log In | Everyone |
| `pages/main_page.html` | Main page: services and the user's own requests and reports | Logged-in users |
| `pages/document_request.html` | Document request, step 1: choose a document, upload its requirements | Logged-in users |
| `pages/document_details.html` | Document request, step 2: the user's details, fee notice | Logged-in users |
| `pages/report_issue.html` | Report an issue | Logged-in users |
| `pages/handle.html` | Handle: list of every request and report, with filters | **Staff and admin only** |
| `pages/handle_details.html` | Handle: one request or report, Set Status | **Staff and admin only** |

| Stylesheet | Used by |
|---|---|
| `css/shared.css` | Every page: the yellow, blue and red buttons, the Back button, the back-to-top arrow |
| `css/landing_page.css` | Landing page |
| `css/account_pages.css` | Log in and sign-up pages |
| `css/main_page.css` | Every signed-in page: header, account menu, status colors; plus the main page |
| `css/news_cards.css` | News cards and the news panel (news page and landing page) |
| `css/news_page.css` | News page and its public header |
| `css/document_request.css` | Document pages; its form parts (fields, locked button, panels) are also used by the report and Handle pages |
| `css/report_issue.css` | Report page |
| `css/handle.css` | Both Handle pages |

`lang/en_lang.json` holds every piece of text on the site, by key (section 10). `assets/` holds the logos,
icons and the barangay hall photo. The pictures in `assets/Buttons/` are no longer used and can be deleted.

Breakpoints: `max-width: 48rem` (phones) and `max-width: 25rem` (narrow phones); the Handle list also
uses `64rem`. Sizes are in `rem` (plus `vh`/`svh` for full-screen parts).

**How the pages get their data.** The pages are static files. They call your endpoints with JavaScript
(`fetch`), fill themselves in with what you return, and send their forms to you. The backend doesn't
render any HTML. Panels, filters, locked buttons and the dropdowns work with HTML and CSS only
(`popover`, `:has()`), in current Chrome, Edge, Firefox and Safari.

## 2. Things every page shares

**Sample data.** Wherever a page shows data from your endpoints, the HTML holds made-up example values
so the static page can be previewed. Repeated items appear once or twice; the JavaScript copies the
example once for each item your endpoint returns and fills in the values.

| Page | Example in the HTML | Replaced by |
|---|---|---|
| Every signed-in page | The account menu's picture and name ("Juan Perez Dela Cruz") | The logged-in user (below) |
| `main_page.html` | One row in the requests and reports list | This user's requests (section 5) |
| `news_page.html` | Two news items, a card and a panel each: one with a picture, one without | Every news item (section 6) |
| `index.html` | One news item in Latest News | The 3 newest news items (section 6) |
| `document_details.html` | The chosen document: Barangay Certificate (`document_type` = `barangayCertificate`) | The document picked in step 1 (section 7) |
| `handle.html` | Two table rows: a report and a document request | Every request and report (section 8) |
| `handle_details.html` | Two cases, both `pending`: a report (10000010) and a document request (10000009) | The one case asked for (section 8) |

**Preview-only bits.** So the static site can be clicked through, a few buttons carry attributes the real
site won't have. Leave them: the frontend removes them when it adds the scripts.

| Page | Preview-only bit |
|---|---|
| `document_request.html` | `formmethod="get" formaction="document_details.html"` on each **Next** button (5 forms) |
| `document_details.html` | `formmethod="get" formaction="main_page.html"` on **Confirm Request** |
| `report_issue.html` | **Send Report** is `type="reset"` |
| `handle.html` | Row links go to `handle_details.html#case-<requestID>`; the real ones use `?id=<requestID>` |
| `handle_details.html` | `formmethod="get" formaction="handle.html"` on every status button; two example cases |

**Forms.** The JavaScript sends each form to your endpoint: as JSON, or as `multipart/form-data` when it
has files. Each section below lists the form's field names.

**The logged-in user.** Every signed-in page asks who is logged in. Return `nameFirst`, `nameMiddle`,
`nameLast`, the picture and `authority`, or a "not logged in" answer (e.g. `401`), and the page goes to
`login.html`.

**Headers.**
- *Signed-in header* (main, document, report and Handle pages): logo → `main_page.html`; News, Documents,
  Report, **Handle**. The page shows **Handle only when `authority` is `staff` or `admin`**.
- *Account menu* (signed-in header): the user's picture and name. The name is
  `nameFirst nameMiddle nameLast`, skipping an empty middle name ("Jose Reyes"). *Switch Account* → `login.html`.
  *Log Out* calls your logout endpoint to **end the session**, then goes to `../index.html`.
- *Profile picture*: a `<label>` for a hidden `<input type="file" name="profile_photo">`. Clicking it
  opens the file picker; uploading and showing the new picture is not built.
- *News page header*: the public one (Sign-Up / Log-In). The page switches to the signed-in header when
  someone is logged in.
- The landing page header is transparent and only jumps to sections of the landing page.

**Errors and messages.** Forms have an empty `<p class="auth-error" role="alert"></p>` (account pages)
or `<p class="form-error" role="alert"></p>` (other forms). The JavaScript puts the text for your error
key inside and it shows in red; it's hidden while empty. The report page also has
`<p class="form-success" role="status"></p>` for good news (section 7). When your API can't be reached or
fails without a key, the page shows `common.errors.serverDown` / `common.errors.generic`.

**Locked buttons.** Next / Submit / Report / Reject stay greyed out until the required fields are filled
(CSS only). The HTML also enforces `required`, `type="email"`, `min`/`max` and `minlength`. **Repeat
every check on the server.**

**File uploads.** At most **5 MB per file**. Each file input has `data-max-size="5242880"` (bytes) and
shows the limit. The JavaScript stops a bigger file before sending it, but **check the size on the
server too** and return `common.errors.fileTooBig`. Requirements take images or PDF
(`accept="image/*,.pdf"`); report photos and the profile picture take images.

## 3. Data model

You can rename the fields, but then update this file. `serviceType`, `status`, `documentType`,
`purpose`, `reportTitle` and `sex` hold **names, not display text**: the words on screen come from
`lang/en_lang.json`, so they can be translated.

### `residents` – the barangay's list of registered residents (filled by the barangay, not by sign-up)

| Field | Type | Notes |
|---|---|---|
| `brngyID` | text, unique | Barangay ID, e.g. `MT3-2024-0003` |
| `nameFirst` | text | |
| `nameMiddle` | text | Empty text `""` when the person has no middle name |
| `nameLast` | text | |
| `address` | text | |

### `users` – accounts (created by sign-up)

| Field | Type | Notes |
|---|---|---|
| `userID` | **text**, 4 digits | `"0001"`, `"0002"`, … Keep it text so the leading zeros stay |
| `authority` | text | `admin`, `staff` or `user`. Sign-up always creates `user`. Staff and admin see Handle |
| `brngyID` | text, unique | Links the account to its resident. One account per resident |
| `emailAddress` | text, unique | Saved in lowercase |
| `phoneNumber` | text, unique | Saved as `09XXXXXXXXX` (see the sign-up rules) |
| `password` | text | **Store a hash only** |
| `nameFB` | text or null | Facebook name; `null` for normal sign-ups (Facebook log in isn't built) |
| `nameFirst`, `nameMiddle`, `nameLast` | text | Copied from the resident record at sign-up |
| `address` | text | Copied from the resident record at sign-up |

### `user_service_requests` – every document request and report (one row each)

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer, 8 digits, unique | Starts at `10000001`, highest + 1 for each new one |
| `userID` | text | The `users.userID` who sent it |
| `serviceType` | text | `documentRequest` or `report` |
| `serviceItem` | text | What lists show as the item: the document's name, the report title, or the user's own "Others" title |
| `dateFiled` | date | `YYYY-MM-DD` |
| `status` | text | `pending` (new), `viewed`, `inProcess`, `resolved` (reports), `readyForPickup` (documents), `rejected` (section 9) |
| `rejectReason` | text or null | Required when `status` is `rejected` |

### `document_requests` – the details of a document request

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer | The `user_service_requests` row |
| `documentType` | text | `barangayCertificate`, `certificateOfResidency`, `certificateOfIndigency`, `firstTimeJobSeeker`, `communityTaxCertificate` |
| `purpose` | text or null | Certificate of Indigency only: `medicalAssistance`, `educationalAssistance`, `financialAid`, `burialAid`, `other` |
| `purposeOther` | text or null | The user's own purpose when `purpose` is `other` |
| `nameFirst`, `nameMiddle`, `nameLast` | text | From the Request Details form (middle may be empty) |
| `address` | text | |
| `age` | integer | 1–120 |
| `sex` | text | `male` or `female` |
| `birthDate` | date | |

### `request_files` – uploaded requirements (several per request)

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer | |
| `field` | text | `valid_id`, `proof_of_residency`, `cedula`, `proof_of_education`, `proof_of_income` |
| `fileUrl` | text | Where you stored the file |

### `reports` – the details of a report

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer | The `user_service_requests` row |
| `reportTitle` | text | `noiseComplaint`, `potholes`, `brokenStreetlight`, `mishandledTrash`, `other` |
| `reportTitleOther` | text or null | The user's own title when `reportTitle` is `other` |
| `description` | text | Up to 2000 characters |
| `location` | text | "Where is it?": address or landmark |

### `report_photos` – photos added to a report (none or several)

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer | |
| `fileUrl` | text | |

### `news`

| Field | Type | Notes |
|---|---|---|
| `newsID` | integer, 8 digits, unique | Starts at `10000001` |
| `headline` | text | |
| `summary` | text | One or two sentences for the card |
| `body` | text | The full news, in paragraphs |
| `imageUrl` | text or null | `null`: the card and panel show a blue background instead |
| `imageAlt` | text | Describes the picture (for screen readers) |
| `datePublished` | date | |
| `postedBy` | text | The `users.userID` (staff or admin) who posted it |

### Sample data (all made up)

Residents:

| brngyID | First | Middle | Last | Address |
|---|---|---|---|---|
| MT3-2024-0001 | Maria | Lopez | Santos | Blk 4 Lot 12 Sampaguita St., Barangay Manuyo Tres |
| MT3-2024-0002 | Jose | *(none)* | Reyes | 27 Ilang-Ilang St., Barangay Manuyo Tres |
| MT3-2024-0003 | Juan | Perez | Dela Cruz | 123 Sample St., Barangay Manuyo Tres |
| MT3-2024-0004 | Ana | Villanueva | Bautista | 8 Rosal St., Barangay Manuyo Tres |
| MT3-2024-0005 | Pedro | *(none)* | Garcia | 45 Camia St., Barangay Manuyo Tres |
| MT3-2024-0006 | Carlo | Torres | Mendoza | 16 Dama de Noche St., Barangay Manuyo Tres |

Users (passwords left out on purpose):

| userID | authority | brngyID | emailAddress | phoneNumber | nameFB |
|---|---|---|---|---|---|
| 0001 | admin | MT3-2024-0001 | maria.santos@example.com | 09171234501 | Maria Santos |
| 0002 | staff | MT3-2024-0002 | jose.reyes@example.com | 09171234502 | Jose Reyes |
| 0003 | user | MT3-2024-0003 | juan.delacruz@example.com | 09171234503 | Juan Dela Cruz |
| 0004 | user | MT3-2024-0004 | ana.bautista@example.com | 09171234504 | *(null)* |
| 0005 | user | MT3-2024-0005 | pedro.garcia@example.com | 09171234505 | *(null)* |

Requests (`user_service_requests`):

| requestID | userID | serviceType | serviceItem | dateFiled | status |
|---|---|---|---|---|---|
| 10000001 | 0003 | report | Clogged Drainage | 2026-10-30 | resolved |
| 10000002 | 0003 | documentRequest | Certificate of Residency | 2026-11-10 | readyForPickup |
| 10000003 | 0002 | documentRequest | Certificate of Indigency | 2026-11-18 | readyForPickup |
| 10000004 | 0003 | report | Broken Streetlight | 2026-11-24 | viewed |
| 10000005 | 0003 | documentRequest | Community Tax Certificate (Cedula) | 2026-11-27 | inProcess |
| 10000006 | 0005 | documentRequest | First-Time Job Seeker Certification | 2026-12-03 | inProcess |
| 10000007 | 0004 | report | Noise Complaint | 2026-12-05 | rejected |
| 10000008 | 0005 | report | Mishandled Trash | 2026-12-07 | viewed |
| 10000009 | 0004 | documentRequest | Barangay Certificate | 2026-12-08 | pending |
| 10000010 | 0003 | report | Potholes | 2026-12-09 | pending |

`rejectReason` of 10000007: "The report doesn't say which house it is. Please send a new report with the
exact address."

## 4. Log in and sign up

### Sign up – step 1 (`signup.html`)

Fields: `email`, `phone`

1. Normalize: e-mail to lowercase; phone without spaces/dashes and with a leading `+63` changed to `0`
   (`+63 917 123 4567` and `0917-123-4567` both become `09171234567`)
2. E-mail not already used by a user → else `signup.errors.emailTaken`
3. Phone not already used by a user → else `signup.errors.phoneTaken`
4. Remember the e-mail and phone for the next steps (session) and answer OK; the page goes to
   `signup_id.html`

### Sign up – step 2 (`signup_id.html`)

Fields: `first_name`, `middle_name` (optional), `last_name`, `barangay_id`, `agree_terms`,
`agree_privacy` (checkboxes)

1. Both checkboxes must be checked. The page hides Next until they are, but **check this on the server too**
2. Find the resident by `barangay_id` (uppercase it first) → else `signup.errors.idNotFound`
3. First, middle and last name must match the resident, ignoring capitals. The middle name must be
   blank when the resident has none → else `signup.errors.nameMismatch`
4. That resident must not have an account yet → else `signup.errors.idTaken`
5. Remember the Barangay ID and answer OK; the page goes to `signup_password.html`
6. If step 1 isn't done in this session, refuse it; the page goes back to `signup.html`

### Sign up – step 3 (`signup_password.html`)

Fields: `password`, `password_confirm`

1. At least 8 characters; both must match → else `signup.errors.passwordMismatch`
2. Check again that the Barangay ID, e-mail and phone are still unused (someone could have taken them
   since steps 1–2)
3. Create the user: next `userID` (highest + 1, 4 digits), `authority: "user"`, `nameFB: null`, names
   and address copied from the resident, password **hashed**
4. Forget the sign-up session and answer OK; the page goes to `signup_finished.html`
5. If steps 1–2 aren't done in this session, refuse it; the page goes back to `signup.html`

### Log in (`login.html`)

Fields: `login` (e-mail **or** phone number), `password`

1. If `login` contains `@`, find the user by e-mail (lowercase); otherwise normalize it as a phone
   number (same rule as sign-up) and find the user by phone
2. Check the password → on any failure show `login.errors.invalid`. Use that one message whether the
   account exists or not, so the page doesn't reveal which accounts exist
3. Start a session for the user (never send the password back to the browser) and answer OK; the page
   goes to `main_page.html`

## 5. Main page (`main_page.html`)

**Only for logged-in users**: anyone else goes to `login.html` (section 2).

**Requests and reports list** (`<ul class="activity__list">`): the page asks for this user's
`user_service_requests` rows, **newest `dateFiled` first**, and copies the example row for each one. The
values go in the elements marked `data-field`:

| `data-field` | Filled from |
|---|---|
| `type` | `serviceType`, shown as the text of `home.activity.types.<serviceType>` |
| `item` | `serviceItem` |
| `dateFiled` | `dateFiled`, e.g. `2026-12-09` shown as `Dec 9, 2026` |
| `status` | `status`, shown as the text of `home.activity.statuses.<status>` with the class from section 9 |

The box shows two rows and scrolls; with more than two, a "Show all" button appears by itself. With no
requests, return an empty list: the page shows `home.activity.empty` in `<p class="activity__note">`,
and does the same when loading fails.

**Services:** Latest News → `news_page.html`, Document Request → `document_request.html`, Report Issues →
`report_issue.html`.

## 6. News (`news_page.html`, and the landing page)

The news page lists every news item, newest first. The landing page's "Latest News" section shows the
**3 newest** the same way, and its "See All News" button opens the news page.

The page asks for the news items, newest first. For each one it copies the example **card** (in
`<ul class="news-list">` or `landing-news__list`) and **panel** (`<div class="news-panel" popover>`,
which opens over the page), and links the two by `news-<newsID>`, so `newsID` must be unique. Each item
needs `newsID`, `headline`, `summary`, `body`, `imageUrl`, `imageAlt` and `datePublished` (the
`data-news` elements).

No picture (`imageUrl` null): the card and panel show a blue background instead. The panel picture's
`alt` is `imageAlt`. No news: return an empty list and the page shows `news.empty`. Writing news (an
admin page) isn't built.

## 7. Document request and report

### Step 1: choose a document (`document_request.html`)

The dropdown isn't sent; picking a document shows **its own form**. Each form sends `document_type` and
its files as `multipart/form-data`. Remember the document and files in the session (or save a draft) and
answer OK; the page goes to `document_details.html`:

| `document_type` | Required | Optional |
|---|---|---|
| `barangayCertificate` | `valid_id`, `proof_of_residency` | `cedula` |
| `certificateOfResidency` | `valid_id`, `proof_of_residency` | `cedula` |
| `certificateOfIndigency` | `valid_id`, `proof_of_residency`, `purpose` | `purpose_other` (**required when `purpose` is `other`**) |
| `firstTimeJobSeeker` | `valid_id` (or a PSA birth certificate in its place), `proof_of_education` | `proof_of_residency` |
| `communityTaxCertificate` | `valid_id` | `proof_of_income` |

### Step 2: request details (`document_details.html`)

The page carries over the document chosen in step 1 (it shows its name and sends it again as
`document_type`) and pre-fills the names and address from the logged-in user.

Fields: `first_name`, `middle_name` (optional), `last_name`, `address`, `age` (1–120), `sex` (`male` /
`female`), `birth_date`.

**Submit Request** only opens the fee panel; **Confirm Request** sends the form. The fee is **₱50.00 for
every document except the Certificate of Indigency, which is free**; the panel picks the right text
from the `document_type` value by itself. On success: create the `user_service_requests` row
(`serviceType` `documentRequest`, `status` `pending`), the `document_requests` row and the
`request_files` rows, and answer OK; the page goes to `main_page.html`.

### Report an issue (`report_issue.html`)

Fields: `report_title` (`noiseComplaint`, `potholes`, `brokenStreetlight`, `mishandledTrash`, `other`),
`report_title_other` (**required when `report_title` is `other`**), `description`, `photos` (optional,
several, 5 MB each), `location`.

**Report** opens a confirmation panel; **Send Report** sends the form as `multipart/form-data`. On
success: create the `user_service_requests` row (`serviceType` `report`, `serviceItem` = the title's
text or `report_title_other`, `status` `pending`), the `reports` row and the `report_photos` rows, and
answer OK; the page empties the form and shows `report.done.body`. **Clear** only empties the form in
the browser.

## 8. Handle (staff and admin only)

Both pages: **only for `staff` and `admin`**. Every Handle endpoint, status changes included, must
check `authority` and refuse anyone else; the page then goes to `main_page.html`.

### List (`handle.html`)

The page asks for the `user_service_requests` rows of **every user**, newest first, and copies the
example table row for each one. Each row needs:

- `serviceType` and `status`: shown as `handle.types.<serviceType>` and `handle.statuses.<status>`
  (with the class from section 9), and used by the filters
- `requestID`, `serviceItem`, `dateFiled`, and the sender's full name
- The item links to the case (`handle_details.html?id=<requestID>`); clicking anywhere on the row
  follows it

The filter panel filters the table **in the browser** as staff click (Type: all / documentRequest / report;
Status: pending, viewed, inProcess, done (= resolved and readyForPickup), rejected), and "N shown" counts
the rows left, so the endpoint can return every row. Nothing to show: return an empty list and the page
shows `handle.empty`.

### One case (`handle_details.html`)

The page asks for **one** case by its `requestID`. It shows, in order:

1. Type
2. Report title / Document requested
3. Reports: Description and "Where is it?"
4. A rejected case: "Reason for Rejecting" (`rejectReason`). Both example cases are `pending`, so the
   preview doesn't show it
5. Submitted By: User ID, Barangay ID, Name
6. Reports: "Photo Documentation Provided:" with each photo, or `handle.case.none` ("N/A") when there is none.
   Document requests: Basic Information (the Request Details form)
7. Set Status (see below), or for a finished case the `handle.case.finished` note in its place

So the case needs: its `user_service_requests` row (with `rejectReason`), its `reports` or
`document_requests` row, its photos, and the sender's `userID`, `brngyID` and name.

**Set Status** lists Rejected, Viewed, In Process and Resolved (reports) / Ready for Pickup (documents).
The page only lets staff pick the next status (rules in section 9). Each choice opens its panel, and
each panel is its own form:

| Panel | Sends |
|---|---|
| Rejected | `request_id`, `status=rejected`, `reason` (**required**; save as `rejectReason`) |
| Viewed / In Process | `request_id`, `status=viewed` / `inProcess` |
| Resolved / Ready for Pickup | `request_id`, `status=resolved` (report) / `readyForPickup` (document request) |

**Check on the server that the change is allowed** (section 9), save it and answer OK; the page shows
the case again with its new status.

## 9. Statuses

| `status` | Handle shows | The user sees (main page) | Class on `.status` |
|---|---|---|---|
| `pending` | Pending | Pending | `status--pending` (grey) |
| `viewed` | Viewed | Reached the admins | `status--received` (light blue) |
| `inProcess` | In Process | Processing | `status--processing` (yellow) |
| `resolved` (reports) | Resolved | Solved | `status--done` (blue) |
| `readyForPickup` (documents) | Ready for Pickup | Ready for pick-up | `status--done` (blue) |
| `rejected` | Rejected | Rejected | `status--rejected` (red) |

Labels: `handle.statuses.<status>` (Handle) and `home.activity.statuses.<status>` (main page).

Every new request starts as `pending`. Statuses only move forward one step:

| From | Allowed next |
|---|---|
| `pending` | `viewed`, `rejected` |
| `viewed` | `inProcess`, `rejected` |
| `inProcess` | `resolved` (report) / `readyForPickup` (document request), `rejected` |
| `resolved`, `readyForPickup`, `rejected` | Nothing: the case is finished |

## 10. Text and translation

All visible text is written in English in the HTML, and the same text is in `lang/en_lang.json`. Each
element carries its key, so the JavaScript can swap in another language:

- `data-i18n="login.title"` → the element's text
- `data-i18n-alt`, `data-i18n-aria-label`, `data-i18n-title`, `data-i18n-placeholder` → that attribute
- `data-i18n-sections="terms.sections"` → the Terms / Data Privacy sections (a list of
  `{ title, body }` or `{ title, items }`)

Top-level groups: `common`, `services`, `landing`, `login`, `signup`, `terms`, `privacyNotice`, `home`
(main page), `news`, `documents`, `report`, `handle`.

A Filipino version would be `lang/fil_lang.json` with the same keys. Your error keys come from the same
file, so they get translated too. The globe icon in the signed-in header is meant to switch language
(not built).

## 11. Not built yet / open decisions

- "Forgot Password?" link
- "Continue with Google / Facebook" buttons (look only)
- AI assistant (chat icon) and language switcher (globe icon) in the signed-in header
- Profile picture upload (the file picker opens, nothing is saved)
- A page for staff to write and post news
- Handle doesn't show a document request's uploaded requirement files yet
- The user doesn't see the reason when a request is rejected (only the "Rejected" status)
- Landing page footer links (About Us, Contact Us, Document Request, Services, Report Issues, socials) and
  the logo point to `#`. The footer e-mail shows `tugon@gov.ph` but links to `mailto:tugonPH@gov.ph`:
  decide which one is right
- The landing page `<title>` still says "TugonPH" (`landing.pageTitle`)

## 12. Security checklist

- Hash passwords (e.g. bcrypt); never send them back to the browser
- Do every check from sections 4, 7 and 8 on the server, including the consent boxes, required fields,
  file size and type, and the status order
- Keep `emailAddress`, `phoneNumber` and `brngyID` unique in the database
- The pages are static files anyone can open, so the protection is in the endpoints: every endpoint for
  signed-in pages needs the session; the Handle endpoints and status changes are only for `staff` and
  `admin`
- A user may only see their own requests and files; staff and admin may see all
- Store uploads outside the public web folder (or behind a check), and never trust the file name
- Return what users type (descriptions, reasons, names) as plain data; the pages show it as text, never
  as HTML
- Don't expose the full users or residents list to the browser
