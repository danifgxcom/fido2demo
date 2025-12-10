package com.example.fido2demo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Service for looking up FIDO2 device metadata by AAGUID
 * Integrates with FIDO Alliance Metadata Service (MDS) and maintains fallback list
 */
@Service
public class AaguidMetadataService {

    private static final Logger logger = LoggerFactory.getLogger(AaguidMetadataService.class);

    private final Map<String, DeviceMetadata> knownDevices = new HashMap<>();
    private final FidoMdsService fidoMdsService;

    public AaguidMetadataService(FidoMdsService fidoMdsService) {
        this.fidoMdsService = fidoMdsService;
        initializeKnownDevices();
    }

    /**
     * Look up device metadata by AAGUID
     * First checks FIDO MDS, then falls back to local database
     * @param aaguid The AAGUID as a hex string (with or without dashes)
     * @return DeviceMetadata if found, empty otherwise
     */
    public Optional<DeviceMetadata> getDeviceMetadata(String aaguid) {
        if (aaguid == null || aaguid.isEmpty()) {
            return Optional.empty();
        }

        // Normalize AAGUID (remove dashes, lowercase)
        String normalizedAaguid = aaguid.replace("-", "").toLowerCase();

        // Try FIDO MDS first
        Optional<FidoMdsService.MetadataEntry> mdsEntry = fidoMdsService.getMetadata(normalizedAaguid);
        if (mdsEntry.isPresent()) {
            FidoMdsService.MetadataEntry entry = mdsEntry.get();
            DeviceMetadata metadata = new DeviceMetadata(
                normalizedAaguid,
                entry.getDescription(),
                extractVendor(entry.getDescription()),
                extractModel(entry.getDescription()),
                entry.getCertificationStatus() + " (FIDO MDS)"
            );
            metadata.setCertified(entry.isCertified());
            metadata.setIcon(entry.getIcon());
            return Optional.of(metadata);
        }

        // Fallback to local database
        return Optional.ofNullable(knownDevices.get(normalizedAaguid));
    }

    /**
     * Extract vendor name from description
     */
    private String extractVendor(String description) {
        if (description == null) return "Unknown";
        String[] parts = description.split(" ");
        return parts.length > 0 ? parts[0] : "Unknown";
    }

    /**
     * Extract model name from description
     */
    private String extractModel(String description) {
        if (description == null) return "Unknown";
        String[] parts = description.split(" ", 2);
        return parts.length > 1 ? parts[1] : description;
    }

    /**
     * Check if FIDO MDS is loaded and available
     */
    public boolean isMdsAvailable() {
        return fidoMdsService.isMetadataLoaded();
    }

    /**
     * Get count of devices in MDS
     */
    public int getMdsDeviceCount() {
        return fidoMdsService.getMetadataCount();
    }

    /**
     * Initialize database of known FIDO2 devices
     * Source: https://github.com/passkeydeveloper/passkey-authenticator-aaguids
     */
    private void initializeKnownDevices() {
        // Google Titan Security Keys
        addDevice("0bb43545-fd2c-4185-87dd-feb0b2916ace",
            "Google Titan Security Key", "Google", "Titan Security Key",
            "Google's FIDO2 security key for two-factor authentication");

        addDevice("ea9b8d66-4d01-1d21-3ce4-b6b48cb575d4",
            "Google Titan Security Key v2", "Google", "Titan Security Key v2",
            "Second generation Google Titan Security Key");

        // YubiKey Series
        addDevice("2fc0579f-8113-47ea-b116-bb5a8db9202a",
            "YubiKey 5 Series", "Yubico", "YubiKey 5",
            "YubiKey 5 series with FIDO2 support");

        addDevice("b92c3f9a-c014-4056-887f-140a2501163b",
            "YubiKey 5 NFC", "Yubico", "YubiKey 5 NFC",
            "YubiKey 5 with NFC capability");

        addDevice("73bb0cd4-e502-49b8-9c6f-b59445bf720b",
            "YubiKey 5Ci", "Yubico", "YubiKey 5Ci",
            "YubiKey with USB-C and Lightning connectors");

        addDevice("c5ef55ff-ad9a-4b9f-b580-adebafe026d0",
            "YubiKey 5C", "Yubico", "YubiKey 5C",
            "YubiKey with USB-C connector");

        addDevice("ee882879-721c-4913-9775-3dfcce97072a",
            "YubiKey 5C NFC", "Yubico", "YubiKey 5C NFC",
            "YubiKey with USB-C and NFC");

        // Windows Hello
        addDevice("08987058-cadc-4b81-b6e1-30de50dcbe96",
            "Windows Hello", "Microsoft", "Windows Hello",
            "Microsoft Windows Hello biometric authentication");

        addDevice("9ddd1817-af5a-4672-a2b9-3e3dd95000a9",
            "Windows Hello Hardware", "Microsoft", "Windows Hello",
            "Windows Hello with hardware security");

        // Apple Touch ID / Face ID
        addDevice("dd4ec289-e01d-41c9-bb89-70fa845d4bf2",
            "Apple Touch ID / Face ID", "Apple", "Secure Enclave",
            "Apple's platform authenticator (Touch ID/Face ID)");

        addDevice("00000000-0000-0000-0000-000000000000",
            "iCloud Keychain", "Apple", "iCloud Keychain",
            "Apple iCloud Keychain synced passkeys");

        // Android Platform
        addDevice("bada5566-a7aa-401f-bd96-45619a55120d",
            "Android Platform Authenticator", "Google", "Android",
            "Android's built-in FIDO2 authenticator");

        // Feitian
        addDevice("12ded745-4bed-47d4-abaa-e713f51d6393",
            "Feitian BioPass", "Feitian", "BioPass",
            "Feitian BioPass FIDO2 Key");

        addDevice("77010bd7-212a-4fc9-b236-d2ca5e9d4084",
            "Feitian ePass FIDO", "Feitian", "ePass FIDO",
            "Feitian ePass FIDO security key");

        // SoloKeys
        addDevice("8876631b-d4a0-427f-5773-0ec71c9e0279",
            "SoloKeys", "SoloKeys", "Solo",
            "Open source FIDO2 security key");

        // Nitrokey
        addDevice("a4e9fc6d-4cbe-4758-b8ba-37598bb5bbaa",
            "Nitrokey FIDO2", "Nitrokey", "Nitrokey FIDO2",
            "Nitrokey FIDO2 security key");

        // OnlyKey
        addDevice("5d629ff1-e824-4c0b-817b-fa4c6aa4b6ab",
            "OnlyKey", "CryptoTrust", "OnlyKey",
            "OnlyKey FIDO2 hardware password manager");

        // Chrome/Edge Virtual Authenticator (for testing)
        addDevice("00000000-0000-0000-0000-000000000001",
            "Chrome Virtual Authenticator", "Chrome", "Virtual",
            "Chrome DevTools Virtual Authenticator for testing");

        // Fallback for all-zeros (sometimes used in testing)
        addDevice("00000000-0000-0000-0000-000000000000",
            "Virtual/Test Authenticator", "Testing", "Virtual",
            "Virtual or test authenticator");
    }

    private void addDevice(String aaguid, String name, String vendor, String model, String description) {
        String normalizedAaguid = aaguid.replace("-", "").toLowerCase();
        knownDevices.put(normalizedAaguid, new DeviceMetadata(aaguid, name, vendor, model, description));
    }

    /**
     * Device metadata information
     */
    public static class DeviceMetadata {
        private final String aaguid;
        private final String name;
        private final String vendor;
        private final String model;
        private final String description;
        private boolean certified;
        private String icon;

        public DeviceMetadata(String aaguid, String name, String vendor, String model, String description) {
            this.aaguid = aaguid;
            this.name = name;
            this.vendor = vendor;
            this.model = model;
            this.description = description;
            this.certified = false;
            this.icon = null;
        }

        public String getAaguid() { return aaguid; }
        public String getName() { return name; }
        public String getVendor() { return vendor; }
        public String getModel() { return model; }
        public String getDescription() { return description; }
        public boolean isCertified() { return certified; }
        public String getIcon() { return icon; }

        public void setCertified(boolean certified) { this.certified = certified; }
        public void setIcon(String icon) { this.icon = icon; }

        @Override
        public String toString() {
            return String.format("%s (%s)%s", name, vendor, certified ? " [FIDO Certified]" : "");
        }
    }
}
