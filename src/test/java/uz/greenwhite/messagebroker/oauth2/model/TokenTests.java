package uz.greenwhite.messagebroker.oauth2.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TokenTests {
    private static final String TEST_ACCESS_TOKEN = "test-access-token";
    private static final String TEST_REFRESH_TOKEN = "test-refresh-token";
    private static final String TEST_TOKEN_TYPE = "Bearer";

    @Test
    void isExpiredTrue() {
        Token expiredToken = new Token(TEST_ACCESS_TOKEN, -1, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);

        assertTrue(expiredToken.isExpired());
    }

    @Test
    void isExpiredFalse() {
        Token token = new Token(TEST_ACCESS_TOKEN, 86400, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);

        assertFalse(token.isExpired());
    }

    @Test
    void getAuthorizationHeader() {
        Token token = new Token(TEST_ACCESS_TOKEN, 86400, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);

        assertEquals(TEST_TOKEN_TYPE + " " + TEST_ACCESS_TOKEN, token.getAuthorizationHeader());
    }

    @Test
    void getAuthorizationHeaderBearer() {
        Token token1 = new Token(TEST_ACCESS_TOKEN, 86400, "bearer", TEST_REFRESH_TOKEN);
        Token token2 = new Token(TEST_ACCESS_TOKEN, 86400, "BEARER", TEST_REFRESH_TOKEN);
        Token token3 = new Token(TEST_ACCESS_TOKEN, 86400, "Bearer", TEST_REFRESH_TOKEN);

        assertEquals("Bearer " + TEST_ACCESS_TOKEN, token1.getAuthorizationHeader());
        assertEquals("Bearer " + TEST_ACCESS_TOKEN, token2.getAuthorizationHeader());
        assertEquals("Bearer " + TEST_ACCESS_TOKEN, token3.getAuthorizationHeader());
    }

    @Test
    void getAuthorizationHeaderTokenTypeNull() {
        Token token = new Token(TEST_ACCESS_TOKEN, 86400, null, TEST_REFRESH_TOKEN);

        assertEquals(null + " " + TEST_ACCESS_TOKEN, token.getAuthorizationHeader());
    }

    @Test
    void getAuthorizationHeaderNull() {
        Token token = new Token(null, 86400, null, TEST_REFRESH_TOKEN);

        assertEquals(null + " " + null, token.getAuthorizationHeader());
    }
}