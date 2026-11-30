# Tugon – Frontend handoff for the backend

## 1. Files

| Path | What it is |
|---|---|
| `index.html` | Landing page (public) |
| `pages/login.html` | Log in |
| `pages/signup.html` | Sign up, step 1: e-mail and phone |
| `pages/signup_id.html` | Sign up, step 2: Barangay ID, name, Terms + Data Privacy consent |
| `pages/signup_password.html` | Sign up, step 3: password (creates the account) |
| `pages/signup_finished.html` | Sign up done → Log In |
| `pages/main_page.html` | Main page for a logged-in resident |
| `css/landing_page.css` | Landing page styles |
| `css/account_pages.css` | Log in and sign-up styles |
| `css/main_page.css` | Main page styles |
| `lang/en_lang.json` | Every piece of text on the site, by key (see section 5) |
| `assets/` | Logos, icons, button shapes, background photo |

Breakpoints: `max-width: 48rem` (phones) and `max-width: 25rem` (narrow phones). Sizes are in `rem` only.

## 2. Data model

You can rename the fields, but then update this file.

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
| `authority` | text | `admin`, `staff` or `user`. Sign-up always creates `user` |
| `brngyID` | text, unique | Links the account to its resident. One account per resident |
| `emailAddress` | text, unique | Saved in lowercase |
| `phoneNumber` | text, unique | Saved as `09XXXXXXXXX` (see the sign-up rules) |
| `password` | text | **Store a hash only** |
| `nameFB` | text or null | Facebook name; `null` for normal sign-ups (Facebook log in isn't built) |
| `nameFirst`, `nameMiddle`, `nameLast` | text | Copied from the resident record at sign-up |
| `address` | text | Copied from the resident record at sign-up (a user's address *is* the resident address) |

### `user_service_requests` – a user's document requests and issue reports

| Field | Type | Notes |
|---|---|---|
| `requestID` | integer, 8 digits, unique | Starts at `10000001` and goes up by 1 for each new request (highest + 1), so it never needs leading zeros |
| `userID` | text | The `users.userID` it belongs to |
| `serviceType` | text | `documentRequest` or `report` |
| `serviceItem` | text | e.g. `Barangay Clearance`, `Broken streetlight` |
| `dateFiled` | date | `YYYY-MM-DD` |
| `status` | text | `processing`, `reachedAdmins`, `readyForPickup` or `solved` |

`serviceType` and `status` hold **names, not display text**. The words shown on screen come from
`lang/en_lang.json` (`home.activity.types.*` and `home.activity.statuses.*`), so they can be translated.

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

Requests:

| requestID | userID | serviceType | serviceItem | dateFiled | status |
|---|---|---|---|---|---|
| 10000001 | 0003 | report | Clogged drainage | 2026-10-30 | solved |
| 10000002 | 0003 | documentRequest | Certificate of Residency | 2026-11-10 | readyForPickup |
| 10000003 | 0002 | documentRequest | Certificate of Indigency | 2026-11-18 | processing |
| 10000004 | 0003 | report | Broken streetlight | 2026-11-24 | reachedAdmins |
| 10000005 | 0003 | documentRequest | Barangay Clearance | 2026-11-27 | processing |

## 3. Forms

Every form is `method="post"` with **no `action` yet** – set it to your endpoint (each form is marked
with a `<!-- Backend: handles this form -->` comment). Field names are the `name` attributes below.
The HTML already enforces `required`, `type="email"` and `minlength`; repeat every check on the server.

**Showing errors:** each form has an empty `<p class="auth-error" role="alert"></p>`. Put the message
text inside it and it appears in red under the fields (it's hidden while empty). The messages are in
`lang/en_lang.json` under the keys listed below.

### Sign up – step 1 (`signup.html`)

Fields: `email`, `email_confirm`, `phone`

1. `email` and `email_confirm` must match, ignoring capitals → else `signup.errors.emailMismatch`
2. Normalize: e-mail to lowercase; phone without spaces/dashes and with a leading `+63` changed to `0`
   (`+63 917 123 4567` and `0917-123-4567` both become `09171234567`)
3. E-mail not already used by a user → else `signup.errors.emailTaken`
4. Phone not already used by a user → else `signup.errors.phoneTaken`
5. Remember the e-mail and phone for the next steps (session), go to `signup_id.html`

### Sign up – step 2 (`signup_id.html`)

Fields: `first_name`, `middle_name` (optional in the form), `last_name`, `barangay_id`,
`agree_terms`, `agree_privacy` (checkboxes)

1. Both checkboxes must be checked. The page hides Next until they are (CSS only), but **check this on
   the server too**
2. Find the resident by `barangay_id` (uppercase it first) → else `signup.errors.idNotFound`
3. First, middle and last name must match the resident, ignoring capitals. The middle name must be
   blank when the resident has none → else `signup.errors.nameMismatch`
4. That resident must not have an account yet → else `signup.errors.idTaken`
5. Remember the Barangay ID, go to `signup_password.html`
6. If someone opens this step without finishing step 1, send them back to `signup.html`

### Sign up – step 3 (`signup_password.html`)

Fields: `password`, `password_confirm`

1. At least 8 characters; both must match → else `signup.errors.passwordMismatch`
2. Check again that the Barangay ID, e-mail and phone are still unused (someone could have taken them
   since steps 1–2)
3. Create the user: next `userID` (highest + 1, 4 digits), `authority: "user"`, `nameFB: null`, names
   and address copied from the resident, password **hashed**
4. Forget the sign-up session, go to `signup_finished.html`
5. If someone opens this step without finishing steps 1–2, send them back to `signup.html`

### Log in (`login.html`)

Fields: `login` (e-mail **or** phone number), `password`

1. If `login` contains `@`, find the user by e-mail (lowercase); otherwise normalize it as a phone
   number (same rule as sign-up) and find the user by phone
2. Check the password → on any failure show `login.errors.invalid`. Use that one message whether the
   account exists or not, so the page doesn't reveal which accounts exist
3. Start a session for the user (never send the password back to the browser), go to `main_page.html`

Server problems on any form: `common.errors.serverDown` / `common.errors.generic`.

## 4. Main page (`main_page.html`)

**Only for logged-in users** – anyone else goes to `login.html`.

Everything inside the profile box and the list is **sample data** for Juan (`0003`); replace it with
the logged-in user's data. The elements to fill are marked:

| Element | Fill with |
|---|---|
| `<dd data-user="name">` | `nameFirst nameMiddle nameLast`, skipping an empty middle name ("Jose Reyes") |
| `<dd data-user="brngyID">` | `brngyID` |
| `<dd data-user="address">` | `address` |

**Requests and reports list** (`<ul class="activity__list">`): one `<li class="activity__item">` per
row of `user_service_requests` for this user, **newest `dateFiled` first**. Copy the structure of the
sample rows; the values go in the elements marked `data-field`:

| `data-field` | Value |
|---|---|
| `type` | Text for `home.activity.types.<serviceType>` |
| `item` | `serviceItem` |
| `dateFiled` | A `<time datetime="2026-11-27">` showing `Nov 27, 2026` |
| `status` | Text for `home.activity.statuses.<status>`, plus the CSS class below |

| status | CSS class on `.status` |
|---|---|
| processing | `status--processing` (yellow) |
| reachedAdmins | `status--received` (light blue) |
| readyForPickup | `status--done` (blue) |
| solved | `status--done` (blue) |

If the user has no requests, leave the list empty and put `home.activity.empty` in
`<p class="activity__note">` (hidden while empty). Use the same element for a loading error.

**Header account menu:** *Switch Account* links to `login.html`. *Log Out* links to `../index.html`
and must **end the session** first (e.g. point it at your logout endpoint, which then redirects to
the landing page).

**Profile picture:** the picture is a `<label>` for a hidden `<input type="file" name="profile_photo"
accept="image/*">`; clicking it opens the file picker. Uploading and showing the new picture is not
built.

## 5. Text and translation

All visible text is written in English directly in the HTML, and the same text is in
`lang/en_lang.json`. Each element carries its key, so the backend (or a later script) can swap in
another language:

- `data-i18n="login.title"` → the element's text
- `data-i18n-alt`, `data-i18n-aria-label`, `data-i18n-title` → that attribute
- `data-i18n-sections="terms.sections"` → the Terms / Data Privacy sections (a list of
  `{ title, body }` or `{ title, items }`)

A Filipino version would be `lang/fil_lang.json` with the same keys. If you use Spring, these keys
map directly to `messages_en.properties` / `messages_fil.properties`. The globe icon in the main page
header is meant to switch language (not built).

## 6. Not built yet / placeholders

- News, Documents and Report pages (header links and service cards point to `#`)
- "Forgot Password?" link
- "Continue with Google / Facebook" buttons (look only)
- AI assistant (chat icon) and language switcher (globe icon) in the main page header
- Profile picture upload
- Landing page footer links (About Us, Contact Us, socials). The footer e-mail shows `tugon@gov.ph`
  but links to `mailto:tugonPH@gov.ph` – decide which one is right
- The landing page `<title>` still says "TugonPH" (`landing.pageTitle`)

## 7. Security checklist

- Hash passwords (e.g. bcrypt); never return them to the browser
- Do every validation from section 3 on the server, including the two consent checkboxes
- Keep `emailAddress`, `phoneNumber` and `brngyID` unique in the database
- Protect `main_page.html` (and every later page) behind the session; check `authority` for staff/admin pages
- Don't expose the full users or residents list to the browser
