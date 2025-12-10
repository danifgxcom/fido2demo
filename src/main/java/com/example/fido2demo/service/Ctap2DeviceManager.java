package com.example.fido2demo.service;

import com.example.fido2demo.model.DeviceInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class Ctap2DeviceManager {
    
    private static final Logger logger = LoggerFactory.getLogger(Ctap2DeviceManager.class);
    
    private final Map<String, DeviceInfo> deviceInfoMap = new ConcurrentHashMap<>();
    private final List<DeviceConnectionListener> listeners = new CopyOnWriteArrayList<>();

    private final WebAuthnService webAuthnService;
    
    public interface DeviceConnectionListener {
        void onDeviceConnected(DeviceInfo deviceInfo);
        void onDeviceDisconnected(String deviceId);
        void onDeviceStatusChanged(DeviceInfo deviceInfo);
    }
    
    public Ctap2DeviceManager(WebAuthnService webAuthnService) {
        this.webAuthnService = webAuthnService;
        // All mock device simulation has been removed.
        logger.info("Ctap2DeviceManager initialized without mock devices.");
    }
    
    public void scanForDevices() {
        // This method is intentionally left blank.
        // In a real hardware-managing application, this would scan for USB/NFC devices.
        logger.info("Device scan requested, but no hardware simulation is active.");
    }
    
    public void resetDevice(String deviceId) {
        logger.info("Reset requested. Deleting all credentials from the server database.");
        webAuthnService.deleteAllCredentials();
        logger.info("All server-side credentials have been deleted.");
    }
    
    // Listener management
    public void addDeviceConnectionListener(DeviceConnectionListener listener) {
        listeners.add(listener);
    }
    
    public void removeDeviceConnectionListener(DeviceConnectionListener listener) {
        listeners.remove(listener);
    }
    
    private void notifyDeviceConnected(DeviceInfo deviceInfo) {
        listeners.forEach(listener -> {
            try {
                listener.onDeviceConnected(deviceInfo);
            } catch (Exception e) {
                logger.error("Error notifying device connection listener", e);
            }
        });
    }
    
    private void notifyDeviceDisconnected(String deviceId) {
        listeners.forEach(listener -> {
            try {
                listener.onDeviceDisconnected(deviceId);
            } catch (Exception e) {
                logger.error("Error notifying device disconnection listener", e);
            }
        });
    }
    
    private void notifyDeviceStatusChanged(DeviceInfo deviceInfo) {
        listeners.forEach(listener -> {
            try {
                listener.onDeviceStatusChanged(deviceInfo);
            } catch (Exception e) {
                logger.error("Error notifying device status change listener", e);
            }
        });
    }
    
    public List<DeviceInfo> getConnectedDevices() {
        // Return an empty list as no devices are managed by this service.
        return Collections.emptyList();
    }
    
    public DeviceInfo getDeviceInfo(String deviceId) {
        // Return null as no devices are managed by this service.
        return null;
    }
}