package com.kodokapp.hayolo.otomatis

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import com.kodokapp.hayolo.periksa.Hasil
import com.kodokapp.hayolo.periksa.Nilai
import com.kodokapp.hayolo.periksa.PembacaRiwayat
import com.kodokapp.hayolo.periksa.Tes
import com.kodokapp.hayolo.t
import org.bouncycastle.asn1.ASN1Boolean
import org.bouncycastle.asn1.ASN1Enumerated
import org.bouncycastle.asn1.ASN1OctetString
import org.bouncycastle.asn1.ASN1Sequence
import org.bouncycastle.asn1.ASN1TaggedObject
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec

data class BuktiBoot(val dariPerangkatKeras: Boolean, val terkunci: Boolean, val keadaan: Int)

/** Chip keamanan HP menandatangani keadaan bootloader-nya, jadi susah dibohongi dari sisi sistem. */
object Gembok {
    private const val OID_BUKTI = "1.3.6.1.4.1.11129.2.1.17"
    private const val TAG_ROOT_OF_TRUST = 704
    private const val ALIAS = "hayolo_bukti"

    /** SHA-256 kunci publik dari https://android.googleapis.com/attestation/root, diambil 2026-12-24. */
    private val ROOT_GOOGLE = setOf(
        "feb2ea7551ee316ed4bb443c8293b884dbfdea40b603ee3e4f4a897e4580fbae",
        "3ee44512a1af2beb39c889490c60ea3f82e43f5d5a5532f5ab9419f676cd07ec",
        "448683040b314116a2de8d318812da1d14ee2102a661859d8a8750ab1e4234c1",
    )

    fun periksa(): Hasil {
        val rantai = runCatching { buatRantai() }.onFailure { Log.w("Hayolo", "attestation: $it") }.getOrNull()
        val bukti = rantai?.firstOrNull()?.getExtensionValue(OID_BUKTI)?.let { runCatching { bacaBukti(it) }.getOrNull() }
        return when {
            rantai == null || bukti == null || !bukti.dariPerangkatKeras ->
                Hasil(Tes.BOOTLOADER, Nilai.TIDAK_TERBACA, t("Chip keamanannya nggak ngasih bukti.", "The security chip gave no proof."))
            !rantaiGoogle(rantai) ->
                Hasil(Tes.BOOTLOADER, Nilai.TIDAK_TERBACA, t("Buktinya bukan dari Google, jadi nggak bisa dipastikan.", "The proof isn’t signed by Google, so it can’t be confirmed."))
            !bukti.terkunci || bukti.keadaan != 0 -> Hasil(Tes.BOOTLOADER, Nilai.CATATAN, PembacaRiwayat.BOOTLOADER_TERBUKA)
            else -> Hasil(Tes.BOOTLOADER, Nilai.BAGUS, PembacaRiwayat.BOOTLOADER_TERKUNCI)
        }
    }

    private fun buatRantai(): List<X509Certificate> {
        val gudang = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        try {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .setAttestationChallenge(ByteArray(16).also(SecureRandom()::nextBytes))
                        .build(),
                )
            }.generateKeyPair()
            return gudang.getCertificateChain(ALIAS).map { it as X509Certificate }
        } finally {
            runCatching { gudang.deleteEntry(ALIAS) }
        }
    }

    private fun rantaiGoogle(rantai: List<X509Certificate>): Boolean {
        val sah = runCatching { rantai.zipWithNext { anak, induk -> anak.verify(induk.publicKey) } }.isSuccess
        val sidik = MessageDigest.getInstance("SHA-256").digest(rantai.last().publicKey.encoded).joinToString("") { "%02x".format(it) }
        return sah && sidik in ROOT_GOOGLE
    }

    /** [ekstensi]: isi mentah getExtensionValue, yaitu KeyDescription yang dibungkus OCTET STRING. */
    fun bacaBukti(ekstensi: ByteArray): BuktiBoot? {
        val isi = ASN1Sequence.getInstance(ASN1OctetString.getInstance(ekstensi).octets)
        val tingkat = ASN1Enumerated.getInstance(isi.getObjectAt(1)).value.toInt()
        val akar = ASN1Sequence.getInstance(isi.getObjectAt(7))
            .map { ASN1TaggedObject.getInstance(it) }
            .firstOrNull { it.tagNo == TAG_ROOT_OF_TRUST }
            ?.let { ASN1Sequence.getInstance(it, true) } ?: return null
        return BuktiBoot(
            dariPerangkatKeras = tingkat > 0,
            terkunci = ASN1Boolean.getInstance(akar.getObjectAt(1)).isTrue,
            keadaan = ASN1Enumerated.getInstance(akar.getObjectAt(2)).value.toInt(),
        )
    }
}
