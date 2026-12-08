package bookmarks;

public record CollectionBookmark(long collectionId, long bookmarkId, int position, String createdAt, String deletedAt) {}
