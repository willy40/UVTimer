#pragma once

#include <Arduino.h>
#include <BLECharacteristic.h>
#include <freertos/FreeRTOS.h>
#include <freertos/semphr.h>

class BleTimerService {
public:
    void begin();

    bool consumeStartRequest();
    bool consumeStopRequest();
    bool consumeNewDuration(uint32_t &outSeconds);
    void notifyStatus(uint32_t remainingSeconds);
    // Semaphore given on every BLE event so loop() (blocked on it) wakes up.
    void setEventSemaphore(SemaphoreHandle_t sem);

    // Called internally by BLE write callbacks.
    void onSetTimeWrite(uint32_t seconds);
    void onControlWrite(uint8_t command);

private:
    volatile uint32_t pendingDurationSec_ = 0;
    volatile bool hasNewDuration_ = false;
    volatile bool startRequested_ = false;
    volatile bool stopRequested_ = false;
    BLECharacteristic* statusCharacteristic_ = nullptr;
    SemaphoreHandle_t eventSemaphore_ = nullptr;
};
