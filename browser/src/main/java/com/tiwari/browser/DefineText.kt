package com.tiwari.browser

/** The words shown in the Define sheet. Plain text only; the provider's definitions are shown as given, no examples. */
object DefineText {
    fun render(r: Dictionary.Result, word: String, t: (Int) -> String): String = when (r) {
        is Dictionary.Result.Found -> r.entries.joinToString("\n\n") { e ->
            (if (e.pos.isNotEmpty()) e.pos + "\n" else "") + e.defs.mapIndexed { i, d -> "${i + 1}. ${d.text}" }.joinToString("\n")
        } + "\n\n" + t(R.string.s_define_source) + "\n" + Dictionary.entryUrl(word) + "\nhttps://creativecommons.org/licenses/by-sa/4.0/"
        Dictionary.Result.NotFound -> t(R.string.s_define_not_found)
        Dictionary.Result.Offline -> t(R.string.s_define_offline)
        Dictionary.Result.Busy -> t(R.string.s_define_busy)
        Dictionary.Result.Bad -> t(R.string.s_define_bad)
    }
}
