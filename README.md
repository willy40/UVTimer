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
    ├── Android/        # Android Studio project for the smartphone app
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
* Open the `Related/Android/` directory using **Android Studio**.
* Build and install the APK on your Android device to control the lamp over BLE.

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
