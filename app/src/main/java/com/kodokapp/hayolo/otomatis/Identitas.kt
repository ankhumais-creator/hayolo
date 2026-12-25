package com.kodokapp.hayolo.otomatis

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.storage.StorageManager
import com.kodokapp.hayolo.periksa.memoriDijual
import com.kodokapp.hayolo.periksa.ramDijual
import com.kodokapp.hayolo.t

data class Identitas(
    val nama: String,
    val android: String,
    val chipset: String,
    val gpu: String,
    val ram: Int,
    val memori: Int,
) {
    /** Diterjemahkan waktu ditampilkan, karena identitasnya cuma dibaca sekali. */
    val namaGpu get() = gpu.ifEmpty { t("nggak kebaca", "can’t read") }
}

fun bacaIdentitas(context: Context): Identitas {
    val info = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val penyimpanan = context.getSystemService(StorageStatsManager::class.java).getTotalBytes(StorageManager.UUID_DEFAULT)
    return Identitas(
        nama = if (Build.MODEL.startsWith(Build.BRAND, true)) Build.MODEL else "${Build.BRAND.replaceFirstChar(Char::uppercase)} ${Build.MODEL}",
        android = "Android ${Build.VERSION.RELEASE}",
        chipset = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE,
        gpu = runCatching(::bacaGpu).getOrDefault(""),
        ram = ramDijual(info.totalMem),
        memori = memoriDijual(penyimpanan),
    )
}

/** Nama GPU cuma bisa ditanya lewat konteks OpenGL, jadi dibuat satu yang nggak kelihatan. */
private fun bacaGpu(): String {
    val layar = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    EGL14.eglInitialize(layar, IntArray(1), 0, IntArray(1), 0)
    val pilihan = arrayOfNulls<EGLConfig>(1)
    EGL14.eglChooseConfig(
        layar,
        intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE),
        0, pilihan, 0, 1, IntArray(1), 0,
    )
    val konteks = EGL14.eglCreateContext(layar, pilihan[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
    val bidang = EGL14.eglCreatePbufferSurface(layar, pilihan[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
    try {
        EGL14.eglMakeCurrent(layar, bidang, bidang, konteks)
        return GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
    } finally {
        EGL14.eglMakeCurrent(layar, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(layar, bidang)
        EGL14.eglDestroyContext(layar, konteks)
    }
}
