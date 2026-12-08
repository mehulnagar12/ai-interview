package bookmarks;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Routes implements HttpHandler {
    private static final Logger LOG = LoggerFactory.getLogger(Routes.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String NOT_FOUND = "bookmark not found";

    private final Store store;

    public Routes(Store store) {
        this.store = store;
    }

    private record Input(String url, String title, String description) {}
    private record CollectionInput(String name) {}
    private record AddBookmarkInput(long bookmarkId) {}
    private record MoveBookmarkInput(int position) {}

    /** Thrown for client errors; carries the status and message returned to the caller. */
    private static final class HttpError extends Exception {
        final int status;

        HttpError(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try {
            route(ex);
        } catch (HttpError e) {
            writeJson(ex, e.status, Map.of("error", e.getMessage()));
        } catch (CollectionNotFoundException | BookmarkNotFoundException e) {
            LOG.debug("Resource not found: {}", e.getMessage());
            writeJson(ex, 404, Map.of("error", e.getMessage()));
        } catch (CollectionAlreadyExistsException e) {
            LOG.debug("Collection already exists: {}", e.getMessage());
            writeJson(ex, 409, Map.of("error", e.getMessage()));
        } catch (InvalidInputException e) {
            LOG.debug("Invalid input: {}", e.getMessage());
            writeJson(ex, 400, Map.of("error", e.getMessage()));
        } catch (SQLException e) {
            LOG.error("Database error", e);
            writeJson(ex, 500, Map.of("error", "internal server error"));
        } finally {
            ex.close();
        }
    }

    private void route(HttpExchange ex) throws IOException, SQLException, HttpError, CollectionNotFoundException, BookmarkNotFoundException, CollectionAlreadyExistsException, InvalidInputException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }

        // Collections routes
        if (path.equals("/collections")) {
            switch (method) {
                case "GET" -> writeJson(ex, 200, store.listCollections());
                case "POST" -> {
                    CollectionInput in = parseCollectionInput(ex);
                    Collection created = store.createCollection(in.name());
                    writeJson(ex, 201, created);
                }
                default -> throw new HttpError(405, "method not allowed");
            }
            return;
        }

        if (path.startsWith("/collections/")) {
            String remainder = path.substring("/collections/".length());
            int nextSlash = remainder.indexOf('/');

            if (nextSlash == -1) {
                // /collections/{id}
                long collectionId = parseId(remainder);
                switch (method) {
                    case "GET" -> writeJson(ex, 200, store.getCollection(collectionId).orElseThrow(() -> new CollectionNotFoundException(collectionId)));
                    case "PUT" -> {
                        CollectionInput in = parseCollectionInput(ex);
                        Collection updated = store.updateCollection(collectionId, in.name()).orElseThrow(() -> new CollectionNotFoundException(collectionId));
                        writeJson(ex, 200, updated);
                    }
                    case "DELETE" -> {
                        store.deleteCollection(collectionId);
                        ex.sendResponseHeaders(204, -1);
                    }
                    default -> throw new HttpError(405, "method not allowed");
                }
                return;
            }

            long collectionId = parseId(remainder.substring(0, nextSlash));
            String subPath = remainder.substring(nextSlash);

            if (subPath.equals("/bookmarks")) {
                // /collections/{id}/bookmarks
                switch (method) {
                    case "GET" -> writeJson(ex, 200, store.getBookmarksInCollection(collectionId));
                    case "POST" -> {
                        AddBookmarkInput in = parseAddBookmarkInput(ex);
                        store.addBookmarkToCollection(collectionId, in.bookmarkId());
                        writeJson(ex, 200, Map.of("message", "bookmark added to collection"));
                    }
                    default -> throw new HttpError(405, "method not allowed");
                }
                return;
            }

            if (subPath.startsWith("/bookmarks/")) {
                // /collections/{id}/bookmarks/{bookmarkId}
                long bookmarkId = parseId(subPath.substring("/bookmarks/".length()));
                switch (method) {
                    case "DELETE" -> {
                        if (!store.removeBookmarkFromCollection(collectionId, bookmarkId)) {
                            throw new HttpError(404, "bookmark not found in collection");
                        }
                        ex.sendResponseHeaders(204, -1);
                    }
                    case "PUT" -> {
                        MoveBookmarkInput in = parseMoveBookmarkInput(ex);
                        if (!store.moveBookmarkInCollection(collectionId, bookmarkId, in.position())) {
                            throw new HttpError(404, "bookmark not found in collection");
                        }
                        writeJson(ex, 200, Map.of("message", "bookmark moved"));
                    }
                    default -> throw new HttpError(405, "method not allowed");
                }
                return;
            }

            throw new HttpError(404, "not found");
        }

        // Bookmarks routes
        if (path.equals("/bookmarks")) {
            switch (method) {
                case "GET" -> writeJson(ex, 200, store.listBookmarks());
                case "POST" -> {
                    Input in = parseInput(ex);
                    writeJson(ex, 201, store.createBookmark(in.url(), in.title(), in.description()));
                }
                default -> throw new HttpError(405, "method not allowed");
            }
            return;
        }

        if (path.startsWith("/bookmarks/")) {
            long id = parseId(path.substring("/bookmarks/".length()));
            switch (method) {
                case "GET" -> writeJson(ex, 200, store.getBookmark(id).orElseThrow(() -> new HttpError(404, NOT_FOUND)));
                case "PUT" -> {
                    Input in = parseInput(ex);
                    Optional<Bookmark> updated = store.updateBookmark(id, in.url(), in.title(), in.description());
                    writeJson(ex, 200, updated.orElseThrow(() -> new HttpError(404, NOT_FOUND)));
                }
                case "DELETE" -> {
                    if (!store.deleteBookmark(id)) {
                        throw new HttpError(404, NOT_FOUND);
                    }
                    ex.sendResponseHeaders(204, -1);
                }
                default -> throw new HttpError(405, "method not allowed");
            }
            return;
        }

        throw new HttpError(404, "not found");
    }

    private static long parseId(String raw) throws HttpError {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new HttpError(404, NOT_FOUND);
        }
    }

    private static Input parseInput(HttpExchange ex) throws IOException, HttpError {
        JsonNode data;
        try (InputStream body = ex.getRequestBody()) {
            data = JSON.readTree(body);
        } catch (IOException e) {
            throw new HttpError(400, "body must be a JSON object");
        }
        if (data == null || !data.isObject()) {
            throw new HttpError(400, "body must be a JSON object");
        }
        String url = requiredString(data, "url");
        String title = requiredString(data, "title");
        JsonNode desc = data.get("description");
        if (desc != null && !desc.isTextual()) {
            throw new HttpError(400, "description must be a string");
        }
        return new Input(url, title, desc == null ? "" : desc.asText());
    }

    private static String requiredString(JsonNode data, String field) throws HttpError {
        JsonNode node = data.get(field);
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            throw new HttpError(400, field + " is required");
        }
        return node.asText().strip();
    }

    private static CollectionInput parseCollectionInput(HttpExchange ex) throws IOException, HttpError {
        JsonNode data;
        try (InputStream body = ex.getRequestBody()) {
            data = JSON.readTree(body);
        } catch (IOException e) {
            throw new HttpError(400, "body must be a JSON object");
        }
        if (data == null || !data.isObject()) {
            throw new HttpError(400, "body must be a JSON object");
        }
        String name = requiredString(data, "name");
        return new CollectionInput(name);
    }

    private static AddBookmarkInput parseAddBookmarkInput(HttpExchange ex) throws IOException, HttpError {
        JsonNode data;
        try (InputStream body = ex.getRequestBody()) {
            data = JSON.readTree(body);
        } catch (IOException e) {
            throw new HttpError(400, "body must be a JSON object");
        }
        if (data == null || !data.isObject()) {
            throw new HttpError(400, "body must be a JSON object");
        }
        JsonNode bookmarkIdNode = data.get("bookmarkId");
        if (bookmarkIdNode == null || !bookmarkIdNode.isIntegralNumber()) {
            throw new HttpError(400, "bookmarkId is required and must be a number");
        }
        return new AddBookmarkInput(bookmarkIdNode.asLong());
    }

    private static MoveBookmarkInput parseMoveBookmarkInput(HttpExchange ex) throws IOException, HttpError {
        JsonNode data;
        try (InputStream body = ex.getRequestBody()) {
            data = JSON.readTree(body);
        } catch (IOException e) {
            throw new HttpError(400, "body must be a JSON object");
        }
        if (data == null || !data.isObject()) {
            throw new HttpError(400, "body must be a JSON object");
        }
        JsonNode positionNode = data.get("position");
        if (positionNode == null || !positionNode.isIntegralNumber()) {
            throw new HttpError(400, "position is required and must be a number");
        }
        int position = positionNode.asInt();
        if (position <= 0) {
            throw new HttpError(400, "position must be a positive integer");
        }
        return new MoveBookmarkInput(position);
    }

    private static void writeJson(HttpExchange ex, int status, Object value) throws IOException {
        byte[] bytes = JSON.writeValueAsString(value).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
