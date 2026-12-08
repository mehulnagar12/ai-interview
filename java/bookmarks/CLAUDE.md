# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Common Commands

**Build and run the app:**
```bash
mvn clean compile exec:java
```
The app starts on `http://localhost:8080` by default. Set `PORT` env var to use a different port:
```bash
PORT=3000 mvn compile exec:java
```

**Package to JAR:**
```bash
mvn clean package
```

**Clean build artifacts:**
```bash
mvn clean
```

**Database reset** (useful during development):
```bash
rm bookmarks.db
```
Or set `DB_PATH` to use a different database file location:
```bash
DB_PATH=/tmp/test.db mvn compile exec:java
```

## Architecture

The codebase follows a layered architecture:

- **App.java** — Entry point. Initializes the database, starts the HTTP server on configurable port (env: `PORT`), and passes all requests to Routes.
- **Routes.java** — HTTP handler. Parses URL paths and HTTP methods, validates JSON input using Jackson, delegates to Store, and formats responses. Throws `HttpError` for client/server errors with appropriate status codes.
- **Store.java** — Business logic layer. Performs CRUD operations on the bookmarks table using JDBC with prepared statements. Returns `Optional` for nullable results.
- **Db.java** — Database initialization and connection pooling. Creates bookmarks table on startup. Uses SQLite with foreign key enforcement enabled.
- **Bookmark.java** — Immutable data model (record) representing a bookmark row.

**Request flow:** HTTP request → Routes.route() → input parsing & validation → Store method → SQL query → Bookmark response → JSON serialization → HTTP response

## Code Conventions

**HTTP handling:**
- Routes uses a switch statement on method and path to dispatch requests
- Strip trailing slashes from paths before matching
- Throw `HttpError(status, message)` for client errors; they're caught and serialized as `{"error": "..."}`
- Use status codes: 200 (GET/PUT), 201 (POST), 204 (DELETE no body), 404 (not found), 405 (method not allowed), 400 (bad input), 500 (server errors)

**Input validation:**
- Use `requiredString()` to validate required string fields (must be non-null, textual, and non-blank)
- Reject non-string values for JSON fields with 400 error
- Parse IDs using `parseId()` which throws HttpError(404) on invalid format

**Database:**
- All DB queries use try-with-resources for connection/statement cleanup
- Use prepared statements with parameterized queries (never string concatenation)
- `scan(ResultSet)` maps rows to Bookmark records
- Methods return `Optional` for queries that may have no result
- Foreign key enforcement is enabled in Db.getConn()

**Data Model:**
- Bookmark is a record with fields: id, url, title, description, createdAt
- All fields are immutable; updates create new records

## Database Schema

The `bookmarks` table is auto-created on app startup:
```sql
CREATE TABLE IF NOT EXISTS bookmarks (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    url TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
)
```

New features that add tables should:
1. Add schema creation to `Db.SCHEMA`
2. Ensure foreign key constraints reference bookmarks(id) with appropriate ON DELETE behavior
3. Add corresponding data model (record) and Store methods

## Next Task: Collections

PROBLEM.md outlines adding a Collections feature with manual ordering:
1. Collection resource with CRUD (name required)
2. Endpoints to add/remove bookmarks from collections (many-to-many)
3. List bookmarks in a collection in user-chosen order
4. Endpoint to reorder bookmarks within a collection

Follow the existing conventions: simple data models as records, Store for business logic, Routes for HTTP handling, and proper error handling with HttpError.
