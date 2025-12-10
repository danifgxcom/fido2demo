package com.example.fido2demo.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class AttestationVerifierTest {

    private final ObjectMapper cborMapper = new ObjectMapper(new CBORFactory());

    @Test
    void testVerifyAttestation_None() throws IOException {
        byte[] attestationObject = createAttestationObject("none", false);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("none", result.getFormat());
        assertTrue(result.isVerified());
        assertEquals("Self-attestation", result.getTrustPath());
        assertTrue(result.getCertificates().isEmpty());
        assertNotNull(result.getAdditionalInfo());
    }

    @Test
    void testVerifyAttestation_PackedSelfAttestation() throws IOException {
        byte[] attestationObject = createAttestationObject("packed", false);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("packed", result.getFormat());
        assertTrue(result.isVerified());
        assertEquals("Self-attestation", result.getTrustPath());
    }

    @Test
    void testVerifyAttestation_PackedWithCertificate() throws IOException {
        byte[] attestationObject = createAttestationObject("packed", true);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("packed", result.getFormat());
        assertTrue(result.isVerified());
        assertEquals("Full attestation with certificate", result.getTrustPath());
        // Note: In real scenario, certificates would be parsed
    }

    @Test
    void testVerifyAttestation_FidoU2F() throws IOException {
        byte[] attestationObject = createAttestationObject("fido-u2f", true);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("fido-u2f", result.getFormat());
        assertTrue(result.isVerified());
        assertEquals("FIDO U2F attestation", result.getTrustPath());
    }

    @Test
    void testVerifyAttestation_AndroidSafetyNet() throws IOException {
        byte[] attestationObject = createAttestationObject("android-safetynet", false);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("android-safetynet", result.getFormat());
        assertTrue(result.isVerified());
        assertTrue(result.getTrustPath().contains("Android SafetyNet"));
    }

    @Test
    void testVerifyAttestation_Apple() throws IOException {
        byte[] attestationObject = createAttestationObject("apple", true);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("apple", result.getFormat());
        assertTrue(result.isVerified());
        assertEquals("Apple attestation", result.getTrustPath());
    }

    @Test
    void testVerifyAttestation_UnknownFormat() throws IOException {
        byte[] attestationObject = createAttestationObject("unknown-format", false);

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(attestationObject);

        assertEquals("unknown-format", result.getFormat());
        assertFalse(result.isVerified());
        assertEquals("Unknown format", result.getTrustPath());
    }

    @Test
    void testVerifyAttestation_InvalidData() {
        byte[] invalidData = new byte[]{1, 2, 3};

        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(invalidData);

        assertEquals("unknown", result.getFormat());
        assertFalse(result.isVerified());
        // Can be either "Invalid structure" or "Parse error" depending on parsing stage
        assertTrue(result.getTrustPath().equals("Invalid structure") ||
                   result.getTrustPath().equals("Parse error"));
    }

    @Test
    void testVerifyAttestation_NullInput() {
        AttestationVerifier.AttestationInfo result =
            AttestationVerifier.verifyAttestation(null);

        assertEquals("unknown", result.getFormat());
        assertFalse(result.isVerified());
    }

    @Test
    void testGetAttestationDescription() {
        assertEquals("No Attestation - Basic self-attestation",
            AttestationVerifier.getAttestationDescription("none"));
        assertEquals("Packed - FIDO2 standard attestation",
            AttestationVerifier.getAttestationDescription("packed"));
        assertEquals("FIDO U2F - Legacy FIDO standard",
            AttestationVerifier.getAttestationDescription("fido-u2f"));
        assertEquals("Android SafetyNet - Google Play Services",
            AttestationVerifier.getAttestationDescription("android-safetynet"));
        assertEquals("Apple - iOS/macOS platform attestation",
            AttestationVerifier.getAttestationDescription("apple"));
        assertEquals("Unknown attestation format",
            AttestationVerifier.getAttestationDescription("unknown"));
    }

    @Test
    void testGetSecurityLevel() {
        // Verified formats
        assertEquals("⚠️ Basic",
            AttestationVerifier.getSecurityLevel("none", true));
        assertEquals("✅ High",
            AttestationVerifier.getSecurityLevel("packed", true));
        assertEquals("✅ High",
            AttestationVerifier.getSecurityLevel("fido-u2f", true));
        assertEquals("✅ High",
            AttestationVerifier.getSecurityLevel("apple", true));
        assertEquals("✅ High",
            AttestationVerifier.getSecurityLevel("android-safetynet", true));

        // Not verified
        assertEquals("❌ Not Verified",
            AttestationVerifier.getSecurityLevel("packed", false));
        assertEquals("❌ Not Verified",
            AttestationVerifier.getSecurityLevel("none", false));

        // Unknown format
        assertEquals("❓ Unknown",
            AttestationVerifier.getSecurityLevel("unknown", true));
    }

    @Test
    void testAttestationInfo_GettersAndConstructor() {
        AttestationVerifier.AttestationInfo info =
            new AttestationVerifier.AttestationInfo(
                "packed",
                true,
                "Full attestation",
                java.util.Arrays.asList("cert1", "cert2"),
                java.util.Map.of("key", "value")
            );

        assertEquals("packed", info.getFormat());
        assertTrue(info.isVerified());
        assertEquals("Full attestation", info.getTrustPath());
        assertEquals(2, info.getCertificates().size());
        assertEquals("value", info.getAdditionalInfo().get("key"));
    }

    // Helper method to create mock attestation objects
    private byte[] createAttestationObject(String format, boolean includeCertificates)
            throws IOException {
        ObjectNode attObj = cborMapper.createObjectNode();
        attObj.put("fmt", format);

        // Create minimal authData (32 bytes RP hash + 1 byte flags + 4 bytes counter)
        byte[] authData = new byte[37];
        attObj.put("authData", authData);

        // Create attestation statement
        ObjectNode attStmt = attObj.putObject("attStmt");

        if (includeCertificates && !format.equals("none")) {
            // Add mock certificate chain
            ArrayNode x5c = attStmt.putArray("x5c");
            // Add a minimal mock certificate (just some bytes, won't be valid)
            x5c.add(new byte[]{48, 1, 2, 3}); // DER-encoded cert would start with 0x30
        }

        return cborMapper.writeValueAsBytes(attObj);
    }
}
