#pragma once
#include <Arduino.h>

// Shared logging switch.
//
// A Print sink that discards everything; used to mute logging at compile time.
class NullPrint : public Print
{
public:
    void begin(unsigned long) {}
    size_t write(uint8_t) override { return 1; }
    size_t write(const uint8_t *, size_t size) override { return size; }
};
extern NullPrint NullLog;

// DLOG: verbose debug logging (e.g. raw MQTT packet dumps).
// Active only in debug builds; muted in PRODUCTION (release) and when Modbus
// uses the USB-CDC console.
#if defined(PRODUCTION)
#define DLOG NullLog
#define LOG NullLog
#else
#define DLOG Serial
#define LOG Serial
#endif