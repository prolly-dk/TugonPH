# Starting the backend on `frontEnd_V`

What must be true before the Spring Boot backend in `backend/` will start and work with the frontend on this branch. API details are in `BACKEND_HANDOFF.md` (the latest copy is on `origin/backEnd`).

## 1. Branch and code

- [ ] **Bring in the latest backend first.** `origin/backEnd` is ahead of this branch (Day 3 handoff, "Prepare Spring Boot backend for cloud deployment"). Your `js/api.js` already calls endpoints that exist only there, such as `GET /api/news/latest` and `PATCH /api/requests/{id}/hide`. On the old backend they return 404.
  ```powershell
  git fetch origin
  git diff --stat HEAD origin/backEnd -- backend
  ```
  No output means you're in sync. Otherwise, commit or stash your frontend work, then:
  ```powershell
  git merge origin/backEnd
  ```
- [ ] Don't edit files under `backend/` on this branch. Backend changes go through `backEnd`, so the two branches don't conflict.

## 2. Tools

- [ ] **JDK 21 or newer** on `PATH` (`java -version`). The project targets Java 21; JDK 25 also works (tested).
- [ ] **No Maven install needed.** Use `backend\mvnw.cmd`. The first run needs internet to download Maven and the dependencies.
- [ ] Docker is **not** needed locally. `backend/Dockerfile` is for cloud hosting.

## 3. Database credentials (required)

| Variable | What it is |
|---|---|
| `DB_URL` | JDBC URL of the TiDB Cloud database `tugon_database`, with TLS, e.g. `jdbc:mysql://<host>:4000/tugon_database?sslMode=VERIFY_IDENTITY` |
| `DB_USERNAME` | Database user |
| `DB_PASSWORD` | Database password |

- [ ] Get the real values privately from the backend owner. **Never** put them in a committed file, in `application.properties`, or in chat.
- [ ] Set them in the same PowerShell window you start the backend from (they last only for that window):
  ```powershell
  $env:DB_URL = "jdbc:mysql://<host>:4000/tugon_database?sslMode=VERIFY_IDENTITY"
  $env:DB_USERNAME = "<user>"
  $env:DB_PASSWORD = "<password>"
  ```
- [ ] **Wrong values don't stop startup.** The backend only connects on the first API call, so a bad URL or password shows up later as `500` errors from `/api/...`, not at launch.
- [ ] Your network can reach TiDB Cloud on port 4000, and your IP is allowed in the cluster's access list if it uses one.
- [ ] **No migration to run.** The `hiddenFromUser` column is already in the shared TiDB database. Only a fresh database needs it.

## 4. File uploads (optional)

- [ ] Uploads go to `%USERPROFILE%\.tugon\uploads` by default. To use another folder, set `$env:TUGON_UPLOAD_DIR` before starting. Never commit this folder or serve it as static files.

## 5. Start it, serving the frontend from the same origin

`js/api.js` calls **relative** URLs (`/api/...`) with `credentials: 'include'`, and the backend has no CORS setup. So the pages must be opened from the backend itself, not from the Python server on port 5500. There, `/api/...` goes to the Python server and returns 404.

You don't need to change any backend file. Start the backend with these extra arguments, which make it serve the repository folder as the website:

- [ ] Port **8080** is free.
  ```powershell
  cd C:\Users\ADMIN\Programs\Web\TugonPH\backend
  .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--spring.web.resources.static-locations=file:../ --server.address=localhost"
  ```
- [ ] It is up when the log shows `Tomcat started on port 8080`. Then open **`http://localhost:8080/`** (home page), `http://localhost:8080/pages/login.html`, and so on.
- [ ] Quick API check from another window:
  ```powershell
  Invoke-RestMethod http://localhost:8080/api/news
  ```
  It should return the news list as JSON. A `500` means the database settings are wrong or the database can't be reached.

Why `--server.address=localhost`: `file:../` serves **everything** in the repository folder, including `.git/`, `backend/` and these notes. That is fine on your own machine, but this argument makes the server reachable only from this computer, not from others on your Wi-Fi. Never use this setup for hosting.

Tested on 14 Dec 2026 (with a dummy database): `/`, `/pages/login.html` and `/js/api.js` load from the backend, and `/api/...` reaches the backend controllers.

## 6. Browser rules

- [ ] **Use `localhost`, not `127.0.0.1`.** The session cookie is `SameSite=Strict`, so mixing the two loses the login.
- [ ] Run the three signup steps in the same browser session (same cookie).
- [ ] Disabled accounts are now rejected on every API call after login, so a `401` with `login.errors.unauthorized` partway through can mean the account was disabled, not a frontend bug.

## 7. Before each test session, in short

1. `backend/` is in sync with `origin/backEnd`.
2. JDK 21+ is installed.
3. `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` are set in the current window.
4. Port 8080 is free.
5. Start with the command in section 5, from `backend\`.
6. Open `http://localhost:8080/` and check `/api/news`.
