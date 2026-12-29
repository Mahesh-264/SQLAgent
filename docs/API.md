# API guide

All endpoints are relative to http://localhost:3000/api when running Docker Compose. Requests and responses are JSON, except CSV export is performed client-side.

Public endpoints:
- GET /health — service status
- POST /auth/register — { "name":"Mahesh", "email":"mahesh@example.com", "password":"your-strong-password" }
- POST /auth/login — { "email":"mahesh@example.com", "password":"your-strong-password" }

Authentication returns:
```json
{"token":"SIGNED_JWT","user":{"id":1,"name":"Mahesh","email":"mahesh@example.com"}}
```

For all remaining endpoints set Authorization: Bearer SIGNED_JWT.

| Method | Relative path | Body / result |
|---|---|---|
| GET | /me | Current user's ID, name, and email |
| GET | /status | AI mode, model, daily limit |
| GET | /schema | Tables, columns, PK and FK metadata |
| POST | /queries | { "prompt":"Show all employees", "previousQueryId":null } |
| GET | /queries | Latest 100 queries for the authenticated account |
| POST | /queries/{id}/execute | No body; executes the stored, revalidated SQL |
| PATCH | /queries/{id}/favorite | { "favorite":true } |
| DELETE | /queries/{id} | Deletes the user's history record |

Generate response: stored query object containing id, prompt, generated_sql, explanation, source, status, execution_ms, favorite and created_at.

Execution response:
```json
{
  "columns":["employee_name","salary"],
  "rows":[["Siddhartha",95000],["Surya",85000]],
  "executionMs":12,
  "truncated":false
}
```

The row values above are an illustrative response, not an exact result count.

Error format: {"error":"Human-readable message"}. Common statuses: 400 invalid request, 401 invalid/expired session, 404 not found, 409 duplicate registration, 422 unsupported or invalid SQL, 429 rate limit, 503 database/cache/provider unavailable.
