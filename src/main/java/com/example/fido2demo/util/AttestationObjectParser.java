package com.example.fido2demo.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Base64;

/**
 * Utility for parsing WebAuthn attestation objects
 */
public class AttestationObjectParser {

    private static final Logger logger = LoggerFactory.getLogger(AttestationObjectParser.class);
    private static final ObjectMapper cborMapper = new ObjectMapper(new CBORFactory());

    /**
     * Parse AAGUID from attestation object
     * @param attestationObject The attestation object bytes
     * @return AAGUID as hex string with dashes (e.g., "0bb43545-fd2c-4185-87dd-feb0b2916ace")
     */
    public static String parseAaguid(byte[] attestationObject) {
        if (attestationObject == null) {
            logger.warn("Attestation object is null");
            return "00000000-0000-0000-0000-000000000000";
        }

        try {
            // Parse CBOR attestation object
            JsonNode attObj = cborMapper.readTree(attestationObject);
            if (attObj == null || attObj.get("authData") == null) {
                logger.warn("Invalid attestation object structure");
                return "00000000-0000-0000-0000-000000000000";
            }

            // Get authData from attestation object
            byte[] authData = attObj.get("authData").binaryValue();

            // AAGUID is at bytes 37-52 in authData
            // Structure:
            // 0-31: rpIdHash (32 bytes)
            // 32: flags (1 byte)
            // 33-36: signCount (4 bytes)
            // 37-52: AAGUID (16 bytes) <- We want this
            // 53-54: credentialIdLength (2 bytes)
            // 55+: credentialId + publicKey

            if (authData.length < 53) {
                logger.warn("AuthData too short to contain AAGUID");
                return "00000000-0000-0000-0000-000000000000";
            }

            // Extract AAGUID (16 bytes at position 37)
            byte[] aaguidBytes = new byte[16];
            System.arraycopy(authData, 37, aaguidBytes, 0, 16);

            // Convert to hex string with dashes (UUID format)
            return formatAaguid(aaguidBytes);

        } catch (IOException e) {
            logger.error("Failed to parse AAGUID from attestation object: {}", e.getMessage());
            return "00000000-0000-0000-0000-000000000000";
        }
    }

    /**
     * Parse attestation format from attestation object
     * @param attestationObject The attestation object bytes
     * @return Attestation format (e.g., "packed", "fido-u2f", "none")
     */
    public static String parseAttestationFormat(byte[] attestationObject) {
        if (attestationObject == null) {
            logger.warn("Attestation object is null");
            return "unknown";
        }

        try {
            JsonNode attObj = cborMapper.readTree(attestationObject);
            if (attObj == null || attObj.get("fmt") == null) {
                logger.warn("Invalid attestation object structure");
                return "unknown";
            }
            String fmt = attObj.get("fmt").asText();
            return fmt != null ? fmt : "unknown";
        } catch (IOException e) {
            logger.error("Failed to parse attestation format: {}", e.getMessage());
            return "unknown";
        }
    }

    /**
     * Format AAGUID bytes as UUID string with dashes
     * @param aaguidBytes 16 bytes of AAGUID
     * @return Formatted string like "0bb43545-fd2c-4185-87dd-feb0b2916ace"
     */
    private static String formatAaguid(byte[] aaguidBytes) {
        if (aaguidBytes.length != 16) {
            return "00000000-0000-0000-0000-000000000000";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            sb.append(String.format("%02x", aaguidBytes[i] & 0xFF));
            // Add dashes at positions 8, 12, 16, 20
            if (i == 3 || i == 5 || i == 7 || i == 9) {
                sb.append("-");
            }
        }
        return sb.toString();
    }

    /**
     * Check if attestation object contains attestation data
     * @param attestationObject The attestation object bytes
     * @return true if attestation data is present
     */
    public static boolean hasAttestation(byte[] attestationObject) {
        try {
            JsonNode attObj = cborMapper.readTree(attestationObject);
            String fmt = attObj.get("fmt").asText();
            return !"none".equals(fmt);
        } catch (IOException e) {
            return false;
        }
    }
}
