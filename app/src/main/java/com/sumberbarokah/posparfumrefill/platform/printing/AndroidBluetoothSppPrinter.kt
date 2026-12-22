package com.sumberbarokah.posparfumrefill.platform.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.UUID

/**
 * Implementasi printer thermal Bluetooth Classic SPP (ESC/POS 58 mm / 80 mm).
 *
 * Prinsip MVP:
 * - Hanya membaca perangkat yang SUDAH dipasangkan (paired / bondedDevices); tidak melakukan scan.
 * - Memeriksa izin Bluetooth sesuai versi Android (BLUETOOTH_CONNECT pada API 31+, BLUETOOTH pada API <= 30).
 * - Mendeteksi perangkat BLE-only dan menolaknya secara eksplisit (tidak berspekulasi memakai GATT).
 * - Kegagalan koneksi/timeout/putus saat cetak tidak pernah memengaruhi transaksi settled.
 */
class AndroidBluetoothSppPrinter(
    context: Context
) : ThermalPrinterClient {

    private val appContext = context.applicationContext
    private val sppUuid: UUID = UUID.fromString(ThermalPrinterClient.SPP_UUID_STRING)

    private fun adapter(): BluetoothAdapter? {
        val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    fun hasRequiredBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun checkAvailability(): BluetoothAvailability {
        val btAdapter = adapter() ?: return BluetoothAvailability.UNSUPPORTED
        if (!btAdapter.isEnabled) return BluetoothAvailability.DISABLED
        if (!hasRequiredBluetoothPermission()) return BluetoothAvailability.PERMISSION_REQUIRED
        val paired = safeBondedDevices(btAdapter)
        return if (paired.isEmpty()) BluetoothAvailability.NO_PAIRED_DEVICES else BluetoothAvailability.READY
    }

    override fun listPairedPrinters(): DomainResult<List<PairedPrinterDevice>> {
        val btAdapter = adapter()
            ?: return DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Perangkat ini tidak mendukung Bluetooth."
            )
        if (!btAdapter.isEnabled) {
            return DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Bluetooth sedang nonaktif. Aktifkan Bluetooth terlebih dahulu."
            )
        }
        if (!hasRequiredBluetoothPermission()) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin perangkat Bluetooth diperlukan untuk menampilkan daftar printer yang dipasangkan."
            )
        }
        val devices = safeBondedDevices(btAdapter).map { device ->
            val deviceType = safeDeviceType(device)
            val isBleOnly = deviceType == BluetoothDevice.DEVICE_TYPE_LE
            val isClassicSupported = deviceType == BluetoothDevice.DEVICE_TYPE_CLASSIC ||
                deviceType == BluetoothDevice.DEVICE_TYPE_DUAL ||
                deviceType == BluetoothDevice.DEVICE_TYPE_UNKNOWN
            PairedPrinterDevice(
                name = safeDeviceName(device),
                address = device.address,
                isClassicSppSupported = isClassicSupported,
                isBleOnly = isBleOnly
            )
        }.sortedWith(compareByDescending<PairedPrinterDevice> { it.isClassicSppSupported }.thenBy { it.name.lowercase() })

        return DomainResult.Success(devices)
    }

    @SuppressLint("MissingPermission")
    override suspend fun printReceipt(
        deviceAddress: String,
        payload: ByteArray,
        timeoutMillis: Long
    ): DomainResult<Unit> = withContext(Dispatchers.IO) {
        val btAdapter = adapter()
            ?: return@withContext DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Perangkat ini tidak mendukung Bluetooth."
            )
        if (!btAdapter.isEnabled) {
            return@withContext DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Bluetooth sedang nonaktif. Aktifkan Bluetooth untuk mencetak struk."
            )
        }
        if (!hasRequiredBluetoothPermission()) {
            return@withContext DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin Bluetooth belum diberikan. Berikan izin untuk mencetak ke printer thermal."
            )
        }

        val targetDevice = safeBondedDevices(btAdapter)
            .firstOrNull { it.address.equals(deviceAddress, ignoreCase = true) }
            ?: return@withContext DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Printer Bluetooth tidak ditemukan pada daftar perangkat yang sudah dipasangkan."
            )

        if (safeDeviceType(targetDevice) == BluetoothDevice.DEVICE_TYPE_LE) {
            return@withContext DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Printer '${safeDeviceName(targetDevice)}' hanya mendukung BLE (bukan Bluetooth Classic SPP) sehingga tidak kompatibel dengan baseline cetak ESC/POS MVP."
            )
        }

        var activeSocket: BluetoothSocket? = null
        val printAttempt = withTimeoutOrNull(timeoutMillis) {
            try {
                val socket = targetDevice.createRfcommSocketToServiceRecord(sppUuid)
                activeSocket = socket
                socket.connect()
                val outStream = socket.outputStream
                // Kirim bertahap agar buffer printer thermal 58 mm stabil
                val chunkSize = 512
                var offset = 0
                while (offset < payload.size) {
                    val end = minOf(offset + chunkSize, payload.size)
                    outStream.write(payload, offset, end - offset)
                    offset = end
                }
                outStream.flush()
                DomainResult.Success(Unit)
            } catch (_: SecurityException) {
                DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Akses Bluetooth ditolak oleh sistem operasi."
                )
            } catch (_: IOException) {
                DomainResult.Failure(
                    code = ErrorCode.PRINTER_UNAVAILABLE,
                    safeMessage = "Gagal terhubung atau mencetak ke printer '${safeDeviceName(targetDevice)}'. Pastikan printer menyala, kertas tersedia, dan berada dalam jangkauan. Transaksi tetap tersimpan aman.",
                    retryable = true
                )
            } catch (_: Throwable) {
                DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Terjadi kendala saat mencetak ke printer Bluetooth. Transaksi tetap tersimpan aman.",
                    retryable = true
                )
            } finally {
                try {
                    activeSocket?.close()
                } catch (_: IOException) {
                }
            }
        }

        if (printAttempt == null) {
            try {
                activeSocket?.close()
            } catch (_: IOException) {
            }
            DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Koneksi ke printer Bluetooth timeout (${timeoutMillis / 1000} detik). Transaksi tetap tersimpan aman dan struk dapat dicetak ulang dari riwayat.",
                retryable = true
            )
        } else {
            printAttempt
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeBondedDevices(adapter: BluetoothAdapter): Set<BluetoothDevice> = try {
        adapter.bondedDevices ?: emptySet()
    } catch (_: SecurityException) {
        emptySet()
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice): String = try {
        device.name?.takeIf { it.isNotBlank() } ?: device.address
    } catch (_: SecurityException) {
        device.address
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceType(device: BluetoothDevice): Int = try {
        device.type
    } catch (_: SecurityException) {
        BluetoothDevice.DEVICE_TYPE_UNKNOWN
    }
}
