package com.example.fido2demo.controller;

import com.example.fido2demo.model.DeviceInfo;
import com.example.fido2demo.service.Ctap2DeviceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/devices")
@CrossOrigin(origins = {"http://localhost:3000", "http://localhost:8081"})
public class DeviceController implements Ctap2DeviceManager.DeviceConnectionListener {
    
    private static final Logger logger = LoggerFactory.getLogger(DeviceController.class);
    
    private final Ctap2DeviceManager deviceManager;
    
    private final SimpMessagingTemplate messagingTemplate;
    
    @Autowired
    public DeviceController(Ctap2DeviceManager deviceManager, SimpMessagingTemplate messagingTemplate) {
        this.deviceManager = deviceManager;
        this.messagingTemplate = messagingTemplate;
    }
    
    @jakarta.annotation.PostConstruct
    public void init() {
        deviceManager.addDeviceConnectionListener(this);
    }
    
    @GetMapping
    public ResponseEntity<List<DeviceInfo>> getConnectedDevices() {
        try {
            List<DeviceInfo> devices = deviceManager.getConnectedDevices();
            return ResponseEntity.ok(devices);
        } catch (Exception e) {
            logger.error("Error getting connected devices: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/{deviceId}")
    public ResponseEntity<DeviceInfo> getDeviceInfo(@PathVariable String deviceId) {
        try {
            DeviceInfo deviceInfo = deviceManager.getDeviceInfo(deviceId);
            if (deviceInfo != null) {
                return ResponseEntity.ok(deviceInfo);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            logger.error("Error getting device info for {}: {}", deviceId, e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @PostMapping("/scan")
    public ResponseEntity<?> scanForDevices() {
        try {
            deviceManager.scanForDevices();
            return ResponseEntity.ok(Map.of("message", "Device scan initiated"));
        } catch (Exception e) {
            logger.error("Error scanning for devices: {}", e.getMessage());
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/{deviceId}/reset")
    public ResponseEntity<?> resetDevice(@PathVariable String deviceId) {
        try {
            deviceManager.resetDevice(deviceId);
            return ResponseEntity.ok(Map.of("message", "Device reset initiated"));
        } catch (Exception e) {
            logger.error("Error resetting device {}: {}", deviceId, e.getMessage());
            return ResponseEntity.badRequest()
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    // DeviceConnectionListener implementation
    @Override
    public void onDeviceConnected(DeviceInfo deviceInfo) {
        logger.info("Device connected via WebSocket: {}", deviceInfo.getDeviceId());
        messagingTemplate.convertAndSend("/topic/devices/connected", deviceInfo);
    }
    
    @Override
    public void onDeviceDisconnected(String deviceId) {
        logger.info("Device disconnected via WebSocket: {}", deviceId);
        messagingTemplate.convertAndSend("/topic/devices/disconnected", Map.of("deviceId", deviceId));
    }
    
    @Override
    public void onDeviceStatusChanged(DeviceInfo deviceInfo) {
        logger.debug("Device status changed via WebSocket: {} - {}", 
            deviceInfo.getDeviceId(), deviceInfo.getStatus());
        messagingTemplate.convertAndSend("/topic/devices/status", deviceInfo);
    }
}