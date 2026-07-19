#include <Arduino.h>
#include "soc/gpio_reg.h"

#include "BleTimerService.h"
#include "debuglog.h"

namespace
{

    constexpr uint8_t UV_LAMP_PIN = 10;
    constexpr uint8_t STATUS_LED_PIN = 8;

    enum class TimerState
    {
        IDLE,
        RUNNING
    };

    BleTimerService bleTimerService;
    TimerState state = TimerState::IDLE;
    uint32_t durationSec = 0;

    hw_timer_t *countdownTimer = nullptr;
    SemaphoreHandle_t eventSem = nullptr;

    // Shared with the timer ISR. ESP32-C3 is single-core, so aligned 32-bit
    // access is atomic and no portMUX critical section is needed.
    volatile uint32_t remainingSec = 0;
    volatile bool tickPending = false;
    volatile bool finishedFromIsr = false;

    // Fires once per second while the countdown runs.
    void ARDUINO_ISR_ATTR onCountdownTick()
    {
        if (remainingSec == 0)
        {
            return; // already at zero; waiting for loop() to stop the timer
        }

        remainingSec = remainingSec - 1; // avoid deprecated volatile compound op (C++20)

        if (remainingSec == 0)
        {
            // Hard cutoff: register-level write is deterministic and IRAM-safe.
            REG_WRITE(GPIO_OUT_W1TC_REG, (1UL << UV_LAMP_PIN));    // lamp pin -> LOW
            REG_WRITE(GPIO_OUT_W1TS_REG, (1UL << STATUS_LED_PIN)); // LED pin -> HIGH (off)
            finishedFromIsr = true;
        }

        tickPending = true;

        BaseType_t higherPriorityTaskWoken = pdFALSE;
        xSemaphoreGiveFromISR(eventSem, &higherPriorityTaskWoken);
        if (higherPriorityTaskWoken == pdTRUE)
        {
            portYIELD_FROM_ISR();
        }
    }

} // namespace

bool shouldPrintChipDebugReport(void)
{
#if defined(PRODUCTION)
    return false; // skip: blocks on HWCDC writes (100ms/line) with no USB host on 5V-only power
#else
    return true;
#endif
}

void setup()
{
    LOG.begin(115200);
    LOG.println("UVTimer: booting");

    pinMode(UV_LAMP_PIN, OUTPUT);
    digitalWrite(UV_LAMP_PIN, LOW);
    pinMode(STATUS_LED_PIN, OUTPUT);
    digitalWrite(STATUS_LED_PIN, HIGH); // active-low LED: HIGH = off
    LOG.println("UVTimer: GPIO initialized LOW");

    eventSem = xSemaphoreCreateBinary();

    // 1 MHz timebase (1 tick = 1 us); alarm every 1e6 ticks = 1 s, autoreload.
    countdownTimer = timerBegin(1000000);
    timerAttachInterrupt(countdownTimer, &onCountdownTick);
    timerAlarm(countdownTimer, 1000000, true, 0);
    timerStop(countdownTimer); // stays stopped until START

    bleTimerService.setEventSemaphore(eventSem);
    bleTimerService.begin();
    LOG.println("UVTimer: BLE service started");
}

void loop()
{
    // Block until a timer tick or a BLE event gives the semaphore.
    xSemaphoreTake(eventSem, portMAX_DELAY);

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
            remainingSec = durationSec;
            finishedFromIsr = false;
            tickPending = false;
            digitalWrite(UV_LAMP_PIN, HIGH);
            digitalWrite(STATUS_LED_PIN, LOW); // active-low LED: LOW = on
            bleTimerService.notifyStatus(remainingSec);
            timerRestart(countdownTimer);
            timerStart(countdownTimer);
            LOG.printf("UVTimer: started, duration=%us, GPIO21=HIGH\n", durationSec);
        }
    }
    else // RUNNING
    {
        if (bleTimerService.consumeStopRequest())
        {
            timerStop(countdownTimer);
            digitalWrite(UV_LAMP_PIN, LOW);
            digitalWrite(STATUS_LED_PIN, HIGH); // active-low LED: HIGH = off
            remainingSec = 0;
            tickPending = false;
            bleTimerService.notifyStatus(0);
            state = TimerState::IDLE;
            LOG.println("UVTimer: stopped, GPIO21=LOW");
        }
        else if (finishedFromIsr)
        {
            finishedFromIsr = false;
            tickPending = false;
            timerStop(countdownTimer);
            // GPIO already driven off inside the ISR.
            bleTimerService.notifyStatus(0);
            state = TimerState::IDLE;
            LOG.println("UVTimer: finished, GPIO21=LOW");
        }
        else if (tickPending)
        {
            tickPending = false;
            uint32_t remaining = remainingSec;
            bleTimerService.notifyStatus(remaining);
            DLOG.printf("UVTimer: remaining=%us\n", remaining);
        }
    }
}
