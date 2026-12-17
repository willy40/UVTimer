# ESP32 UV Nail Lamp Timer (NE555 Replacement)
![Android](https://img.shields.io/badge/Android-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white)
![C++](https://img.shields.io/badge/C%2B%2B-00599C.svg?style=for-the-badge&logo=cplusplus&logoColor=white)
![ESP32](https://img.shields.io/badge/ESP32-E7352C.svg?style=for-the-badge&logo=espressif&logoColor=white)
![PlatformIO](https://img.shields.io/badge/PlatformIO-F34F29.svg?style=for-the-badge&logo=platformio&logoColor=white)
![KiCad](https://img.shields.io/badge/KiCad-1A2C5B.svg?style=for-the-badge&logo=kicad&logoColor=white)
![Bluetooth](https://img.shields.io/badge/Bluetooth_LE-0082FC.svg?style=for-the-badge&logo=bluetooth&logoColor=white)
![Hardware](https://img.shields.io/badge/PCB-UV_Lamp-purple.svg?style=for-the-badge)

This project is a modern, BLE-controlled replacement for the traditional NE555 hardware timer used in UV nail lamps. It replaces the legacy analog timer with an ESP32 microcontroller, enabling precise wireless control via an Android application.

## Background & Inspiration

This project is designed to upgrade and replace the classic analog circuit based on the NE555 timer and BT134/BT136 triac. For a detailed breakdown of how the original UV lamps operate, their schematics, and common hardware issues, check out this excellent reference article:
* **Project Context & Teardown:** [Jak naprawić suszarkę do paznokci (lampę UV)](https://wiedza-jest-super.blogspot.com/2017/03/jak-naprawic-suszarke-do-paznokci-lampe.html)

Low-cost UV lamps typically rely on a basic RC network around an NE555 set to a nominal 120-second cycle. Over the years, aging capacitors cause severe timing drift—in my unit, actual exposure times varied unpredictably between 30 and 200 seconds. While acceptable for nail polish, such inconsistency makes reliable photoresist and solder mask exposure for DIY PCBs nearly impossible.

## Features

* **Direct Triac Control:** The base circuit connects directly to a BT136 triac via a current-limiting resistor.
* **Wireless Control:** Managed via a dedicated Android application using the Bluetooth Low Energy (BLE) stack.
* **High Precision:** Time settings with 1-second accuracy.
* **Flexible Timing:** Supports a maximum countdown time of 999 seconds.
* **Hardware Platform:** Powered by the ESP32 microcontroller.

## Repository Structure

```text
├── include/            # ESP32: Header files (.h)
├── src/                # ESP32: Source code (.cpp)
├── platformio.ini      # ESP32: PlatformIO configuration file
├── .gitignore          # Git ignore rules
├── README.md           # Project documentation
└── Related/
    ├── Android/
    │   └── prebuilt/   # Precompiled release APK ready to install
    └── Kicad/          # KiCad schematic and PCB layout files
```

## Getting Started

### Hardware (KiCad)
* Navigate to the `Related/Kicad/` directory to view the schematic and PCB layout.
* The design includes the ESP32 module, power supply section, and the BT136 triac driver interface.

### Firmware (ESP32)
1. Open the root directory in VS Code with the **PlatformIO** extension installed.
2. PlatformIO will automatically download the required ESP32 core and dependencies.
3. Build and flash the firmware to your ESP32 board.

### Mobile App (Android)

- **Quick Install:** Download the precompiled APK directly from [Related/Android/prebuilt/app-release.apk](Related/Android/prebuilt/app-release.apk) and install it on your Android device (you may need to allow installation from unknown sources).
- **Build from Source:** Alternatively, open the `Related/Android/` directory in **Android Studio**, build, and install the app manually.

#### App Screenshots

| Time & Profile Selection | Active Countdown |
| :---: | :---: |
| <img src="docs/images/screen1.png" width="260" alt="Time and Profile Selection"> | <img src="docs/images/screen2.png" width="260" alt="Active Countdown"> |

## Changelog

### v1.1.0 (Android App UI & BLE Update)
- **Redesigned UI:** Added a dark theme with an interactive circular dial for precise time selection and live countdown progress.
- **Custom Profiles:** Added the ability to save, select, and delete custom time presets.
- **Recently Used:** Added a quick-access dropdown list for recently used timer values.
- **Improved BLE Discovery & Bluetooth Check:** Fixed lamp scanning reliability and added a prompt to enable Bluetooth if it is turned off, preventing the app from scanning indefinitely.

*All UI and functional improvements in this release were shaped by 5 months of real-world use, making the workflow significantly smoother and more comfortable during DIY PCB fabrication and other UV curing tasks.*

### v1.0.0 (Initial Release)
- **Hardware & Firmware:** Replaced the legacy NE555 analog timer with an ESP32 microcontroller driving a BT136 triac.
- **BLE Control:** Implemented basic Bluetooth Low Energy communication between the ESP32 and the Android app.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
