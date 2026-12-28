# GOBOULT Thrux — Technical Compatibility Report

**Target device:** GOBOULT Thrux  
**Official companion app:** GOBOULT Fit  
**Target display:** 1.39" circular HD, 360 × 360 px (~366 PPI)  
**Assessment policy:** Confirmed public facts are separated from unverified hardware internals and closed-ecosystem limitations. No specifications are fabricated.

---

## 1. Confirmed Hardware & Connectivity Facts

| Property | Status | Details |
| :--- | :--- | :--- |
| Display size & shape | Confirmed | 1.39-inch round HD display, Always-On Display (AOD), working crown button |
| Resolution | Confirmed | **360 × 360 pixels** (~366 PPI, ~350 nits peak) |
| Bluetooth | Confirmed | Dual-mode **Bluetooth 5.2** (BLE for companion app sync + Classic BT for calling) |
| Pairing name | Reported in manuals | Advertises as **`Smartwatch RP`** during setup (verify on your physical unit) |
| Sensors / Features | Confirmed | Heart rate, SpO2, blood pressure, sleep, 123+ sports modes, built-in GPS, IP67 |
| SoC / MCU / BT chipset | **Unknown** | Not publicly disclosed by GoBoult; inspect live via GATT `0x180A` if exposed |
| Hardware / Firmware rev | **Unknown** | Not publicly disclosed; read from Device Information Service (`0x180A`) on hardware |

---

## 2. GOBOULT Fit Compatibility Investigation

1. **How watch-face downloads work:**  
   GOBOULT Fit hosts a cloud library (290+ dials) and transfers watch-face payloads to the watch using its internal, proprietary BLE protocol.
2. **Can users import custom watch faces?**  
   **Partially.** Users can import a **JPEG/PNG** background image into the app's **Custom / DIY Watch Face** template, crop it, choose a built-in clock overlay position/style, and sync it to the watch.
3. **Are third-party theme files supported?**  
   **No.** There is no public support for importing arbitrary third-party XML, widget, or compiled `.bin` watch-face packages.
4. **File format:**  
   End-user input format is standard **JPEG / PNG** for custom photo dials. Internal OTA watch-face binary formats are undocumented and proprietary.
5. **Can custom watch faces be pushed directly over Bluetooth?**  
   **Unsupported safely.** No documented BLE protocol or cryptographic signing spec exists for pushing compiled watch faces directly from a third-party Android app. `WatchTransferManager` intentionally blocks direct transfer to avoid bricking or writing unverified data to watch flash memory.
6. **Official APIs / SDKs:**  
   **None.** GoBoult does not publish a developer API, watch-face SDK, or companion-app intent interface for GOBOULT Fit.

---

## 3. Watch Face vs. System UI vs. Firmware Modification

| Layer | Feasibility | App Behavior |
| :--- | :--- | :--- |
| **Custom Watch-Face Backgrounds** | Supported via manual GOBOULT Fit workflow | Full 360×360 editor + PNG/JPEG wallpaper export |
| **Direct BLE Watch-Face Push** | Blocked (proprietary, undocumented) | Explicitly disabled; shows `Export Only` validation |
| **System UI Modification** | Unsupported (closed RTOS) | Not implemented |
| **Firmware Flashing / Bypass** | Unsafe / unsupported | Explicitly excluded; use official GOBOULT Fit OTA only |

---

## 4. Recommended Workflow Today

1. Design your watch face in **Thrux Watch Studio** (360 × 360 circular canvas).
2. Tap **Export → `360×360 PNG/JPEG (GOBOULT Fit Wallpaper)`**.
   - This exports only the background and decorative elements (omitting the studio clock overlay) so the watch's native time readout layers cleanly on top.
3. Open **GOBOULT Fit → Device → Dial Library → Custom / DIY Watch Face**.
4. Select the exported 360 × 360 image from your phone gallery.
5. Adjust the built-in clock layout and tap **Sync / Apply**.
