# SQLAgent
### Ask your database in natural language.

SQLAgent is a local-first full-stack natural-language-to-SQL workspace. It generates a read-only SQL statement from an English question, shows and explains the statement, then executes it only after the user selects **Execute query**. Results can be explored in a table or bar chart and exported as CSV.

This is a complete **local single-database MVP**, intended for portfolio learning and development. It uses original interface design and fictional sample employee/project data. n8n, Python, and FastAPI are not required.

## 1. Technology stack

| Component | Technology |
|---|---|
| Frontend | React 18, Vite, responsive CSS, Nginx |
| Backend | Java 21, Spring Boot 3.5, Maven |
| AI | Google Gemini REST API or offline rule-based demo |
| Database | MySQL 8.4 Community |
| Cache & rate limits | Redis 7.4 |
| Security | BCrypt, signed JWT (8-hour session), JSqlParser + conservative SQL allowlist, restricted MySQL account |
| Deployment | Docker Compose |
| Export / chart | CSV and native responsive React bar chart |

Architecture:
```text
Browser -> Nginx / React -> Spring Boot
                              |-- MySQL app account (users, history)
                              |-- Redis (schema cache + quotas)
                              |-- Gemini HTTPS API (optional, no n8n)
                              `-- MySQL reader account (company_db SELECT only)
```

## 2. Budget: ₹0

The default AI_MODE=demo requires **no API key, paid account, or external AI requests**. Running the software on an existing computer is free (excluding electricity, internet, hardware). Docker Desktop's free personal-use license is subject to its terms. Linux can use Docker Engine + Compose instead.

To activate actual generative AI, use an eligible Gemini API **free-tier** project only. Google controls availability, quotas, model names and pricing. Do not attach a billing account or purchase credits. The included local cap (20 requests/day by default) limits requests but cannot guarantee Google's billing classification. If free-tier access is unavailable, leave demo mode enabled.

Official references:
- https://aistudio.google.com/apikey
- https://ai.google.dev/gemini-api/docs/pricing
- https://ai.google.dev/gemini-api/docs/rate-limits
- https://docs.docker.com/desktop/

## 3. First-time installation: Windows

You only need to install Docker Desktop and have it running. Git, Node.js, Java, Maven, MySQL and Redis do not need separate local installation when using Compose.

1. Extract the ZIP into a folder, e.g. A:\Projects\SQLAgent.
2. Install Docker Desktop: https://www.docker.com/products/docker-desktop/. Enable its WSL 2 backend when requested and complete installation/restart.
3. Open Docker Desktop and wait until its engine is running.
4. Open the extracted SQLAgent folder in VS Code, then open its PowerShell terminal. Confirm you see compose.yaml and setup.ps1.
5. Run:

```powershell
docker version
docker compose version
powershell -ExecutionPolicy Bypass -File .\setup.ps1
docker compose up -d --build
```

The setup script creates a private .env file with random local database passwords and a JWT signing secret. It never overwrites an existing .env. The first Docker build downloads images and dependencies; it can take several minutes.

6. Check service status:

```powershell
docker compose ps
docker compose logs -f backend
```

When the frontend is running and the backend is healthy, open **http://localhost:3000** in your browser. Press Ctrl+C to stop following logs (this does not stop the containers).

7. Click **Create account** and register with a name, an email and a password (minimum eight characters, maximum 72 UTF-8 bytes). Sign in. No external email service is involved.

If 3000 is already occupied, set WEB_PORT=3001 in .env and run docker compose up -d again, then open http://localhost:3001.

## 4. macOS / Linux

Install Docker Desktop or an appropriate Docker Engine + Compose installation. From the project folder:

```bash
bash setup.sh
docker compose up -d --build
docker compose ps
```

Open http://localhost:3000 and register.

## 5. Demo walkthrough (no API key)

1. Register and open Workspace.
2. Click the **Top earners** example. It fills the prompt.
3. Click **Generate SQL**. Inspect the generated statement and explanation.
4. Click **Execute query**. You should see five employees, with Siddhartha (95,000) first.
5. Choose **Chart** to view a bar chart, or **Export CSV**.
6. Click the star to save the query, then visit Saved queries.
7. In Database schema, expand any table to see its columns and relationships.

Try:
- Show all employees
- Show the top 5 highest-paid employees
- Show the average salary by department
- Count employees in each department
- Find the second highest distinct salary
- Find employees not assigned to any project
- Show employees working on multiple projects
- Show employees with their department names
- Find departments with an average salary above 60000
- Show employees earning above 60000
- Calculate the total salary of each department
- Find employees hired after 2023
- Show projects in progress

Demo mode supports a deliberately limited collection of English patterns. It is **not an AI model**. Unsupported questions produce a message rather than fake SQL. Some compound or ambiguous natural-language questions are not understood in demo mode. Use Gemini for more flexible requests.

## 6. Activate Gemini (optional)

Only do this if your Google AI Studio project is eligible for free-tier API access, with no paid billing enabled.

1. Visit https://aistudio.google.com/apikey and create an API key.
2. Check the current supported free-tier model name in your account. The .env.example suggests gemini-3.5-flash-lite; change it if your account does not offer that model.
3. Open the generated .env file and change these entries:

```dotenv
AI_MODE=gemini
GEMINI_API_KEY=YOUR_REAL_KEY
GEMINI_MODEL=YOUR_SUPPORTED_FREE_TIER_MODEL
AI_DAILY_LIMIT=20
```

4. Recreate the backend (no source changes required):

```powershell
docker compose up -d --force-recreate backend
docker compose restart frontend
docker compose ps
```

5. Reload the browser; the top-right indicator should show Gemini. The key stays in the backend container. Never paste it into React code, share it in screenshots or commit .env.

Gemini receives the authorized database schema, your question and optional previous SQL only; result rows are not sent to the model. Do not put sensitive data in prompts. Free-tier provider data handling may differ from paid tiers: consult current provider terms.

If Gemini returns 429, wait for quota reset. If it returns 403/404, check free-tier eligibility or the model ID. Do not enable billing just to run this application. To restore demo mode, set AI_MODE=demo and GEMINI_API_KEY=, then recreate backend and restart frontend as above.

## 7. Stop, resume and rebuild safely

```bash
docker compose stop
docker compose start
docker compose logs --tail=100 backend
docker compose up -d --build
docker compose down
```

MySQL and Redis data persist in named Docker volumes. Changing DB passwords in .env after initial database creation does not update MySQL users automatically. For development only, if you are certain you want to erase all local accounts, history and cached data:

```bash
docker compose down -v
docker compose up -d --build
```

**Warning:** down -v permanently deletes the project's database and Redis volumes. Never run it if you need the data.

## 8. Project layout

```text
SQLAgent/
  frontend/
    src/main.jsx, src/styles.css
    package.json, package-lock.json, vite.config.js
    Dockerfile, nginx.conf
  backend/
    pom.xml, Dockerfile
    src/main/java/com/sqlagent/
      SqlAgentApplication.java
      SqlAgentController.java
      AuthService.java
      AiService.java
      DemoGenerator.java
      SqlGuard.java
      BusinessDatabase.java
      ApiErrors.java, ApiException.java
    src/main/resources/application.properties
    src/test/java/com/sqlagent/SqlGuardTest.java
  database/
    01-schema.sql
    02-users.sh
  docs/
    API.md
    TESTING.md
  .env.example
  compose.yaml
  setup.ps1, setup.sh
  README.md
```

## 9. Security design and limits

- The UI is exposed only on 127.0.0.1, not on all network interfaces.
- Internal MySQL, backend and Redis ports are not published.
- BCrypt hashes passwords. HMAC-SHA256 JWTs expire in eight hours; kept in sessionStorage and removed on sign-out.
- Query history and favorites are scoped to the authenticated user.
- SQL generated by either mode is parsed and restricted to supported single SELECT statements on four approved tables; comments, writes, extra statements, unsafe functions, variables and locking operations are blocked.
- The SQL is revalidated before execution. A separate MySQL account has SELECT grants on those exact four business tables, not the application database.
- Five-second query timeout, maximum 200 returned rows, maximum 40 columns and per-minute request caps.
- Redis caches schema for ten minutes and enforces request caps. Gemini calls stop if the Redis rate limiter is unavailable.
- User input, model output and database content are escaped by React; CSV export neutralizes obvious formula prefixes in text fields.
- .env is ignored by Git. Never use real credentials in source.

This is a learning MVP, not a production security certification. The SQL grammar is intentionally conservative (no CTEs, UNION, window functions or arbitrary databases). It uses a fixed fictional company dataset shared by local accounts, not multitenant access control for real company data. No arbitrary external DB connection UI, per-user table permissions, password-reset emails, full admin role, persistent chat threads, full SQL optimizer, PDF/XLSX export or automated query correction are implemented. Follow-up context is supported only in Gemini mode using the currently selected query; query history is persisted but result rows are not. Local sign-out removes the current tab token; issued tokens remain valid until expiry. Do not expose the application over the internet without production-grade TLS, secret management, auth/session revocation, authorization, auditing, penetration testing, and deployment hardening.

See docs/API.md and docs/TESTING.md.
