package com.example.fido2demo.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AaguidMetadataServiceTest {

    private AaguidMetadataService service;

    @Mock
    private FidoMdsService mockFidoMdsService;

    @BeforeEach
    void setUp() {
        // Mock FidoMdsService to return empty by default (fallback to static list)
        when(mockFidoMdsService.getMetadata(anyString())).thenReturn(Optional.empty());
        when(mockFidoMdsService.isMetadataLoaded()).thenReturn(false);
        when(mockFidoMdsService.getMetadataCount()).thenReturn(0);

        service = new AaguidMetadataService(mockFidoMdsService);
    }

    @Test
    void testGetDeviceMetadata_GoogleTitan() {
        // Google Titan Security Key AAGUID
        String googleTitanAaguid = "0bb43545-fd2c-4185-87dd-feb0b2916ace";

        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(googleTitanAaguid);

        assertTrue(result.isPresent(), "Should find Google Titan metadata");
        assertEquals("Google Titan Security Key", result.get().getName());
        assertEquals("Google", result.get().getVendor());
        assertEquals("Titan Security Key", result.get().getModel());
    }

    @Test
    void testGetDeviceMetadata_YubiKey5() {
        // YubiKey 5 Series AAGUID
        String yubikey5Aaguid = "2fc0579f-8113-47ea-b116-bb5a8db9202a";

        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(yubikey5Aaguid);

        assertTrue(result.isPresent(), "Should find YubiKey 5 metadata");
        assertEquals("YubiKey 5 Series", result.get().getName());
        assertEquals("Yubico", result.get().getVendor());
    }

    @Test
    void testGetDeviceMetadata_VirtualAuthenticator() {
        // Virtual/Test authenticator AAGUID (all zeros)
        String virtualAaguid = "00000000-0000-0000-0000-000000000000";

        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(virtualAaguid);

        assertTrue(result.isPresent(), "Should find Virtual authenticator metadata");
        assertEquals("Virtual/Test Authenticator", result.get().getName());
        assertEquals("Testing", result.get().getVendor());
    }

    @Test
    void testGetDeviceMetadata_UnknownDevice() {
        // Unknown AAGUID
        String unknownAaguid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";

        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(unknownAaguid);

        assertFalse(result.isPresent(), "Should not find unknown device");
    }

    @Test
    void testGetDeviceMetadata_NullInput() {
        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(null);

        assertFalse(result.isPresent(), "Should handle null input gracefully");
    }

    @Test
    void testGetDeviceMetadata_EmptyString() {
        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata("");

        assertFalse(result.isPresent(), "Should handle empty string gracefully");
    }

    @Test
    void testGetDeviceMetadata_CaseInsensitive() {
        // Test with different case - should still find
        String upperCaseAaguid = "0BB43545-FD2C-4185-87DD-FEB0B2916ACE";

        Optional<AaguidMetadataService.DeviceMetadata> result =
            service.getDeviceMetadata(upperCaseAaguid);

        assertTrue(result.isPresent(), "Should find device regardless of case");
        assertEquals("Google Titan Security Key", result.get().getName());
    }

    @Test
    void testDeviceMetadata_ConstructorAndGetters() {
        AaguidMetadataService.DeviceMetadata metadata =
            new AaguidMetadataService.DeviceMetadata(
                "test-aaguid-123",
                "Test Device",
                "Test Vendor",
                "Test Model",
                "Test Description"
            );

        assertEquals("test-aaguid-123", metadata.getAaguid());
        assertEquals("Test Device", metadata.getName());
        assertEquals("Test Vendor", metadata.getVendor());
        assertEquals("Test Model", metadata.getModel());
        assertEquals("Test Description", metadata.getDescription());
    }

    @Test
    void testServiceInitialization() {
        // Just verify service initializes without errors
        assertNotNull(service);

        // Verify it has loaded some known devices from static list
        assertTrue(service.getDeviceMetadata("2fc0579f-8113-47ea-b116-bb5a8db9202a").isPresent(),
            "Service should have known devices loaded from static list");
    }
}
