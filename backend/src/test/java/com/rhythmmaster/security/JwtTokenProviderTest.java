package com.rhythmmaster.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

@DisplayName("JwtTokenProvider Unit Tests")
class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;

    private static final String TEST_SECRET = "TestSecretKeyForJWTTokenGenerationMustBeAtLeast256BitsLong!!!";
    private static final long EXPIRATION = 86400000L; // 24 hours

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, EXPIRATION);
    }

    // ==================== Generate Token Tests ====================

    @Test
    @DisplayName("testGenerateToken: token is not null, contains claims")
    void testGenerateToken() {
        Long userId = 1L;
        String username = "testuser";
        String role = "user";

        String token = jwtTokenProvider.generateToken(userId, username, role);

        assertThat(token).isNotNull();
        assertThat(token).isNotEmpty();
        // JWT tokens have 3 parts separated by dots
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    @DisplayName("testGenerateToken_AdminRole: token contains admin role")
    void testGenerateToken_AdminRole() {
        String token = jwtTokenProvider.generateToken(1L, "admin", "admin");

        assertThat(token).isNotNull();
        assertThat(jwtTokenProvider.getRoleFromToken(token)).isEqualTo("admin");
    }

    @Test
    @DisplayName("testGenerateToken_NullRole: defaults to user")
    void testGenerateToken_NullRole() {
        String token = jwtTokenProvider.generateToken(2L, "testuser", null);

        assertThat(token).isNotNull();
        assertThat(jwtTokenProvider.getRoleFromToken(token)).isEqualTo("user");
    }

    // ==================== Validate Token Tests ====================

    @Test
    @DisplayName("testValidateToken_Valid: returns true")
    void testValidateToken_Valid() {
        String token = jwtTokenProvider.generateToken(1L, "testuser", "user");

        boolean isValid = jwtTokenProvider.validateToken(token);

        assertThat(isValid).isTrue();
    }

    @Test
    @DisplayName("testValidateToken_Expired: returns false")
    void testValidateToken_Expired() {
        // Create a provider with very short expiration (1ms)
        JwtTokenProvider shortLivedProvider = new JwtTokenProvider(TEST_SECRET, 1L);
        String token = shortLivedProvider.generateToken(1L, "testuser", "user");

        // Wait for the token to expire
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        boolean isValid = shortLivedProvider.validateToken(token);
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("testValidateToken_InvalidToken: returns false for malformed token")
    void testValidateToken_InvalidToken() {
        boolean isValid = jwtTokenProvider.validateToken("this.is.not.a.valid.token");
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("testValidateToken_EmptyString: returns false")
    void testValidateToken_EmptyString() {
        boolean isValid = jwtTokenProvider.validateToken("");
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("testValidateToken_Null: returns false")
    void testValidateToken_Null() {
        boolean isValid = jwtTokenProvider.validateToken(null);
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("testValidateToken_TamperedToken: returns false")
    void testValidateToken_TamperedToken() {
        String token = jwtTokenProvider.generateToken(1L, "testuser", "user");
        // Tamper with the token by changing a character
        String tampered = token.substring(0, token.length() - 5) + "XXXXX";

        boolean isValid = jwtTokenProvider.validateToken(tampered);
        assertThat(isValid).isFalse();
    }

    // ==================== Extract Claims Tests ====================

    @Test
    @DisplayName("testGetUsernameFromToken: extracts correct username")
    void testGetUsernameFromToken() {
        String token = jwtTokenProvider.generateToken(1L, "testuser", "user");

        String username = jwtTokenProvider.getUsernameFromToken(token);

        assertThat(username).isEqualTo("testuser");
    }

    @Test
    @DisplayName("testGetUserIdFromToken: extracts correct user ID")
    void testGetUserIdFromToken() {
        String token = jwtTokenProvider.generateToken(42L, "testuser", "user");

        Long userId = jwtTokenProvider.getUserIdFromToken(token);

        assertThat(userId).isEqualTo(42L);
    }

    @Test
    @DisplayName("testGetRoleFromToken: extracts correct role")
    void testGetRoleFromToken() {
        String token = jwtTokenProvider.generateToken(1L, "testuser", "admin");

        String role = jwtTokenProvider.getRoleFromToken(token);

        assertThat(role).isEqualTo("admin");
    }

    @Test
    @DisplayName("testGetExpiration: returns configured expiration time")
    void testGetExpiration() {
        long expiration = jwtTokenProvider.getExpiration();

        assertThat(expiration).isEqualTo(EXPIRATION);
    }

    // ==================== Different Users Tests ====================

    @Test
    @DisplayName("testTokensForDifferentUsers: generate distinct tokens")
    void testTokensForDifferentUsers() {
        String token1 = jwtTokenProvider.generateToken(1L, "user1", "user");
        String token2 = jwtTokenProvider.generateToken(2L, "user2", "user");

        assertThat(token1).isNotEqualTo(token2);
        assertThat(jwtTokenProvider.getUserIdFromToken(token1)).isEqualTo(1L);
        assertThat(jwtTokenProvider.getUserIdFromToken(token2)).isEqualTo(2L);
        assertThat(jwtTokenProvider.getUsernameFromToken(token1)).isEqualTo("user1");
        assertThat(jwtTokenProvider.getUsernameFromToken(token2)).isEqualTo("user2");
    }

    @Test
    @DisplayName("testTokenWithForeignSecret: rejected")
    void testTokenWithForeignSecret() {
        JwtTokenProvider otherProvider = new JwtTokenProvider(
                "AnotherSecretKeyThatIsLongEnoughForHS256Algorithm!!!", 86400000L);
        String foreignToken = otherProvider.generateToken(1L, "testuser", "user");

        boolean isValid = jwtTokenProvider.validateToken(foreignToken);
        assertThat(isValid).isFalse();
    }
}
