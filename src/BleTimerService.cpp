#include "BleTimerService.h"

#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>

#include "debuglog.h"

namespace {

constexpr char SERVICE_UUID[]       = "f387825f-e2ac-435a-972c-032473091597";
constexpr char CHAR_SET_TIME_UUID[] = "90a421e3-8f4c-4fdb-8329-fb81651a77e2";
constexpr char CHAR_CONTROL_UUID[]  = "6c65f530-0188-4057-aa10-c1aed0526f98";
constexpr char CHAR_STATUS_UUID[]   = "4c955014-9008-40eb-9000-9af2236a987e";

class SetTimeCallbacks : public BLECharacteristicCallbacks {
public:
    explicit SetTimeCallbacks(BleTimerService* service) : service_(service) {}

    void onWrite(BLECharacteristic* characteristic) override {
        if (characteristic->getLength() == 4) {
            uint32_t seconds;
            memcpy(&seconds, characteristic->getData(), sizeof(seconds));
            LOG.printf("BleTimerService: SET_TIME received, seconds=%u\n", seconds);
            service_->onSetTimeWrite(seconds);
        } else {
            LOG.printf("BleTimerService: SET_TIME invalid length=%u (expected 4)\n", characteristic->getLength());
        }
    }

private:
    BleTimerService* service_;
};

class ControlCallbacks : public BLECharacteristicCallbacks {
public:
    explicit ControlCallbacks(BleTimerService* service) : service_(service) {}

    void onWrite(BLECharacteristic* characteristic) override {
        if (characteristic->getLength() == 1) {
            uint8_t command = characteristic->getData()[0];
            LOG.printf("BleTimerService: CONTROL received, command=0x%02X\n", command);
            service_->onControlWrite(command);
        } else {
            LOG.printf("BleTimerService: CONTROL invalid length=%u (expected 1)\n", characteristic->getLength());
        }
    }

private:
    BleTimerService* service_;
};

class ServerCallbacks : public BLEServerCallbacks {
    void onConnect(BLEServer* server) override {
        LOG.println("BleTimerService: client connected");
    }

    void onDisconnect(BLEServer* server) override {
        LOG.println("BleTimerService: client disconnected, restarting advertising");
        BLEDevice::startAdvertising();
    }
};

}  // namespace

void BleTimerService::begin() {
    LOG.println("BleTimerService: initializing BLE, advertising as 'UVTimer'");

    BLEDevice::init("UVTimer");
    BLEServer* server = BLEDevice::createServer();
    server->setCallbacks(new ServerCallbacks());
    BLEService* service = server->createService(SERVICE_UUID);

    BLECharacteristic* setTimeChar = service->createCharacteristic(
        CHAR_SET_TIME_UUID, BLECharacteristic::PROPERTY_WRITE);
    setTimeChar->setCallbacks(new SetTimeCallbacks(this));

    BLECharacteristic* controlChar = service->createCharacteristic(
        CHAR_CONTROL_UUID, BLECharacteristic::PROPERTY_WRITE);
    controlChar->setCallbacks(new ControlCallbacks(this));

    statusCharacteristic_ = service->createCharacteristic(
        CHAR_STATUS_UUID, BLECharacteristic::PROPERTY_NOTIFY);

    service->start();

    BLEAdvertising* advertising = BLEDevice::getAdvertising();
    advertising->addServiceUUID(SERVICE_UUID);
    advertising->setScanResponse(true);
    BLEDevice::startAdvertising();

    LOG.println("BleTimerService: advertising started");
}

void BleTimerService::setEventSemaphore(SemaphoreHandle_t sem) {
    eventSemaphore_ = sem;
}

void BleTimerService::onSetTimeWrite(uint32_t seconds) {
    DLOG.printf("BleTimerService::onSetTimeWrite: pendingDurationSec=%u\n", seconds);
    pendingDurationSec_ = seconds;
    hasNewDuration_ = true;
    if (eventSemaphore_ != nullptr) {
        xSemaphoreGive(eventSemaphore_);
    }
}

void BleTimerService::onControlWrite(uint8_t command) {
    if (command == 0x01) {
        DLOG.println("BleTimerService::onControlWrite: START requested");
        startRequested_ = true;
        if (eventSemaphore_ != nullptr) {
            xSemaphoreGive(eventSemaphore_);
        }
    } else if (command == 0x00) {
        DLOG.println("BleTimerService::onControlWrite: STOP requested");
        stopRequested_ = true;
        if (eventSemaphore_ != nullptr) {
            xSemaphoreGive(eventSemaphore_);
        }
    } else {
        LOG.printf("BleTimerService::onControlWrite: unknown command=0x%02X\n", command);
    }
}

bool BleTimerService::consumeStartRequest() {
    if (!startRequested_) return false;
    startRequested_ = false;
    return true;
}

bool BleTimerService::consumeStopRequest() {
    if (!stopRequested_) return false;
    stopRequested_ = false;
    return true;
}

bool BleTimerService::consumeNewDuration(uint32_t &outSeconds) {
    if (!hasNewDuration_) return false;
    hasNewDuration_ = false;
    outSeconds = pendingDurationSec_;
    return true;
}

void BleTimerService::notifyStatus(uint32_t remainingSeconds) {
    if (statusCharacteristic_ == nullptr) return;
    statusCharacteristic_->setValue(reinterpret_cast<uint8_t*>(&remainingSeconds), sizeof(remainingSeconds));
    statusCharacteristic_->notify();
}
