# ResolveFlow

A Java 21 service desk for managing support requests across independent company workspaces. Built by **Ayush Pawar**.

![ResolveFlow dashboard with ticket status counts and queue](docs/dashboard.png)

[Illustrated guide (PDF)](docs/ResolveFlow.pdf) · [Editable guide (Word)](docs/ResolveFlow.docx) · [Browser walkthrough](docs/ResolveFlow-Walkthrough.html)

## Run locally

Install a JDK 21 or newer. Extract or clone the project, open a terminal in the directory containing ResolveFlow.java and index.html, then run

```sh
java ResolveFlow.java
```

Open **http://127.0.0.1:8787/**. Select **Create a workspace** and register the first administrator. Use demonstration accounts and a password of at least ten characters. Stop the server with Ctrl+C. The application requires no external libraries or database server.

## Try the workflow

1. Open Team and create an agent and a requester using distinct emails.
2. Sign in as the requester in a private browser window and submit a ticket with a description and priority. A file of up to 500 KB is optional.
3. Watch the administrator's queue update within 15 seconds. Filter by priority or search for the subject.
4. Assign an agent and save the **In progress** status. Post a reply, then mark the ticket **Resolved**. Review the timestamped activity history.
5. To demonstrate edit conflicts, open one ticket in two tabs. Save in the first tab and submit a different change in the second. The older version is rejected.

## Permissions and deadlines

| Role | Ticket visibility | Actions |
| --- | --- | --- |
| Requester | Own requests | Submit requests, reply and download attachments |
| Agent | Workspace | Requester actions, assignment and status updates |
| Admin | Workspace | Agent actions and member creation |

Resolution targets are 1 hour for Critical, 4 for High, 24 for Normal and 72 for Low. A scheduled job flags overdue unresolved tickets every 15 seconds. Escalations appear in the app. No email is sent. Reopening retains the original deadline.

## Design

- **ResolveFlow.java** serves the browser interface and handles POST /api operations using the JDK HTTP server and virtual threads. The server derives the workspace from the session. Requesters receive only their tickets.
- **index.html** contains responsive HTML, CSS and JavaScript. Queue polling preserves filters and skips editing screens. The standalone walkthrough uses sample data and is read-only.
- **Persistence** uses a synchronized snapshot and atomic file replacement. A version token detects stale edits. Passwords use salted PBKDF2-HMAC-SHA256. Sessions expire after eight hours or on restart.
- **Limitations** include a single process, serialized transactions and full visible attachments in responses. This is a local portfolio demo. Keep desk.properties private. Before internet deployment, add TLS, rate limiting, password recovery, database-backed transactions and separate attachment storage.

## Verify

From the project root, use a fresh output directory. DeskTest refuses to overwrite an existing store.

```sh
javac -encoding UTF-8 -d build ResolveFlow.java DeskTest.java
cd build
java DeskTest
```

Expected result is **PASS**. The test exercises the service directly, including workspace separation, requester visibility, stale edits, escalation, comments, attachments and logout. Test files are disposable.

## Rebuild the guides

Only the documentation scripts require Python. In a separate demo copy, install dependencies with `python -m pip install playwright python-docx reportlab pillow` and `python -m playwright install chromium`. Start the Java server and run `python capture.py` in another terminal from the same folder. It creates demo records and writes captures under screens and documents in the working directory. The bundled illustrated edition uses Java test responses and Windows compatibility styling. Its appearance may differ slightly from Chrome.
