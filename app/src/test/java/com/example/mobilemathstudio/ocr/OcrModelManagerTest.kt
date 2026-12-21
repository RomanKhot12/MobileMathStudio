package com.example.mobilemathstudio.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class OcrModelManagerTest {
    @Test
    fun zipSlipEntriesAreRejected() {
        val root = File(System.getProperty("java.io.tmpdir"), "ocr-zip-root").canonicalFile
        root.mkdirs()
        assertThrows(IllegalStateException::class.java) {
            OcrModelManager.resolveZipEntry(root, "../escape.txt")
        }
        assertThrows(IllegalStateException::class.java) {
            OcrModelManager.resolveZipEntry(root, "nested/../../outside.txt")
        }
        val safe = OcrModelManager.resolveZipEntry(root, "encoder_model.onnx")
        assertEquals(File(root, "encoder_model.onnx").canonicalFile, safe)
    }
}
