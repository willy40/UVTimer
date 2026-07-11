#include <Arduino.h>

#include "BleTimerService.h"
#include "debuglog.h"

namespace
{

    constexpr uint8_t UV_LAMP_PIN = 21;
    constexpr uint8_t STATUS_LED_PIN = 8;

    enum class TimerState
    {
        IDLE,
        RUNNING
    };

    BleTimerService bleTimerService;
    TimerState state = TimerState::IDLE;
    uint32_t durationSec = 0;
    uint32_t startedAtMs = 0;
    uint32_t lastReportedRemaining = UINT32_MAX;

} // namespace

bool shouldPrintChipDebugReport(void)
{
    return true;
}

void setup()
{
    LOG.begin(115200);
    LOG.println("UVTimer: booting");

    pinMode(UV_LAMP_PIN, OUTPUT);
    digitalWrite(UV_LAMP_PIN, LOW);
    pinMode(STATUS_LED_PIN, OUTPUT);
    digitalWrite(STATUS_LED_PIN, HIGH); // active-low LED: HIGH = off
    LOG.println("UVTimer: GPIO3 initialized LOW");

    bleTimerService.begin();
    LOG.println("UVTimer: BLE service started");
}

void loop()
{
    uint32_t newDuration;
    if (bleTimerService.consumeNewDuration(newDuration))
    {
        durationSec = newDuration;
    }

    if (state == TimerState::IDLE)
    {
        if (bleTimerService.consumeStartRequest() && durationSec > 0)
        {
            state = TimerState::RUNNING;
            startedAtMs = millis();
            lastReportedRemaining = UINT32_MAX;
            digitalWrite(UV_LAMP_PIN, HIGH);
            digitalWrite(STATUS_LED_PIN, LOW); // active-low LED: LOW = on
            LOG.printf("UVTimer: started, duration=%us, GPIO3=HIGH\n", durationSec);
        }
    }
    else
    {
        uint32_t elapsedSec = (millis() - startedAtMs) / 1000;
        bool stopRequested = bleTimerService.consumeStopRequest();
        uint32_t remaining = (elapsedSec >= durationSec) ? 0 : durationSec - elapsedSec;

        if (stopRequested || remaining == 0)
        {
            digitalWrite(UV_LAMP_PIN, LOW);
            digitalWrite(STATUS_LED_PIN, HIGH); // active-low LED: HIGH = off
            bleTimerService.notifyStatus(0);
            state = TimerState::IDLE;
            LOG.printf("UVTimer: %s, GPIO3=LOW\n", stopRequested ? "stopped" : "finished");
        }
        else if (remaining != lastReportedRemaining)
        {
            lastReportedRemaining = remaining;
            bleTimerService.notifyStatus(remaining);
            DLOG.printf("UVTimer: remaining=%us\n", remaining);
        }
    }
}
