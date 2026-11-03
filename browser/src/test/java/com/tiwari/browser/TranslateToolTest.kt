package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test

/** Fixture mirrors the live Remote Settings catalog shape: pairs exist ONLY with English. */
class TranslateToolTest {
    private val langs = setOf("en", "hi", "ta", "ur", "mr")
    private val pairs = setOf("en" to "hi", "hi" to "en", "en" to "ta", "ta" to "en", "en" to "ur", "ur" to "en", "en" to "mr", "mr" to "en")

    @Test fun normalize_fullAndBaseAndUnknown() {
        assertEquals("en", TranslateTool.normalize("en-US", langs))
        assertEquals("hi", TranslateTool.normalize("HI", langs))
        assertEquals("ta", TranslateTool.normalize("ta_IN", langs))
        assertNull(TranslateTool.normalize("sa", langs))          // Sanskrit: no models exist
        assertNull(TranslateTool.normalize(null, langs))
        assertNull(TranslateTool.normalize("  ", langs))
    }

    @Test fun plan_directPair() {
        val p = TranslateTool.plan("hi", "en", langs, pairs)
        assertTrue(p.ok); assertEquals(listOf("hi" to "en"), p.pairs)
    }

    @Test fun plan_pivotThroughEnglish() {
        val p = TranslateTool.plan("hi-IN", "ta", langs, pairs)
        assertTrue(p.ok)
        assertEquals(listOf("hi" to "en", "en" to "ta"), p.pairs)
    }

    @Test fun plan_unsupportedSourceAndTargetAndSame() {
        assertEquals(TranslateTool.PlanError.UNSUPPORTED_SOURCE, TranslateTool.plan("sa", "en", langs, pairs).error)
        assertEquals(TranslateTool.PlanError.UNSUPPORTED_TARGET, TranslateTool.plan("en", "pa", langs, pairs).error)
        assertEquals(TranslateTool.PlanError.SAME_LANGUAGE, TranslateTool.plan("en-US", "en", langs, pairs).error)
        assertEquals(TranslateTool.PlanError.UNSUPPORTED_TARGET, TranslateTool.plan("hi", "ur" + "du", langs, pairs).error)
    }

    @Test fun missingModels_onlyUndownloadedPairs() {
        val p = TranslateTool.plan("hi", "ta", langs, pairs)
        assertEquals(listOf("hi" to "en", "en" to "ta"), TranslateTool.missingModels(p, emptySet()))
        assertEquals(listOf("en" to "ta"), TranslateTool.missingModels(p, setOf("hi" to "en")))
        assertEquals(emptyList<Pair<String,String>>(), TranslateTool.missingModels(p, p.pairs.toSet()))
    }

    @Test fun canAct_gating() {
        assertTrue(TranslateTool.canAct(false, "hi", "en", "x.in", emptySet(), langs))
        assertFalse(TranslateTool.canAct(true, "hi", "en", "x.in", emptySet(), langs))          // private tab
        assertFalse(TranslateTool.canAct(false, "hi", "en", "x.in", setOf("x.in"), langs))      // never-translate site
        assertFalse(TranslateTool.canAct(false, "en", "en", "x.in", emptySet(), langs))         // already target language
        assertFalse(TranslateTool.canAct(false, "sa", "en", "x.in", emptySet(), langs))         // unsupported page language
        assertFalse(TranslateTool.canAct(false, "hi", "pa", "x.in", emptySet(), langs))         // unsupported UI target
        assertFalse(TranslateTool.canAct(false, null, "en", "x.in", emptySet(), langs))         // unknown page language
    }

    @Test fun formatSize_engineBytesOnly() {
        assertEquals("23 MB", TranslateTool.formatSize(22_700_000))
        assertEquals("900 KB", TranslateTool.formatSize(900_000))
        assertEquals("", TranslateTool.formatSize(0))
        assertEquals("", TranslateTool.formatSize(-5))
    }

    @Test fun totalSize_sumsEngineValues() {
        assertEquals(44_200_000L, TranslateTool.totalSize(listOf(22_700_000, 21_500_000)))
        assertEquals(0L, TranslateTool.totalSize(emptyList()))
    }
}
