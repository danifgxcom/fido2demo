package com.example.fido2demo.service;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.repository.CredentialRepository;
import com.example.fido2demo.util.AttestationObjectParser;
import com.example.fido2demo.util.AttestationVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;
import com.yubico.webauthn.exception.AssertionFailedException;
import com.yubico.webauthn.exception.RegistrationFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WebAuthnService {
    
    private static final Logger logger = LoggerFactory.getLogger(WebAuthnService.class);
    
    private final CredentialRepository credentialRepository;

    private final AaguidMetadataService aaguidMetadataService;

    private final RelyingParty relyingParty;
    private final SecureRandom random = new SecureRandom();
    
    private final Map<String, PublicKeyCredentialCreationOptions> pendingRegistrations = new HashMap<>();
    private final Map<String, AssertionRequest> pendingAuthentications = new HashMap<>();
    
    public WebAuthnService(CredentialRepository credentialRepository, AaguidMetadataService aaguidMetadataService) {
        this.credentialRepository = credentialRepository;
        this.aaguidMetadataService = aaguidMetadataService;
        this.relyingParty = RelyingParty.builder()
            .identity(RelyingPartyIdentity.builder()
                .id("localhost")
                .name("FIDO2 Demo")
                .build())
            .credentialRepository(new WebAuthnCredentialRepository())
            .allowOriginPort(true)
            .allowOriginSubdomain(true)
            .build();
    }
    
    public static class RegistrationStartResponse {
        private final PublicKeyCredentialCreationOptions publicKey;
        private final String sessionId;

        public RegistrationStartResponse(PublicKeyCredentialCreationOptions publicKey, String sessionId) {
            this.publicKey = publicKey;
            this.sessionId = sessionId;
        }

        public PublicKeyCredentialCreationOptions getPublicKey() { return publicKey; }
        public String getSessionId() { return sessionId; }
    }

    public RegistrationStartResponse startRegistration(String username, String displayName,
                                                               boolean requireResidentKey) {

        logger.info("Starting registration for user: {}", username);

        byte[] userHandle = generateUserHandle(username);

        UserIdentity user = UserIdentity.builder()
            .name(username)
            .displayName(displayName)
            .id(new ByteArray(userHandle))
            .build();

        StartRegistrationOptions.StartRegistrationOptionsBuilder builder = StartRegistrationOptions.builder()
            .user(user)
            .authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                .userVerification(UserVerificationRequirement.REQUIRED)
                .residentKey(requireResidentKey ? ResidentKeyRequirement.REQUIRED : ResidentKeyRequirement.DISCOURAGED)
                .build())
            // Request credProps extension to get actual RK status from authenticator
            .extensions(RegistrationExtensionInputs.builder()
                .credProps()
                .build());

        StartRegistrationOptions startRegistrationOptions = builder.build();
        PublicKeyCredentialCreationOptions request = relyingParty.startRegistration(startRegistrationOptions);

        String sessionId = generateSessionId();
        pendingRegistrations.put(sessionId, request);

        logger.info("Registration started for user: {} with session: {}", username, sessionId);
        return new RegistrationStartResponse(request, sessionId);
    }
    
    public RegistrationResult finishRegistration(String sessionId, String credentialJson) {
        PublicKeyCredentialCreationOptions request = pendingRegistrations.remove(sessionId);
        if (request == null) {
            throw new RuntimeException("No pending registration found for session: " + sessionId);
        }
        
        try {
            PublicKeyCredential<AuthenticatorAttestationResponse, ClientRegistrationExtensionOutputs> credential =
                PublicKeyCredential.parseRegistrationResponseJson(credentialJson);
            
            FinishRegistrationOptions finishRegistrationOptions = FinishRegistrationOptions.builder()
                .request(request)
                .response(credential)
                .build();
            
            RegistrationResult result = relyingParty.finishRegistration(finishRegistrationOptions);
            
            // RegistrationResult doesn't have isSuccess() method in this version
            saveCredential(request, credential, result);
            logger.info("Registration successful for session: {}", sessionId);
            
            return result;
            
        } catch (RegistrationFailedException e) {
            logger.error("Registration failed for session {}: {}", sessionId, e.getMessage());
            throw new RuntimeException("Registration failed: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error processing registration for session {}: {}", sessionId, e.getMessage());
            throw new RuntimeException("Error processing registration: " + e.getMessage(), e);
        }
    }
    
    private void saveCredential(PublicKeyCredentialCreationOptions request,
                               PublicKeyCredential<AuthenticatorAttestationResponse, ClientRegistrationExtensionOutputs> credential,
                               RegistrationResult result) {

        byte[] attestationObjectBytes = credential.getResponse().getAttestationObject().getBytes();

        // Parse AAGUID from attestation object
        String aaguid = AttestationObjectParser.parseAaguid(attestationObjectBytes);
        logger.info("Parsed AAGUID: {}", aaguid);

        // Parse attestation format
        String attestationType = AttestationObjectParser.parseAttestationFormat(attestationObjectBytes);
        logger.info("Attestation format: {}", attestationType);

        // Verify attestation
        AttestationVerifier.AttestationInfo attestationInfo =
            AttestationVerifier.verifyAttestation(attestationObjectBytes);
        logger.info("Attestation verified: {} - Trust path: {}",
            attestationInfo.isVerified(), attestationInfo.getTrustPath());

        // Look up device metadata
        AaguidMetadataService.DeviceMetadata deviceMetadata = aaguidMetadataService.getDeviceMetadata(aaguid)
            .orElse(null);

        Credential dbCredential = new Credential(
            credential.getId().getBase64Url(),
            request.getUser().getId().getBase64Url(),
            request.getUser().getName(),
            request.getUser().getDisplayName(),
            result.getPublicKeyCose().getBytes(),
            aaguid
        );

        dbCredential.setSignatureCount(result.getSignatureCount());
        dbCredential.setAttestationType(attestationType);
        dbCredential.setAttestationObject(attestationObjectBytes);

        // Set attestation verification info
        dbCredential.setAttestationVerified(attestationInfo.isVerified());
        dbCredential.setAttestationTrustPath(attestationInfo.getTrustPath());
        try {
            // Save additional attestation info as JSON
            ObjectMapper mapper = new ObjectMapper();
            String detailsJson = mapper.writeValueAsString(attestationInfo.getAdditionalInfo());
            dbCredential.setAttestationDetails(detailsJson);
        } catch (Exception e) {
            logger.warn("Failed to serialize attestation details: {}", e.getMessage());
            dbCredential.setAttestationDetails("{}");
        }

        // Set device metadata if found
        if (deviceMetadata != null) {
            dbCredential.setDeviceName(deviceMetadata.getName());
            dbCredential.setDeviceVendor(deviceMetadata.getVendor());
            dbCredential.setDeviceModel(deviceMetadata.getModel());
            logger.info("Device identified: {} by {}", deviceMetadata.getName(), deviceMetadata.getVendor());
        } else {
            dbCredential.setDeviceName("Unknown Device");
            dbCredential.setDeviceVendor("Unknown");
            dbCredential.setDeviceModel("Unknown");
            logger.warn("Unknown device with AAGUID: {}", aaguid);
        }

        // Check if this is a discoverable credential based on authenticatorSelection
        boolean isDiscoverable = request.getAuthenticatorSelection()
            .map(authSel -> authSel.getResidentKey()
                .map(rk -> rk == ResidentKeyRequirement.REQUIRED)
                .orElse(false))
            .orElse(false);

        // Process credProps extension if present to confirm actual RK status
        ClientRegistrationExtensionOutputs extensions = credential.getClientExtensionResults();
        if (extensions != null && extensions.getCredProps().isPresent()) {
            Optional<Boolean> rkOpt = extensions.getCredProps().get().getRk();
            if (rkOpt.isPresent()) {
                isDiscoverable = rkOpt.get();
                logger.info("credProps extension confirmed RK status: {}", rkOpt.get());
            }
        }
        dbCredential.setDiscoverable(isDiscoverable);

        credentialRepository.save(dbCredential);

        logger.info("Credential saved: {} for user: {} using device: {}",
            dbCredential.getCredentialId(), dbCredential.getUsername(), dbCredential.getDeviceName());
    }
    
    public static class AuthenticationStartResponse {
        private final AssertionRequest assertionRequest;
        private final String sessionId;

        public AuthenticationStartResponse(AssertionRequest assertionRequest, String sessionId) {
            this.assertionRequest = assertionRequest;
            this.sessionId = sessionId;
        }

        public AssertionRequest getAssertionRequest() { return assertionRequest; }
        public String getSessionId() { return sessionId; }
    }

    public AuthenticationStartResponse startAuthentication(String username, boolean requireUserVerification) {
        logger.info("Starting authentication for user: {}", username);

        StartAssertionOptions.StartAssertionOptionsBuilder builder = StartAssertionOptions.builder();

        if (username != null && !username.isEmpty()) {
            // Username provided - library will automatically look up credentials via CredentialRepository
            List<Credential> credentials = credentialRepository.findByUsername(username);
            if (credentials.isEmpty()) {
                throw new RuntimeException("No credentials found for user: " + username);
            }

            // Set username on builder - library will fetch allowCredentials via CredentialRepository
            builder.username(username);
        }

        if (requireUserVerification) {
            builder.userVerification(UserVerificationRequirement.REQUIRED);
        }

        AssertionRequest request = relyingParty.startAssertion(builder.build());

        String sessionId = generateSessionId();
        pendingAuthentications.put(sessionId, request);

        logger.info("Authentication started for user: {} with session: {}", username, sessionId);
        return new AuthenticationStartResponse(request, sessionId);
    }
    
    public AssertionResult finishAuthentication(String sessionId, String credentialJson) {
        AssertionRequest request = pendingAuthentications.remove(sessionId);
        if (request == null) {
            throw new RuntimeException("No pending authentication found for session: " + sessionId);
        }

        try {
            logger.info("Received credential JSON: {}", credentialJson.substring(0, Math.min(200, credentialJson.length())));
            PublicKeyCredential<AuthenticatorAssertionResponse, ClientAssertionExtensionOutputs> credential =
                PublicKeyCredential.parseAssertionResponseJson(credentialJson);
            
            FinishAssertionOptions finishAssertionOptions = FinishAssertionOptions.builder()
                .request(request)
                .response(credential)
                .build();
            
            AssertionResult result = relyingParty.finishAssertion(finishAssertionOptions);
            
            if (result.isSuccess()) {
                updateCredentialSignatureCount(credential.getId().getBase64Url(), result.getSignatureCount());
                logger.info("Authentication successful for session: {}", sessionId);
            }
            
            return result;
            
        } catch (AssertionFailedException e) {
            logger.error("Authentication failed for session {}: {}", sessionId, e.getMessage());
            throw new RuntimeException("Authentication failed: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error processing authentication for session {}: {}", sessionId, e.getMessage());
            throw new RuntimeException("Error processing authentication: " + e.getMessage(), e);
        }
    }
    
    private void updateCredentialSignatureCount(String credentialId, long signatureCount) {
        Optional<Credential> credentialOpt = credentialRepository.findByCredentialId(credentialId);
        if (credentialOpt.isPresent()) {
            Credential credential = credentialOpt.get();
            long storedCounter = credential.getSignatureCount();

            // Signature counter validation - detect cloned credentials
            if (signatureCount <= storedCounter && storedCounter > 0) {
                logger.warn("⚠️ SECURITY ALERT: Signature counter anomaly detected!");
                logger.warn("Credential ID: {}", credentialId);
                logger.warn("Stored counter: {}, Received counter: {}", storedCounter, signatureCount);
                logger.warn("This may indicate a CLONED credential!");
                logger.warn("User: {}", credential.getUsername());

                // Flag credential as suspicious
                if (!credential.isSuspiciousActivity()) {
                    credential.setSuspiciousActivity(true);
                    credential.setSuspiciousActivityDetectedAt(LocalDateTime.now());
                    logger.warn("Credential has been flagged as suspicious");
                }

                // In production, you should also:
                // - Notify the user via email/SMS
                // - Temporarily disable the credential
                // - Log to security monitoring system (SIEM)
                // - Alert security team

                // For now, we still update but credential is flagged
                logger.warn("Proceeding with authentication but credential is now flagged as suspicious");
            }

            credential.setSignatureCount(signatureCount);
            credential.setLastUsedAt(LocalDateTime.now());
            credentialRepository.save(credential);

            logger.debug("Signature counter updated: {} -> {} for credential {}",
                storedCounter, signatureCount, credentialId);
        }
    }
    
    public List<Credential> getCredentialsForUser(String username) {
        return credentialRepository.findByUsername(username);
    }
    
    public List<Credential> getAllCredentials() {
        return credentialRepository.findAll();
    }
    
    public List<Credential> getDiscoverableCredentials() {
        return credentialRepository.findByDiscoverableTrue();
    }
    
    public void deleteCredential(String credentialId) {
        credentialRepository.deleteByCredentialId(credentialId);
        logger.info("Credential deleted: {}", credentialId);
    }
    
    public void deleteAllCredentialsForUser(String username) {
        List<Credential> credentials = credentialRepository.findByUsername(username);
        credentialRepository.deleteAll(credentials);
        logger.info("All credentials deleted for user: {}", username);
    }

    public void deleteAllCredentials() {
        credentialRepository.deleteAll();
        logger.info("All credentials have been deleted.");
    }
    
    private byte[] generateUserHandle(String username) {
        // Generate a consistent userHandle based on username
        // This ensures the same username always gets the same userHandle
        return (username + "-user-handle").getBytes(StandardCharsets.UTF_8);
    }
    
    private String generateSessionId() {
        byte[] sessionId = new byte[16];
        random.nextBytes(sessionId);
        return Base64.getEncoder().encodeToString(sessionId);
    }
    
    // Inner class implementing CredentialRepository for WebAuthn
    private class WebAuthnCredentialRepository implements com.yubico.webauthn.CredentialRepository {
        
        @Override
        public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
            List<Credential> credentials = WebAuthnService.this.credentialRepository.findByUsername(username);
            return credentials.stream()
                .map(cred -> {
                    PublicKeyCredentialDescriptor.PublicKeyCredentialDescriptorBuilder descriptorBuilder =
                        PublicKeyCredentialDescriptor.builder()
                            .id(new ByteArray(Base64.getUrlDecoder().decode(cred.getCredentialId())))
                            .type(PublicKeyCredentialType.PUBLIC_KEY);

                    return descriptorBuilder.build();
                })
                .collect(Collectors.toSet());
        }
        
        @Override
        public Optional<ByteArray> getUserHandleForUsername(String username) {
            List<Credential> credentials = WebAuthnService.this.credentialRepository.findByUsername(username);
            if (!credentials.isEmpty()) {
                return Optional.of(new ByteArray(Base64.getUrlDecoder().decode(credentials.get(0).getUserHandle())));
            }
            return Optional.empty();
        }
        
        @Override
        public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
            List<Credential> credentials = WebAuthnService.this.credentialRepository
                .findByUserHandle(userHandle.getBase64Url());
            if (!credentials.isEmpty()) {
                return Optional.of(credentials.get(0).getUsername());
            }
            return Optional.empty();
        }
        
        @Override
        public Optional<RegisteredCredential> lookup(ByteArray credentialId, ByteArray userHandle) {
            Optional<Credential> credentialOpt = WebAuthnService.this.credentialRepository
                .findByCredentialId(credentialId.getBase64Url());
            
            if (credentialOpt.isPresent()) {
                Credential credential = credentialOpt.get();
                if (credential.getUserHandle().equals(userHandle.getBase64Url())) {
                    return Optional.of(RegisteredCredential.builder()
                        .credentialId(credentialId)
                        .userHandle(userHandle)
                        .publicKeyCose(new ByteArray(credential.getPublicKey()))
                        .signatureCount(credential.getSignatureCount())
                        .build());
                }
            }
            return Optional.empty();
        }
        
        @Override
        public Set<RegisteredCredential> lookupAll(ByteArray credentialId) {
            Optional<Credential> credentialOpt = WebAuthnService.this.credentialRepository
                .findByCredentialId(credentialId.getBase64Url());
            
            if (credentialOpt.isPresent()) {
                Credential credential = credentialOpt.get();
                RegisteredCredential registeredCredential = RegisteredCredential.builder()
                    .credentialId(credentialId)
                    .userHandle(new ByteArray(Base64.getUrlDecoder().decode(credential.getUserHandle())))
                    .publicKeyCose(new ByteArray(credential.getPublicKey()))
                    .signatureCount(credential.getSignatureCount())
                    .build();
                return Set.of(registeredCredential);
            }
            return Set.of();
        }
    }
}