package com.example.mobilemathstudio.ocr

import java.io.File

/**
 * Replaces the working model folder only after the staged copy is complete.
 * A failed swap puts the previous folder back.
 */
object OcrModelActivation {
    fun isComplete(dir: File): Boolean =
        OcrModelManager.REQUIRED_FILES.all { File(dir, it).isFile }

    fun activate(liveDir: File, stagedRoot: File) {
        if (!isComplete(stagedRoot)) {
            error("Staged OCR model is incomplete")
        }
        val parent = liveDir.parentFile ?: error("Missing OCR model parent")
        parent.mkdirs()
        val backup = File(parent, liveDir.name + ".bak")
        if (backup.exists() && !backup.deleteRecursively()) {
            error("Could not clear the previous OCR backup")
        }
        val hadLive = liveDir.exists()
        if (hadLive && !liveDir.renameTo(backup)) {
            error("Could not set aside the current OCR model")
        }
        try {
            if (!stagedRoot.renameTo(liveDir)) {
                stagedRoot.copyRecursively(liveDir, overwrite = true)
                stagedRoot.deleteRecursively()
            }
            if (!isComplete(liveDir)) error("Unpacked model is incomplete")
            backup.deleteRecursively()
        } catch (error: Throwable) {
            liveDir.deleteRecursively()
            if (hadLive && backup.exists()) backup.renameTo(liveDir)
            throw error
        }
    }
}
