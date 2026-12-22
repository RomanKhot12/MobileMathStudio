package com.example.mobilemathstudio.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GithubOcrReleaseTest {
    @Test
    fun parsesTagZipUrlAndShaDigest() {
        val json = """
            {
              "tag_name": "v1",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "mobile_math_ocr_v1.zip",
                  "browser_download_url": "https://github.com/RomanKhot12/MobileMathOCR-Models/releases/download/v1/mobile_math_ocr_v1.zip",
                  "digest": "sha256:885a547589721ca5577407e14b9fc5d2ed0c24c278bd24dbff3b40dacf608a91"
                }
              ]
            }
        """.trimIndent()
        val asset = GithubOcrRelease.parse(json)
        assertEquals("v1", asset.tagName)
        assertEquals(
            "https://github.com/RomanKhot12/MobileMathOCR-Models/releases/download/v1/mobile_math_ocr_v1.zip",
            asset.downloadUrl,
        )
        assertEquals(
            "885a547589721ca5577407e14b9fc5d2ed0c24c278bd24dbff3b40dacf608a91",
            asset.sha256,
        )
    }

    @Test
    fun comparesLocalAndRemoteModelVersions() {
        assertEquals(0, GithubOcrRelease.compareVersions("v1", "v1"))
        assertTrue(GithubOcrRelease.compareVersions("v1", "v2") < 0)
        assertTrue(GithubOcrRelease.compareVersions("v1", "v1.1") < 0)
        assertEquals("v1", GithubOcrRelease.displayVersion("1"))
    }

    @Test
    fun failedActivationLeavesTheWorkingModelUntouched() {
        val root = File(System.getProperty("java.io.tmpdir"), "ocr-activate-${System.nanoTime()}")
        val live = File(root, "v1")
        val staging = File(root, "staging")
        try {
            live.mkdirs()
            File(live, "encoder_model.onnx").writeText("live-encoder")
            File(live, "decoder_model.onnx").writeText("live-decoder")
            File(live, "tokenizer.json").writeText("live-tokenizer")
            File(live, "manifest.json").writeText("""{"version":1}""")
            staging.mkdirs()
            File(staging, "encoder_model.onnx").writeText("new-encoder")

            val failed = runCatching { OcrModelActivation.activate(live, staging) }
            assertTrue(failed.isFailure)
            assertEquals("live-encoder", File(live, "encoder_model.onnx").readText())
            assertEquals("live-decoder", File(live, "decoder_model.onnx").readText())
            assertTrue(OcrModelActivation.isComplete(live))
        } finally {
            root.deleteRecursively()
        }
    }
}
