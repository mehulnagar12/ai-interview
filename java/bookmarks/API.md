# Bookmarks API - Complete Documentation

## Overview

A RESTful API for managing bookmarks with collection support and manual ordering. Built with Java 17 and SQLite.

**Base URL:** `http://localhost:8080`

---

## Table of Contents

1. [Bookmarks](#bookmarks)
2. [Collections](#collections)
3. [Collection-Bookmark Operations](#collection-bookmark-operations)
4. [Error Handling](#error-handling)
5. [Data Models](#data-models)

---

## Bookmarks

### List All Bookmarks

**Endpoint:** `GET /bookmarks`

**Description:** Retrieve all bookmarks in the system.

**Response:**
```json
[
  {
    "id": 1,
    "url": "https://example.com",
    "title": "Example Site",
    "description": "A test bookmark",
    "createdAt": "2026-12-08 05:57:20"
  },
  {
    "id": 2,
    "url": "https://another.com",
    "title": "Another Site",
    "description": "",
    "createdAt": "2026-12-08 05:57:21"
  }
]
```

**Status:** `200 OK`

---

### Create Bookmark

**Endpoint:** `POST /bookmarks`

**Description:** Create a new bookmark.

**Request Body:**
```json
{
  "url": "https://example.com",
  "title": "Example Site",
  "description": "Optional description"
}
```

**Response:**
```json
{
  "id": 1,
  "url": "https://example.com",
  "title": "Example Site",
  "description": "Optional description",
  "createdAt": "2026-12-08 05:57:20"
}
```

**Status:** `201 Created`

**Errors:**
- `400 Bad Request` - Missing required fields (url, title) or invalid JSON
- `400 Bad Request` - Description must be a string

---

### Get Single Bookmark

**Endpoint:** `GET /bookmarks/{id}`

**Description:** Retrieve a specific bookmark by ID.

**Parameters:**
- `id` (path, required) - Bookmark ID

**Response:**
```json
{
  "id": 1,
  "url": "https://example.com",
  "title": "Example Site",
  "description": "Description",
  "createdAt": "2026-12-08 05:57:20"
}
```

**Status:** `200 OK`

**Errors:**
- `404 Not Found` - Bookmark does not exist

---

### Update Bookmark

**Endpoint:** `PUT /bookmarks/{id}`

**Description:** Update an existing bookmark.

**Parameters:**
- `id` (path, required) - Bookmark ID

**Request Body:**
```json
{
  "url": "https://updated.com",
  "title": "Updated Title",
  "description": "Updated description"
}
```

**Response:**
```json
{
  "id": 1,
  "url": "https://updated.com",
  "title": "Updated Title",
  "description": "Updated description",
  "createdAt": "2026-12-08 05:57:20"
}
```

**Status:** `200 OK`

**Errors:**
- `400 Bad Request` - Invalid input
- `404 Not Found` - Bookmark does not exist

---

### Delete Bookmark

**Endpoint:** `DELETE /bookmarks/{id}`

**Description:** Delete a bookmark. This also removes it from all collections.

**Parameters:**
- `id` (path, required) - Bookmark ID

**Response:** Empty body

**Status:** `204 No Content`

**Errors:**
- `404 Not Found` - Bookmark does not exist

---

## Collections

### List All Collections

**Endpoint:** `GET /collections`

**Description:** Retrieve all active (non-deleted) collections.

**Response:**
```json
[
  {
    "id": 1,
    "name": "Reading List",
    "createdAt": "2026-12-08 05:57:20",
    "deletedAt": null
  },
  {
    "id": 2,
    "name": "Recipes",
    "createdAt": "2026-12-08 05:57:21",
    "deletedAt": null
  }
]
```

**Status:** `200 OK`

---

### Create Collection

**Endpoint:** `POST /collections`

**Description:** Create a new collection.

**Request Body:**
```json
{
  "name": "Reading List"
}
```

**Response:**
```json
{
  "id": 1,
  "name": "Reading List",
  "createdAt": "2026-12-08 05:57:20",
  "deletedAt": null
}
```

**Status:** `201 Created`

**Validation:**
- `name` is required and must be non-blank
- `name` must be unique across all active collections

**Errors:**
- `400 Bad Request` - Name is missing or blank
- `409 Conflict` - Collection with this name already exists

---

### Get Single Collection

**Endpoint:** `GET /collections/{id}`

**Description:** Retrieve a specific collection by ID.

**Parameters:**
- `id` (path, required) - Collection ID

**Response:**
```json
{
  "id": 1,
  "name": "Reading List",
  "createdAt": "2026-12-08 05:57:20",
  "deletedAt": null
}
```

**Status:** `200 OK`

**Errors:**
- `404 Not Found` - Collection does not exist or has been deleted

---

### Update Collection

**Endpoint:** `PUT /collections/{id}`

**Description:** Update a collection's name.

**Parameters:**
- `id` (path, required) - Collection ID

**Request Body:**
```json
{
  "name": "Must Read"
}
```

**Response:**
```json
{
  "id": 1,
  "name": "Must Read",
  "createdAt": "2026-12-08 05:57:20",
  "deletedAt": null
}
```

**Status:** `200 OK`

**Validation:**
- `name` is required and must be non-blank
- `name` must be unique across active collections (excluding the current collection)

**Errors:**
- `400 Bad Request` - Name is missing or blank
- `404 Not Found` - Collection does not exist
- `409 Conflict` - Another collection already has this name

---

### Delete Collection

**Endpoint:** `DELETE /collections/{id}`

**Description:** Soft-delete a collection. The collection and all its associations are marked as deleted but remain in the database for audit purposes. The bookmarks themselves are not deleted.

**Parameters:**
- `id` (path, required) - Collection ID

**Response:** Empty body

**Status:** `204 No Content`

**Errors:**
- `404 Not Found` - Collection does not exist

**Side Effects:**
- All bookmarks in the collection are removed from the association (soft-deleted)
- Original bookmarks remain in the system

---

## Collection-Bookmark Operations

### List Bookmarks in Collection

**Endpoint:** `GET /collections/{id}/bookmarks`

**Description:** Retrieve all bookmarks in a collection, ordered by user-chosen position.

**Parameters:**
- `id` (path, required) - Collection ID

**Response:**
```json
[
  {
    "id": 2,
    "url": "https://first.com",
    "title": "First Bookmark",
    "description": "",
    "createdAt": "2026-12-08 05:57:20"
  },
  {
    "id": 3,
    "url": "https://second.com",
    "title": "Second Bookmark",
    "description": "",
    "createdAt": "2026-12-08 05:57:21"
  }
]
```

**Status:** `200 OK`

**Ordering:** Results are ordered by position (1-indexed), respecting user-chosen order.

**Errors:**
- `404 Not Found` - Collection does not exist or has been deleted

---

### Add Bookmark to Collection

**Endpoint:** `POST /collections/{id}/bookmarks`

**Description:** Add a bookmark to a collection. Idempotent - adding an already-present bookmark returns success.

**Parameters:**
- `id` (path, required) - Collection ID

**Request Body:**
```json
{
  "bookmarkId": 2
}
```

**Response:**
```json
{
  "message": "bookmark added to collection"
}
```

**Status:** `200 OK`

**Behavior:**
- If bookmark is already in collection: returns 200 (idempotent)
- If bookmark was previously removed (soft-deleted): automatically re-adds it
- New bookmarks are added with the next available position (max existing position + 1)

**Position Tracking:**
- Positions start at 1 (1-indexed)
- Positions may have gaps after deletions (e.g., 1, 3, 5) but queries order correctly

**Validation:**
- `bookmarkId` is required and must be a valid integer

**Errors:**
- `400 Bad Request` - Invalid input (missing bookmarkId, non-integer)
- `404 Not Found` - Collection does not exist or bookmark does not exist

---

### Remove Bookmark from Collection

**Endpoint:** `DELETE /collections/{id}/bookmarks/{bookmarkId}`

**Description:** Remove a bookmark from a collection (soft-delete the association).

**Parameters:**
- `id` (path, required) - Collection ID
- `bookmarkId` (path, required) - Bookmark ID

**Response:** Empty body

**Status:** `204 No Content`

**Behavior:**
- Soft-deletes the association, preserving history
- The bookmark remains in the system; only the relationship is removed

**Errors:**
- `404 Not Found` - Collection, bookmark, or the association does not exist

---

### Move Bookmark to New Position

**Endpoint:** `PUT /collections/{id}/bookmarks/{bookmarkId}`

**Description:** Reorder a bookmark within a collection by changing its position.

**Parameters:**
- `id` (path, required) - Collection ID
- `bookmarkId` (path, required) - Bookmark ID

**Request Body:**
```json
{
  "position": 3
}
```

**Response:**
```json
{
  "message": "bookmark moved"
}
```

**Status:** `200 OK`

**Position Details:**
- Positions are 1-indexed integers (1, 2, 3, ...)
- Moving to a gap (e.g., position 10 when only 1-3 exist) is allowed
- Positions don't auto-compact; gaps are acceptable
- Results of `GET /collections/{id}/bookmarks` will correctly order by position

**Validation:**
- `position` is required and must be a positive integer (> 0)

**Errors:**
- `400 Bad Request` - Position is invalid (missing, zero, or negative)
- `404 Not Found` - Collection or bookmark not found in collection

---

## Error Handling

### HTTP Status Codes

| Code | Meaning | Scenario |
|------|---------|----------|
| `200` | OK | Successful GET, PUT, or POST returning data |
| `201` | Created | Successful resource creation |
| `204` | No Content | Successful DELETE or POST with no response body |
| `400` | Bad Request | Invalid input (missing required fields, wrong types, blank values) |
| `404` | Not Found | Resource does not exist or has been deleted |
| `405` | Method Not Allowed | Invalid HTTP method for endpoint |
| `409` | Conflict | Constraint violation (e.g., duplicate collection name) |
| `500` | Internal Server Error | Database or unexpected server error |

### Error Response Format

All errors return JSON with this format:

```json
{
  "error": "descriptive error message"
}
```

### Common Error Messages

| Message | Cause | Status |
|---------|-------|--------|
| `name is required` | Collection name is missing or blank | 400 |
| `url is required` | Bookmark URL is missing | 400 |
| `title is required` | Bookmark title is missing | 400 |
| `body must be a JSON object` | Invalid request body | 400 |
| `position must be a positive integer` | Position is 0, negative, or not provided | 400 |
| `bookmarkId is required and must be a number` | Missing or invalid bookmarkId | 400 |
| `collection not found` | Collection ID doesn't exist or is deleted | 404 |
| `bookmark not found` | Bookmark ID doesn't exist | 404 |
| `bookmark not found in collection` | Bookmark not in the specified collection | 404 |
| `collection with name 'X' already exists` | Collection name violates uniqueness | 409 |
| `method not allowed` | HTTP verb not supported on endpoint | 405 |
| `internal server error` | Database or server error | 500 |

---

## Data Models

### Bookmark

Represents a saved web bookmark.

```json
{
  "id": 1,
  "url": "https://example.com",
  "title": "Example Site",
  "description": "Optional text description",
  "createdAt": "2026-12-08 05:57:20"
}
```

| Field | Type | Required | Notes |
|-------|------|----------|-------|
| `id` | long | auto | Auto-generated, unique identifier |
| `url` | string | yes | Must be non-blank |
| `title` | string | yes | Must be non-blank |
| `description` | string | no | Defaults to empty string |
| `createdAt` | string | auto | ISO 8601 format, auto-set |

---

### Collection

Represents a named group of bookmarks.

```json
{
  "id": 1,
  "name": "Reading List",
  "createdAt": "2026-12-08 05:57:20",
  "deletedAt": null
}
```

| Field | Type | Required | Notes |
|-------|------|----------|-------|
| `id` | long | auto | Auto-generated, unique identifier |
| `name` | string | yes | Unique across active collections |
| `createdAt` | string | auto | ISO 8601 format, auto-set |
| `deletedAt` | string | soft-delete | Null if active, timestamp if deleted |

---

### Collection-Bookmark Association

Internal model tracking position and state of bookmarks within collections.

| Field | Type | Required | Notes |
|-------|------|----------|-------|
| `collectionId` | long | yes | Foreign key to collections |
| `bookmarkId` | long | yes | Foreign key to bookmarks |
| `position` | int | yes | 1-indexed user-chosen order |
| `createdAt` | string | auto | ISO 8601 format |
| `deletedAt` | string | soft-delete | Null if active, timestamp if deleted |

---

## Examples

### Complete Workflow

**1. Create a collection:**
```bash
curl -X POST http://localhost:8080/collections \
  -H "Content-Type: application/json" \
  -d '{"name":"Reading List"}'
# Response: {"id":1,"name":"Reading List",...}
```

**2. Create some bookmarks:**
```bash
curl -X POST http://localhost:8080/bookmarks \
  -H "Content-Type: application/json" \
  -d '{"url":"https://medium.com/article","title":"Great Article"}'
# Response: {"id":1,...}

curl -X POST http://localhost:8080/bookmarks \
  -H "Content-Type: application/json" \
  -d '{"url":"https://dev.to/post","title":"Dev Post"}'
# Response: {"id":2,...}
```

**3. Add bookmarks to collection:**
```bash
curl -X POST http://localhost:8080/collections/1/bookmarks \
  -H "Content-Type: application/json" \
  -d '{"bookmarkId":1}'
# Response: {"message":"bookmark added to collection"}

curl -X POST http://localhost:8080/collections/1/bookmarks \
  -H "Content-Type: application/json" \
  -d '{"bookmarkId":2}'
```

**4. List bookmarks in order:**
```bash
curl http://localhost:8080/collections/1/bookmarks
# Returns bookmarks ordered by position
```

**5. Reorder:**
```bash
curl -X PUT http://localhost:8080/collections/1/bookmarks/2 \
  -H "Content-Type: application/json" \
  -d '{"position":1}'
# Second bookmark moves to position 1
```

**6. Remove from collection:**
```bash
curl -X DELETE http://localhost:8080/collections/1/bookmarks/1
# Removes bookmark 1 from collection (bookmark still exists in system)
```

**7. Delete collection:**
```bash
curl -X DELETE http://localhost:8080/collections/1
# Soft-deletes the collection
```

---

## Implementation Notes

- **Soft Deletes:** Collections and collection-bookmarks use soft-delete with `deleted_at` timestamp
- **Foreign Key Cascading:** Deleting a bookmark hard-deletes it from all collections
- **Idempotent Adds:** Adding an already-present bookmark returns 200 OK
- **Position Gaps:** Allowed and acceptable; queries order correctly by position
- **Thread Safety:** Each request gets its own database connection with transaction
- **Timestamps:** All timestamps use SQLite's `CURRENT_TIMESTAMP` (ISO 8601 format)
