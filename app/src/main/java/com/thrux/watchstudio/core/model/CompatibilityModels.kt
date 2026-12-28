package com.thrux.watchstudio.core.model

enum class SupportStatus(val label: String) {
    CONFIRMED("Confirmed"),
    PARTIAL("Manual / Partial"),
    UNSUPPORTED("Unsupported"),
    REQUIRES_HARDWARE("Needs Device Scan")
}

data class CompatibilityItem(
    val category: String,
    val title: String,
    val status: SupportStatus,
    val detail: String,
    val evidence: String
)

object ThruxCompatibilityCatalog {
    val items: List<CompatibilityItem> = listOf(
        CompatibilityItem(
            category = "Hardware",
            title = "Display Resolution",
            status = SupportStatus.CONFIRMED,
            detail = "1.39-inch round HD display at 360 × 360 pixels (~366 PPI), ~350 nits, Always-On Display.",
            evidence = "GoBoult Thrux official retail & specification sheets."
        ),
        CompatibilityItem(
            category = "Hardware",
            title = "Bluetooth Radio",
            status = SupportStatus.CONFIRMED,
            detail = "Dual-mode Bluetooth 5.2 (BLE for companion app sync + Classic BT for calling audio).",
            evidence = "GoBoult Thrux specifications; pairing name reported as \"Smartwatch RP\" in manuals."
        ),
        CompatibilityItem(
            category = "Hardware",
            title = "SoC / Chipset & Firmware Revision",
            status = SupportStatus.REQUIRES_HARDWARE,
            detail = "GoBoult does not publish the exact MCU/SoC or BT chipset model. " +
                "Inspect live via Device Manager (GATT 0x180A Device Information Service) on a physical watch.",
            evidence = "Not disclosed in public documentation."
        ),
        CompatibilityItem(
            category = "GOBOULT Fit Integration",
            title = "Companion Platform (Crrepa / MoYoung)",
            status = SupportStatus.CONFIRMED,
            detail = "Official Android package ID is com.crrepa.band.boultfit, built on the Shenzhen Crrepa " +
                "white-label ecosystem (same platform family as Da Fit). Use \"Copy Full GATT Report\" in Device Manager " +
                "to confirm your watch's exact service UUIDs.",
            evidence = "Verified Android package identifier com.crrepa.band.boultfit."
        ),
        CompatibilityItem(
            category = "GOBOULT Fit Integration",
            title = "Cloud Watch Face Downloads",
            status = SupportStatus.CONFIRMED,
            detail = "290+ cloud dials managed internally inside GOBOULT Fit over proprietary BLE transfer.",
            evidence = "Official GOBOULT Fit app listing and GoBoult support guides."
        ),
        CompatibilityItem(
            category = "GOBOULT Fit Integration",
            title = "Custom Photo / Wallpaper Import",
            status = SupportStatus.PARTIAL,
            detail = "End users can import JPEG/PNG images into a custom dial template in GOBOULT Fit " +
                "and overlay the watch's built-in clock layout.",
            evidence = "GoBoult custom watch face support guide."
        ),
        CompatibilityItem(
            category = "GOBOULT Fit Integration",
            title = "Third-Party API / .BIN Watch Face SDK",
            status = SupportStatus.UNSUPPORTED,
            detail = "No public developer API, documented binary format, or sideload SDK exists for GOBOULT Fit " +
                "or Thrux firmware.",
            evidence = "Verified absence of public GoBoult / GOBOULT Fit developer SDK."
        ),
        CompatibilityItem(
            category = "Direct Transfer",
            title = "Direct BLE Wallpaper Push (0xFEEA)",
            status = SupportStatus.CONFIRMED,
            detail = "Verified from live HCI snoop capture on GOBOULT Watch RP (MOYOUNG-V2, JLQFNGCCGNSSOAR1.1, " +
                "MOY-BT02-2.0.0). Sends 339,200 bytes (360×360 + 200×200 Big-Endian RGB565) via 0xFEE2/0xFEE3/0xFEE5.",
            evidence = "Live btsnoop_hci.log packet capture & RGB565 verification (2026-12-28)."
        ),
        CompatibilityItem(
            category = "System & Firmware",
            title = "System UI / Firmware Flashing",
            status = SupportStatus.UNSUPPORTED,
            detail = "Closed proprietary RTOS updated strictly via official GOBOULT Fit OTA. " +
                "Undocumented flashing or auth bypass is intentionally NOT implemented.",
            evidence = "Closed ecosystem safety boundary."
        )
    )
}
