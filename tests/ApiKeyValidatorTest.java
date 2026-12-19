package dev.zero.companion;

/** Fake keys only — never put a real API key in tests. */
public class ApiKeyValidatorTest {
    private static int checks = 0;

    private static void expect(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError("FAILED: " + label);
    }

    public static void main(String[] args) {
        // New-format key containing a dot (the 0.6.0-test rejection bug).
        expect(ApiKeyValidator.isAcceptable("AQ.Ab8RN6J_fakeNewFormatKey-0123456789abcd"),
                "new-format key with dot accepted");
        // Legacy AIza-style key.
        expect(ApiKeyValidator.isAcceptable("AIzaSyFakeLegacyKey_0123456789-abcdefghij"),
                "legacy AIza-style key accepted");
        // Whitespace/newline-padded paste is trimmed, then accepted.
        String padded = "  \n AQ.Ab8RN6J_fakeNewFormatKey-0123456789abcd \r\n";
        expect(ApiKeyValidator.isAcceptable(ApiKeyValidator.normalize(padded)),
                "whitespace-padded paste accepted after trim");
        expect("AQ.Ab8RN6J_fakeNewFormatKey-0123456789abcd"
                        .equals(ApiKeyValidator.normalize(padded)),
                "normalize trims to the bare key");
        // Empty clears the saved key.
        expect(ApiKeyValidator.isAcceptable(""), "empty key allowed (clear)");
        expect(ApiKeyValidator.isAcceptable(ApiKeyValidator.normalize(null)),
                "null normalizes to empty/clear");
        // Invalid characters still rejected.
        expect(!ApiKeyValidator.isAcceptable("AQ.Ab8RN6J fake key with spaces 0123456789"),
                "internal spaces rejected");
        expect(!ApiKeyValidator.isAcceptable("AIzaSyFake/Key+WithBadChars0123456789abcd"),
                "slash/plus rejected");
        expect(!ApiKeyValidator.isAcceptable("\"AIzaSyFakeQuotedKey0123456789abcdefghij\""),
                "quoted key rejected");
        // Length bounds.
        expect(!ApiKeyValidator.isAcceptable("AQ.short"), "too-short key rejected");
        StringBuilder longKey = new StringBuilder("AQ.");
        for (int i = 0; i < 220; i++) longKey.append('a');
        expect(!ApiKeyValidator.isAcceptable(longKey.toString()), "over-200 key rejected");
        System.out.println("ApiKeyValidatorTest: " + checks + " checks passed");
    }
}
