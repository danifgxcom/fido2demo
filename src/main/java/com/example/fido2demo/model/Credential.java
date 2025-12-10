package com.example.fido2demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "credentials")
public class Credential {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String credentialId;
    
    @Column(nullable = false)
    private String userHandle;
    
    @Column(nullable = false)
    private String username;
    
    @Column(nullable = false)
    private String displayName;
    
    @Lob
    @Column(nullable = false)
    private byte[] publicKey;
    
    @Column(nullable = false)
    private Long signatureCount;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    private LocalDateTime lastUsedAt;
    
    @Column(nullable = false)
    private String aaguid;

    // Device metadata
    @Column
    private String deviceName;      // e.g., "Google Titan Security Key"

    @Column
    private String deviceVendor;    // e.g., "Google"

    @Column
    private String deviceModel;     // e.g., "Titan Security Key"

    @Column(nullable = false)
    private boolean discoverable;

    // Transports - stored as comma-separated string (e.g., "usb,nfc,ble")
    @Column
    private String transports;

    @Lob
    private byte[] attestationObject;

    @Column
    private String attestationType;

    // Attestation verification details
    @Column
    private boolean attestationVerified;

    @Column
    private String attestationTrustPath;

    @Column(length = 1000)
    private String attestationDetails;

    // Security flags
    @Column
    private boolean suspiciousActivity;

    @Column
    private LocalDateTime suspiciousActivityDetectedAt;

    public Credential() {}

    public Credential(String credentialId, String userHandle, String username, 
                     String displayName, byte[] publicKey, String aaguid) {
        this.credentialId = credentialId;
        this.userHandle = userHandle;
        this.username = username;
        this.displayName = displayName;
        this.publicKey = publicKey;
        this.signatureCount = 0L;
        this.createdAt = LocalDateTime.now();
        this.aaguid = aaguid;
        this.discoverable = false;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCredentialId() { return credentialId; }
    public void setCredentialId(String credentialId) { this.credentialId = credentialId; }

    public String getUserHandle() { return userHandle; }
    public void setUserHandle(String userHandle) { this.userHandle = userHandle; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public byte[] getPublicKey() { return publicKey; }
    public void setPublicKey(byte[] publicKey) { this.publicKey = publicKey; }

    public Long getSignatureCount() { return signatureCount; }
    public void setSignatureCount(Long signatureCount) { this.signatureCount = signatureCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(LocalDateTime lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    public String getAaguid() { return aaguid; }
    public void setAaguid(String aaguid) { this.aaguid = aaguid; }

    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }

    public String getDeviceVendor() { return deviceVendor; }
    public void setDeviceVendor(String deviceVendor) { this.deviceVendor = deviceVendor; }

    public String getDeviceModel() { return deviceModel; }
    public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }

    public boolean isDiscoverable() { return discoverable; }
    public void setDiscoverable(boolean discoverable) { this.discoverable = discoverable; }

    public String getTransports() { return transports; }
    public void setTransports(String transports) { this.transports = transports; }

    public byte[] getAttestationObject() { return attestationObject; }
    public void setAttestationObject(byte[] attestationObject) { this.attestationObject = attestationObject; }

    public String getAttestationType() { return attestationType; }
    public void setAttestationType(String attestationType) { this.attestationType = attestationType; }

    public boolean isAttestationVerified() { return attestationVerified; }
    public void setAttestationVerified(boolean attestationVerified) { this.attestationVerified = attestationVerified; }

    public String getAttestationTrustPath() { return attestationTrustPath; }
    public void setAttestationTrustPath(String attestationTrustPath) { this.attestationTrustPath = attestationTrustPath; }

    public String getAttestationDetails() { return attestationDetails; }
    public void setAttestationDetails(String attestationDetails) { this.attestationDetails = attestationDetails; }

    public boolean isSuspiciousActivity() { return suspiciousActivity; }
    public void setSuspiciousActivity(boolean suspiciousActivity) { this.suspiciousActivity = suspiciousActivity; }

    public LocalDateTime getSuspiciousActivityDetectedAt() { return suspiciousActivityDetectedAt; }
    public void setSuspiciousActivityDetectedAt(LocalDateTime suspiciousActivityDetectedAt) { this.suspiciousActivityDetectedAt = suspiciousActivityDetectedAt; }
}