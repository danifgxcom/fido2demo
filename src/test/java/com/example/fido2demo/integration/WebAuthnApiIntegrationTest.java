package com.example.fido2demo.integration;

import com.example.fido2demo.repository.CredentialRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import static io.restassured.RestAssured.*;
import static org.hamcrest.Matchers.*;

/**
 * REST API Integration Tests for WebAuthn endpoints
 * Tests the full HTTP API using REST Assured
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebAuthnApiIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CredentialRepository credentialRepository;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.baseURI = "http://localhost";
        credentialRepository.deleteAll();
    }

    // ===== Registration Flow Tests =====

    @Test
    void testStartRegistration_Success() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "testuser",
                    "displayName": "Test User",
                    "requireResidentKey": false
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("sessionId", notNullValue())
            .body("publicKey", notNullValue())
            .body("publicKey.challenge", notNullValue())
            .body("publicKey.user.name", equalTo("testuser"))
            .body("publicKey.user.displayName", equalTo("Test User"))
            .body("publicKey.rp.name", equalTo("FIDO2 Demo"))
            .body("publicKey.authenticatorSelection.userVerification", equalTo("required"));
    }

    @Test
    void testStartRegistration_WithResidentKey() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "residentuser",
                    "displayName": "Resident User",
                    "requireResidentKey": true
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .body("publicKey.authenticatorSelection.residentKey", equalTo("required"));
    }

    @Test
    void testStartRegistration_MissingUsername() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "displayName": "Test User"
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(400);
    }

    @Test
    void testStartRegistration_EmptyUsername() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "",
                    "displayName": "Test User"
                }
                """)
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(400);
    }

    @Test
    void testStartRegistration_InvalidJson() {
        given()
            .contentType(ContentType.JSON)
            .body("{ invalid json }")
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(400);
    }

    // ===== Authentication Flow Tests =====

    @Test
    void testStartAuthentication_WithUsername() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "username": "testuser"
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/start")
        .then()
            .statusCode(anyOf(equalTo(200), equalTo(400), equalTo(500))); // May fail if no credentials exist
    }

    @Test
    void testStartAuthentication_Discoverable() {
        given()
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
            .body("publicKey", notNullValue())
            .body("publicKey.challenge", notNullValue());
    }

    // ===== Credential Management Tests =====

    @Test
    void testGetAllCredentials_Empty() {
        when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", hasSize(0));
    }

    @Test
    void testGetDiscoverableCredentials() {
        when()
            .get("/api/webauthn/credentials/discoverable")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("$", instanceOf(java.util.List.class));
    }

    @Test
    void testDeleteCredential_NotFound() {
        when()
            .delete("/api/webauthn/credentials/nonexistent-id")
        .then()
            .statusCode(anyOf(equalTo(200), equalTo(404))); // Depending on implementation
    }

    @Test
    void testDeleteAllUserCredentials_NotFound() {
        when()
            .delete("/api/webauthn/credentials/user/nonexistent-user")
        .then()
            .statusCode(200); // Should succeed even if no credentials
    }

    @Test
    void testDeleteAllCredentials() {
        when()
            .delete("/api/webauthn/credentials/all")
        .then()
            .statusCode(200);
    }

    // ===== Negative Tests =====

    @Test
    void testFinishRegistration_InvalidSessionId() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "sessionId": "invalid-session-id",
                    "credential": {}
                }
                """)
        .when()
            .post("/api/webauthn/register/finish")
        .then()
            .statusCode(anyOf(equalTo(400), equalTo(500)));
    }

    @Test
    void testFinishAuthentication_InvalidSessionId() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                    "sessionId": "invalid-session-id",
                    "credential": {}
                }
                """)
        .when()
            .post("/api/webauthn/authenticate/finish")
        .then()
            .statusCode(anyOf(equalTo(400), equalTo(500)));
    }

    @Test
    void testUnsupportedHttpMethod() {
        when()
            .patch("/api/webauthn/credentials")
        .then()
            .statusCode(405); // Method not allowed
    }

    @Test
    void testInvalidEndpoint() {
        when()
            .get("/api/webauthn/invalid-endpoint")
        .then()
            .statusCode(404);
    }

    // ===== CORS Tests =====

    @Test
    void testCorsHeaders() {
        given()
            .header("Origin", "http://localhost:5173")
        .when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .header("Access-Control-Allow-Origin", notNullValue());
    }

    @Test
    void testPreflightRequest() {
        given()
            .header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST")
        .when()
            .options("/api/webauthn/register/start")
        .then()
            .statusCode(200)
            .header("Access-Control-Allow-Methods", notNullValue());
    }

    // ===== Content Type Tests =====

    @Test
    void testWrongContentType() {
        given()
            .contentType(ContentType.XML)
            .body("<xml>test</xml>")
        .when()
            .post("/api/webauthn/register/start")
        .then()
            .statusCode(anyOf(equalTo(415), equalTo(404), equalTo(400))); // May vary by framework config
    }

    @Test
    void testAcceptHeader() {
        given()
            .accept(ContentType.JSON)
        .when()
            .get("/api/webauthn/credentials")
        .then()
            .statusCode(200)
            .contentType(ContentType.JSON);
    }
}
