# Physical Hardware Testing Guide (GOBOULT Thrux)

Use this checklist when testing **Thrux Watch Studio** against your physical GOBOULT Thrux smartwatch.

## Phase A: Offline Studio Verification (No Watch Needed)

1. Launch **Thrux Watch Studio**.
2. Confirm the **Dashboard** displays the 5 pre-seeded presets (`Obsidian Minimal`, `Aether Telemetry`, `Tactical Sector`, `Monolith Chrono`, `Graphite Grid`).
3. Open **Watch Face Editor**:
   - Drag the digital clock / date elements on the 360×360 canvas.
   - Add a **Custom Text** label, **Circle**, or **Image** background.
   - Switch to **Layers** tab: reorder, hide/show, and delete layers.
   - Switch to **Style** tab: change color, font, size, opacity, and 24-hour/seconds toggles.
   - Test **Undo** and **Redo**.
   - Tap **Save** and confirm it appears in **Theme Library**.
4. Test **Export**:
   - Export as `360×360 PNG (Full Preview)` and verify dimensions are exactly `360×360`.
   - Export as `360×360 PNG/JPEG (GOBOULT Fit Wallpaper)` and confirm clock/date/battery text is excluded.
   - Export as `.json` and re-import via **Theme Library → Import**.

## Phase B: Live BLE Diagnostics

1. Keep the GOBOULT Thrux awake and near your phone.
2. Temporarily close or disconnect **GOBOULT Fit** if the watch refuses a second BLE connection.
3. In **Thrux Watch Studio → Device Manager**, tap **Scan BLE** and grant Bluetooth permissions.
4. Look for a device highlighted with **Thrux Match** (expected name: `Smartwatch RP` or similar).
5. Tap the device to connect.
6. Record:
   - Exact advertised Bluetooth name and MAC address.
   - Whether **Device Information (`0x180A`)** exposes Manufacturer, Model, Hardware Rev, or Firmware Rev.
   - Whether **Battery Service (`0x180F` / `0x2A19`)** returns a live battery percentage.
   - Every vendor/custom GATT service UUID and characteristic property (`READ`, `WRITE`, `NOTIFY`).
7. Save screenshots or copy the **BLE Diagnostic Log** for further analysis.

## Phase C: Manual Transfer via GOBOULT Fit

1. Reconnect the watch in **GOBOULT Fit**.
2. Open **Device → Dial Library → Custom / DIY Watch Face**.
3. Import your exported `360×360` PNG/JPEG wallpaper from Thrux Watch Studio.
4. Verify alignment inside the circular bezel and confirm the watch's clock overlay remains legible.
