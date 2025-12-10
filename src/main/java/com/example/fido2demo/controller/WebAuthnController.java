package com.example.fido2demo.controller;

import com.example.fido2demo.model.Credential;
import com.example.fido2demo.service.WebAuthnService;
import com.fasterxml.jackson.databind.JsonNode;
import com.yubico.webauthn.AssertionResult;
import com.yubico.webauthn.RegistrationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/webauthn")
@CrossOrigin(origins = "*", allowedHeaders = "*", methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.DELETE, RequestMethod.OPTIONS})
@Validated
public class WebAuthnController {
    
    private static final Logger logger = LoggerFactory.getLogger(WebAuthnController.class);
    
    private final WebAuthnService webAuthnService;

    @Autowired
    public WebAuthnController(WebAuthnService webAuthnService) {
        this.webAuthnService = webAuthnService;
    }
    
    @PostMapping({"/register/begin", "/register/start"})
    public ResponseEntity<?> beginRegistration(@Valid @RequestBody RegistrationRequest request) {
        try {
            logger.info("Begin registration request for user: {}", request.getUsername());

            WebAuthnService.RegistrationStartResponse startResponse = webAuthnService.startRegistration(
                request.getUsername(),
                request.getDisplayName(),
                request.isRequireResidentKey()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("publicKey", startResponse.getPublicKey());
            response.put("sessionId", startResponse.getSessionId());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error beginning registration: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/register/finish")
    public ResponseEntity<?> finishRegistration(@RequestBody FinishRegistrationRequest request) {
        try {
            logger.info("Finish registration request for session: {}", request.getSessionId());
            
            String credentialJson = getCredentialJson(request.getCredential());
            
            RegistrationResult result = webAuthnService.finishRegistration(
                request.getSessionId(),
                credentialJson
            );
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true); // If we reach here, registration was successful
            response.put("message", "Registration completed successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error finishing registration: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Error processing registration: " + e.getMessage()));
        }
    }
    
    @PostMapping({"/authenticate/begin", "/authenticate/start"})
    public ResponseEntity<?> beginAuthentication(@RequestBody AuthenticationRequest request) {
        try {
            logger.info("Begin authentication request for user: {}", request.getUsername());

            WebAuthnService.AuthenticationStartResponse startResponse = webAuthnService.startAuthentication(
                request.getUsername(),
                request.isRequireUserVerification()
            );

            Map<String, Object> response = new HashMap<>();
            response.put("publicKey", startResponse.getAssertionRequest().getPublicKeyCredentialRequestOptions());
            response.put("sessionId", startResponse.getSessionId());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error beginning authentication: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/authenticate/finish")
    public ResponseEntity<?> finishAuthentication(@RequestBody FinishAuthenticationRequest request) {
        try {
            logger.info("Finish authentication request for session: {}", request.getSessionId());
            
            String credentialJson = getCredentialJson(request.getCredential());
            
            AssertionResult result = webAuthnService.finishAuthentication(
                request.getSessionId(),
                credentialJson
            );
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", result.isSuccess());
            if (result.isSuccess()) {
                response.put("username", result.getUsername());
                response.put("userHandle", result.getUserHandle().getBase64Url());
            }
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error finishing authentication: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Error processing authentication: " + e.getMessage()));
        }
    }

    private String getCredentialJson(JsonNode credentialNode) {
        if (credentialNode.isTextual()) {
            return credentialNode.asText();
        } else {
            return credentialNode.toString();
        }
    }
    
    @GetMapping("/credentials")
    public ResponseEntity<List<Credential>> getAllCredentials() {
        try {
            List<Credential> credentials = webAuthnService.getAllCredentials();
            return ResponseEntity.ok(credentials);
        } catch (Exception e) {
            logger.error("Error getting credentials: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/credentials/user/{username}")
    public ResponseEntity<List<Credential>> getCredentialsForUser(@PathVariable String username) {
        try {
            List<Credential> credentials = webAuthnService.getCredentialsForUser(username);
            return ResponseEntity.ok(credentials);
        } catch (Exception e) {
            logger.error("Error getting credentials for user {}: {}", username, e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/credentials/discoverable")
    public ResponseEntity<List<Credential>> getDiscoverableCredentials() {
        try {
            List<Credential> credentials = webAuthnService.getDiscoverableCredentials();
            return ResponseEntity.ok(credentials);
        } catch (Exception e) {
            logger.error("Error getting discoverable credentials: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @DeleteMapping("/credentials/{credentialId}")
    public ResponseEntity<?> deleteCredential(@PathVariable String credentialId) {
        try {
            webAuthnService.deleteCredential(credentialId);
            return ResponseEntity.ok(Map.of("message", "Credential deleted successfully"));
        } catch (Exception e) {
            logger.error("Error deleting credential {}: {}", credentialId, e.getMessage());
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    @DeleteMapping("/credentials/user/{username}")
    public ResponseEntity<?> deleteAllCredentialsForUser(@PathVariable String username) {
        try {
            webAuthnService.deleteAllCredentialsForUser(username);
            return ResponseEntity.ok(Map.of("message", "All credentials deleted for user"));
        } catch (Exception e) {
            logger.error("Error deleting credentials for user {}: {}", username, e.getMessage());
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/credentials/all")
    public ResponseEntity<?> deleteAllCredentials() {
        try {
            webAuthnService.deleteAllCredentials();
            return ResponseEntity.ok(Map.of("message", "All credentials deleted"));
        } catch (Exception e) {
            logger.error("Error deleting all credentials: {}", e.getMessage());
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    // Request DTOs
    public static class RegistrationRequest {
        @NotBlank(message = "Username is required")
        private String username;

        private String displayName;
        private boolean requireResidentKey;

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }

        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }

        public boolean isRequireResidentKey() { return requireResidentKey; }
        public void setRequireResidentKey(boolean requireResidentKey) { this.requireResidentKey = requireResidentKey; }
    }
    
    public static class FinishRegistrationRequest {
        private String sessionId;
        private JsonNode credential;
        
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        
        public JsonNode getCredential() { return credential; }
        public void setCredential(JsonNode credential) { this.credential = credential; }
    }
    
    public static class AuthenticationRequest {
        private String username;
        private boolean requireUserVerification;
        
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        
        public boolean isRequireUserVerification() { return requireUserVerification; }
        public void setRequireUserVerification(boolean requireUserVerification) { this.requireUserVerification = requireUserVerification; }
    }
    
    public static class FinishAuthenticationRequest {
        private String sessionId;
        private JsonNode credential;
        
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        
        public JsonNode getCredential() { return credential; }
        public void setCredential(JsonNode credential) { this.credential = credential; }
    }
}