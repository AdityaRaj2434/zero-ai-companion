package dev.zero.companion;

/**
 * Format check for a user-pasted Gemini API key.
 *
 * Google issues two key shapes: the legacy "AIza..." form and a newer form
 * containing a dot (e.g. "AQ.Ab..."). Both use only letters, digits, '-',
 * '_' and '.'. Anything else (spaces inside the key, quotes, slashes, etc.)
 * is rejected so an obvious paste mistake fails here instead of at the API.
 * This is a shape check only; the key itself is never logged or stored here.
 */
final class ApiKeyValidator {
    private ApiKeyValidator() {}

    /** Trim surrounding whitespace/newlines from a pasted key. Null becomes "". */
    static String normalize(String raw) {
        return raw == null ? "" : raw.trim();
    }

    /** Empty means "clear the saved key" and is allowed. */
    static boolean isAcceptable(String normalizedKey) {
        if (normalizedKey == null || normalizedKey.isEmpty()) return true;
        int length = normalizedKey.length();
        if (length < 20 || length > 200) return false;
        return normalizedKey.matches("[A-Za-z0-9._-]+");
    }
}
