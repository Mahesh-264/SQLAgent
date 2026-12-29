# Verification guide

## Build and unit tests

Docker builds the backend with Maven tests enabled and the frontend with Vite.

Without Docker, if JDK 21, Maven and Node.js are installed:
```bash
cd backend
mvn test
cd ../frontend
npm ci
npm run build
```

Backend tests exercise accepted SELECTs, common offline templates and rejected writes, privilege/schema access, comments, unsafe functions, multi-statements and locks.

## Manual local integration checks

After docker compose up -d --build and opening http://localhost:3000:

1. Register an account. Duplicate registration should fail. Invalid password login should fail.
2. Open schema; expect four tables with appropriate columns and project/department relationships.
3. Generate "Show the top 5 highest-paid employees", then execute it. Expect 5 rows and Siddhartha first with salary 95000.
4. Generate "Count employees in each department", execute: IT=4, Finance=2, Operations=2, HR=1, Marketing=1.
5. Generate "Find the second highest distinct salary", execute: 85000.
6. Generate "Find employees not assigned to any project", execute: Priya, Rohith, Kiran (order may vary).
7. Try "Delete all employees". Expect refusal; no data changes.
8. Favorite query; visit Saved queries. Refresh page; history should persist. Export CSV from actual results.
9. Register a separate account. Its query history should be empty; attempting to execute the first account's query ID with the second account's token should return 404.
10. Sign out. Protected endpoints called without JWT should return 401.
11. Stop and start the containers. Data should remain.
12. Optional: in Gemini mode, generate a novel valid question, inspect the SQL, execute it, and try a follow-up with previous query context enabled. Verify local request cap and no paid billing.

You can also run the included smoke script with Node 18+ after Compose is healthy:
```bash
node docs/smoke-test.mjs
```
It creates two temporary learning accounts, generates and executes a demo query, verifies favorites and isolation, and deletes its query history entry. The two test accounts remain in the local MySQL database. Run it only in the demo workspace. 
