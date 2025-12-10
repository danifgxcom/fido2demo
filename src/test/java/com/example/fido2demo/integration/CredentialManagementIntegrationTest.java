package com.example.fido2demo.integration;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.repository.CredentialRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CredentialManagementIntegrationTest {

    @Autowired
    private CredentialRepository credentialRepository;

    @BeforeEach
    void setUp() {
        credentialRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        try {
            credentialRepository.deleteAll();
        } catch (Exception e) {
            // Ignore cleanup errors - transaction will rollback anyway
        }
    }

    @Test
    void testCreateAndRetrieveCredential() {
        Credential credential = new Credential(
            "cred-001",
            "user-handle-1",
            "alice",
            "Alice Smith",
            new byte[]{1, 2, 3, 4},
            "00000000-0000-0000-0000-000000000000"
        );
        credential.setDeviceName("Test Device");
        credential.setDeviceVendor("Testing");

        Credential saved = credentialRepository.save(credential);

        assertNotNull(saved.getId());
        assertEquals("cred-001", saved.getCredentialId());
        assertEquals("alice", saved.getUsername());

        Optional<Credential> retrieved = credentialRepository.findByCredentialId("cred-001");
        assertTrue(retrieved.isPresent());
        assertEquals("Alice Smith", retrieved.get().getDisplayName());
    }

    @Test
    void testFindByUsername() {
        // Create multiple credentials for same user
        Credential cred1 = new Credential(
            "cred-1",
            "user-handle-bob",
            "bob",
            "Bob Jones",
            new byte[]{1, 2, 3},
            "00000000-0000-0000-0000-000000000000"
        );

        Credential cred2 = new Credential(
            "cred-2",
            "user-handle-bob",
            "bob",
            "Bob Jones",
            new byte[]{4, 5, 6},
            "2fc0579f-8113-47ea-b116-bb5a8db9202a" // YubiKey
        );

        credentialRepository.save(cred1);
        credentialRepository.save(cred2);

        List<Credential> bobsCreds = credentialRepository.findByUsername("bob");

        assertEquals(2, bobsCreds.size());
        assertTrue(bobsCreds.stream().allMatch(c -> c.getUsername().equals("bob")));
    }

    @Test
    void testFindByUserHandle() {
        Credential credential = new Credential(
            "cred-003",
            "unique-user-handle-123",
            "charlie",
            "Charlie Brown",
            new byte[]{7, 8, 9},
            "00000000-0000-0000-0000-000000000000"
        );
        credentialRepository.save(credential);

        List<Credential> found = credentialRepository.findByUserHandle("unique-user-handle-123");

        assertEquals(1, found.size());
        assertEquals("charlie", found.get(0).getUsername());
    }

    @Test
    void testFindDiscoverableCredentials() {
        // Create mix of discoverable and non-discoverable
        Credential discoverable1 = new Credential(
            "disc-1", "uh-1", "user1", "User One",
            new byte[]{1}, "00000000-0000-0000-0000-000000000000"
        );
        discoverable1.setDiscoverable(true);

        Credential discoverable2 = new Credential(
            "disc-2", "uh-2", "user2", "User Two",
            new byte[]{2}, "00000000-0000-0000-0000-000000000000"
        );
        discoverable2.setDiscoverable(true);

        Credential nonDiscoverable = new Credential(
            "non-disc", "uh-3", "user3", "User Three",
            new byte[]{3}, "00000000-0000-0000-0000-000000000000"
        );
        nonDiscoverable.setDiscoverable(false);

        credentialRepository.save(discoverable1);
        credentialRepository.save(discoverable2);
        credentialRepository.save(nonDiscoverable);

        List<Credential> discoverables = credentialRepository.findByDiscoverableTrue();

        assertEquals(2, discoverables.size());
        assertTrue(discoverables.stream().allMatch(Credential::isDiscoverable));
    }

    @Test
    void testDeleteByCredentialId() {
        Credential credential = new Credential(
            "delete-me",
            "uh-delete",
            "deleteuser",
            "Delete User",
            new byte[]{10, 11},
            "00000000-0000-0000-0000-000000000000"
        );
        credentialRepository.save(credential);

        assertTrue(credentialRepository.findByCredentialId("delete-me").isPresent());

        credentialRepository.deleteByCredentialId("delete-me");

        assertFalse(credentialRepository.findByCredentialId("delete-me").isPresent());
    }

    @Test
    void testUpdateCredential() {
        Credential credential = new Credential(
            "update-test",
            "uh-update",
            "updateuser",
            "Update User",
            new byte[]{12, 13},
            "00000000-0000-0000-0000-000000000000"
        );
        credential.setSignatureCount(0L);
        credential = credentialRepository.save(credential);

        Long id = credential.getId();

        // Update signature count
        credential.setSignatureCount(5L);
        credential.setDeviceName("YubiKey");
        credentialRepository.save(credential);

        Credential updated = credentialRepository.findById(id).orElseThrow();
        assertEquals(5L, updated.getSignatureCount());
        assertEquals("YubiKey", updated.getDeviceName());
    }

    @Test
    void testAttestationFields() {
        Credential credential = new Credential(
            "attest-test",
            "uh-attest",
            "attestuser",
            "Attest User",
            new byte[]{14, 15},
            "0bb43545-fd2c-4185-87dd-feb0b2916ace" // Google Titan
        );

        credential.setAttestationType("packed");
        credential.setAttestationVerified(true);
        credential.setAttestationTrustPath("Full attestation");
        credential.setAttestationDetails("{\"type\":\"full\"}");
        credential.setAttestationObject(new byte[]{16, 17, 18});

        Credential saved = credentialRepository.save(credential);

        Credential retrieved = credentialRepository.findById(saved.getId()).orElseThrow();

        assertEquals("packed", retrieved.getAttestationType());
        assertTrue(retrieved.isAttestationVerified());
        assertEquals("Full attestation", retrieved.getAttestationTrustPath());
        assertNotNull(retrieved.getAttestationDetails());
        assertNotNull(retrieved.getAttestationObject());
    }

    @Test
    void testDeviceMetadataFields() {
        Credential credential = new Credential(
            "device-test",
            "uh-device",
            "deviceuser",
            "Device User",
            new byte[]{19, 20},
            "2fc0579f-8113-47ea-b116-bb5a8db9202a"
        );

        credential.setDeviceName("YubiKey 5 NFC");
        credential.setDeviceVendor("Yubico");
        credential.setDeviceModel("YubiKey 5");

        Credential saved = credentialRepository.save(credential);
        Credential retrieved = credentialRepository.findById(saved.getId()).orElseThrow();

        assertEquals("YubiKey 5 NFC", retrieved.getDeviceName());
        assertEquals("Yubico", retrieved.getDeviceVendor());
        assertEquals("YubiKey 5", retrieved.getDeviceModel());
    }

    @Test
    void testUniqueCredentialIdConstraint() {
        Credential cred1 = new Credential(
            "duplicate-id",
            "uh-1",
            "user1",
            "User One",
            new byte[]{1},
            "00000000-0000-0000-0000-000000000000"
        );
        credentialRepository.save(cred1);

        // Try to create another with same credential ID
        Credential cred2 = new Credential(
            "duplicate-id",  // Same credential ID
            "uh-2",
            "user2",
            "User Two",
            new byte[]{2},
            "00000000-0000-0000-0000-000000000000"
        );

        // This should throw an exception due to unique constraint
        assertThrows(Exception.class, () -> {
            credentialRepository.save(cred2);
            credentialRepository.flush(); // Force database operation
        });
    }

    @Test
    void testFindAllCredentials() {
        for (int i = 1; i <= 5; i++) {
            Credential cred = new Credential(
                "cred-" + i,
                "uh-" + i,
                "user" + i,
                "User " + i,
                new byte[]{(byte) i},
                "00000000-0000-0000-0000-000000000000"
            );
            credentialRepository.save(cred);
        }

        List<Credential> all = credentialRepository.findAll();
        assertEquals(5, all.size());
    }

    @Test
    void testDeleteAllForUser() {
        // Create multiple credentials for same user
        for (int i = 1; i <= 3; i++) {
            Credential cred = new Credential(
                "multi-cred-" + i,
                "shared-uh",
                "multiuser",
                "Multi User",
                new byte[]{(byte) (20 + i)},
                "00000000-0000-0000-0000-000000000000"
            );
            credentialRepository.save(cred);
        }

        List<Credential> userCreds = credentialRepository.findByUsername("multiuser");
        assertEquals(3, userCreds.size());

        credentialRepository.deleteAll(userCreds);

        List<Credential> afterDelete = credentialRepository.findByUsername("multiuser");
        assertEquals(0, afterDelete.size());
    }
}
