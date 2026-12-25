package com.kodokapp.hayolo.adb

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

enum class TahapAdb { PUTUS, MENCARI, SIAP_KODE, MEMASANGKAN, TERSAMBUNG }

/** [galat] berupa fungsi supaya ikut bahasa waktu ditampilkan. */
data class StatusAdb(val tahap: TahapAdb = TahapAdb.PUTUS, val galat: (() -> String)? = null)

data class HasilPerintah(val kode: Int, val teks: String)

/** ADB ke HP ini sendiri lewat Debugging Nirkabel. Diringkas dari KodokAdbManager milik Kakas. */
class AdbHayolo private constructor(context: Context) : AbsAdbConnectionManager() {

    private val appContext = context.applicationContext
    private val kunci = AdbKeyManager(appContext)
    private val mutex = Mutex()

    private val _status = MutableStateFlow(StatusAdb())
    val status: StateFlow<StatusAdb> = _status.asStateFlow()

    init {
        setApi(Build.VERSION.SDK_INT)
        setTimeout(4, TimeUnit.SECONDS)
        setThrowOnUnauthorised(true)
    }

    override fun getPrivateKey(): PrivateKey = kunci.ensureKeys().first
    override fun getCertificate(): Certificate = kunci.ensureKeys().second
    override fun getDeviceName(): String = "Hayolo"

    fun ubahTahap(tahap: TahapAdb, galat: (() -> String)? = null) {
        if (_status.value.tahap == TahapAdb.TERSAMBUNG && isConnected) return
        _status.value = StatusAdb(tahap, galat)
    }

    suspend fun pasangkan(host: String, port: Int, kode: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            _status.value = StatusAdb(TahapAdb.MEMASANGKAN)
            runCatching { disconnect() }
            var galat: Throwable? = null
            for (calon in PairingLogic.buildHostCandidates(host, preferLoopbackFirst = true)) {
                val coba = runCatching { withTimeout(6500L) { pair(calon, port, kode) } }
                if (coba.getOrNull() == true) return@withContext Result.success(Unit)
                galat = coba.exceptionOrNull() ?: galat
                Log.d(TAG, "pair $calon:$port gagal: $galat")
            }
            Result.failure(IOException("Kodenya ditolak.", galat))
        }
    }

    suspend fun sambung(batasMs: Long = 3000L): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (isConnected) {
                _status.value = StatusAdb(TahapAdb.TERSAMBUNG)
                return@withContext Result.success(Unit)
            }
            val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val gembok = wifi?.createMulticastLock("hayolo_adb")?.apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }
            try {
                // HyperOS 3 cuma mengumumkan alamat pairing, jadi kalau mDNS diam port-nya dicari sendiri.
                val tujuan = cariLayanan(batasMs)
                    ?.let { (host, port) -> PairingLogic.buildHostCandidates(host, preferLoopbackFirst = true).map { it to port } }
                    ?: portTerbuka().map { PairingLogic.LOOPBACK_HOST to it }
                if (tujuan.isEmpty()) return@withContext Result.failure(IOException("Debugging Nirkabel nggak ketemu."))
                var galat: Throwable? = null
                for ((calon, port) in tujuan) {
                    runCatching { disconnect() }
                    val coba = runCatching { withTimeout(5000L) { connect(calon, port) } }
                    if (coba.getOrNull() == true && isConnected) {
                        _status.value = StatusAdb(TahapAdb.TERSAMBUNG)
                        return@withContext Result.success(Unit)
                    }
                    galat = coba.exceptionOrNull() ?: galat
                    Log.d(TAG, "connect $calon:$port gagal: $galat")
                }
                Result.failure(IOException("Belum bisa nyambung.", galat))
            } finally {
                runCatching { if (gembok?.isHeld == true) gembok.release() }
            }
        }
    }

    /** Port HP ini sendiri yang terbuka, di rentang port acak yang dipakai adbd. */
    private suspend fun portTerbuka(): List<Int> = coroutineScope {
        (32768..60999).chunked(500).map { bagian ->
            async(Dispatchers.IO) {
                bagian.filter { port ->
                    runCatching {
                        Socket().use {
                            it.connect(InetSocketAddress(PairingLogic.LOOPBACK_HOST, port), 300)
                            it.localPort != port // Linux bisa menyambungkan soket ke dirinya sendiri.
                        }
                    }.getOrDefault(false)
                }
            }
        }.awaitAll().flatten()
    }

    private suspend fun cariLayanan(batasMs: Long): Pair<String?, Int>? {
        val ketemu = CompletableDeferred<Pair<String?, Int>>()
        val mdns = LocalAdbMdns(appContext, "_adb-tls-connect._tcp") { host, port ->
            if (port > 0) ketemu.complete(host to port)
        }
        return try {
            mdns.start()
            withTimeoutOrNull(batasMs) { ketemu.await() }
        } finally {
            runCatching { mdns.stop() }
        }
    }

    /** Menjalankan satu perintah shell. Melempar IOException kalau sambungannya putus atau kelamaan. */
    suspend fun jalankan(perintah: String, batasMs: Long = 15_000L, maksByte: Int = 512 * 1024): HasilPerintah =
        withContext(Dispatchers.IO) {
            if (!isConnected) sambung(3000L).getOrThrow()
            try {
                jalankanSekali(perintah, batasMs, maksByte)
            } catch (e: CancellationException) {
                throw e
            } catch (e: KelamaanException) {
                throw e
            } catch (e: Exception) {
                // Sambungan basi (mis. HP sempat tidur): sambung ulang sekali.
                mutex.withLock { runCatching { disconnect() } }
                sambung(3000L).getOrThrow()
                jalankanSekali(perintah, batasMs, maksByte)
            }
        }

    suspend fun putus() = withContext(Dispatchers.IO) {
        mutex.withLock { runCatching { disconnect() } }
        _status.value = StatusAdb()
    }

    private class KelamaanException(perintah: String) : IOException("Kelamaan: ${perintah.take(60)}")

    /** read() di libadb memblokir, jadi penjaga waktunya menutup stream dari utas lain. */
    private suspend fun jalankanSekali(perintah: String, batasMs: Long, maksByte: Int): HasilPerintah = coroutineScope {
        val penanda = "__HAYOLO_${"%08x".format(acak.nextInt())}__"
        val pola = Regex("""(?:^|\n)$penanda(\d+)\r?\n$""")
        val aliran = AtomicReference<AdbStream?>(null)
        val beres = AtomicBoolean(false)
        val kelamaan = AtomicBoolean(false)
        val koneksi = adbConnection
        val penjaga = launch {
            delay(batasMs)
            if (beres.compareAndSet(false, true)) {
                kelamaan.set(true)
                penutup.execute { runCatching { aliran.get()?.close() ?: koneksi?.close() } }
            }
        }
        try {
            val stream = openStream("shell:($perintah) 2>&1; printf '\\n$penanda%d\\n' \$?")
            aliran.set(stream)
            val keluar = ByteArrayOutputStream()
            var ekor = ""
            var cocok: MatchResult? = null
            stream.openInputStream().let { masuk ->
                val buf = ByteArray(4096)
                while (cocok == null) {
                    val n = masuk.read(buf)
                    if (n <= 0) break
                    if (keluar.size() < maksByte) keluar.write(buf, 0, minOf(n, maksByte - keluar.size()))
                    ekor = (ekor + String(buf, 0, n, Charsets.UTF_8)).takeLast(256)
                    cocok = pola.find(ekor)
                }
            }
            if (!beres.compareAndSet(false, true)) throw KelamaanException(perintah)
            val kode = cocok?.groupValues?.get(1)?.toIntOrNull() ?: throw IOException("Jawabannya kepotong.")
            HasilPerintah(kode, keluar.toString("UTF-8").substringBeforeLast("\n$penanda").trim())
        } catch (e: IOException) {
            throw if (kelamaan.get()) KelamaanException(perintah) else e
        } finally {
            penjaga.cancel()
            aliran.get()?.let { s -> penutup.execute { runCatching { s.close() } } }
        }
    }

    companion object {
        private const val TAG = "HayoloAdb"
        private val acak = SecureRandom()
        private val penutup = Executors.newFixedThreadPool(2) { r -> Thread(r, "hayolo-adb-tutup").apply { isDaemon = true } }

        @Volatile
        private var instance: AdbHayolo? = null

        fun ambil(context: Context): AdbHayolo =
            instance ?: synchronized(this) { instance ?: AdbHayolo(context).also { instance = it } }
    }
}
