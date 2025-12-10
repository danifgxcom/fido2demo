package com.example.fido2demo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for fetching and caching FIDO Alliance Metadata Service (MDS)
 * Downloads certified authenticator metadata from https://mds.fidoalliance.org/
 */
@Service
public class FidoMdsService {

    private static final Logger logger = LoggerFactory.getLogger(FidoMdsService.class);

    // FIDO Alliance MDS3 endpoint
    private static final String MDS_URL = "https://mds3.fidoalliance.org/";
    private static final String CACHE_DIR = "./data/mds-cache";
    private static final String CACHE_FILE = "mds-metadata.json";
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(30);

    private final Map<String, MetadataEntry> metadataCache = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient;

    public FidoMdsService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(DOWNLOAD_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @PostConstruct
    public void initialize() {
        logger.info("Initializing FIDO MDS Service");
        try {
            // Create cache directory
            Files.createDirectories(Paths.get(CACHE_DIR));

            // Try to load from cache first
            if (loadFromCache()) {
                logger.info("Loaded {} metadata entries from cache", metadataCache.size());
            }

            // Download fresh metadata in background
            downloadMetadataAsync();

        } catch (Exception e) {
            logger.error("Error initializing FIDO MDS Service", e);
        }
    }

    /**
     * Download metadata asynchronously to avoid blocking startup
     */
    private void downloadMetadataAsync() {
        new Thread(() -> {
            try {
                downloadAndProcessMetadata();
            } catch (Exception e) {
                logger.error("Error downloading MDS metadata", e);
            }
        }).start();
    }

    /**
     * Scheduled task to refresh metadata daily
     */
    @Scheduled(cron = "0 0 2 * * ?") // 2 AM daily
    public void refreshMetadata() {
        logger.info("Starting scheduled MDS metadata refresh");
        try {
            downloadAndProcessMetadata();
        } catch (Exception e) {
            logger.error("Error refreshing MDS metadata", e);
        }
    }

    /**
     * Download and process metadata from FIDO MDS
     */
    private void downloadAndProcessMetadata() {
        try {
            logger.info("Downloading FIDO MDS metadata from {}", MDS_URL);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(MDS_URL))
                    .timeout(DOWNLOAD_TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                String payload = extractPayloadFromJwt(response.body());
                processMetadata(payload);
                saveToCache(payload);
                logger.info("Successfully downloaded and processed {} metadata entries", metadataCache.size());
            } else {
                logger.warn("Failed to download MDS metadata. Status: {}", response.statusCode());
            }

        } catch (Exception e) {
            logger.error("Error downloading MDS metadata", e);
        }
    }

    /**
     * Extract payload from JWT (MDS returns data as JWT)
     */
    private String extractPayloadFromJwt(String jwt) {
        try {
            String[] parts = jwt.split("\\.");
            if (parts.length >= 2) {
                // Decode base64url payload
                byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
                return new String(decoded);
            }
        } catch (Exception e) {
            logger.warn("Error extracting JWT payload, using as-is", e);
        }
        return jwt;
    }

    /**
     * Process metadata JSON and populate cache
     */
    private void processMetadata(String jsonPayload) {
        try {
            JsonNode root = objectMapper.readTree(jsonPayload);
            JsonNode entries = root.get("entries");

            if (entries != null && entries.isArray()) {
                int count = 0;
                for (JsonNode entry : entries) {
                    try {
                        MetadataEntry metadata = parseEntry(entry);
                        if (metadata != null && metadata.aaguid != null) {
                            metadataCache.put(metadata.aaguid, metadata);
                            count++;
                        }
                    } catch (Exception e) {
                        logger.debug("Error parsing entry: {}", e.getMessage());
                    }
                }
                logger.info("Processed {} valid metadata entries", count);
            }

        } catch (Exception e) {
            logger.error("Error processing metadata", e);
        }
    }

    /**
     * Parse individual metadata entry
     */
    private MetadataEntry parseEntry(JsonNode entry) {
        try {
            JsonNode metadataStatement = entry.get("metadataStatement");
            if (metadataStatement == null) {
                return null;
            }

            String aaguid = metadataStatement.path("aaguid").asText(null);
            if (aaguid == null || aaguid.isEmpty()) {
                return null;
            }

            String description = metadataStatement.path("description").asText("Unknown Device");

            // Try to get authenticator version
            int authenticatorVersion = metadataStatement.path("authenticatorVersion").asInt(0);

            // Get icon if available
            String icon = metadataStatement.path("icon").asText(null);

            // Parse status reports
            JsonNode statusReports = entry.get("statusReports");
            String certificationStatus = "NOT_FIDO_CERTIFIED";
            if (statusReports != null && statusReports.isArray() && statusReports.size() > 0) {
                certificationStatus = statusReports.get(0).path("status").asText("UNKNOWN");
            }

            return new MetadataEntry(
                    aaguid,
                    description,
                    authenticatorVersion,
                    certificationStatus,
                    icon
            );

        } catch (Exception e) {
            logger.debug("Error parsing metadata entry: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Load metadata from local cache
     */
    private boolean loadFromCache() {
        try {
            Path cachePath = Paths.get(CACHE_DIR, CACHE_FILE);
            if (Files.exists(cachePath)) {
                String json = Files.readString(cachePath);
                processMetadata(json);
                return !metadataCache.isEmpty();
            }
        } catch (Exception e) {
            logger.warn("Error loading from cache", e);
        }
        return false;
    }

    /**
     * Save metadata to local cache
     */
    private void saveToCache(String jsonPayload) {
        try {
            Path cachePath = Paths.get(CACHE_DIR, CACHE_FILE);
            Files.writeString(cachePath, jsonPayload);
            logger.debug("Saved metadata to cache");
        } catch (Exception e) {
            logger.warn("Error saving to cache", e);
        }
    }

    /**
     * Get metadata for a specific AAGUID
     */
    public Optional<MetadataEntry> getMetadata(String aaguid) {
        if (aaguid == null || aaguid.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(metadataCache.get(aaguid.toLowerCase()));
    }

    /**
     * Get all cached metadata
     */
    public Map<String, MetadataEntry> getAllMetadata() {
        return new HashMap<>(metadataCache);
    }

    /**
     * Check if metadata is loaded
     */
    public boolean isMetadataLoaded() {
        return !metadataCache.isEmpty();
    }

    /**
     * Get count of loaded metadata entries
     */
    public int getMetadataCount() {
        return metadataCache.size();
    }

    /**
     * Metadata entry representing a FIDO authenticator
     */
    public static class MetadataEntry {
        private final String aaguid;
        private final String description;
        private final int authenticatorVersion;
        private final String certificationStatus;
        private final String icon;

        public MetadataEntry(String aaguid, String description, int authenticatorVersion,
                             String certificationStatus, String icon) {
            this.aaguid = aaguid;
            this.description = description;
            this.authenticatorVersion = authenticatorVersion;
            this.certificationStatus = certificationStatus;
            this.icon = icon;
        }

        public String getAaguid() {
            return aaguid;
        }

        public String getDescription() {
            return description;
        }

        public int getAuthenticatorVersion() {
            return authenticatorVersion;
        }

        public String getCertificationStatus() {
            return certificationStatus;
        }

        public String getIcon() {
            return icon;
        }

        public boolean isCertified() {
            return certificationStatus != null &&
                    (certificationStatus.contains("FIDO_CERTIFIED") ||
                     certificationStatus.contains("FIDO_CERTIFIED_L1") ||
                     certificationStatus.contains("FIDO_CERTIFIED_L2") ||
                     certificationStatus.contains("FIDO_CERTIFIED_L3"));
        }
    }
}
