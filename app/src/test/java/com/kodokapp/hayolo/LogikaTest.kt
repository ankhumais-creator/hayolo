package com.kodokapp.hayolo

import com.kodokapp.hayolo.Bahasa
import com.kodokapp.hayolo.otomatis.Gembok
import com.kodokapp.hayolo.periksa.*
import org.bouncycastle.asn1.*
import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class LogikaTest {
    private fun h(t: Tes, n: Nilai) = Hasil(t, n, "x")
    private val semuaBagus = Tes.entries.map { h(it, Nilai.BAGUS) }
    private fun ganti(vararg baru: Hasil) = semuaBagus.filter { a -> baru.none { it.tes == a.tes } } + baru

    // Bahasa

    @Test fun `bahasa otomatis dari bahasa HP dan zona waktu`() {
        assertTrue(Bahasa.otomatisInggris(listOf("en"), "America/New_York"))
        assertFalse(Bahasa.otomatisInggris(listOf("en"), "Asia/Jakarta"))
        assertFalse(Bahasa.otomatisInggris(listOf("id"), "Europe/London"))
    }

    // Putusan

    @Test fun `semua bagus berarti aman`() = assertEquals(Vonis.AMAN, putuskan(semuaBagus).vonis)

    @Test fun `belum ada hasil berarti belum lengkap`() {
        val p = putuskan(emptyList())
        assertEquals(Vonis.BELUM_LENGKAP, p.vonis)
        assertEquals(Tes.entries.filter { it.penting }, p.belum)
    }

    @Test fun `tes penting yang kosong mencegah aman, yang biasa nggak`() {
        assertEquals(Vonis.BELUM_LENGKAP, putuskan(ganti(h(Tes.SIM, Nilai.DILEWATI))).vonis)
        assertEquals(Vonis.AMAN, putuskan(ganti(h(Tes.NFC, Nilai.TIDAK_TERBACA))).vonis)
    }

    @Test fun `catatan berarti tawar, tapi cuma kalau yang penting sudah dicek`() {
        assertEquals(Vonis.TAWAR, putuskan(ganti(h(Tes.GETAR, Nilai.CATATAN))).vonis)
        assertEquals(Vonis.BELUM_LENGKAP, putuskan(ganti(h(Tes.GETAR, Nilai.CATATAN), h(Tes.KREDIT, Nilai.DILEWATI))).vonis)
        assertEquals(Vonis.JANGAN_BELI, putuskan(ganti(h(Tes.AKSES, Nilai.BAHAYA), h(Tes.KREDIT, Nilai.DILEWATI))).vonis)
    }

    @Test fun `bahaya mengalahkan catatan dan jadi alasan pertama`() {
        val p = putuskan(ganti(h(Tes.SPEK, Nilai.CATATAN), h(Tes.AKSES, Nilai.BAHAYA)))
        assertEquals(Vonis.JANGAN_BELI, p.vonis)
        assertEquals(listOf(Tes.AKSES, Tes.SPEK), p.alasan.map { it.tes })
    }

    @Test fun `gabung dua sumber`() {
        val bagus = h(Tes.BOOTLOADER, Nilai.BAGUS); val catatan = h(Tes.BOOTLOADER, Nilai.CATATAN); val kosong = h(Tes.BOOTLOADER, Nilai.TIDAK_TERBACA)
        assertEquals(catatan, gabung(bagus, catatan))
        assertEquals(catatan, gabung(catatan, bagus))
        assertEquals(bagus, gabung(kosong, bagus))
        assertEquals(bagus, gabung(bagus, kosong))
        assertEquals(kosong, gabung(null, kosong))
    }

    // Spek

    @Test fun `ram dan memori dibulatkan ke ukuran jualan`() {
        val g = 1024.0 * 1024 * 1024
        for ((terbaca, dijual) in listOf(2.7 to 3, 3.6 to 4, 5.4 to 6, 7.3 to 8, 11.2 to 12, 15.1 to 16)) assertEquals(dijual, ramDijual((terbaca * g).toLong()))
        for ((terbaca, dijual) in listOf(64_000_000_000 to 64, 128_000_000_000 to 128, 256_000_000_000 to 256, 1_000_000_000_000 to 1024)) assertEquals(dijual, memoriDijual(terbaca))
    }

    @Test fun `spek kurang dari iklan itu bahaya, lebih nggak apa-apa`() {
        assertEquals(Nilai.BAHAYA, nilaiSpek(4, 64, 8, 256).nilai)
        assertEquals(Nilai.BAHAYA, nilaiSpek(8, 64, 8, 128).nilai)
        assertEquals(Nilai.BAGUS, nilaiSpek(8, 256, 8, 128).nilai)
        assertEquals(Nilai.BAGUS, nilaiSpek(8, 256, null, null).nilai)
    }

    @Test fun `merek serumpun dan nama pabrik umum nggak dituduh palsu`() {
        assertEquals(Nilai.BAGUS, nilaiMerek("POCO", "2311DRK48G", "Xiaomi").nilai)
        assertEquals(Nilai.BAGUS, nilaiMerek("samsung", "SM-A546E", "alps").nilai)
        assertEquals(Nilai.BAGUS, nilaiMerek("samsung", "SM-A546E", null).nilai)
        assertEquals(Nilai.BAHAYA, nilaiMerek("samsung", "SM-S928B", "TECNO").nilai)
    }

    // Baterai

    @Test fun `satuan arus dan tegangan disamakan`() {
        assertEquals(850, arusMa(-850_000)); assertEquals(850, arusMa(850)); assertNull(arusMa(0)); assertNull(arusMa(Int.MIN_VALUE))
        assertEquals(4111, teganganMv(4_111_511)); assertEquals(4111, teganganMv(4111)); assertNull(teganganMv(0))
    }

    @Test fun `beban wajar, soak, dan data mandek`() {
        val santai = List(5) { Contoh(4000, 300) }
        assertEquals(Nilai.BAGUS, nilaiBeban(santai, List(20) { Contoh(3850, 1800) }, 0, 36.0).nilai)
        assertEquals(Nilai.CATATAN, nilaiBeban(santai, List(20) { Contoh(3400, 1800) }, 0, 36.0).nilai)
        assertEquals(Nilai.CATATAN, nilaiBeban(santai, List(20) { Contoh(3900, 1800) }, 4, 36.0).nilai)
        assertEquals(Nilai.TIDAK_TERBACA, nilaiBeban(santai, List(20) { Contoh(4000, 300) }, 0, 36.0).nilai)
        assertEquals(Nilai.BAGUS, nilaiBeban(santai, List(20) { Contoh(3850, null) }, 0, 36.0).nilai)
    }

    @Test fun `kesehatan baterai dari tiap merek`() {
        val xiaomi = "charge_full=3984000\ncharge_full_design=4000000\ncycle_count=686"
        val samsung = "Current Battery Service state:\n  AC powered: false\n  level: 66\n  mSavedBatteryAsoc: 78\n  mSavedBatteryUsage: 33248"
        val aosp = "  Estimated battery capacity: 5000 mAh\n  Last learned battery capacity: 4350 mAh\n  Min learned battery capacity: 4300 mAh"
        fun k(resmi: Int? = null, b: String = "", s: String = "", t: String = "") = PembacaRiwayat.kesehatan(resmi, b, s, t)
        k(s = xiaomi).let { assertEquals(Nilai.BAGUS, it.nilai); assertTrue(it.isi, "3984 mAh dari 4000 mAh" in it.isi) }
        k(b = samsung).let { assertEquals(Nilai.CATATAN, it.nilai); assertTrue(it.isi, "78%" in it.isi) }
        k(t = aosp).let { assertEquals(Nilai.BAGUS, it.nilai); assertTrue(it.isi, "87%" in it.isi) }
        assertTrue("91%" in k(resmi = 91, s = xiaomi).isi)
        assertEquals(Nilai.TIDAK_TERBACA, k().nilai)
        assertEquals(Nilai.TIDAK_TERBACA, k(b = "  mSavedBatteryAsoc: -1").nilai)
        assertEquals(Nilai.TIDAK_TERBACA, k(s = "charge_full=100\ncharge_full_design=5000000").nilai)
        assertEquals(686, PembacaRiwayat.siklus("", xiaomi))
        assertNull(PembacaRiwayat.siklus("", "cycle_count=0"))
    }

    // Riwayat

    private val kini = System.currentTimeMillis()
    private fun baris(jamLalu: Int, tag: String) =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(kini - jamLalu * 3_600_000L)) + " $tag (compressed text, 1234 bytes)"
    private fun dropbox(vararg b: String) = "Drop box contents: ${b.size} entries\nMax entries: 1000\n\n" + b.joinToString("\n")
    private fun detikLalu(hari: Int) = (kini - hari * 86_400_000L) / 1000

    @Test fun `restart dihitung dari catatan yang masih baru`() {
        fun r(d: String, b: String = "") = PembacaRiwayat.restart(d, b, kini)
        val sehat = r(dropbox(baris(5, "SYSTEM_BOOT"), baris(4, "data_app_crash")), "reboot,userrequested,${detikLalu(1)}")
        assertEquals(Nilai.BAGUS, sehat.nilai)
        assertTrue(sehat.isi, sehat.isi.startsWith("Nggak ada"))
        assertEquals(Nilai.CATATAN, r("", "kernel_panic,sysrq,${detikLalu(1)}\nwatchdog,,${detikLalu(2)}\nreboot,ota,${detikLalu(3)}").nilai)
        assertEquals(Nilai.BAGUS, r("", "kernel_panic,sysrq,${detikLalu(90)}\nkernel_panic,sysrq,${detikLalu(91)}").nilai)
        assertEquals(Nilai.CATATAN, r(dropbox(baris(5, "system_server_watchdog"), baris(20, "SYSTEM_RESTART"), baris(40, "SYSTEM_RESTART"))).nilai)
        // Satu kejadian yang menulis tiga catatan tetap satu kejadian.
        assertEquals(Nilai.BAGUS, r(dropbox(baris(5, "system_server_watchdog"), baris(5, "SYSTEM_RESTART"), baris(5, "system_server_crash"))).nilai)
        assertEquals(Nilai.TIDAK_TERBACA, r("", "").nilai)
        assertEquals(Nilai.TIDAK_TERBACA, r("Drop box contents: 0 entries").nilai)
    }

    @Test fun `akun pengunci masuk daftar sebelum bayar`() {
        assertNull(PembacaRiwayat.akun("\n").sebelumBayar)
        val a = PembacaRiwayat.akun("com.google\ncom.whatsapp\ncom.xiaomi")
        assertTrue(a.isi, "Google, Xiaomi" in a.isi)
        assertTrue(a.sebelumBayar!!, "keluar dari akun Google, Xiaomi" in a.sebelumBayar!!)
        assertFalse("keluar" in PembacaRiwayat.akun("com.whatsapp").sebelumBayar!!)
    }

    @Test fun `kunci cicilan`() {
        val normal = "Current Device Policy Manager state:\n  Immutable state:\n    mHasFeature=true\n  Enabled Device Admins (User 0, provisioningState: 0):\n"
        val pemilik = "Current Device Policy Manager state:\n  Device Owner: \n    admin=ComponentInfo{com.kredit.lock/com.kredit.lock.Admin}\n    name=\n    package=com.kredit.lock\n"
        fun k(d: String, p: Map<String, String> = emptyMap(), pkt: String = "") = PembacaRiwayat.kredit(d, p, pkt)
        assertEquals(Nilai.BAGUS, k(normal, pkt = "package:com.google.android.devicelockcontroller\npackage:com.samsung.android.kgclient").nilai)
        k(pemilik).let { assertEquals(Nilai.BAHAYA, it.nilai); assertTrue(it.isi, "com.kredit.lock)" in it.isi) }
        assertEquals(Nilai.BAHAYA, k(normal, mapOf("knox.kg.state" to "Locked")).nilai)
        assertEquals(Nilai.BAGUS, k(normal, mapOf("knox.kg.state" to "Completed")).nilai)
        assertEquals(Nilai.BAHAYA, k(normal, pkt = "package:com.google.android.apps.devicelock").nilai)
        assertEquals(Nilai.TIDAK_TERBACA, k("").nilai)
    }

    @Test fun `getprop dan bootloader`() {
        val p = PembacaRiwayat.bacaProp("[ro.boot.verifiedbootstate]: [orange]\r\n[ro.boot.flash.locked]: [0]\n[persist.x]: [a\nb]\n[ro.product.vendor.brand]: [POCO]".replace("\r", ""))
        assertEquals("POCO", p["ro.product.vendor.brand"])
        assertEquals(Nilai.CATATAN, PembacaRiwayat.bootloader(p)!!.nilai)
        assertEquals(Nilai.BAGUS, PembacaRiwayat.bootloader(mapOf("ro.boot.verifiedbootstate" to "green", "ro.boot.flash.locked" to "1"))!!.nilai)
        assertEquals(Nilai.CATATAN, PembacaRiwayat.bootloader(mapOf("ro.boot.verifiedbootstate" to "green", "ro.boot.flash.locked" to "1", "ro.boot.warranty_bit" to "1"))!!.nilai)
        assertNull(PembacaRiwayat.bootloader(emptyMap()))
    }

    // Suara

    private fun rekaman(keras: Double, f: Double = 1000.0, derau: Double = 200.0) = Random(1).let { r ->
        ShortArray(22_050) { (sin(2 * PI * f * it / 44_100) * keras + r.nextDouble(-derau, derau)).toInt().toShort() }
    }

    @Test fun `nada ketemu di antara derau`() {
        assertTrue(porsiNadaStabil(rekaman(3000.0), 44_100, 1000.0) > 0.9)
        assertTrue(porsiNadaStabil(rekaman(0.0), 44_100, 1000.0) < 0.05)
        assertTrue(porsiNadaStabil(rekaman(3000.0, f = 2600.0), 44_100, 1000.0) < 0.05)
        assertEquals(0.0, porsiNadaStabil(ShortArray(0), 44_100, 1000.0), 0.0)
    }

    @Test fun `nilai suara`() {
        assertEquals(Nilai.BAGUS, nilaiSuara(listOf(.01, .01), listOf(.8, .5), true).nilai)
        assertEquals(Nilai.CATATAN, nilaiSuara(listOf(.01, .01), listOf(.8, .02), true).nilai)
        assertEquals(Nilai.CATATAN, nilaiSuara(listOf(.01, .01), listOf(.01, .01), true).nilai)
        assertTrue("Mikrofonnya" in nilaiSuara(listOf(.0, .0), listOf(.0, .0), false).isi)
    }

    // Attestation

    private fun bukti(tingkat: Int, terkunci: Boolean, keadaan: Int, pakaiAkar: Boolean = true): ByteArray {
        val akar = DERSequence(arrayOf(DEROctetString(ByteArray(32)), ASN1Boolean.getInstance(terkunci), ASN1Enumerated(keadaan), DEROctetString(ByteArray(32))))
        val keras = ASN1EncodableVector().apply {
            add(DERTaggedObject(true, 2, ASN1Integer(3)))
            if (pakaiAkar) add(DERTaggedObject(true, 704, akar))
            add(DERTaggedObject(true, 706, ASN1Integer(202611)))
        }
        val isi = DERSequence(
            arrayOf(
                ASN1Integer(300), ASN1Enumerated(tingkat), ASN1Integer(300), ASN1Enumerated(tingkat),
                DEROctetString(ByteArray(16)), DEROctetString(ByteArray(0)), DERSequence(), DERSequence(keras),
            ),
        )
        return DEROctetString(isi.encoded).encoded
    }

    @Test fun `bukti bootloader dari chip`() {
        Gembok.bacaBukti(bukti(1, true, 0))!!.let { assertTrue(it.dariPerangkatKeras && it.terkunci); assertEquals(0, it.keadaan) }
        Gembok.bacaBukti(bukti(2, false, 2))!!.let { assertFalse(it.terkunci); assertEquals(2, it.keadaan) }
        assertFalse(Gembok.bacaBukti(bukti(0, true, 0))!!.dariPerangkatKeras)
        assertNull(Gembok.bacaBukti(bukti(1, true, 0, pakaiAkar = false)))
    }
}
