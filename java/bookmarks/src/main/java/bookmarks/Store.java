package bookmarks;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Store {
    private static final Logger LOG = LoggerFactory.getLogger(Store.class);
    private static final String COLS = "id, url, title, description, created_at";
    private static final String COLLECTION_COLS = "id, name, created_at, deleted_at";
    private static final String COLLECTION_BOOKMARK_COLS = "collection_id, bookmark_id, position, created_at, deleted_at";

    private static Bookmark scan(ResultSet rs) throws SQLException {
        return new Bookmark(
            rs.getLong("id"),
            rs.getString("url"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getString("created_at"));
    }

    private static Collection scanCollection(ResultSet rs) throws SQLException {
        return new Collection(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("created_at"),
            rs.getString("deleted_at"));
    }

    private static CollectionBookmark scanCollectionBookmark(ResultSet rs) throws SQLException {
        return new CollectionBookmark(
            rs.getLong("collection_id"),
            rs.getLong("bookmark_id"),
            rs.getInt("position"),
            rs.getString("created_at"),
            rs.getString("deleted_at"));
    }

    public List<Bookmark> listBookmarks() throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement("SELECT " + COLS + " FROM bookmarks ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            List<Bookmark> bookmarks = new ArrayList<>();
            while (rs.next()) {
                bookmarks.add(scan(rs));
            }
            return bookmarks;
        }
    }

    public Optional<Bookmark> getBookmark(long id) throws SQLException {
        try (Connection conn = Db.getConn()) {
            return getBookmark(conn, id);
        }
    }

    private Optional<Bookmark> getBookmark(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT " + COLS + " FROM bookmarks WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(scan(rs)) : Optional.empty();
            }
        }
    }

    public Bookmark createBookmark(String url, String title, String description) throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement(
                 "INSERT INTO bookmarks (url, title, description) VALUES (?, ?, ?)",
                 Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, url);
            ps.setString(2, title);
            ps.setString(3, description);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return getBookmark(conn, keys.getLong(1)).orElseThrow();
            }
        }
    }

    public Optional<Bookmark> updateBookmark(long id, String url, String title, String description)
            throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement(
                 "UPDATE bookmarks SET url = ?, title = ?, description = ? WHERE id = ?")) {
            ps.setString(1, url);
            ps.setString(2, title);
            ps.setString(3, description);
            ps.setLong(4, id);
            if (ps.executeUpdate() == 0) {
                return Optional.empty();
            }
            return getBookmark(conn, id);
        }
    }

    public boolean deleteBookmark(long id) throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM bookmarks WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // Collection CRUD methods

    public Collection createCollection(String name) throws InvalidInputException, CollectionAlreadyExistsException, SQLException {
        if (name == null || name.isBlank()) {
            LOG.warn("Attempted to create collection with blank name");
            throw new InvalidInputException("name is required");
        }

        try (Connection conn = Db.getConn()) {
            // Check if collection with this name already exists (and not deleted)
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT id FROM collections WHERE name = ? AND deleted_at IS NULL")) {
                check.setString(1, name);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        LOG.warn("Attempted to create collection with duplicate name: {}", name);
                        throw new CollectionAlreadyExistsException(name);
                    }
                }
            }

            // Create the collection
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO collections (name) VALUES (?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    long id = keys.getLong(1);
                    LOG.info("Created collection: id={}, name={}", id, name);
                    return getCollection(conn, id).orElseThrow();
                }
            }
        } catch (SQLException e) {
            LOG.error("Database error creating collection: {}", name, e);
            throw e;
        }
    }

    public Optional<Collection> getCollection(long id) throws SQLException {
        try (Connection conn = Db.getConn()) {
            return getCollection(conn, id);
        }
    }

    private Optional<Collection> getCollection(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT " + COLLECTION_COLS + " FROM collections WHERE id = ? AND deleted_at IS NULL")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(scanCollection(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.error("Database error fetching collection: id={}", id, e);
            throw e;
        }
    }

    public List<Collection> listCollections() throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT " + COLLECTION_COLS + " FROM collections WHERE deleted_at IS NULL ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            List<Collection> collections = new ArrayList<>();
            while (rs.next()) {
                collections.add(scanCollection(rs));
            }
            LOG.debug("Listed {} collections", collections.size());
            return collections;
        } catch (SQLException e) {
            LOG.error("Database error listing collections", e);
            throw e;
        }
    }

    public Optional<Collection> updateCollection(long id, String name) throws InvalidInputException, CollectionAlreadyExistsException, CollectionNotFoundException, SQLException {
        if (name == null || name.isBlank()) {
            LOG.warn("Attempted to update collection with blank name: id={}", id);
            throw new InvalidInputException("name is required");
        }

        try (Connection conn = Db.getConn()) {
            // Verify collection exists
            Optional<Collection> existing = getCollection(conn, id);
            if (existing.isEmpty()) {
                LOG.warn("Attempted to update non-existent collection: id={}", id);
                throw new CollectionNotFoundException(id);
            }

            // Check if another collection has this name
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT id FROM collections WHERE name = ? AND id != ? AND deleted_at IS NULL")) {
                check.setString(1, name);
                check.setLong(2, id);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        LOG.warn("Attempted to update collection to duplicate name: id={}, name={}", id, name);
                        throw new CollectionAlreadyExistsException(name);
                    }
                }
            }

            // Update the collection
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE collections SET name = ? WHERE id = ? AND deleted_at IS NULL")) {
                ps.setString(1, name);
                ps.setLong(2, id);
                if (ps.executeUpdate() == 0) {
                    LOG.warn("Collection not found for update: id={}", id);
                    throw new CollectionNotFoundException(id);
                }
                LOG.info("Updated collection: id={}, name={}", id, name);
                return getCollection(conn, id);
            }
        } catch (SQLException e) {
            LOG.error("Database error updating collection: id={}, name={}", id, name, e);
            throw e;
        }
    }

    public boolean deleteCollection(long id) throws CollectionNotFoundException, SQLException {
        try (Connection conn = Db.getConn()) {
            // Soft-delete collection
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE collections SET deleted_at = CURRENT_TIMESTAMP WHERE id = ? AND deleted_at IS NULL")) {
                ps.setLong(1, id);
                int collectionsUpdated = ps.executeUpdate();
                if (collectionsUpdated == 0) {
                    LOG.warn("Collection not found for delete: id={}", id);
                    throw new CollectionNotFoundException(id);
                }
            }

            // Soft-delete all associations
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE collection_bookmarks SET deleted_at = CURRENT_TIMESTAMP WHERE collection_id = ? AND deleted_at IS NULL")) {
                ps.setLong(1, id);
                int bookmarksDeleted = ps.executeUpdate();
                LOG.info("Deleted collection: id={}, bookmarks_removed={}", id, bookmarksDeleted);
            }

            return true;
        } catch (SQLException e) {
            LOG.error("Database error deleting collection: id={}", id, e);
            throw e;
        }
    }

    // Bookmark-Collection operations

    public void addBookmarkToCollection(long collectionId, long bookmarkId) throws CollectionNotFoundException, BookmarkNotFoundException, SQLException {
        try (Connection conn = Db.getConn()) {
            // Verify collection exists
            if (getCollection(conn, collectionId).isEmpty()) {
                LOG.warn("Attempted to add bookmark to non-existent collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
                throw new CollectionNotFoundException(collectionId);
            }

            // Verify bookmark exists
            if (getBookmark(conn, bookmarkId).isEmpty()) {
                LOG.warn("Attempted to add non-existent bookmark to collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
                throw new BookmarkNotFoundException(bookmarkId);
            }

            // Check if already exists (even if deleted)
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT deleted_at FROM collection_bookmarks WHERE collection_id = ? AND bookmark_id = ?")) {
                check.setLong(1, collectionId);
                check.setLong(2, bookmarkId);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        String deletedAt = rs.getString("deleted_at");
                        if (deletedAt == null) {
                            // Already in collection (idempotent)
                            LOG.debug("Bookmark already in collection (idempotent): collectionId={}, bookmarkId={}", collectionId, bookmarkId);
                            return;
                        } else {
                            // Was deleted, soft-undelete it
                            try (PreparedStatement undelete = conn.prepareStatement(
                                    "UPDATE collection_bookmarks SET deleted_at = NULL WHERE collection_id = ? AND bookmark_id = ?")) {
                                undelete.setLong(1, collectionId);
                                undelete.setLong(2, bookmarkId);
                                undelete.executeUpdate();
                                LOG.info("Soft-undeleted bookmark in collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
                            }
                            return;
                        }
                    }
                }
            }

            // Find max position for this collection
            int nextPosition = 1;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MAX(position) as max_pos FROM collection_bookmarks WHERE collection_id = ? AND deleted_at IS NULL")) {
                ps.setLong(1, collectionId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int maxPos = rs.getInt("max_pos");
                        if (!rs.wasNull()) {
                            nextPosition = maxPos + 1;
                        }
                    }
                }
            }

            // Insert new entry
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO collection_bookmarks (collection_id, bookmark_id, position) VALUES (?, ?, ?)")) {
                ps.setLong(1, collectionId);
                ps.setLong(2, bookmarkId);
                ps.setInt(3, nextPosition);
                ps.executeUpdate();
                LOG.info("Added bookmark to collection: collectionId={}, bookmarkId={}, position={}", collectionId, bookmarkId, nextPosition);
            }
        } catch (SQLException e) {
            LOG.error("Database error adding bookmark to collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId, e);
            throw e;
        }
    }

    public boolean removeBookmarkFromCollection(long collectionId, long bookmarkId) throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE collection_bookmarks SET deleted_at = CURRENT_TIMESTAMP WHERE collection_id = ? AND bookmark_id = ? AND deleted_at IS NULL")) {
            ps.setLong(1, collectionId);
            ps.setLong(2, bookmarkId);
            boolean removed = ps.executeUpdate() > 0;
            if (removed) {
                LOG.info("Removed bookmark from collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
            } else {
                LOG.debug("Bookmark not found in collection for removal: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
            }
            return removed;
        } catch (SQLException e) {
            LOG.error("Database error removing bookmark from collection: collectionId={}, bookmarkId={}", collectionId, bookmarkId, e);
            throw e;
        }
    }

    public List<Bookmark> getBookmarksInCollection(long collectionId) throws CollectionNotFoundException, SQLException {
        try (Connection conn = Db.getConn()) {
            // Verify collection exists and not deleted
            if (getCollection(conn, collectionId).isEmpty()) {
                LOG.warn("Attempted to get bookmarks from non-existent collection: collectionId={}", collectionId);
                throw new CollectionNotFoundException(collectionId);
            }

            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT b.id, b.url, b.title, b.description, b.created_at
                    FROM bookmarks b
                    JOIN collection_bookmarks cb ON b.id = cb.bookmark_id
                    WHERE cb.collection_id = ? AND cb.deleted_at IS NULL
                    ORDER BY cb.position ASC""")) {
                ps.setLong(1, collectionId);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Bookmark> bookmarks = new ArrayList<>();
                    while (rs.next()) {
                        bookmarks.add(scan(rs));
                    }
                    LOG.debug("Retrieved {} bookmarks from collection: collectionId={}", bookmarks.size(), collectionId);
                    return bookmarks;
                }
            }
        } catch (SQLException e) {
            LOG.error("Database error retrieving bookmarks from collection: collectionId={}", collectionId, e);
            throw e;
        }
    }

    public boolean moveBookmarkInCollection(long collectionId, long bookmarkId, int newPosition) throws SQLException {
        try (Connection conn = Db.getConn();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE collection_bookmarks SET position = ? WHERE collection_id = ? AND bookmark_id = ? AND deleted_at IS NULL")) {
            ps.setInt(1, newPosition);
            ps.setLong(2, collectionId);
            ps.setLong(3, bookmarkId);
            boolean moved = ps.executeUpdate() > 0;
            if (moved) {
                LOG.info("Moved bookmark in collection: collectionId={}, bookmarkId={}, newPosition={}", collectionId, bookmarkId, newPosition);
            } else {
                LOG.debug("Bookmark not found in collection for move: collectionId={}, bookmarkId={}", collectionId, bookmarkId);
            }
            return moved;
        } catch (SQLException e) {
            LOG.error("Database error moving bookmark in collection: collectionId={}, bookmarkId={}, newPosition={}", collectionId, bookmarkId, newPosition, e);
            throw e;
        }
    }
}
