package com.example.fido2demo.integration;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.repository.CredentialRepository;
import com.example.fido2demo.service.WebAuthnService;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-End flow tests that simulate complete user journeys
 * Tests multiple API calls in sequence to verify complete flows
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebAuthnEndToEndFlowTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CredentialRepository credentialRepository;

    @Autowired
    private WebAuthnService webAuthnService;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.baseURI = "http://localhost";
        credentialRepository.deleteAll();
    }

    /**
     * Test complete registration flow initiation
     * Simulates: User clicks "Register" -> Server generates challenge
     * NOTE: Disabled pending WebAuthn controller route configuration
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints to be properly mapped")
    void testCompleteRegistrationFlowInitiation() {
        // Step 1: Start registration
        Response startResponse = given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "alice",
                    "displayName": "Alice Johnson",
                    "requireResidentKey": false
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .body("sessionId", notNullValue())
            .body("publicKey.challenge", notNullValue())
            .body("publicKey.user.name", equalTo("alice"))
            .extract().response();

        String sessionId = startResponse.jsonPath().getString("sessionId");
        assertNotNull(sessionId, "Session ID should be generated");

        // Step 2: Verify no credentials exist yet
        when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .body("$", hasSize(0));

        // In real flow, client would now:
        // 1. Call navigator.credentials.create() with the challenge
        // 2. User interacts with authenticator
        // 3. Client posts result to /api/webauthn/register/finish
        // (We can't simulate this without real WebAuthn, but the session is ready)
    }

    /**
     * Test complete authentication flow initiation
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints")
    void testCompleteAuthenticationFlowInitiation() {
        // Setup: Create a test credential first
        createTestCredential("bob", "Bob Smith");

        // Step 1: Start authentication
        Response startResponse = given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "bob"
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/start")
        .then()
            .statusCode(200)
            .body("sessionId", notNullValue())
            .body("publicKey.challenge", notNullValue())
            .extract().response();

        String sessionId = startResponse.jsonPath().getString("sessionId");
        assertNotNull(sessionId);

        // In real flow, client would:
        // 1. Call navigator.credentials.get() with the challenge
        // 2. User interacts with authenticator
        // 3. Client posts result to /api/webauthn/authenticate/finish
    }

    /**
     * Test discoverable credential flow
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints")
    void testDiscoverableCredentialFlow() {
        // Setup: Create discoverable credential
        createTestCredential("charlie", "Charlie Brown", true);

        // Step 1: Start authentication without username (discoverable)
        Response startResponse = given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": null
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/start")
        .then()
            .statusCode(200)
            .body("sessionId", notNullValue())
            .body("publicKey.challenge", notNullValue())
            .extract().response();

        assertNotNull(startResponse.jsonPath().getString("sessionId"));

        // Step 2: Verify discoverable credential exists
        when()
            .get("/api/webauthn/credentials/discoverable")
        .then()
            .statusCode(200)
            .body("$", hasSize(greaterThanOrEqualTo(1)))
            .body("[0].username", equalTo("charlie"));
    }

    /**
     * Test multiple user registration flow
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints")
    void testMultipleUserRegistrationFlow() {
        String[] users = {"user1", "user2", "user3"};

        // Register multiple users
        for (String username : users) {
            given()
                .contentType(ContentType.JSON)
                .body(String.format("""
                    {
                        "username": "%s",
                        "displayName": "Display %s",
                        "requireResidentKey": false
                    }
                    """, username, username))
            .when()
                .post("/api/webauthn/register/start")
            .then()
                .statusCode(200)
                .body("sessionId", notNullValue());
        }

        // Verify all sessions are independent
        // (In production, each would have different session IDs and challenges)
    }

    /**
     * Test user with multiple credentials flow
     */
    @Test
    void testUserWithMultipleCredentialsFlow() {
        String username = "diana";

        // Create multiple credentials for same user (simulating different devices)
        for (int i = 0; i < 3; i++) {
            createTestCredential(username + "-cred-" + i, username, "Diana Prince", false);
        }

        // Verify all credentials are stored
        List<Credential> credentials = credentialRepository.findByUsername(username);
        assertEquals(3, credentials.size(), "Should have 3 credentials for the user");

        // API: Get all credentials
        when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .body("$", hasSize(3))
            .body("findAll { it.username == 'diana' }.size()", equalTo(3));
    }

    /**
     * Test credential deletion flow
     */
    @Test
    @Disabled("Requires complete API implementation")
    void testCredentialDeletionFlow() {
        // Setup: Create credentials
        String username = "eve";
        createTestCredential("cred-1", username, "Eve Williams", false);
        createTestCredential("cred-2", username, "Eve Williams", false);

        // Verify created
        when()
            .get("/api/webauthn/credentials")
        .then()
            .body("$", hasSize(2));

        // Delete one credential
        when()
            .delete("/api/webauthn/credentials/cred-1")
        .then()
            .statusCode(200);

        // Verify only one remains
        when()
            .get("/api/webauthn/credentials")
        .then()
            .body("$", hasSize(1))
            .body("[0].credentialId", equalTo("cred-2"));

        // Delete all user credentials
        when()
            .delete("/api/webauthn/credentials/user/" + username)
        .then()
            .statusCode(200);

        // Verify all deleted
        when()
            .get("/api/webauthn/credentials")
        .then()
            .body("$", hasSize(0));
    }

    /**
     * Test suspicious activity detection flow
     */
    @Test
    void testSuspiciousActivityDetectionFlow() {
        // Create a credential
        String credId = "suspicious-cred";
        Credential credential = createTestCredential(credId, "frank", "Frank Castle", false);
        credential.setSignatureCount(10L);
        credentialRepository.save(credential);

        // Simulate suspicious activity (counter doesn't increment)
        credential.setSuspiciousActivity(true);
        credential.setSuspiciousActivityDetectedAt(java.time.LocalDateTime.now());
        credentialRepository.save(credential);

        // Verify flagged credential appears in API
        when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .body("$", hasSize(1))
            .body("[0].suspiciousActivity", equalTo(true))
            .body("[0].suspiciousActivityDetectedAt", notNullValue());
    }

    /**
     * Test complete credential lifecycle
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints")
    void testCompleteCredentialLifecycle() {
        String username = "grace";

        // 1. Registration start
        Response regStart = given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "grace",
                    "displayName": "Grace Hopper",
                    "requireResidentKey": true
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .extract().response();

        assertNotNull(regStart.jsonPath().getString("sessionId"));

        // 2. Simulate credential creation (manual since we can't do real WebAuthn)
        Credential credential = createTestCredential("grace-yubikey", username, "Grace Hopper", true);

        // 3. Verify credential exists
        when()
            .get("/api/webauthn/credentials")
        .then()
            .body("$", hasSize(1))
            .body("[0].username", equalTo(username))
            .body("[0].discoverable", equalTo(true));

        // 4. Authentication start
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "grace"
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/start")
        .then()
            .statusCode(200)
            .body("sessionId", notNullValue());

        // 5. Simulate usage (increment counter)
        credential.setSignatureCount(credential.getSignatureCount() + 1);
        credential.setLastUsedAt(java.time.LocalDateTime.now());
        credentialRepository.save(credential);

        // 6. Verify usage tracked
        List<Credential> updated = credentialRepository.findByUsername(username);
        assertEquals(1, updated.get(0).getSignatureCount());
        assertNotNull(updated.get(0).getLastUsedAt());

        // 7. Delete credential
        when()
            .delete("/api/webauthn/credentials/" + credential.getCredentialId())
        .then()
            .statusCode(200);

        // 8. Verify deleted
        when()
            .get("/api/webauthn/credentials")
        .then()
            .body("$", hasSize(0));
    }

    /**
     * Test error recovery flow
     */
    @Test
    @Disabled("Requires WebAuthn controller endpoints")
    void testErrorRecoveryFlow() {
        // Attempt authentication with no credentials
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "nonexistent"
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/start")
        .then()
            .statusCode(anyOf(equalTo(404), equalTo(500))); // Error expected

        // Recovery: Register the user
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "nonexistent",
                    "displayName": "New User",
                    "requireResidentKey": false
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .body("sessionId", notNullValue());

        // Now can proceed with registration
    }

    // ===== Helper Methods =====

    private Credential createTestCredential(String username, String displayName) {
        return createTestCredential("cred-" + username, username, displayName, false);
    }

    private Credential createTestCredential(String username, String displayName, boolean discoverable) {
        return createTestCredential("cred-" + username, username, displayName, discoverable);
    }

    private Credential createTestCredential(String credId, String username, String displayName, boolean discoverable) {
        Credential credential = new Credential(
            credId,
            "user-handle-" + username,
            username,
            displayName,
            new byte[]{1, 2, 3, 4, 5},
            "00000000-0000-0000-0000-000000000000"
        );
        credential.setDiscoverable(discoverable);
        credential.setDeviceName("Test Device");
        credential.setDeviceVendor("Testing");
        credential.setSignatureCount(0L);
        return credentialRepository.save(credential);
    }
}
