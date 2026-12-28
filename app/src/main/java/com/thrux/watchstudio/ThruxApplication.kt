package com.thrux.watchstudio

import android.app.Application
import com.thrux.watchstudio.ble.BleGattClient
import com.thrux.watchstudio.ble.BleScanner
import com.thrux.watchstudio.data.export.ThemeExportManager
import com.thrux.watchstudio.data.local.WatchFaceDatabase
import com.thrux.watchstudio.data.repository.DevicePreferences
import com.thrux.watchstudio.data.repository.WatchFaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ThruxApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: WatchFaceDatabase
        private set
    lateinit var repository: WatchFaceRepository
        private set
    lateinit var preferences: DevicePreferences
        private set
    lateinit var exportManager: ThemeExportManager
        private set
    lateinit var bleScanner: BleScanner
        private set
    lateinit var bleGattClient: BleGattClient
        private set

    override fun onCreate() {
        super.onCreate()
        database = WatchFaceDatabase.getInstance(this)
        repository = WatchFaceRepository(database.watchFaceDao())
        preferences = DevicePreferences(this)
        exportManager = ThemeExportManager(this, repository)
        bleScanner = BleScanner(this)
        bleGattClient = BleGattClient(this)

        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
