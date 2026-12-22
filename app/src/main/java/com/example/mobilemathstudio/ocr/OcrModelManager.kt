package com.example.mobilemathstudio.ocr

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Stores the unpacked Pix2Text-MFR INT8 bundle under `filesDir/ocr_model/v1/`.
 * Import, hashing and unpacking always run on [Dispatchers.IO].
 */
class OcrModelManager(context: Context) {
    private val appContext = context.applicationContext
    val modelDir: File = File(File(appContext.filesDir, "ocr_model"), "v1")
    @Volatile private var downloadCancelled = false

    fun cancelDownload() {
        downloadCancelled = true
    }

    fun isInstalled(): Boolean = REQUIRED_FILES.all { File(modelDir, it).isFile }

    fun unpackedBytes(): Long {
        if (!modelDir.isDirectory) return 0L
        return modelDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun installFromUri(
        uri: Uri,
        onProgress: (InstallProgress) -> Unit = {},
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stagingZip = File(appContext.cacheDir, "ocr_import.zip")
            val stagingDir = File(appContext.cacheDir, "ocr_unpack_staging")
            try {
                onProgress(InstallProgress.Copying)
                copyUri(uri, stagingZip)
                onProgress(InstallProgress.Verifying)
                verifyZip(stagingZip)
                onProgress(InstallProgress.Unpacking)
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                stagingDir.mkdirs()
                unpackZip(stagingZip, stagingDir)
                val unpacked = locateModelRoot(stagingDir)
                    ?: error("Archive is missing encoder_model.onnx, decoder_model.onnx, tokenizer.json or manifest.json")
                replaceModelDir(unpacked)
            } finally {
                stagingZip.delete()
                stagingDir.deleteRecursively()
            }
        }
    }

    suspend fun deleteModel(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = File(appContext.filesDir, "ocr_model")
            if (root.exists() && !root.deleteRecursively()) {
                error("Could not delete OCR model files")
            }
        }
    }

    private fun copyUri(uri: Uri, dest: File) {
        dest.parentFile?.mkdirs()
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        } ?: error("Could not open the selected archive")
        if (!dest.isFile || dest.length() <= 0L) error("Selected archive is empty")
    }

    private fun verifyZip(zip: File) {
        val digest = sha256(zip)
        if (!digest.equals(EXPECTED_SHA256, ignoreCase = true)) {
            error("SHA-256 mismatch: expected $EXPECTED_SHA256, got $digest")
        }
        ZipFile(zip).use { opened ->
            val names = opened.entries().asSequence().map { it.name }.toList()
            if (names.isEmpty()) error("ZIP archive is empty")
        }
    }

    private fun unpackZip(zip: File, destDir: File) {
        val destRoot = destDir.canonicalFile
        ZipFile(zip).use { opened ->
            val entries = opened.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val target = resolveZipEntry(destRoot, entry.name)
                if (entry.isDirectory) {
                    target.mkdirs()
                    continue
                }
                target.parentFile?.mkdirs()
                opened.getInputStream(entry).use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
            }
        }
    }

    private fun locateModelRoot(staging: File): File? {
        if (REQUIRED_FILES.all { File(staging, it).isFile }) return staging
        val nested = staging.walkTopDown().maxDepth(3).firstOrNull { dir ->
            dir.isDirectory && REQUIRED_FILES.all { File(dir, it).isFile }
        }
        return nested
    }

    private fun replaceModelDir(unpacked: File) {
        val parent = modelDir.parentFile ?: error("Missing OCR model parent")
        parent.mkdirs()
        if (modelDir.exists() && !modelDir.deleteRecursively()) {
            error("Could not replace the previous OCR model")
        }
        if (!unpacked.renameTo(modelDir)) {
            unpacked.copyRecursively(modelDir, overwrite = true)
            unpacked.deleteRecursively()
        }
        if (!isInstalled()) error("Unpacked model is incomplete")
    }

    suspend fun downloadAndInstall(
        onProgress: (DownloadProgress) -> Unit = {},
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stagingZip = File(appContext.cacheDir, "ocr_download.zip")
            val stagingDir = File(appContext.cacheDir, "ocr_unpack_staging")
            downloadCancelled = false
            try {
                downloadZip(stagingZip, onProgress)
                onProgress(DownloadProgress.Verifying)
                verifyZip(stagingZip)
                onProgress(DownloadProgress.Unpacking)
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                stagingDir.mkdirs()
                unpackZip(stagingZip, stagingDir)
                val unpacked = locateModelRoot(stagingDir)
                    ?: error("Archive is missing encoder_model.onnx, decoder_model.onnx, tokenizer.json or manifest.json")
                replaceModelDir(unpacked)
            } finally {
                stagingZip.delete()
                stagingDir.deleteRecursively()
            }
        }
    }

    private fun downloadZip(dest: File, onProgress: (DownloadProgress) -> Unit) {
        dest.parentFile?.mkdirs()
        val connection = (java.net.URL(DEFAULT_MODEL_URL).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) {
                error("Download failed: HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        if (downloadCancelled || Thread.currentThread().isInterrupted) error("Download cancelled")
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        copied += read
                        val percent = if (total > 0L) ((copied * 100L) / total).toInt().coerceIn(0, 100) else 0
                        onProgress(DownloadProgress.Downloading(percent, copied, total))
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (!dest.isFile || dest.length() <= 0L) error("Downloaded archive is empty")
    }

    companion object {
        const val DEFAULT_MODEL_URL =
            "https://github.com/RomanKhot12/MobileMathOCR-Models/releases/download/v1/mobile_math_ocr_v1.zip"
        const val EXPECTED_SHA256 =
            "885a547589721ca5577407e14b9fc5d2ed0c24c278bd24dbff3b40dacf608a91"
        val REQUIRED_FILES = listOf(
            "encoder_model.onnx",
            "decoder_model.onnx",
            "tokenizer.json",
            "manifest.json",
        )

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /**
         * Resolves a ZIP entry under [destRoot] and rejects zip-slip paths.
         */
        fun resolveZipEntry(destRoot: File, entryName: String): File {
            val normalized = entryName.replace('\\', '/')
            if (normalized.isBlank()) error("ZIP entry has an empty name")
            if (normalized.startsWith("/") || normalized.contains(":")) {
                error("ZIP entry escapes the destination: $entryName")
            }
            val parts = normalized.split('/')
            if (parts.any { it == ".." }) {
                error("ZIP entry escapes the destination: $entryName")
            }
            val target = File(destRoot, normalized).canonicalFile
            val rootPath = destRoot.canonicalFile.path
            val targetPath = target.path
            if (targetPath != rootPath && !targetPath.startsWith(rootPath + File.separator)) {
                error("ZIP entry escapes the destination: $entryName")
            }
            return target
        }
    }
}

enum class InstallProgress {
    Copying,
    Verifying,
    Unpacking,
}

sealed class DownloadProgress {
    data class Downloading(val percent: Int, val copied: Long, val total: Long) : DownloadProgress()
    data object Verifying : DownloadProgress()
    data object Unpacking : DownloadProgress()
}
