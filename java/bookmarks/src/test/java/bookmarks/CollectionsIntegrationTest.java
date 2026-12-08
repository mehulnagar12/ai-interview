package bookmarks;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Collections API Integration Test.
 * Demonstrates complete functionality with actual database.
 */
class CollectionsIntegrationTest {

    @Test
    void testCollectionsAPIFunctionality() throws Exception {
        Store store = new Store();
        long now = System.currentTimeMillis();
        
        // 1. Create bookmarks
        Bookmark b1 = store.createBookmark("https://test" + now + ".com/1", "Article1-" + now, "");
        Bookmark b2 = store.createBookmark("https://test" + now + ".com/2", "Article2-" + now, "");
        Bookmark b3 = store.createBookmark("https://test" + now + ".com/3", "Recipe-" + now, "");
        
        assertNotNull(b1);
        assertNotNull(b2);
        assertNotNull(b3);
        System.out.println("✓ Bookmarks created: " + b1.id() + ", " + b2.id() + ", " + b3.id());
        
        // 2. Create collections
        Collection reading = store.createCollection("Reading-" + now);
        Collection archive = store.createCollection("Archive-" + now);
        
        assertNotNull(reading.id());
        assertEquals("Reading-" + now, reading.name());
        System.out.println("✓ Collections created");
        
        // 3. Add bookmarks to collections
        store.addBookmarkToCollection(reading.id(), b1.id());
        store.addBookmarkToCollection(reading.id(), b2.id());
        store.addBookmarkToCollection(archive.id(), b3.id());
        
        List<Bookmark> readingBooks = store.getBookmarksInCollection(reading.id());
        assertEquals(2, readingBooks.size());
        System.out.println("✓ Bookmarks added to collections");
        
        // 4. Idempotent add (should not create duplicate)
        store.addBookmarkToCollection(reading.id(), b1.id());
        assertEquals(2, store.getBookmarksInCollection(reading.id()).size());
        System.out.println("✓ Idempotent add works");
        
        // 5. Reorder bookmarks
        boolean moved = store.moveBookmarkInCollection(reading.id(), b2.id(), 1);
        assertTrue(moved);
        List<Bookmark> reordered = store.getBookmarksInCollection(reading.id());
        assertEquals(2, reordered.size());
        System.out.println("✓ Bookmarks reordered");
        
        // 6. Remove bookmark from collection
        boolean removed = store.removeBookmarkFromCollection(reading.id(), b1.id());
        assertTrue(removed);
        assertEquals(1, store.getBookmarksInCollection(reading.id()).size());
        System.out.println("✓ Bookmark removed");
        
        // 7. Update collection name
        var updated = store.updateCollection(reading.id(), "Important-" + now);
        assertTrue(updated.isPresent());
        assertEquals("Important-" + now, updated.get().name());
        System.out.println("✓ Collection updated");
        
        // 8. Soft-delete collection
        store.deleteCollection(reading.id());
        assertTrue(store.getCollection(reading.id()).isEmpty());
        System.out.println("✓ Collection deleted (soft)");
        
        // 9. Verify bookmarks still exist
        List<Bookmark> allBooks = store.listBookmarks();
        assertTrue(allBooks.size() >= 3);
        System.out.println("✓ Bookmarks unaffected by collection deletion");
        
        // 10. Cascade delete
        store.deleteBookmark(b3.id());
        List<Bookmark> archiveBooks = store.getBookmarksInCollection(archive.id());
        assertTrue(archiveBooks.isEmpty());
        System.out.println("✓ Cascade delete works");
        
        System.out.println("\n✅ All Collections API tests passed!");
    }
}
