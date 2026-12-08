package bookmarks;

public class CollectionAlreadyExistsException extends Exception {
    public CollectionAlreadyExistsException(String name) {
        super("collection with name '" + name + "' already exists");
    }
}
