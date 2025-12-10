package com.example.fido2demo.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AttestationObjectParserTest {

    private final ObjectMapper cborMapper = new ObjectMapper(new CBORFactory());

    @Test
    void testParseAaguid_ValidAttestationObject() throws IOException {
        // Create a mock attestation object with known AAGUID
        byte[] aaguid = uuidToBytes(UUID.fromString("00000000-0000-0000-0000-000000000000"));
        byte[] attestationObject = createMockAttestationObject(aaguid);

        String result = AttestationObjectParser.parseAaguid(attestationObject);

        assertEquals("00000000-0000-0000-0000-000000000000", result);
    }

    @Test
    void testParseAaguid_GoogleTitanAaguid() throws IOException {
        // Google Titan AAGUID
        byte[] aaguid = uuidToBytes(UUID.fromString("0bb43545-fd2c-4185-87dd-feb0b2916ace"));
        byte[] attestationObject = createMockAttestationObject(aaguid);

        String result = AttestationObjectParser.parseAaguid(attestationObject);

        assertEquals("0bb43545-fd2c-4185-87dd-feb0b2916ace", result);
    }

    @Test
    void testParseAaguid_InvalidData() {
        byte[] invalidData = new byte[]{1, 2, 3, 4};

        String result = AttestationObjectParser.parseAaguid(invalidData);

        // Should return default zero AAGUID on error
        assertEquals("00000000-0000-0000-0000-000000000000", result);
    }

    @Test
    void testParseAaguid_NullInput() {
        String result = AttestationObjectParser.parseAaguid(null);

        // Should handle null gracefully
        assertEquals("00000000-0000-0000-0000-000000000000", result);
    }

    @Test
    void testParseAttestationFormat_None() throws IOException {
        byte[] attestationObject = createMockAttestationObjectWithFormat("none");

        String result = AttestationObjectParser.parseAttestationFormat(attestationObject);

        assertEquals("none", result);
    }

    @Test
    void testParseAttestationFormat_Packed() throws IOException {
        byte[] attestationObject = createMockAttestationObjectWithFormat("packed");

        String result = AttestationObjectParser.parseAttestationFormat(attestationObject);

        assertEquals("packed", result);
    }

    @Test
    void testParseAttestationFormat_FidoU2F() throws IOException {
        byte[] attestationObject = createMockAttestationObjectWithFormat("fido-u2f");

        String result = AttestationObjectParser.parseAttestationFormat(attestationObject);

        assertEquals("fido-u2f", result);
    }

    @Test
    void testParseAttestationFormat_Apple() throws IOException {
        byte[] attestationObject = createMockAttestationObjectWithFormat("apple");

        String result = AttestationObjectParser.parseAttestationFormat(attestationObject);

        assertEquals("apple", result);
    }

    @Test
    void testParseAttestationFormat_InvalidData() {
        byte[] invalidData = new byte[]{1, 2, 3};

        String result = AttestationObjectParser.parseAttestationFormat(invalidData);

        assertEquals("unknown", result);
    }

    @Test
    void testParseAttestationFormat_NullInput() {
        String result = AttestationObjectParser.parseAttestationFormat(null);

        assertEquals("unknown", result);
    }

    // Helper methods to create mock attestation objects

    private byte[] createMockAttestationObject(byte[] aaguid) throws IOException {
        // Create authData (simplified - only need 53+ bytes with AAGUID at position 37-52)
        byte[] authData = new byte[53];
        // RP ID hash (32 bytes)
        for (int i = 0; i < 32; i++) authData[i] = 0;
        // Flags (1 byte) - set AT flag (bit 6) to indicate attested credential data
        authData[32] = (byte) 0x41; // 0100 0001 - UP and AT flags
        // Signature counter (4 bytes)
        authData[33] = 0; authData[34] = 0; authData[35] = 0; authData[36] = 0;
        // AAGUID (16 bytes at position 37-52)
        System.arraycopy(aaguid, 0, authData, 37, 16);

        // Create attestation object
        ObjectNode attObj = cborMapper.createObjectNode();
        attObj.put("fmt", "none");
        attObj.put("authData", authData);
        attObj.putObject("attStmt"); // Empty attestation statement

        return cborMapper.writeValueAsBytes(attObj);
    }

    private byte[] createMockAttestationObjectWithFormat(String format) throws IOException {
        byte[] authData = new byte[53];
        byte[] aaguid = uuidToBytes(UUID.fromString("00000000-0000-0000-0000-000000000000"));

        for (int i = 0; i < 32; i++) authData[i] = 0;
        authData[32] = (byte) 0x41;
        authData[33] = 0; authData[34] = 0; authData[35] = 0; authData[36] = 0;
        System.arraycopy(aaguid, 0, authData, 37, 16);

        ObjectNode attObj = cborMapper.createObjectNode();
        attObj.put("fmt", format);
        attObj.put("authData", authData);
        attObj.putObject("attStmt");

        return cborMapper.writeValueAsBytes(attObj);
    }

    private byte[] uuidToBytes(UUID uuid) {
        byte[] bytes = new byte[16];
        long msb = uuid.getMostSignificantBits();
        long lsb = uuid.getLeastSignificantBits();

        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) (msb >>> (8 * (7 - i)));
        }
        for (int i = 8; i < 16; i++) {
            bytes[i] = (byte) (lsb >>> (8 * (15 - i)));
        }

        return bytes;
    }
}
