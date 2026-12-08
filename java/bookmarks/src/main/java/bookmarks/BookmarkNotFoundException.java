package bookmarks;

public class BookmarkNotFoundException extends Exception {
    public BookmarkNotFoundException(long id) {
        super("bookmark not found");
    }
}
