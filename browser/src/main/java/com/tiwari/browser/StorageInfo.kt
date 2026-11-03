package com.tiwari.browser

import java.io.File

/** "App storage": sizes of the two folders Android gives this app (files and cache), counted from the folder itself and nothing else. Read-only, only totals are shown, no file names. */
object StorageInfo {
    const val MAX_ENTRIES = 200_000
    data class Size(val bytes: Long, val files: Int, val partial: Boolean)
    /** Adds up regular files under dir. Symbolic links are not followed. Stops at MAX_ENTRIES, or skips a folder it cannot list, and says so (partial). A missing folder is zero. */
    fun measure(dir: File?, max: Int = MAX_ENTRIES): Size {
        if (dir == null || !dir.exists()) return Size(0, 0, false)
        var bytes = 0L; var files = 0; var seen = 0; var partial = false
        val stack = ArrayDeque<File>(); stack.add(dir)
        while (stack.isNotEmpty() && !partial) {
            val d = stack.removeLast()
            val kids = try { d.listFiles() } catch (e: Exception) { null }
            if (kids == null) { partial = true; continue }   // a folder that could not be listed makes the total incomplete
            for (k in kids) {
                if (++seen > max) { partial = true; break }
                try {
                    if (java.nio.file.Files.isSymbolicLink(k.toPath())) continue
                    if (k.isDirectory) stack.add(k) else if (k.isFile) { bytes += k.length(); files++ }
                } catch (e: Exception) { }
            }
        }
        return Size(bytes, files, partial)
    }
    /** 1024-based, one decimal from KB up. */
    fun format(b: Long): String {
        if (b < 1024) return "$b B"
        val u = arrayOf("KB", "MB", "GB", "TB"); var v = b / 1024.0; var i = 0
        while (v >= 1024 && i < u.size - 1) { v /= 1024; i++ }
        return String.format(java.util.Locale.US, "%.1f %s", v, u[i])
    }
}
