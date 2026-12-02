package com.example.data.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Peripheral connection type
 */
enum class ConnectionType {
    BLUETOOTH,
    USB,
    NETWORK,
    ANDROID_PRINT_A4
}

/**
 * Coarse runtime status preserved for backward compatibility with existing callers.
 */
enum class DeviceStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

/**
 * Full truthful runtime printer connection & printing state machine (POS-002 / POS-015).
 * Never falsely reports CONNECTED when paired, saved, idle, or when no live socket exists.
 */
enum class PrinterConnectionState(val displayLabel: String) {
    NOT_CONFIGURED("Not Configured"),
    BLUETOOTH_DISABLED("Bluetooth Off"),
    PERMISSION_REQUIRED("Permission Required"),
    SEARCHING("Searching Nearby..."),
    DEVICE_FOUND("Devices Found"),
    PAIRED("Saved / Paired (Not Connected)"),
    CONNECTING("Connecting..."),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected"),
    CONNECTION_FAILED("Connection Failed"),
    PRINTING("Printing..."),
    PRINT_FAILED("Print Failed")
}

/**
 * Pure policy helper mapping granular printer states to truthful coarse status and labels.
 */
object PrinterStatePolicy {
    fun toCoarseStatus(state: PrinterConnectionState): DeviceStatus = when (state) {
        PrinterConnectionState.CONNECTED,
        PrinterConnectionState.PRINTING -> DeviceStatus.CONNECTED
        PrinterConnectionState.CONNECTING,
        PrinterConnectionState.SEARCHING -> DeviceStatus.CONNECTING
        PrinterConnectionState.CONNECTION_FAILED,
        PrinterConnectionState.PRINT_FAILED,
        PrinterConnectionState.BLUETOOTH_DISABLED,
        PrinterConnectionState.PERMISSION_REQUIRED -> DeviceStatus.ERROR
        PrinterConnectionState.NOT_CONFIGURED,
        PrinterConnectionState.DEVICE_FOUND,
        PrinterConnectionState.PAIRED,
        PrinterConnectionState.DISCONNECTED -> DeviceStatus.DISCONNECTED
    }

    /**
     * Restoring a saved printer profile on startup MUST NEVER mark the printer as CONNECTED.
     */
    fun stateAfterProfileRestore(savedAddress: String, savedType: ConnectionType): PrinterConnectionState {
        return when {
            savedType == ConnectionType.ANDROID_PRINT_A4 -> PrinterConnectionState.PAIRED
            savedAddress.isBlank() -> PrinterConnectionState.NOT_CONFIGURED
            else -> PrinterConnectionState.DISCONNECTED
        }
    }

    /**
     * Selecting a paired or discovered Bluetooth printer MUST NOT mark it CONNECTED until
     * a real RFCOMM socket handshake succeeds.
     */
    fun stateAfterDeviceSelection(printer: PosDevice): PrinterConnectionState {
        return when {
            printer.id == "not_configured" || printer.addressOrPath.isBlank() -> PrinterConnectionState.NOT_CONFIGURED
            printer.type == ConnectionType.ANDROID_PRINT_A4 -> PrinterConnectionState.PAIRED
            else -> PrinterConnectionState.PAIRED
        }
    }
}

/**
 * Paper width format for ESC/POS thermal printers
 */
enum class PaperWidth(val charsPerLine: Int, val label: String, val mm: Int) {
    MM_58(32, "58mm (32 chars)", 58),
    MM_80(48, "80mm (48 chars)", 80)
}

/**
 * Representation of a detected, paired, or saved POS hardware device
 */
data class PosDevice(
    val id: String,
    val name: String,
    val addressOrPath: String,
    val type: ConnectionType,
    val isPrinter: Boolean = true,
    val isScanner: Boolean = false,
    val isDrawer: Boolean = false,
    val isBonded: Boolean = false,
    val isConnected: Boolean = false
)

/**
 * Result of an actual asynchronous print or drawer-kick operation.
 */
data class PrinterOperationResult(
    val success: Boolean,
    val message: String,
    val stateAfter: PrinterConnectionState,
    val bytesPrepared: Int = 0
)

/**
 * Hardware State container for UI observation.
 * Defaults to honest NOT_CONFIGURED / DISCONNECTED with zero fabricated printer names.
 */
data class HardwareState(
    val printerState: PrinterConnectionState = PrinterConnectionState.NOT_CONFIGURED,
    val bluetoothPrinterStatus: DeviceStatus = DeviceStatus.DISCONNECTED,
    val selectedPrinter: PosDevice = PosDevice(
        id = "not_configured",
        name = "No Printer Configured",
        addressOrPath = "",
        type = ConnectionType.BLUETOOTH,
        isPrinter = true,
        isBonded = false,
        isConnected = false
    ),
    val pairedPrinters: List<PosDevice> = emptyList(),
    val discoveredPrinters: List<PosDevice> = emptyList(),
    val isDiscovering: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasBluetoothPermissions: Boolean = false,
    val usbScannerStatus: DeviceStatus = DeviceStatus.DISCONNECTED,
    val connectedUsbScanner: PosDevice? = null,
    val cashDrawerStatus: DeviceStatus = DeviceStatus.DISCONNECTED,
    val cashDrawerInterface: String = "Printer RJ11/RJ12 Kick Port (ATPOS / ELCONS / LACMO / RETSOL)",
    val autoKickDrawerOnCash: Boolean = false,
    val autoPrintReceiptOnCheckout: Boolean = true,
    val paperWidth: PaperWidth = PaperWidth.MM_58,
    val lastKickTimestamp: Long = 0L,
    val lastPrintTimestamp: Long = 0L,
    val lastErrorMessage: String = "",
    val hardwareLog: List<String> = listOf("Printer Hub ready. Scan or select a Bluetooth/USB printer.")
)

/**
 * Singleton Hardware Manager orchestrating real Bluetooth Classic SPP ESC/POS discovery,
 * socket lifecycle, USB OTG detection, Android System Print (A4), and optional RJ11 Cash Drawer
 * pulses (`ESC p m t1 t2`) (POS-002 & POS-015).
 */
class HardwareManager private constructor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val socketLock = Any()

    private val _state = MutableStateFlow(HardwareState())
    val state: StateFlow<HardwareState> = _state.asStateFlow()

    @Volatile
    private var activeSocket: BluetoothSocket? = null

    @Volatile
    private var activeSocketAddress: String? = null

    private var discoveryReceiver: BroadcastReceiver? = null
    private var connectJob: Job? = null

    // Idempotency tracker for automatic checkout prints (manual reprints bypass this guard)
    private val autoPrintedReceipts = mutableSetOf<String>()

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    init {
        refreshPeripherals()
    }

    /**
     * Checks runtime Bluetooth permissions across Android 12+ (S) and legacy Android versions.
     */
    fun hasRequiredBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            val bt = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
            val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            bt && loc
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothAdapterEnabled(): Boolean {
        return try {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            btManager?.adapter?.isEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Restores persisted printer settings from Room without falsely claiming CONNECTED.
     */
    fun restoreSavedPrinterProfile(
        savedName: String,
        savedAddress: String,
        savedType: String,
        paperWidthMm: Int,
        autoPrint: Boolean,
        autoKickDrawer: Boolean
    ) {
        val parsedType = runCatching { ConnectionType.valueOf(savedType) }.getOrDefault(ConnectionType.BLUETOOTH)
        val width = if (paperWidthMm == 80) PaperWidth.MM_80 else PaperWidth.MM_58
        val currentlyConnected = isSocketActivelyConnected(savedAddress)

        val restoredDevice = if (savedAddress.isNotBlank() && savedName.isNotBlank()) {
            PosDevice(
                id = if (parsedType == ConnectionType.ANDROID_PRINT_A4) "android_system_print_a4" else "bt_$savedAddress",
                name = savedName,
                addressOrPath = savedAddress,
                type = parsedType,
                isPrinter = true,
                isBonded = true,
                isConnected = currentlyConnected
            )
        } else {
            PosDevice(
                id = "not_configured",
                name = "No Printer Configured",
                addressOrPath = "",
                type = ConnectionType.BLUETOOTH,
                isPrinter = true,
                isBonded = false,
                isConnected = false
            )
        }

        val honestState = if (currentlyConnected) {
            PrinterConnectionState.CONNECTED
        } else {
            PrinterStatePolicy.stateAfterProfileRestore(savedAddress, parsedType)
        }

        _state.value = _state.value.copy(
            selectedPrinter = restoredDevice,
            printerState = honestState,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(honestState),
            paperWidth = width,
            autoPrintReceiptOnCheckout = autoPrint,
            autoKickDrawerOnCash = autoKickDrawer
        )
    }

    /**
     * Queries real Android bonded Bluetooth devices, attached USB OTG peripherals, and System Print.
     * Updates permission and Bluetooth adapter state honestly.
     */
    @SuppressLint("MissingPermission")
    fun refreshPeripherals() {
        val pairedList = mutableListOf<PosDevice>()
        val hasConnectPerm = hasBluetoothConnectPermission()
        val hasAllBtPerm = hasRequiredBluetoothPermissions()
        val btManager = try {
            context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        } catch (_: Exception) { null }
        val adapter = btManager?.adapter
        val btEnabled = try { adapter?.isEnabled == true } catch (_: Exception) { false }

        // 1. Bonded Bluetooth Classic devices
        if (hasConnectPerm && adapter != null && btEnabled) {
            try {
                val bonded = adapter.bondedDevices.orEmpty()
                for (device in bonded) {
                    val devName = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device (${device.address})"
                    val liveConnected = isSocketActivelyConnected(device.address)
                    pairedList.add(
                        PosDevice(
                            id = "bt_${device.address}",
                            name = devName,
                            addressOrPath = device.address,
                            type = ConnectionType.BLUETOOTH,
                            isPrinter = true,
                            isBonded = true,
                            isConnected = liveConnected
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("HardwareManager", "Bonded Bluetooth query failed: ${e.message}")
            }
        }

        // 2. USB OTG devices
        try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            val deviceList: Map<String, UsbDevice>? = usbManager?.deviceList
            if (!deviceList.isNullOrEmpty()) {
                for ((key, usbDev) in deviceList) {
                    val prodName = usbDev.productName ?: "USB POS Printer (${usbDev.vendorId}:${usbDev.productId})"
                    pairedList.add(
                        PosDevice(
                            id = "usb_$key",
                            name = prodName,
                            addressOrPath = "USB://${usbDev.vendorId}:${usbDev.productId}",
                            type = ConnectionType.USB,
                            isPrinter = true,
                            isBonded = true,
                            isConnected = false
                        )
                    )
                }
                appendLog("Detected ${deviceList.size} USB peripheral(s).")
            }
        } catch (e: Exception) {
            Log.e("HardwareManager", "Error detecting USB devices", e)
        }

        // 3. Android System Print Framework (A4 / Wi-Fi / PDF)
        pairedList.add(
            PosDevice(
                id = "android_system_print_a4",
                name = "System Print Service (A4 / Wi-Fi / PDF)",
                addressOrPath = "ANDROID_PRINT_MANAGER",
                type = ConnectionType.ANDROID_PRINT_A4,
                isPrinter = true,
                isBonded = true,
                isConnected = false
            )
        )

        val currentSelected = _state.value.selectedPrinter
        val liveSocketOpen = isSocketActivelyConnected(currentSelected.addressOrPath)
        val nextPrinterState = when {
            liveSocketOpen -> PrinterConnectionState.CONNECTED
            _state.value.isDiscovering -> PrinterConnectionState.SEARCHING
            !hasAllBtPerm && currentSelected.type == ConnectionType.BLUETOOTH -> PrinterConnectionState.PERMISSION_REQUIRED
            !btEnabled && currentSelected.type == ConnectionType.BLUETOOTH -> PrinterConnectionState.BLUETOOTH_DISABLED
            currentSelected.id == "not_configured" || currentSelected.addressOrPath.isBlank() -> PrinterConnectionState.NOT_CONFIGURED
            currentSelected.type == ConnectionType.ANDROID_PRINT_A4 -> PrinterConnectionState.PAIRED
            else -> PrinterConnectionState.DISCONNECTED
        }

        _state.value = _state.value.copy(
            pairedPrinters = pairedList,
            isBluetoothEnabled = btEnabled,
            hasBluetoothPermissions = hasAllBtPerm,
            printerState = nextPrinterState,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(nextPrinterState),
            selectedPrinter = currentSelected.copy(isConnected = liveSocketOpen)
        )
    }

    /**
     * Starts real Bluetooth Classic nearby device discovery via BluetoothAdapter.startDiscovery()
     * and BroadcastReceiver for ACTION_FOUND / ACTION_DISCOVERY_FINISHED (POS-015).
     */
    @SuppressLint("MissingPermission")
    fun startBluetoothDiscovery() {
        if (!hasRequiredBluetoothPermissions()) {
            _state.value = _state.value.copy(
                hasBluetoothPermissions = false,
                isDiscovering = false,
                printerState = PrinterConnectionState.PERMISSION_REQUIRED,
                bluetoothPrinterStatus = DeviceStatus.ERROR,
                lastErrorMessage = "Grant Bluetooth permissions to scan for nearby thermal printers."
            )
            appendLog("Bluetooth discovery blocked: runtime permission not granted.")
            return
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            _state.value = _state.value.copy(
                isBluetoothEnabled = false,
                isDiscovering = false,
                printerState = PrinterConnectionState.CONNECTION_FAILED,
                bluetoothPrinterStatus = DeviceStatus.ERROR,
                lastErrorMessage = "This device does not have a Bluetooth radio."
            )
            appendLog("Bluetooth adapter unavailable on this device.")
            return
        }
        if (!adapter.isEnabled) {
            _state.value = _state.value.copy(
                isBluetoothEnabled = false,
                isDiscovering = false,
                printerState = PrinterConnectionState.BLUETOOTH_DISABLED,
                bluetoothPrinterStatus = DeviceStatus.ERROR,
                lastErrorMessage = "Bluetooth is turned off. Enable Bluetooth to scan for printers."
            )
            appendLog("Bluetooth is disabled.")
            return
        }

        refreshPeripherals()
        stopBluetoothDiscovery()

        val foundMap = linkedMapOf<String, PosDevice>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null && !device.address.isNullOrBlank()) {
                            val devName = try {
                                device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Printer (${device.address})"
                            } catch (_: SecurityException) {
                                "Bluetooth Device (${device.address})"
                            }
                            val isBonded = try {
                                device.bondState == BluetoothDevice.BOND_BONDED
                            } catch (_: Exception) { false }
                            val posDevice = PosDevice(
                                id = "bt_${device.address}",
                                name = devName,
                                addressOrPath = device.address,
                                type = ConnectionType.BLUETOOTH,
                                isPrinter = true,
                                isBonded = isBonded,
                                isConnected = isSocketActivelyConnected(device.address)
                            )
                            foundMap[device.address] = posDevice
                            val filteredNearby = foundMap.values.filterNot { found ->
                                _state.value.pairedPrinters.any { it.addressOrPath == found.addressOrPath }
                            }
                            _state.value = _state.value.copy(
                                discoveredPrinters = filteredNearby
                            )
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        val foundCount = _state.value.discoveredPrinters.size
                        val currentState = _state.value
                        val postState = when {
                            isSocketActivelyConnected(currentState.selectedPrinter.addressOrPath) -> PrinterConnectionState.CONNECTED
                            foundCount > 0 -> PrinterConnectionState.DEVICE_FOUND
                            currentState.selectedPrinter.addressOrPath.isNotBlank() -> PrinterConnectionState.DISCONNECTED
                            else -> PrinterConnectionState.NOT_CONFIGURED
                        }
                        _state.value = currentState.copy(
                            isDiscovering = false,
                            printerState = postState,
                            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(postState)
                        )
                        appendLog("Bluetooth discovery finished ($foundCount nearby device(s) found).")
                        unregisterDiscoveryReceiver()
                    }
                }
            }
        }

        try {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            discoveryReceiver = receiver

            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            val started = adapter.startDiscovery()
            if (started) {
                _state.value = _state.value.copy(
                    isDiscovering = true,
                    discoveredPrinters = emptyList(),
                    printerState = PrinterConnectionState.SEARCHING,
                    bluetoothPrinterStatus = DeviceStatus.CONNECTING,
                    lastErrorMessage = ""
                )
                appendLog("Scanning for nearby Bluetooth Classic printers...")
            } else {
                unregisterDiscoveryReceiver()
                _state.value = _state.value.copy(
                    isDiscovering = false,
                    printerState = PrinterConnectionState.CONNECTION_FAILED,
                    bluetoothPrinterStatus = DeviceStatus.ERROR,
                    lastErrorMessage = "Could not start Bluetooth discovery. Ensure Location/Bluetooth is enabled."
                )
                appendLog("Bluetooth startDiscovery() returned false.")
            }
        } catch (e: Exception) {
            unregisterDiscoveryReceiver()
            _state.value = _state.value.copy(
                isDiscovering = false,
                printerState = PrinterConnectionState.CONNECTION_FAILED,
                bluetoothPrinterStatus = DeviceStatus.ERROR,
                lastErrorMessage = "Bluetooth scan error: ${e.localizedMessage ?: "Unknown error"}"
            )
            appendLog("Bluetooth discovery error: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBluetoothDiscovery() {
        try {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
            if (hasRequiredBluetoothPermissions() && adapter?.isDiscovering == true) {
                adapter.cancelDiscovery()
            }
        } catch (_: Exception) {
        }
        unregisterDiscoveryReceiver()
        if (_state.value.isDiscovering) {
            val selected = _state.value.selectedPrinter
            val fallbackState = when {
                isSocketActivelyConnected(selected.addressOrPath) -> PrinterConnectionState.CONNECTED
                selected.addressOrPath.isNotBlank() -> PrinterConnectionState.DISCONNECTED
                else -> PrinterConnectionState.NOT_CONFIGURED
            }
            _state.value = _state.value.copy(
                isDiscovering = false,
                printerState = fallbackState,
                bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(fallbackState)
            )
        }
    }

    private fun unregisterDiscoveryReceiver() {
        discoveryReceiver?.let { r ->
            try {
                context.unregisterReceiver(r)
            } catch (_: Exception) {
            }
        }
        discoveryReceiver = null
    }

    /**
     * Selects a printer profile honestly. Selecting does NOT falsely show CONNECTED;
     * if switching away from an actively connected printer, the previous socket is closed.
     */
    fun selectPrinter(printer: PosDevice) {
        if (activeSocketAddress != null && activeSocketAddress != printer.addressOrPath) {
            closeActiveSocket()
        }
        val liveConnected = isSocketActivelyConnected(printer.addressOrPath)
        val nextState = if (liveConnected) {
            PrinterConnectionState.CONNECTED
        } else {
            PrinterStatePolicy.stateAfterDeviceSelection(printer)
        }
        val updatedPaired = _state.value.pairedPrinters.map {
            it.copy(isConnected = isSocketActivelyConnected(it.addressOrPath))
        }
        val updatedDiscovered = _state.value.discoveredPrinters.map {
            it.copy(isConnected = isSocketActivelyConnected(it.addressOrPath))
        }

        _state.value = _state.value.copy(
            selectedPrinter = printer.copy(isConnected = liveConnected),
            pairedPrinters = updatedPaired,
            discoveredPrinters = updatedDiscovered,
            printerState = nextState,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(nextState),
            lastErrorMessage = ""
        )
        appendLog("Selected printer: ${printer.name} (${nextState.displayLabel}).")
    }

    /**
     * Connects to the selected Bluetooth Classic printer over SPP (RFCOMM) on Dispatchers.IO
     * with an explicit timeout and clean socket handling (POS-015).
     */
    fun connectSelectedPrinter(
        timeoutMs: Long = 8_000L,
        onComplete: (PrinterOperationResult) -> Unit = {}
    ) {
        val target = _state.value.selectedPrinter
        if (target.id == "not_configured" || target.addressOrPath.isBlank()) {
            val res = PrinterOperationResult(
                success = false,
                message = "No printer configured. Select a Bluetooth printer first.",
                stateAfter = PrinterConnectionState.NOT_CONFIGURED
            )
            _state.value = _state.value.copy(
                printerState = PrinterConnectionState.NOT_CONFIGURED,
                bluetoothPrinterStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = res.message
            )
            onComplete(res)
            return
        }

        if (target.type == ConnectionType.ANDROID_PRINT_A4) {
            val res = PrinterOperationResult(
                success = true,
                message = "Android System Print (A4/PDF) opens on print action.",
                stateAfter = PrinterConnectionState.PAIRED
            )
            _state.value = _state.value.copy(
                printerState = PrinterConnectionState.PAIRED,
                bluetoothPrinterStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = ""
            )
            onComplete(res)
            return
        }

        if (target.type != ConnectionType.BLUETOOTH) {
            val res = PrinterOperationResult(
                success = false,
                message = "${target.type} thermal printing requires physical USB OTG host permission.",
                stateAfter = PrinterConnectionState.DISCONNECTED
            )
            _state.value = _state.value.copy(
                printerState = PrinterConnectionState.DISCONNECTED,
                bluetoothPrinterStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = res.message
            )
            onComplete(res)
            return
        }

        connectJob?.cancel()
        connectJob = scope.launch {
            val result = connectBluetoothSppSuspend(target, timeoutMs)
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    /**
     * Cleanly closes any open Bluetooth SPP socket and marks status DISCONNECTED.
     */
    fun disconnectPrinter() {
        connectJob?.cancel()
        closeActiveSocket()
        val selected = _state.value.selectedPrinter
        val nextState = if (selected.addressOrPath.isBlank()) {
            PrinterConnectionState.NOT_CONFIGURED
        } else {
            PrinterConnectionState.DISCONNECTED
        }
        _state.value = _state.value.copy(
            printerState = nextState,
            bluetoothPrinterStatus = DeviceStatus.DISCONNECTED,
            cashDrawerStatus = DeviceStatus.DISCONNECTED,
            selectedPrinter = selected.copy(isConnected = false),
            pairedPrinters = _state.value.pairedPrinters.map { it.copy(isConnected = false) },
            discoveredPrinters = _state.value.discoveredPrinters.map { it.copy(isConnected = false) },
            lastErrorMessage = ""
        )
        appendLog("Disconnected printer socket.")
    }

    fun setPaperWidth(width: PaperWidth) {
        _state.value = _state.value.copy(paperWidth = width)
        appendLog("Thermal paper width set to ${width.label}.")
    }

    fun setAutoKickDrawer(enabled: Boolean) {
        _state.value = _state.value.copy(autoKickDrawerOnCash = enabled)
        appendLog("Auto-kick cash drawer on cash tender: $enabled")
    }

    fun setAutoPrintReceipt(enabled: Boolean) {
        _state.value = _state.value.copy(autoPrintReceiptOnCheckout = enabled)
        appendLog("Auto-print receipt on checkout: $enabled")
    }

    /**
     * Asynchronous RJ11 cash drawer kick pulse (`ESC p 0 25 250`) on Dispatchers.IO.
     * Never reports false success if no thermal printer socket accepts the bytes.
     */
    fun kickCashDrawerAsync(onComplete: (PrinterOperationResult) -> Unit = {}) {
        scope.launch {
            val result = kickCashDrawerSuspend()
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    /**
     * Synchronous compatibility wrapper for RJ11 cash drawer kick.
     */
    fun kickCashDrawer(): Boolean {
        val escPosKickPin2 = EscPosBuilder(_state.value.paperWidth).kickDrawer().build()
        val selected = _state.value.selectedPrinter
        if (selected.type != ConnectionType.BLUETOOTH || selected.addressOrPath.isBlank()) {
            _state.value = _state.value.copy(
                lastKickTimestamp = System.currentTimeMillis(),
                cashDrawerStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = "Connect a Bluetooth thermal printer with an RJ11 port to kick the cash drawer."
            )
            appendLog("RJ11 kick skipped: no thermal printer connected.")
            return false
        }
        val sent = transmitBluetoothBytesBlocking(selected.addressOrPath, escPosKickPin2)
        _state.value = _state.value.copy(
            lastKickTimestamp = System.currentTimeMillis(),
            cashDrawerStatus = if (sent) DeviceStatus.CONNECTED else DeviceStatus.DISCONNECTED,
            lastErrorMessage = if (sent) "" else "Could not reach ${selected.name} to fire RJ11 drawer pulse."
        )
        return sent
    }

    private suspend fun kickCashDrawerSuspend(): PrinterOperationResult = withContext(Dispatchers.IO) {
        val escPosKickPin2 = EscPosBuilder(_state.value.paperWidth).kickDrawer().build()
        val selected = _state.value.selectedPrinter
        if (selected.type != ConnectionType.BLUETOOTH || selected.addressOrPath.isBlank()) {
            val msg = "Connect a Bluetooth thermal printer with an RJ11 port before kicking the drawer."
            _state.value = _state.value.copy(
                lastKickTimestamp = System.currentTimeMillis(),
                cashDrawerStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = msg
            )
            appendLog(msg)
            return@withContext PrinterOperationResult(false, msg, _state.value.printerState, escPosKickPin2.size)
        }
        val res = writeToBluetoothPrinterSuspend(selected, escPosKickPin2, "RJ11 Cash Drawer Kick")
        _state.value = _state.value.copy(
            lastKickTimestamp = System.currentTimeMillis(),
            cashDrawerStatus = if (res.success) DeviceStatus.CONNECTED else DeviceStatus.DISCONNECTED
        )
        res
    }

    /**
     * Asynchronous truthful Test Print on Dispatchers.IO (POS-015).
     */
    fun printTestReceiptAsync(onComplete: (PrinterOperationResult) -> Unit = {}) {
        scope.launch {
            val result = printTestReceiptSuspend()
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    /**
     * Synchronous compatibility wrapper for Test Print.
     */
    fun printTestReceipt(): Boolean {
        val testBytes = buildTestReceiptBytes()
        val selected = _state.value.selectedPrinter
        if (selected.type != ConnectionType.BLUETOOTH || selected.addressOrPath.isBlank()) {
            _state.value = _state.value.copy(
                lastPrintTimestamp = System.currentTimeMillis(),
                printerState = if (selected.addressOrPath.isBlank()) PrinterConnectionState.NOT_CONFIGURED else PrinterConnectionState.DISCONNECTED,
                bluetoothPrinterStatus = DeviceStatus.DISCONNECTED,
                lastErrorMessage = "No physical Bluetooth thermal printer connected. Connect a printer first."
            )
            appendLog("Test print not sent: no physical Bluetooth thermal printer connected.")
            return false
        }
        val sent = transmitBluetoothBytesBlocking(selected.addressOrPath, testBytes)
        val newState = if (sent) PrinterConnectionState.CONNECTED else PrinterConnectionState.PRINT_FAILED
        _state.value = _state.value.copy(
            lastPrintTimestamp = System.currentTimeMillis(),
            printerState = newState,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(newState),
            lastErrorMessage = if (sent) "" else "Test print failed: unable to connect/write to ${selected.name}."
        )
        return sent
    }

    private suspend fun printTestReceiptSuspend(): PrinterOperationResult = withContext(Dispatchers.IO) {
        val testBytes = buildTestReceiptBytes()
        val selected = _state.value.selectedPrinter
        if (selected.type != ConnectionType.BLUETOOTH || selected.addressOrPath.isBlank()) {
            val msg = "No Bluetooth thermal printer configured. Scan, select, and connect a printer first."
            val st = if (selected.addressOrPath.isBlank()) PrinterConnectionState.NOT_CONFIGURED else PrinterConnectionState.DISCONNECTED
            _state.value = _state.value.copy(
                printerState = st,
                bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(st),
                lastErrorMessage = msg
            )
            appendLog(msg)
            return@withContext PrinterOperationResult(false, msg, st, testBytes.size)
        }
        writeToBluetoothPrinterSuspend(selected, testBytes, "Test Receipt")
    }

    private fun buildTestReceiptBytes(): ByteArray {
        return EscPosBuilder(_state.value.paperWidth)
            .initialize()
            .alignCenter()
            .bold(true)
            .doubleSize(true)
            .text("POS PRINTER TEST\n")
            .doubleSize(false)
            .text("Hardware Diagnostics\n")
            .bold(false)
            .line()
            .alignLeft()
            .text("Printer: ${_state.value.selectedPrinter.name}\n")
            .text("Interface: ${_state.value.selectedPrinter.type}\n")
            .text("Paper: ${_state.value.paperWidth.label}\n")
            .text("Cash Drawer: RJ11 (ESC p 0 25 250)\n")
            .line()
            .alignCenter()
            .text("ESC/POS Output Verified\n")
            .feed(3)
            .cutPaper()
            .build()
    }

    /**
     * Asynchronous receipt print with idempotency guard for auto-print vs explicit manual reprint (POS-015).
     */
    fun printSalesReceiptAsync(
        storeName: String,
        address: String,
        phone: String,
        receiptNumber: String,
        cashier: String,
        items: List<Triple<String, Int, Double>>,
        subtotal: Double,
        tax: Double,
        discount: Double,
        total: Double,
        paymentMethod: String,
        amountTendered: Double,
        changeGiven: Double,
        footerMessage: String,
        currencySymbol: String,
        isManualReprint: Boolean = false,
        onComplete: (PrinterOperationResult) -> Unit = {}
    ) {
        if (!isManualReprint && receiptNumber.isNotBlank()) {
            synchronized(autoPrintedReceipts) {
                if (autoPrintedReceipts.contains(receiptNumber)) {
                    onComplete(
                        PrinterOperationResult(
                            success = true,
                            message = "Receipt $receiptNumber was already auto-printed.",
                            stateAfter = _state.value.printerState
                        )
                    )
                    return
                }
            }
        }
        scope.launch {
            val receiptBytes = buildSalesReceiptBytes(
                storeName, address, phone, receiptNumber, cashier, items,
                subtotal, tax, discount, total, paymentMethod, amountTendered,
                changeGiven, footerMessage, currencySymbol
            )
            val selected = _state.value.selectedPrinter
            if (selected.type != ConnectionType.BLUETOOTH || selected.addressOrPath.isBlank()) {
                val msg = "Receipt saved, but no Bluetooth thermal printer is connected. Use Reprint once connected."
                _state.value = _state.value.copy(lastErrorMessage = msg)
                appendLog("Receipt $receiptNumber not sent: no Bluetooth printer connected.")
                withContext(Dispatchers.Main) {
                    onComplete(PrinterOperationResult(false, msg, _state.value.printerState, receiptBytes.size))
                }
                return@launch
            }
            val result = writeToBluetoothPrinterSuspend(selected, receiptBytes, "Receipt $receiptNumber")
            if (result.success && !isManualReprint && receiptNumber.isNotBlank()) {
                synchronized(autoPrintedReceipts) {
                    autoPrintedReceipts.add(receiptNumber)
                }
            }
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    /**
     * Synchronous compatibility wrapper for sales receipt printing.
     */
    fun printSalesReceipt(
        storeName: String,
        address: String,
        phone: String,
        receiptNumber: String,
        cashier: String,
        items: List<Triple<String, Int, Double>>,
        subtotal: Double,
        tax: Double,
        discount: Double,
        total: Double,
        paymentMethod: String,
        amountTendered: Double,
        changeGiven: Double,
        footerMessage: String,
        currencySymbol: String
    ): Boolean {
        val receiptBytes = buildSalesReceiptBytes(
            storeName, address, phone, receiptNumber, cashier, items,
            subtotal, tax, discount, total, paymentMethod, amountTendered,
            changeGiven, footerMessage, currencySymbol
        )
        val selected = _state.value.selectedPrinter
        val sent = if (selected.type == ConnectionType.BLUETOOTH && selected.addressOrPath.isNotBlank()) {
            transmitBluetoothBytesBlocking(selected.addressOrPath, receiptBytes)
        } else {
            false
        }
        val nextState = when {
            sent -> PrinterConnectionState.CONNECTED
            selected.addressOrPath.isBlank() -> PrinterConnectionState.NOT_CONFIGURED
            else -> PrinterConnectionState.PRINT_FAILED
        }
        _state.value = _state.value.copy(
            lastPrintTimestamp = System.currentTimeMillis(),
            printerState = nextState,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(nextState),
            lastErrorMessage = if (sent) "" else "Could not print receipt $receiptNumber: printer not connected."
        )
        appendLog(
            if (sent) "Receipt $receiptNumber transmitted (${receiptBytes.size} bytes)."
            else "Receipt $receiptNumber failed to transmit (${receiptBytes.size} bytes) — printer not connected."
        )
        return sent
    }

    private fun buildSalesReceiptBytes(
        storeName: String,
        address: String,
        phone: String,
        receiptNumber: String,
        cashier: String,
        items: List<Triple<String, Int, Double>>,
        subtotal: Double,
        tax: Double,
        discount: Double,
        total: Double,
        paymentMethod: String,
        amountTendered: Double,
        changeGiven: Double,
        footerMessage: String,
        currencySymbol: String
    ): ByteArray {
        val builder = EscPosBuilder(_state.value.paperWidth)
            .initialize()
            .alignCenter()
            .bold(true)
            .doubleSize(true)
            .text("$storeName\n")
            .doubleSize(false)
            .bold(false)
            .text("$address\n")
            .text("Tel: $phone\n")
            .line()
            .alignLeft()
            .text("Receipt: $receiptNumber\n")
            .text("Cashier: $cashier\n")
            .text("Date: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())}\n")
            .line()
            .bold(true)
            .row("ITEM", "QTY", "TOTAL")
            .bold(false)
            .line()

        for (item in items) {
            val formattedTotal = "$currencySymbol${String.format(java.util.Locale.US, "%.2f", item.third)}"
            builder.row(item.first, "${item.second}x", formattedTotal)
        }

        builder.line()
            .alignRight()
            .text("Subtotal: $currencySymbol${String.format(java.util.Locale.US, "%.2f", subtotal)}\n")

        if (discount > 0) {
            builder.text("Discount: -$currencySymbol${String.format(java.util.Locale.US, "%.2f", discount)}\n")
        }

        builder.text("Tax: $currencySymbol${String.format(java.util.Locale.US, "%.2f", tax)}\n")
            .bold(true)
            .doubleHeight(true)
            .text("TOTAL: $currencySymbol${String.format(java.util.Locale.US, "%.2f", total)}\n")
            .doubleHeight(false)
            .bold(false)
            .line()
            .alignLeft()
            .text("Payment: $paymentMethod\n")

        if (paymentMethod.equals("CASH", ignoreCase = true)) {
            builder.text("Tendered: $currencySymbol${String.format(java.util.Locale.US, "%.2f", amountTendered)}\n")
            builder.text("Change: $currencySymbol${String.format(java.util.Locale.US, "%.2f", changeGiven)}\n")
        }

        builder.line()
            .alignCenter()
            .text("$footerMessage\n")
            .text("*** THANK YOU FOR YOUR BUSINESS ***\n")
            .feed(3)
            .cutPaper()

        if (_state.value.autoKickDrawerOnCash && paymentMethod.equals("CASH", ignoreCase = true)) {
            builder.kickDrawer()
        }

        return builder.build()
    }

    /**
     * Triggers Android System PrintManager for A4 / Wi-Fi / PDF invoice printing.
     */
    fun printA4InvoiceWithSystemPrintManager(
        activityContext: Context,
        jobName: String,
        storeName: String,
        receiptNumber: String,
        items: List<Triple<String, Int, Double>>,
        totalAmount: Double,
        currencySymbol: String = "₹"
    ) {
        try {
            val webView = WebView(activityContext)
            val rowsHtml = items.joinToString("") { (name, qty, total) ->
                "<tr><td style='padding:8px;border-bottom:1px solid #e2e8f0;'>$name</td>" +
                    "<td style='padding:8px;text-align:center;border-bottom:1px solid #e2e8f0;'>$qty</td>" +
                    "<td style='padding:8px;text-align:right;border-bottom:1px solid #e2e8f0;'>$currencySymbol${"%.2f".format(java.util.Locale.US, total)}</td></tr>"
            }
            val html = """
                <html>
                <body style="font-family: sans-serif; padding: 24px; color: #0f172a;">
                    <h2 style="margin-bottom: 4px; color: #4338ca;">$storeName</h2>
                    <p style="margin-top: 0; color: #64748b;">Tax Invoice / Receipt #$receiptNumber</p>
                    <hr style="border: 1px solid #cbd5e1;" />
                    <table style="width: 100%; border-collapse: collapse; margin-top: 16px;">
                        <thead>
                            <tr style="background: #eef2ff;">
                                <th style="padding: 8px; text-align: left;">Item</th>
                                <th style="padding: 8px; text-align: center;">Qty</th>
                                <th style="padding: 8px; text-align: right;">Total</th>
                            </tr>
                        </thead>
                        <tbody>$rowsHtml</tbody>
                    </table>
                    <h3 style="text-align: right; margin-top: 20px;">Grand Total: $currencySymbol${"%.2f".format(java.util.Locale.US, totalAmount)}</h3>
                </body>
                </html>
            """.trimIndent()

            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    printManager?.print(jobName, adapter, PrintAttributes.Builder().build())
                    appendLog("Opened Android System Print dialog for $jobName.")
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            Log.e("HardwareManager", "System PrintManager error", e)
            appendLog("System Print dialog error: ${e.localizedMessage}")
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectBluetoothSppSuspend(
        target: PosDevice,
        timeoutMs: Long
    ): PrinterOperationResult = withContext(Dispatchers.IO) {
        if (!hasBluetoothConnectPermission()) {
            val msg = "Bluetooth Connect permission is required to connect to ${target.name}."
            updatePrinterFailureState(PrinterConnectionState.PERMISSION_REQUIRED, msg)
            return@withContext PrinterOperationResult(false, msg, PrinterConnectionState.PERMISSION_REQUIRED)
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            val msg = "Bluetooth is turned off. Turn on Bluetooth and retry."
            updatePrinterFailureState(PrinterConnectionState.BLUETOOTH_DISABLED, msg)
            return@withContext PrinterOperationResult(false, msg, PrinterConnectionState.BLUETOOTH_DISABLED)
        }

        stopBluetoothDiscovery()
        _state.value = _state.value.copy(
            printerState = PrinterConnectionState.CONNECTING,
            bluetoothPrinterStatus = DeviceStatus.CONNECTING,
            lastErrorMessage = ""
        )
        appendLog("Connecting to ${target.name} (${target.addressOrPath})...")

        return@withContext try {
            withTimeout(timeoutMs) {
                synchronized(socketLock) {
                    if (isSocketActivelyConnected(target.addressOrPath)) {
                        return@synchronized
                    }
                    closeActiveSocketLocked()
                    val device = adapter.getRemoteDevice(target.addressOrPath)
                    val socket = device.createRfcommSocketToServiceRecord(sppUuid)
                    socket.connect()
                    activeSocket = socket
                    activeSocketAddress = target.addressOrPath
                }
            }
            _state.value = _state.value.copy(
                printerState = PrinterConnectionState.CONNECTED,
                bluetoothPrinterStatus = DeviceStatus.CONNECTED,
                selectedPrinter = target.copy(isConnected = true),
                pairedPrinters = _state.value.pairedPrinters.map { it.copy(isConnected = it.addressOrPath == target.addressOrPath) },
                discoveredPrinters = _state.value.discoveredPrinters.map { it.copy(isConnected = it.addressOrPath == target.addressOrPath) },
                lastErrorMessage = ""
            )
            appendLog("Connected to ${target.name} via Bluetooth SPP.")
            PrinterOperationResult(true, "Connected to ${target.name}.", PrinterConnectionState.CONNECTED)
        } catch (e: Exception) {
            closeActiveSocket()
            val msg = "Failed to connect to ${target.name}: ${e.localizedMessage ?: "Printer unreachable or timed out"}"
            updatePrinterFailureState(PrinterConnectionState.CONNECTION_FAILED, msg)
            appendLog(msg)
            PrinterOperationResult(false, msg, PrinterConnectionState.CONNECTION_FAILED)
        }
    }

    private suspend fun writeToBluetoothPrinterSuspend(
        target: PosDevice,
        payload: ByteArray,
        jobLabel: String
    ): PrinterOperationResult = withContext(Dispatchers.IO) {
        if (!isSocketActivelyConnected(target.addressOrPath)) {
            val connectResult = connectBluetoothSppSuspend(target, 8_000L)
            if (!connectResult.success) {
                return@withContext connectResult.copy(bytesPrepared = payload.size)
            }
        }

        _state.value = _state.value.copy(
            printerState = PrinterConnectionState.PRINTING,
            bluetoothPrinterStatus = DeviceStatus.CONNECTED,
            lastErrorMessage = ""
        )

        return@withContext try {
            synchronized(socketLock) {
                val socket = activeSocket
                    ?: throw IllegalStateException("Bluetooth socket closed before write.")
                val out = socket.outputStream
                out.write(payload)
                out.flush()
            }
            _state.value = _state.value.copy(
                lastPrintTimestamp = System.currentTimeMillis(),
                printerState = PrinterConnectionState.CONNECTED,
                bluetoothPrinterStatus = DeviceStatus.CONNECTED,
                lastErrorMessage = ""
            )
            val msg = "$jobLabel sent to ${target.name} (${payload.size} bytes)."
            appendLog(msg)
            PrinterOperationResult(true, msg, PrinterConnectionState.CONNECTED, payload.size)
        } catch (e: Exception) {
            closeActiveSocket()
            val msg = "$jobLabel failed: ${e.localizedMessage ?: "Printer disconnected during write."}"
            updatePrinterFailureState(PrinterConnectionState.PRINT_FAILED, msg)
            appendLog(msg)
            PrinterOperationResult(false, msg, PrinterConnectionState.PRINT_FAILED, payload.size)
        }
    }

    @SuppressLint("MissingPermission")
    private fun transmitBluetoothBytesBlocking(macAddress: String, payload: ByteArray): Boolean {
        return try {
            if (!hasBluetoothConnectPermission()) return false
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter ?: return false
            if (!adapter.isEnabled) return false

            synchronized(socketLock) {
                if (!isSocketActivelyConnected(macAddress)) {
                    closeActiveSocketLocked()
                    val device = adapter.getRemoteDevice(macAddress) ?: return false
                    val socket = device.createRfcommSocketToServiceRecord(sppUuid)
                    socket.connect()
                    activeSocket = socket
                    activeSocketAddress = macAddress
                }
                val out = activeSocket?.outputStream ?: return false
                out.write(payload)
                out.flush()
            }
            true
        } catch (e: Exception) {
            closeActiveSocket()
            Log.w("HardwareManager", "SPP socket write failed for $macAddress: ${e.message}")
            false
        }
    }

    private fun isSocketActivelyConnected(address: String): Boolean {
        if (address.isBlank()) return false
        return synchronized(socketLock) {
            activeSocketAddress == address && activeSocket?.isConnected == true
        }
    }

    private fun closeActiveSocket() {
        synchronized(socketLock) {
            closeActiveSocketLocked()
        }
    }

    private fun closeActiveSocketLocked() {
        try {
            activeSocket?.close()
        } catch (_: Exception) {
        } finally {
            activeSocket = null
            activeSocketAddress = null
        }
    }

    private fun updatePrinterFailureState(state: PrinterConnectionState, errorMessage: String) {
        _state.value = _state.value.copy(
            printerState = state,
            bluetoothPrinterStatus = PrinterStatePolicy.toCoarseStatus(state),
            selectedPrinter = _state.value.selectedPrinter.copy(isConnected = false),
            pairedPrinters = _state.value.pairedPrinters.map { it.copy(isConnected = false) },
            discoveredPrinters = _state.value.discoveredPrinters.map { it.copy(isConnected = false) },
            lastErrorMessage = errorMessage
        )
    }

    private fun appendLog(msg: String) {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val updated = (listOf("[$time] $msg") + _state.value.hardwareLog).take(30)
        _state.value = _state.value.copy(hardwareLog = updated)
    }

    companion object {
        @Volatile
        private var instance: HardwareManager? = null

        fun getInstance(context: Context): HardwareManager {
            return instance ?: synchronized(this) {
                instance ?: HardwareManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

/**
 * ESC/POS Command Builder Utility
 */
class EscPosBuilder(private val paperWidth: PaperWidth) {
    private val buffer = ByteArrayOutputStream()

    fun initialize(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x40)) // ESC @
        return this
    }

    fun alignLeft(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x61, 0x00)) // ESC a 0
        return this
    }

    fun alignCenter(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x61, 0x01)) // ESC a 1
        return this
    }

    fun alignRight(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x61, 0x02)) // ESC a 2
        return this
    }

    fun bold(enable: Boolean): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x45, if (enable) 0x01 else 0x00)) // ESC E n
        return this
    }

    fun doubleSize(enable: Boolean): EscPosBuilder {
        buffer.write(byteArrayOf(0x1D, 0x21, if (enable) 0x11 else 0x00)) // GS ! n
        return this
    }

    fun doubleHeight(enable: Boolean): EscPosBuilder {
        buffer.write(byteArrayOf(0x1D, 0x21, if (enable) 0x01 else 0x00)) // GS ! 1
        return this
    }

    fun text(str: String): EscPosBuilder {
        buffer.write(str.toByteArray(StandardCharsets.UTF_8))
        return this
    }

    fun line(): EscPosBuilder {
        val width = paperWidth.charsPerLine
        val lineStr = "-".repeat(width) + "\n"
        buffer.write(lineStr.toByteArray(StandardCharsets.UTF_8))
        return this
    }

    fun row(col1: String, col2: String, col3: String): EscPosBuilder {
        val total = paperWidth.charsPerLine
        val col1Width = total / 2
        val col2Width = total / 4
        val col3Width = total - col1Width - col2Width

        val c1 = col1.take(col1Width).padEnd(col1Width)
        val c2 = col2.take(col2Width).padStart(col2Width)
        val c3 = col3.take(col3Width).padStart(col3Width)

        buffer.write("$c1$c2$c3\n".toByteArray(StandardCharsets.UTF_8))
        return this
    }

    fun feed(lines: Int = 1): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x64, lines.toByte())) // ESC d n
        return this
    }

    fun cutPaper(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00)) // GS V 66 0
        return this
    }

    fun kickDrawer(): EscPosBuilder {
        buffer.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte())) // ESC p 0 25 250
        return this
    }

    fun build(): ByteArray {
        return buffer.toByteArray()
    }
}
