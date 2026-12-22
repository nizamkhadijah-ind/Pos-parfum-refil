package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

/**
 * Abstraksi printer thermal Bluetooth Classic SPP (ESC/POS) agar logika struk
 * tidak bergantung langsung pada perangkat keras tertentu.
 */
interface ThermalPrinterClient {
    fun checkAvailability(): BluetoothAvailability

    fun listPairedPrinters(): DomainResult<List<PairedPrinterDevice>>

    suspend fun printReceipt(
        deviceAddress: String,
        payload: ByteArray,
        timeoutMillis: Long = DEFAULT_PRINT_TIMEOUT_MILLIS
    ): DomainResult<Unit>

    companion object {
        const val DEFAULT_PRINT_TIMEOUT_MILLIS = 10_000L
        const val SPP_UUID_STRING = "00001101-0000-1000-8000-00805F9B34FB"
    }
}
