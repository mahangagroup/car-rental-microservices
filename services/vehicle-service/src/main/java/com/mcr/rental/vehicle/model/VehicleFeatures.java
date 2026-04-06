package com.mcr.rental.vehicle.model;

import java.util.List;

public class VehicleFeatures {
    // Safety
    private boolean adaptiveCruiseControl;
    private boolean allWheelDrive;
    private boolean backupCamera;
    private boolean blindSpotWarning;
    private boolean brakeAssist;
    private boolean laneDepartureWarning;
    private boolean laneKeepingAssist;

    // Device Connectivity
    private boolean androidAuto;
    private boolean appleCarPlay;
    private boolean bluetooth;
    private boolean usbCharger;
    private boolean usbInput;

    // Convenience
    private boolean gps;
    private boolean keylessEntry;
    private boolean tollPass;
    private boolean heatedSeats;
    private boolean sunroof;

    // Custom
    private List<String> customFeatures;

    public boolean isAdaptiveCruiseControl() { return adaptiveCruiseControl; }
    public void setAdaptiveCruiseControl(boolean v) { this.adaptiveCruiseControl = v; }
    public boolean isAllWheelDrive() { return allWheelDrive; }
    public void setAllWheelDrive(boolean v) { this.allWheelDrive = v; }
    public boolean isBackupCamera() { return backupCamera; }
    public void setBackupCamera(boolean v) { this.backupCamera = v; }
    public boolean isBlindSpotWarning() { return blindSpotWarning; }
    public void setBlindSpotWarning(boolean v) { this.blindSpotWarning = v; }
    public boolean isBrakeAssist() { return brakeAssist; }
    public void setBrakeAssist(boolean v) { this.brakeAssist = v; }
    public boolean isLaneDepartureWarning() { return laneDepartureWarning; }
    public void setLaneDepartureWarning(boolean v) { this.laneDepartureWarning = v; }
    public boolean isLaneKeepingAssist() { return laneKeepingAssist; }
    public void setLaneKeepingAssist(boolean v) { this.laneKeepingAssist = v; }
    public boolean isAndroidAuto() { return androidAuto; }
    public void setAndroidAuto(boolean v) { this.androidAuto = v; }
    public boolean isAppleCarPlay() { return appleCarPlay; }
    public void setAppleCarPlay(boolean v) { this.appleCarPlay = v; }
    public boolean isBluetooth() { return bluetooth; }
    public void setBluetooth(boolean v) { this.bluetooth = v; }
    public boolean isUsbCharger() { return usbCharger; }
    public void setUsbCharger(boolean v) { this.usbCharger = v; }
    public boolean isUsbInput() { return usbInput; }
    public void setUsbInput(boolean v) { this.usbInput = v; }
    public boolean isGps() { return gps; }
    public void setGps(boolean v) { this.gps = v; }
    public boolean isKeylessEntry() { return keylessEntry; }
    public void setKeylessEntry(boolean v) { this.keylessEntry = v; }
    public boolean isTollPass() { return tollPass; }
    public void setTollPass(boolean v) { this.tollPass = v; }
    public boolean isHeatedSeats() { return heatedSeats; }
    public void setHeatedSeats(boolean v) { this.heatedSeats = v; }
    public boolean isSunroof() { return sunroof; }
    public void setSunroof(boolean v) { this.sunroof = v; }
    public List<String> getCustomFeatures() { return customFeatures; }
    public void setCustomFeatures(List<String> v) { this.customFeatures = v; }
}