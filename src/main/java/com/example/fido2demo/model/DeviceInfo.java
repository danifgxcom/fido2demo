package com.example.fido2demo.model;

public class DeviceInfo {
    private String deviceId;
    private String manufacturer;
    private String product;
    private String aaguid;
    private boolean connected;
    private boolean userPresenceRequired;
    private boolean userVerificationCapable;
    private boolean pinConfigured;
    private int remainingPinAttempts;
    private boolean touchRequired;
    private DeviceStatus status;
    private String firmware;
    private int maxCredentials;
    private int currentCredentials;

    public enum DeviceStatus {
        DISCONNECTED,
        CONNECTED,
        WAITING_FOR_TOUCH,
        PROCESSING,
        ERROR
    }

    public DeviceInfo() {}

    public DeviceInfo(String deviceId, String manufacturer, String product, String aaguid) {
        this.deviceId = deviceId;
        this.manufacturer = manufacturer;
        this.product = product;
        this.aaguid = aaguid;
        this.connected = false;
        this.status = DeviceStatus.DISCONNECTED;
    }

    // Getters and Setters
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public String getProduct() { return product; }
    public void setProduct(String product) { this.product = product; }

    public String getAaguid() { return aaguid; }
    public void setAaguid(String aaguid) { this.aaguid = aaguid; }

    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }

    public boolean isUserPresenceRequired() { return userPresenceRequired; }
    public void setUserPresenceRequired(boolean userPresenceRequired) { this.userPresenceRequired = userPresenceRequired; }

    public boolean isUserVerificationCapable() { return userVerificationCapable; }
    public void setUserVerificationCapable(boolean userVerificationCapable) { this.userVerificationCapable = userVerificationCapable; }

    public boolean isPinConfigured() { return pinConfigured; }
    public void setPinConfigured(boolean pinConfigured) { this.pinConfigured = pinConfigured; }

    public int getRemainingPinAttempts() { return remainingPinAttempts; }
    public void setRemainingPinAttempts(int remainingPinAttempts) { this.remainingPinAttempts = remainingPinAttempts; }

    public boolean isTouchRequired() { return touchRequired; }
    public void setTouchRequired(boolean touchRequired) { this.touchRequired = touchRequired; }

    public DeviceStatus getStatus() { return status; }
    public void setStatus(DeviceStatus status) { this.status = status; }

    public String getFirmware() { return firmware; }
    public void setFirmware(String firmware) { this.firmware = firmware; }

    public int getMaxCredentials() { return maxCredentials; }
    public void setMaxCredentials(int maxCredentials) { this.maxCredentials = maxCredentials; }

    public int getCurrentCredentials() { return currentCredentials; }
    public void setCurrentCredentials(int currentCredentials) { this.currentCredentials = currentCredentials; }
}