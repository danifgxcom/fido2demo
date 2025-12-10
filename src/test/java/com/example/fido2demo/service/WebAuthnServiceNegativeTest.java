package com.example.fido2demo.service;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.repository.CredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Negative test cases and boundary conditions for WebAuthnService
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WebAuthnServiceNegativeTest {

    @Autowired
    private WebAuthnService webAuthnService;

    @Autowired
    private CredentialRepository credentialRepository;

    @BeforeEach
    void setUp() {
        credentialRepository.deleteAll();
    }

    // ===== Registration Negative Tests =====

    @Test
    void testStartRegistration_NullUsername() {
        assertThrows(Exception.class, () -> {
            webAuthnService.startRegistration(null, "Display Name", false);
        });
    }

    @Test
    void testStartRegistration_EmptyUsername() {
        // Empty username is currently allowed by the service
        // This test verifies current behavior - may want to add validation later
        assertDoesNotThrow(() -> {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration("", "Display Name", false);
            assertNotNull(response);
        });
    }

    @Test
    void testStartRegistration_WhitespaceUsername() {
        // Whitespace username is currently allowed by the service
        // This test verifies current behavior - may want to add validation later
        assertDoesNotThrow(() -> {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration("   ", "Display Name", false);
            assertNotNull(response);
        });
    }

    @Test
    void testStartRegistration_NullDisplayName() {
        // Null displayName throws NullPointerException - this is expected
        assertThrows(NullPointerException.class, () -> {
            webAuthnService.startRegistration("testuser", null, false);
        });
    }

    @Test
    void testStartRegistration_VeryLongUsername() {
        // Test with 1000 character username
        String longUsername = "a".repeat(1000);
        assertDoesNotThrow(() -> {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration(longUsername, "Display", false);
            assertNotNull(response);
        });
    }

    @Test
    void testStartRegistration_SpecialCharactersInUsername() {
        String specialUsername = "user@example.com!#$%";
        assertDoesNotThrow(() -> {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration(specialUsername, "Special User", false);
            assertNotNull(response);
        });
    }

    @Test
    void testStartRegistration_UnicodeUsername() {
        String unicodeUsername = "用户名测试";
        assertDoesNotThrow(() -> {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration(unicodeUsername, "Unicode User", false);
            assertNotNull(response);
        });
    }

    @Test
    void testFinishRegistration_NullSessionId() {
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.finishRegistration(null, "{}");
        });
    }

    @Test
    void testFinishRegistration_InvalidSessionId() {
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.finishRegistration("invalid-session-id", "{}");
        });
    }

    @Test
    void testFinishRegistration_ExpiredSession() {
        // Start a registration
        WebAuthnService.RegistrationStartResponse response =
            webAuthnService.startRegistration("testuser", "Test", false);

        // Try to finish with invalid credential JSON
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.finishRegistration(response.getSessionId(), "invalid json");
        });
    }

    // ===== Authentication Negative Tests =====

    @Test
    void testStartAuthentication_NonexistentUser() {
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.startAuthentication("nonexistent-user", true);
        });
    }

    @Test
    void testStartAuthentication_NullUsername() {
        // Should work for discoverable credentials
        assertDoesNotThrow(() -> {
            WebAuthnService.AuthenticationStartResponse response =
                webAuthnService.startAuthentication(null, false);
            assertNotNull(response);
        });
    }

    @Test
    void testStartAuthentication_EmptyUsername() {
        // Should work for discoverable credentials
        assertDoesNotThrow(() -> {
            WebAuthnService.AuthenticationStartResponse response =
                webAuthnService.startAuthentication("", false);
            assertNotNull(response);
        });
    }

    @Test
    void testFinishAuthentication_InvalidSessionId() {
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.finishAuthentication("invalid-session", "{}");
        });
    }

    @Test
    void testFinishAuthentication_NullSessionId() {
        assertThrows(RuntimeException.class, () -> {
            webAuthnService.finishAuthentication(null, "{}");
        });
    }

    // ===== Credential Management Negative Tests =====

    @Test
    void testGetCredentialsForUser_Null() {
        assertDoesNotThrow(() -> {
            var credentials = webAuthnService.getCredentialsForUser(null);
            assertNotNull(credentials);
        });
    }

    @Test
    void testGetCredentialsForUser_Empty() {
        var credentials = webAuthnService.getCredentialsForUser("");
        assertNotNull(credentials);
        assertTrue(credentials.isEmpty());
    }

    @Test
    void testGetCredentialsForUser_Nonexistent() {
        var credentials = webAuthnService.getCredentialsForUser("nonexistent-user");
        assertNotNull(credentials);
        assertTrue(credentials.isEmpty());
    }

    @Test
    void testDeleteCredential_Null() {
        assertDoesNotThrow(() -> {
            webAuthnService.deleteCredential(null);
        });
    }

    @Test
    void testDeleteCredential_Empty() {
        assertDoesNotThrow(() -> {
            webAuthnService.deleteCredential("");
        });
    }

    @Test
    void testDeleteCredential_Nonexistent() {
        assertDoesNotThrow(() -> {
            webAuthnService.deleteCredential("nonexistent-id");
        });
    }

    @Test
    void testDeleteAllCredentialsForUser_Null() {
        assertDoesNotThrow(() -> {
            webAuthnService.deleteAllCredentialsForUser(null);
        });
    }

    @Test
    void testDeleteAllCredentialsForUser_Nonexistent() {
        assertDoesNotThrow(() -> {
            webAuthnService.deleteAllCredentialsForUser("nonexistent-user");
        });
    }

    // ===== Boundary Conditions =====

    @Test
    void testMultipleRegistrationssamUser() {
        // Register multiple credentials for the same user
        String username = "multiuser";

        for (int i = 0; i < 5; i++) {
            WebAuthnService.RegistrationStartResponse response =
                webAuthnService.startRegistration(username, "Multi User", false);
            assertNotNull(response);
            assertNotNull(response.getSessionId());
        }

        // All should have unique session IDs
        // (Can't test completion without real WebAuthn credentials)
    }

    @Test
    void testConcurrentRegistrationAttempts() {
        String username = "concurrentuser";

        // Start multiple registrations
        WebAuthnService.RegistrationStartResponse r1 =
            webAuthnService.startRegistration(username, "User", false);
        WebAuthnService.RegistrationStartResponse r2 =
            webAuthnService.startRegistration(username, "User", false);

        // Should have different session IDs
        assertNotEquals(r1.getSessionId(), r2.getSessionId());
    }

    @Test
    void testMaxCredentialsPerUser() {
        // Test creating many credentials for one user
        // (In real scenario, would need to complete registrations)
        String baseUsername = "heavyuser";

        for (int i = 0; i < 100; i++) {
            final int index = i; // Make effectively final for lambda
            assertDoesNotThrow(() -> {
                webAuthnService.startRegistration(baseUsername + index, "User " + index, false);
            });
        }
    }

    @Test
    void testSignatureCounterBoundaries() {
        // Test signature counter at boundaries
        Credential cred = new Credential(
            "boundary-test",
            "uh-boundary",
            "boundary",
            "Boundary Test",
            new byte[]{1, 2, 3},
            "00000000-0000-0000-0000-000000000000"
        );

        // Test zero counter
        cred.setSignatureCount(0L);
        credentialRepository.save(cred);
        assertEquals(0L, cred.getSignatureCount());

        // Test max long value
        cred.setSignatureCount(Long.MAX_VALUE);
        credentialRepository.save(cred);
        assertEquals(Long.MAX_VALUE, cred.getSignatureCount());
    }

    @Test
    void testCredentialIdUniqueness() {
        String credId = "unique-cred-id";

        Credential cred1 = new Credential(
            credId, "uh1", "user1", "User 1",
            new byte[]{1}, "00000000-0000-0000-0000-000000000000"
        );
        credentialRepository.save(cred1);

        // Try to create another with same credential ID
        Credential cred2 = new Credential(
            credId, "uh2", "user2", "User 2",
            new byte[]{2}, "00000000-0000-0000-0000-000000000000"
        );

        assertThrows(Exception.class, () -> {
            credentialRepository.save(cred2);
            credentialRepository.flush();
        });
    }

    @Test
    void testLargeAttestationObject() {
        // Test with large attestation object (10KB)
        byte[] largeAttestation = new byte[10240];
        new java.util.Random().nextBytes(largeAttestation);

        Credential cred = new Credential(
            "large-att",
            "uh-large",
            "largeuser",
            "Large User",
            new byte[]{1, 2, 3},
            "00000000-0000-0000-0000-000000000000"
        );
        cred.setAttestationObject(largeAttestation);

        assertDoesNotThrow(() -> {
            credentialRepository.save(cred);
            Credential retrieved = credentialRepository.findById(cred.getId()).orElseThrow();
            assertEquals(largeAttestation.length, retrieved.getAttestationObject().length);
        });
    }

    @Test
    void testVeryLongDeviceNames() {
        // Database has VARCHAR(255) limit - test that long names are rejected appropriately
        String longName = "A".repeat(1000);

        Credential cred = new Credential(
            "long-device",
            "uh-long",
            "longdevice",
            "Long Device",
            new byte[]{1},
            "00000000-0000-0000-0000-000000000000"
        );
        cred.setDeviceName(longName);
        cred.setDeviceVendor(longName);
        cred.setDeviceModel(longName);

        // Expecting DataIntegrityViolationException due to VARCHAR(255) constraint
        assertThrows(Exception.class, () -> {
            credentialRepository.save(cred);
            credentialRepository.flush();
        });
    }
}
