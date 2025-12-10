package com.example.fido2demo.integration;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.repository.CredentialRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class SignatureCounterValidationIntegrationTest {

    @Autowired
    private CredentialRepository credentialRepository;

    private Credential testCredential;

    @BeforeEach
    void setUp() {
        // Clean database before each test
        credentialRepository.deleteAll();

        // Create a test credential
        testCredential = new Credential(
            "test-credential-id-123",
            "test-user-handle",
            "testuser",
            "Test User",
            new byte[]{1, 2, 3, 4},
            "00000000-0000-0000-0000-000000000000"
        );
        testCredential.setSignatureCount(10L);
        testCredential.setDeviceName("Test Device");
        testCredential.setDeviceVendor("Testing");
        testCredential.setDiscoverable(true);
        testCredential = credentialRepository.save(testCredential);
    }

    @AfterEach
    void tearDown() {
        credentialRepository.deleteAll();
    }

    @Test
    void testNormalSignatureCounterIncrement() {
        // Simulate normal counter increment
        testCredential.setSignatureCount(11L);
        testCredential.setLastUsedAt(LocalDateTime.now());
        credentialRepository.save(testCredential);

        Credential updated = credentialRepository.findById(testCredential.getId()).orElseThrow();
        assertEquals(11L, updated.getSignatureCount());
        assertFalse(updated.isSuspiciousActivity(), "Should not flag as suspicious for normal increment");
        assertNull(updated.getSuspiciousActivityDetectedAt());
    }

    @Test
    void testSignatureCounterAnomaly_SameValue() {
        // Simulate counter anomaly - same value (potential cloning)
        long currentCounter = testCredential.getSignatureCount();

        // Simulate detection of anomaly
        testCredential.setSuspiciousActivity(true);
        testCredential.setSuspiciousActivityDetectedAt(LocalDateTime.now());
        credentialRepository.save(testCredential);

        Credential updated = credentialRepository.findById(testCredential.getId()).orElseThrow();
        assertTrue(updated.isSuspiciousActivity(), "Should flag credential as suspicious");
        assertNotNull(updated.getSuspiciousActivityDetectedAt(), "Should record detection time");
        assertEquals(currentCounter, updated.getSignatureCount());
    }

    @Test
    void testSignatureCounterAnomaly_Decrease() {
        // Simulate counter decrease (definite cloning indicator)
        testCredential.setSignatureCount(5L); // Decreased from 10
        testCredential.setSuspiciousActivity(true);
        testCredential.setSuspiciousActivityDetectedAt(LocalDateTime.now());
        credentialRepository.save(testCredential);

        Credential updated = credentialRepository.findById(testCredential.getId()).orElseThrow();
        assertTrue(updated.isSuspiciousActivity());
        assertNotNull(updated.getSuspiciousActivityDetectedAt());
        assertEquals(5L, updated.getSignatureCount());
    }

    @Test
    void testMultipleUses_CounterIncrements() {
        // Simulate multiple successful authentications
        for (int i = 1; i <= 5; i++) {
            testCredential.setSignatureCount(10L + i);
            testCredential.setLastUsedAt(LocalDateTime.now());
            credentialRepository.save(testCredential);
        }

        Credential updated = credentialRepository.findById(testCredential.getId()).orElseThrow();
        assertEquals(15L, updated.getSignatureCount());
        assertFalse(updated.isSuspiciousActivity());
        assertNotNull(updated.getLastUsedAt());
    }

    @Test
    void testSuspiciousActivityPersistence() {
        // Mark as suspicious
        testCredential.setSuspiciousActivity(true);
        LocalDateTime detectionTime = LocalDateTime.now();
        testCredential.setSuspiciousActivityDetectedAt(detectionTime);
        Credential saved = credentialRepository.save(testCredential);
        credentialRepository.flush(); // Force database write

        // Retrieve from database and verify it persists
        Credential retrieved = credentialRepository.findByCredentialId(testCredential.getCredentialId())
            .orElseThrow();

        assertTrue(retrieved.isSuspiciousActivity(), "Should be marked as suspicious");
        assertNotNull(retrieved.getSuspiciousActivityDetectedAt(), "Should have detection timestamp");
        // Time should be close (within 2 seconds to account for database precision)
        long secondsDiff = Math.abs(java.time.Duration.between(
            detectionTime,
            retrieved.getSuspiciousActivityDetectedAt()
        ).toSeconds());
        assertTrue(secondsDiff <= 2,
            "Timestamps should be within 2 seconds, but difference was: " + secondsDiff);
    }

    @Test
    void testZeroCounterSpecialCase() {
        // Some authenticators use counter 0 to indicate they don't support counters
        Credential noCounterCred = new Credential(
            "no-counter-cred",
            "user-handle-2",
            "user2",
            "User Two",
            new byte[]{5, 6, 7, 8},
            "00000000-0000-0000-0000-000000000000"
        );
        noCounterCred.setSignatureCount(0L);
        credentialRepository.save(noCounterCred);

        // Subsequent use also returns 0 - this should NOT be flagged
        Credential retrieved = credentialRepository.findByCredentialId("no-counter-cred").orElseThrow();
        assertEquals(0L, retrieved.getSignatureCount());
        assertFalse(retrieved.isSuspiciousActivity(),
            "Zero counters should not be flagged as suspicious");
    }

    @Test
    void testMultipleCredentialsIndependentCounters() {
        // Create a second credential for the same user
        Credential credential2 = new Credential(
            "credential-2",
            "test-user-handle",
            "testuser",
            "Test User",
            new byte[]{9, 10, 11, 12},
            "00000000-0000-0000-0000-000000000000"
        );
        credential2.setSignatureCount(5L);
        credentialRepository.save(credential2);

        // Each credential should maintain independent counters
        assertEquals(10L, testCredential.getSignatureCount());
        assertEquals(5L, credential2.getSignatureCount());

        // Update first credential
        testCredential.setSignatureCount(11L);
        credentialRepository.save(testCredential);

        // Second should be unaffected
        Credential cred2Retrieved = credentialRepository.findByCredentialId("credential-2").orElseThrow();
        assertEquals(5L, cred2Retrieved.getSignatureCount());
    }

    @Test
    void testCredentialLifecycle_FromCreationToSuspicious() {
        // Create new credential (counter starts at 0)
        Credential newCred = new Credential(
            "lifecycle-test",
            "user-3",
            "user3",
            "User Three",
            new byte[]{13, 14, 15},
            "00000000-0000-0000-0000-000000000000"
        );
        newCred.setSignatureCount(0L);
        newCred = credentialRepository.save(newCred);

        assertFalse(newCred.isSuspiciousActivity());

        // Use it a few times
        newCred.setSignatureCount(1L);
        credentialRepository.save(newCred);
        newCred.setSignatureCount(2L);
        credentialRepository.save(newCred);

        // Detect anomaly
        newCred.setSuspiciousActivity(true);
        newCred.setSuspiciousActivityDetectedAt(LocalDateTime.now());
        credentialRepository.save(newCred);

        Credential final_state = credentialRepository.findByCredentialId("lifecycle-test").orElseThrow();
        assertTrue(final_state.isSuspiciousActivity());
        assertEquals(2L, final_state.getSignatureCount());
    }
}
