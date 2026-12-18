# Secure Context

Spring Boot 4.1.3 on Java 21, Maven 3.9.10 and PostgreSQL 18 for Windows.
The primary deliverable is the backend. The default model is a deterministic mock.
The built-in sign-in and chat page needs no separate frontend server. Run from the folder with pom.xml.

## Fastest demo with no existing credentials

Set JAVA_HOME to the JDK 21 folder. Use a fresh PowerShell process for each
command. The scripts default to C:\Program Files\PostgreSQL\18\bin and
D:\maven-repository. Override with -PgBin and -Repo if needed. First Maven use
may download missing build artifacts.

```powershell
powershell.exe -NoProfile -File .\scripts\test-local.ps1 -Demo
```

Choose three different disposable passwords at the hidden prompts, in order
sales, support, admin. Allow a few seconds for startup, then open http://127.0.0.1:8080/ in your browser.
Sign in with sales and the temporary password you chose for sales. Ask about
November revenue. Sign out before trying support or admin. Refreshing signs you out.
If your demo predates this page and shows 401 at the root, stop it with Ctrl+C
and rerun the command. A restart discards disposable demo history.
Ctrl+C stops the demo. It creates a temporary loopback cluster, seeds 20 synthetic rows,
uses random DB passwords and independent encryption and signing keys, then
removes that cluster on normal exit. Never use real data or passwords in demo
mode. Closing the whole terminal abruptly may leave a test cluster behind.

## Try a calculated answer

Restart the disposable demo to load the updated code and synthetic dates.
Do not run the bootstrap script on an existing database. No production records
are inserted by the application. In the UI, computed replies are labelled Calculated.

| Login | Question | Expected result |
| --- | --- | --- |
| sales | What is year-on-year revenue growth in November 2026? | 25%, up INR 500000 |
| sales | Compare annual revenue in 2024 and 2025 | 20% growth |
| sales | What was November 2026 month-over-month revenue growth? | 4.17% |
| sales | Average revenue for October and November 2026 | INR 2450000 |
| sales | What is 12.5% of November 2026 revenue? | INR 312500 |
| support | YoY change in pending tickets | -16% |
| support | Year-over-year change in resolution rate | +6 percentage points, 6.67% relative |
| admin | Calculate operating profit and margin | INR 1300000 and 52% |
| admin | What percentage of revenue is spent on salaries? | 32% |
| sales | Calculate operating profit and margin | Insufficient accessible data |

With no dates, YoY compares the latest recorded month to the same month a year
earlier. An explicit year without a month uses a separate annual total. The demo
has full-year revenue only for 2024 and 2025. 2026 is a monthly snapshot.
A short "YoY growth" follow-up uses the most recent recognized metric and period,
or revenue if there is no previous metric. Name a metric explicitly for clarity.

This is a fixed set of formulas over the catalog. Phrase recognition is limited.
Unsupported wording can require clarification. A comparison needs both periods.
A missing baseline or denied input produces no computed result. Source dates
must describe reporting periods, with a single value for each metric and period.
The demo expects whole typed fields such as INR 2500000, 42 or 96%, without
additional prose. Historical values cannot be reconstructed from today's data.

## Reproduce verification

```powershell
powershell.exe -NoProfile -File .\scripts\test-local.ps1 -Review
powershell.exe -NoProfile -File .\scripts\test-local.ps1
```

Review packages the JAR and runs black-box HTTP and log checks in a separate
process. The second command runs all 25 tests against a fresh temporary PostgreSQL
server. Plain `mvn test` skips database-dependent cases. See docs/TEST_REPORT.txt.

## Postman
Import postman/SecureContext.postman_collection.json. Use an offline local
environment with salesPassword, supportPassword and adminPassword as sensitive
local variables. Run the whole collection in order with Collection Runner.
Tokens exist in runner scope only. Use synthetic credentials and data. Do not
export populated environments, save examples or sync request history.

## Use the existing installation instead

1. Preserve the existing secure_context database and its forced RLS policies.
   Only for a **fresh cluster** create secure_context as a setup owner, run
   db/01-bootstrap.sql and set the three role passwords with interactive psql
   commands `\password sales_user`, `\password support_user`, `\password admin_user`.
   Never use the setup owner in the application.
2. As the setup owner, confirm the chat schema name is unused. Apply these
   additive migrations once. Supply connection host and username if required.

```powershell
$psql = 'C:\Program Files\PostgreSQL\18\bin\psql.exe'
& $psql -X -v ON_ERROR_STOP=1 -d secure_context -f db/02-history.sql
& $psql -X -v ON_ERROR_STOP=1 -d secure_context -f db/03-quota.sql
```

3. In IntelliJ Run > Edit Configurations > Main > Environment variables, set
   all eight names listed in .env.example. Keep the run configuration unshared.
   The DB_*_PASSWORD values belong to the matching restricted roles. Use distinct
   strong APP_*_PASSWORD values up to 72 UTF-8 bytes. Use a password manager to
   generate two independent random 32-byte keys encoded as Base64 for JWT_SECRET
   and HISTORY_KEY. Keep the history key stable across restarts. A different
   key cannot decrypt earlier turns. Never put values in code, terminal arguments,
   logs, git, Postman exports or messages. No automatic dotenv loading.
4. Start Main in IntelliJ, or provide process environment variables via a secret
   manager and run `mvn "-Dmaven.repo.local=D:\maven-repository" spring-boot:run`.
   The app uses 127.0.0.1:5432/secure_context. Root logging is disabled.
   Test startup by requesting GET /api/history without a token and checking 401,
   then verify a permitted question to check DB connectivity.

## HTTP contract

Use http://127.0.0.1:8080 on this machine. POST application/json with Content-Length
up to 8192 bytes. POST /api/auth/login takes username and password. Use accessToken
in the Authorization Bearer header for ten minutes. POST /api/chat takes only
`{"question":"What was November revenue?"}` and returns answer and model. Limit
500 characters. "Repeat that" repeats the last non-repeat lookup among ten live
turns. GET /api/history returns up to ten masked pairs, newest first. Expiry is
24 hours. Cleanup runs every minute while the service is up.

400 invalid input, 401 invalid credentials or token, 411 missing length, 413 too
large, 429 quota reached (60 shared chat/history calls per user per minute),
503 service unavailable. Check schema, keys and restricted database connectivity
locally. Keep request logging disabled. Use TLS for any non-local deployment.

## Inference
Default `chat.model=mock` needs no model installation. For an approved offline
Ollama with llama3.2:1b already installed, set CHAT_MODEL=local only after disabling
cloud features, blocking egress and verifying local retention and prompt logging.
The adapter targets 127.0.0.1:11434/api/chat. No fallback to a hosted provider.


## Review materials
docs/ARCHITECTURE.txt is the design document. Start with docs/HALFWAY_MEETING.txt
for the demo, then read docs/TECHNICAL_EXPLANATION.txt for code explanations and
docs/DEVELOPMENT_LOG.txt for the chronological Hinglish development record.

The Postman runner includes calculation examples. The default mock remains for
ordinary questions. The calculation path uses Java decimal arithmetic and reports
model=calculation in the JSON response.
