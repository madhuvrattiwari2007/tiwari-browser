package com.tiwari.browser

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Writes the REAL generated page data of every finished in-tab page to /tmp/docs so it can be rendered and looked at. Not an assertion test. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class InternalDocDumpTest {
    @Test fun dump() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); java.io.File("/tmp/docs").mkdirs()
        for ((addr, pg) in InternalPages.listed) { val d = InternalDocs.build(a, pg, addr) ?: continue; java.io.File("/tmp/docs/" + addr.removePrefix("tiwari://") + ".txt").writeText(InternalDoc.url(d)) }
    }
}
