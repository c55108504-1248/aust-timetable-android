package cn.aust.mytimetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondClassFileChooserTest {

    @Test
    fun nineXueqiHomeworkAcceptStarMultipleNormalizesToAnyMime() {
        val spec = buildWebFileChooserSpec(
            acceptTypes = arrayOf("*"),
            allowMultiple = true,
        )
        assertEquals("*/*", spec.primaryMimeType)
        assertEquals(emptyList<String>(), spec.extraMimeTypes)
        assertTrue(spec.allowMultiple)
        assertEquals("选择要上传的文件", resolveWebFileChooserTitle(null, spec))
    }

    @Test
    fun nullEmptyAndBlankAcceptTypesFallbackToAnyMime() {
        val inputs = listOf(
            null,
            emptyArray(),
            arrayOf(""),
            arrayOf("   "),
            arrayOf(" , "),
        )
        for (input in inputs) {
            val spec = buildWebFileChooserSpec(acceptTypes = input, allowMultiple = false)
            assertEquals("*/*", spec.primaryMimeType)
            assertEquals(emptyList<String>(), spec.extraMimeTypes)
            assertFalse(spec.allowMultiple)
        }
    }

    @Test
    fun imageWildcardUsesSingleImageMimeAndImageTitle() {
        val spec = buildWebFileChooserSpec(
            acceptTypes = arrayOf("image/*"),
            allowMultiple = false,
        )
        assertEquals("image/*", spec.primaryMimeType)
        assertEquals(emptyList<String>(), spec.extraMimeTypes)
        assertEquals("选择图片", resolveWebFileChooserTitle(null, spec))
        assertEquals("上传凭证", resolveWebFileChooserTitle("  上传凭证  ", spec))
    }

    @Test
    fun normalizesImageJpgAndCollapsesSubtypesUnderWildcard() {
        val jpgSpec = buildWebFileChooserSpec(
            acceptTypes = arrayOf("image/jpg"),
            allowMultiple = false,
        )
        assertEquals("image/jpeg", jpgSpec.primaryMimeType)
        assertEquals(emptyList<String>(), jpgSpec.extraMimeTypes)
        assertEquals("选择图片", resolveWebFileChooserTitle(null, jpgSpec))

        val collapsedSpec = buildWebFileChooserSpec(
            acceptTypes = arrayOf("image/*", "image/jpeg", "image/png"),
            allowMultiple = true,
        )
        assertEquals("image/*", collapsedSpec.primaryMimeType)
        assertEquals(emptyList<String>(), collapsedSpec.extraMimeTypes)
        assertEquals("选择图片", resolveWebFileChooserTitle(null, collapsedSpec))
    }

    @Test
    fun splitsCommaSeparatedExtensionsAndMapsMimeTypes() {
        val mediaAndPdf = buildWebFileChooserSpec(
            acceptTypes = arrayOf(".jpg,.png,.pdf"),
            allowMultiple = true,
        )
        assertEquals("*/*", mediaAndPdf.primaryMimeType)
        assertEquals(
            listOf("image/jpeg", "image/png", "application/pdf"),
            mediaAndPdf.extraMimeTypes,
        )
        assertEquals("选择要上传的文件", resolveWebFileChooserTitle(null, mediaAndPdf))

        val officeDocs = buildWebFileChooserSpec(
            acceptTypes = arrayOf(".docx", ".xlsx"),
            allowMultiple = false,
        )
        assertEquals("*/*", officeDocs.primaryMimeType)
        assertEquals(
            listOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            ),
            officeDocs.extraMimeTypes,
        )
    }

    @Test
    fun unknownExtensionOrMalformedMimeFallsBackToAnyMime() {
        val unknownExt = buildWebFileChooserSpec(
            acceptTypes = arrayOf(".pdf", ".mycustom"),
            allowMultiple = true,
        )
        assertEquals("*/*", unknownExt.primaryMimeType)
        assertEquals(emptyList<String>(), unknownExt.extraMimeTypes)

        val malformedMime = buildWebFileChooserSpec(
            acceptTypes = arrayOf("invalid"),
            allowMultiple = false,
        )
        assertEquals("*/*", malformedMime.primaryMimeType)
        assertEquals(emptyList<String>(), malformedMime.extraMimeTypes)
    }

    @Test
    fun selectFileChooserResultsHandlesCancelSingleMultiAndDedup() {
        assertNull(
            selectFileChooserResults(
                resultOk = false,
                clipItems = listOf("a"),
                singleItem = "b",
                allowMultiple = true,
            ),
        )
        assertNull(
            selectFileChooserResults<String>(
                resultOk = true,
                clipItems = emptyList(),
                singleItem = null,
                allowMultiple = true,
            ),
        )
        assertEquals(
            listOf("single"),
            selectFileChooserResults(
                resultOk = true,
                clipItems = emptyList(),
                singleItem = "single",
                allowMultiple = true,
            ),
        )
        assertEquals(
            listOf("a", "b"),
            selectFileChooserResults(
                resultOk = true,
                clipItems = listOf("a", "b"),
                singleItem = null,
                allowMultiple = true,
            ),
        )
        assertEquals(
            listOf("a", "b"),
            selectFileChooserResults(
                resultOk = true,
                clipItems = listOf("a", "b", "a"),
                singleItem = "a",
                allowMultiple = true,
            ),
        )
        assertEquals(
            listOf("first"),
            selectFileChooserResults(
                resultOk = true,
                clipItems = listOf("first", "second"),
                singleItem = null,
                allowMultiple = false,
            ),
        )
    }

    @Test
    fun pendingFileChooserRelayDeliversAtMostOnceAndCancelsPrevious() {
        val relay = PendingFileChooserRelay<String>()
        val firstResults = mutableListOf<String?>()
        val secondResults = mutableListOf<String?>()

        relay.begin(allowMultiple = true) { firstResults.add(it) }
        assertTrue(relay.pendingAllowMultiple)

        relay.begin(allowMultiple = false) { secondResults.add(it) }
        assertEquals(listOf<String?>(null), firstResults)
        assertFalse(relay.pendingAllowMultiple)

        relay.complete("chosen")
        relay.complete("duplicate")
        assertEquals(listOf<String?>("chosen"), secondResults)

        relay.cancelPending()
        assertEquals(listOf<String?>("chosen"), secondResults)

        val thirdResults = mutableListOf<String?>()
        relay.begin(allowMultiple = true) { thirdResults.add(it) }
        relay.cancelPending()
        relay.cancelPending()
        assertEquals(listOf<String?>(null), thirdResults)
    }
}
