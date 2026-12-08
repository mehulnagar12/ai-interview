package bookmarks;

public class CollectionNotFoundException extends Exception {
    public CollectionNotFoundException(long id) {
        super("collection not found");
    }
}
