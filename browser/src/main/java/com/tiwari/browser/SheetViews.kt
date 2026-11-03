package com.tiwari.browser

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** The bottom-sheet / menu building blocks, split out of MainActivity so they can also be drawn on their own (no engine needed). Same look as before. */
object SheetViews {
    private fun px(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun text(ctx: Context, t: String, sz: Float, col: Int, bold: Boolean = false) = TextView(ctx).apply {
        text = t; textSize = sz; setTextColor(col); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun card(ctx: Context, priv: Boolean, top: Boolean): LinearLayout {
        val dark = priv || Theme.dark(ctx)
        val bg = if (dark) Theme.pc(priv, 0xFF262638.toInt()) else if (Look.fresh(ctx)) 0xFFFAF9FF.toInt() else 0xFFFFFFFF.toInt()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(ctx, 14), px(ctx, 8), px(ctx, 14), px(ctx, 10))
            background = GradientDrawable().apply {
                setColor(bg); val r = px(ctx, if (Look.fresh(ctx)) 28 else 24).toFloat(); cornerRadii = if (top) floatArrayOf(r, r, r, r, r, r, r, r) else floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(px(ctx, 1), if (dark) Theme.pc(priv, 0xFF3A3A52.toInt()) else if (Look.fresh(ctx)) 0xFFE3E1F5.toInt() else 0xFFE5E7EB.toInt())
            }
        }
        val handle = View(ctx).apply { background = GradientDrawable().apply { setColor(if (dark) Theme.pc(priv, 0xFF55556B.toInt()) else 0xFFD1D5DB.toInt()); cornerRadius = px(ctx, 2).toFloat() } }
        if (!top) card.addView(handle, LinearLayout.LayoutParams(px(ctx, 36), px(ctx, 4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = px(ctx, 8) })
        return card
    }

    fun row(ctx: Context, priv: Boolean, icon: String, label: String, sub: String?, onClick: () -> Unit, trailing: View? = null, danger: Boolean = false, subLines: Int = 2): View {
        fun px(v: Int) = px(ctx, v)
        val dark = priv || Theme.dark(ctx)
        val ink = if (danger) 0xFFDC2626.toInt() else if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val subInk = if (dark) Theme.pc(priv, 0xFFB4B6C4.toInt()) else 0xFF6B7280.toInt()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(50); setPadding(px(8), px(4), px(8), px(4))
            isClickable = true; isFocusable = true
            val tv = android.util.TypedValue(); context.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true); setBackgroundResource(tv.resourceId)
            contentDescription = label + (if (sub != null) ", $sub" else "")
            setOnClickListener { onClick() }
            Motion.press(this)
        }
        val ic: View = (if (icon.startsWith("@")) ImageView(ctx).apply { setImageResource(ctx.resources.getIdentifier(icon.substring(1), "drawable", ctx.packageName)); setColorFilter(if (Look.fresh(ctx) && !dark && !danger) Look.accentFill(ctx) else ink); setPadding(px(8), px(8), px(8), px(8)) } else text(ctx, icon, 20f, ink)).apply { if (this is TextView) gravity = Gravity.CENTER; background = GradientDrawable().apply { setColor(if (dark) Theme.pc(priv, 0xFF34344A.toInt()) else if (Look.fresh(ctx)) 0xFFEAE8FF.toInt() else 0xFFF0F1F5.toInt()); cornerRadius = px(if (Look.fresh(ctx)) 18 else 12).toFloat() } }
        row.addView(ic, LinearLayout.LayoutParams(px(36), px(36)).apply { rightMargin = px(12) })
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(text(ctx, label, 14.5f, ink, true))
        if (sub != null) col.addView(text(ctx, sub, 12.5f, subInk).apply { maxLines = subLines })
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (trailing != null) row.addView(trailing)
        return row
    }

    /** Thin separator between menu groups. */
    fun divider(ctx: Context, priv: Boolean): View {
        val dark = priv || Theme.dark(ctx)
        return View(ctx).apply {
            setBackgroundColor(if (dark) Theme.pc(priv, 0xFF3A3A52.toInt()) else 0xFFE5E7EB.toInt())
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply { topMargin = px(ctx, 6); bottomMargin = px(ctx, 6); leftMargin = px(ctx, 6); rightMargin = px(ctx, 6) }
        }
    }

    class FindBar(val view: LinearLayout, val field: android.widget.EditText, val info: TextView, val prev: TextView, val next: TextView, val close: TextView, val matchCase: TextView, val wholeWord: TextView)

    /** Find-in-page bar: stays on the page (not a dialog) so the page and the highlighted match remain visible. Wiring to the engine stays in the activity. */
    fun findBar(ctx: Context, priv: Boolean, hint: String, prevLabel: String, nextLabel: String, closeLabel: String, caseLabel: String = "", wordLabel: String = ""): FindBar {
        val dark = priv || Theme.dark(ctx)
        val ink = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val sub = if (dark) Theme.pc(priv, 0xFFB4B6C4.toInt()) else 0xFF6B7280.toInt()
        fun btn(glyph: String, desc: String) = TextView(ctx).apply {
            text = glyph; textSize = 30f; setTextColor(ink); gravity = Gravity.CENTER; contentDescription = desc; isClickable = true; isFocusable = true
            minWidth = px(ctx, 44); minHeight = px(ctx, 44)
        }
        val et = android.widget.EditText(ctx).apply {
            setSingleLine(); this.hint = hint; setTextColor(ink); setHintTextColor(sub); textSize = 16f
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        val info = TextView(ctx).apply { setTextColor(sub); textSize = 13f; setPadding(px(ctx, 6), 0, px(ctx, 6), 0); maxLines = 1 }
        fun tog(glyph: String, desc: String) = TextView(ctx).apply {
            text = glyph; textSize = 13f; setTextColor(sub); gravity = Gravity.CENTER; contentDescription = desc; isClickable = true; isFocusable = true
            minWidth = px(ctx, 44); minHeight = px(ctx, 36); setPadding(px(ctx, 8), 0, px(ctx, 8), px(ctx, 4)); setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val mcase = tog("Aa", caseLabel); val mword = tog("ab", wordLabel)
        val prev = btn("\u2039", prevLabel); val next = btn("\u203A", nextLabel); val close = btn("\u2715", closeLabel)
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(ctx, 14), px(ctx, 6), px(ctx, 8), px(ctx, 6)); elevation = px(ctx, 8).toFloat()
            background = GradientDrawable().apply {
                setColor(if (dark) Theme.pc(priv, 0xFF262638.toInt()) else 0xFFFFFFFF.toInt()); val r = px(ctx, 18).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(px(ctx, 1), if (dark) Theme.pc(priv, 0xFF3A3A52.toInt()) else 0xFFE5E7EB.toInt())
            }
            addView(et, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)); addView(info); addView(prev); addView(next); addView(close)
        }
        // the two options sit on their own small row so the search box keeps its full width on narrow screens and large fonts
        val opts = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(ctx, 8), 0, 0, 0); addView(mcase); addView(mword) }
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; elevation = bar.elevation; background = bar.background
            bar.elevation = 0f; bar.background = null
            addView(bar); addView(opts)
        }
        return FindBar(outer, et, info, prev, next, close, mcase, mword)
    }

    class SelBar(val view: LinearLayout, val count: TextView)

    /** Selection-mode bar for the tab grid: "N selected" + Done. The actions themselves live in the header three-dot menu (user's reference). Real component used by MainActivity; also drawn on its own in render tests. */
    fun selectionBar(ctx: Context, dark: Boolean, priv: Boolean, onDone: () -> Unit): SelBar {
        val ink = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val bar = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(ctx, 16), px(ctx, 2), px(ctx, 8), px(ctx, 2)) }
        val count = text(ctx, "", 15f, ink, true)
        bar.addView(count, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val done = text(ctx, L.t(R.string.s_done), 14f, Look.accent(ctx, dark), true).apply {
            isClickable = true; isFocusable = true; contentDescription = L.t(R.string.s_done)
            setPadding(px(ctx, 12), px(ctx, 10), px(ctx, 12), px(ctx, 10))
            val tv = android.util.TypedValue(); ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true); setBackgroundResource(tv.resourceId)
            setOnClickListener { onDone() }
        }
        bar.addView(done)
        return SelBar(bar, count)
    }

    /** Three-dot button at the end of the tab-grid header; opens the tab-screen options where Close all lives. Disabled look when no tabs of this kind exist. Moved out of MainActivity so it can be drawn on its own. */
    fun tabOverflowButton(ctx: Context, dark: Boolean, priv: Boolean, enabled: Boolean, onTap: (View) -> Unit): ImageView =
        ImageView(ctx).apply {
            setImageResource(R.drawable.ic_more); setColorFilter(if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF2B2D3A.toInt()); val pd = px(ctx, 10); setPadding(pd, pd, pd, pd)
            contentDescription = L.t(R.string.s_tab_options); isClickable = enabled; isFocusable = enabled; alpha = if (enabled) 1f else 0.35f
            setOnClickListener { onTap(it) }
        }

    /** Confirmation dialog for closing every tab of one kind; null when there is nothing to close. Same content MainActivity had inline. */
    fun confirmCloseAll(ctx: Context, priv: Boolean, n: Int, onConfirm: () -> Unit): android.app.AlertDialog? {
        if (n == 0) return null
        return android.app.AlertDialog.Builder(ctx).setTitle(L.t(R.string.s_close_all_tabs))
            .setMessage(L.f(if (priv) R.string.sf_close_all_private_n else R.string.sf_close_all_normal_n, n))
            .setPositiveButton(L.t(R.string.s_close_all)) { _, _ -> onConfirm() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()
    }


    fun confirmCloseDuplicates(ctx: Context, n: Int, onConfirm: () -> Unit): android.app.AlertDialog =
        android.app.AlertDialog.Builder(ctx).setTitle(L.t(R.string.s_close_duplicate_tabs))
            .setMessage(L.f(R.string.sf_close_duplicates_n, n))
            .setPositiveButton(L.t(R.string.s_close)) { _, _ -> onConfirm() }
            .setNegativeButton(L.t(R.string.s_cancel), null).show()

    /** Collapsed tab-group card: one rounded card with a 2x2 mini preview grid, group name and a count chip in the group colour. previews[i]/labels[i] describe up to 4 tabs; label used when preview is null (host name or the private-tab string). */
    fun groupCard(ctx: Context, dark: Boolean, priv: Boolean, name: String, color: Int, count: Int,
                  previews: List<android.graphics.Bitmap?>, labels: List<String>,
                  onClick: () -> Unit, onLongClick: () -> Unit): View {
        fun px(v: Int) = px(ctx, v)
        // Chrome-style collapsed tile: the card itself carries the group colour, header on top, 2x2 mini previews below. Sits in one normal card slot of the tab grid.
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(color); cornerRadius = px(14).toFloat() }
            setPadding(px(8), px(8), px(8), px(8)); isClickable = true; isFocusable = true
            setOnClickListener { onClick() }
            setOnLongClickListener { onLongClick(); true }
            Motion.press(this) 
            minimumHeight = px(246) }   // same footprint as a normal tab card (12 pad + 40 title row + 4 + 190 preview)
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), 0, px(2), px(6)) }
        head.addView(View(ctx).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(px(2), 0xFFFFFFFF.toInt()) } }, LinearLayout.LayoutParams(px(14), px(14)).apply { setMargins(px(2), 0, px(8), 0) })
        head.addView(text(ctx, name, 14f, 0xFFFFFFFF.toInt(), bold = true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(text(ctx, count.toString(), 12f, 0xFFFFFFFF.toInt(), bold = true).apply {
            background = GradientDrawable().apply { setColor(0x38FFFFFF); cornerRadius = px(12).toFloat() }; setPadding(px(10), px(2), px(10), px(2)) })
        card.addView(head)
        val cellBg = 0xE6FFFFFF.toInt()
        for (r in 0 until 2) {
            val rowL = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            for (c2 in 0 until 2) {
                val i = r * 2 + c2
                val cell = android.widget.FrameLayout(ctx)
                val img = ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = GradientDrawable().apply { setColor(cellBg); cornerRadius = px(10).toFloat() }
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, px(10).toFloat()) } } }
                cell.addView(img, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
                if (i < previews.size) {
                    val b = previews[i]
                    if (b != null) img.setImageBitmap(b)
                    else cell.addView(text(ctx, labels.getOrElse(i) { "" }, 10f, 0xFF60636F.toInt()).apply { gravity = Gravity.CENTER; setPadding(px(4), 0, px(4), 0) })
                }
                rowL.addView(cell, LinearLayout.LayoutParams(0, px(94), 1f).apply { setMargins(px(2), px(2), px(2), px(2)) })
            }
            card.addView(rowL)
        }
        return card
    }

    /** "New tab group" dialog (his Chrome reference): title field prefilled and selected, the app palette as colour circles (ring = picked), Done commits name + colour. */
    fun newGroupDialog(ctx: Context, dark: Boolean, initialTitle: String, colors: IntArray, onDone: (String, Int) -> Unit): android.app.AlertDialog {
        fun px(v: Int) = px(ctx, v)
        val ink = if (dark) 0xFFEDEEF3.toInt() else 0xFF1B1D2A.toInt()
        val sub = if (dark) 0xFFA0A3B1.toInt() else 0xFF6B6F80.toInt()
        var sel = 0
        val et = android.widget.EditText(ctx).apply { setText(initialTitle); setSingleLine(); setSelectAllOnFocus(true); setTextColor(ink); textSize = 16f
            filters = arrayOf(android.text.InputFilter.LengthFilter(30)) }
        val rowL = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(10), 0, px(2)) }
        val dots = colors.map { c -> android.view.View(ctx).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }; isClickable = true; isFocusable = true } }
        fun paintDots() = dots.forEachIndexed { i, v -> (v.background as GradientDrawable).setStroke(if (i == sel) px(3) else 0, ink) }
        dots.forEachIndexed { i, v -> v.setOnClickListener { sel = i; paintDots() }; rowL.addView(v, android.widget.LinearLayout.LayoutParams(px(34), px(34)).apply { setMargins(px(6), px(4), px(6), px(4)) }) }
        paintDots()
        val body = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(px(20), px(2), px(20), px(4))
            addView(text(ctx, L.t(R.string.s_title), 12.5f, sub).apply { setPadding(px(2), 0, 0, px(2)) })
            addView(et); addView(rowL) }
        return android.app.AlertDialog.Builder(ctx).setTitle(L.t(R.string.s_new_tab_group)).setView(body)
            .setPositiveButton(L.t(R.string.s_done)) { _, _ -> val n = et.text.toString().trim(); onDone(if (n.isEmpty()) initialTitle else n, colors[sel]) }
            .setNegativeButton(L.t(R.string.s_cancel), null).create()
    }

    /** Ungroup confirmation with a "don't ask again" checkbox; onUngroup receives the checkbox state so the caller can persist it. Caller decides whether to show at all (skips when the user asked not to be asked). */
    fun confirmUngroup(ctx: Context, name: String, onUngroup: (Boolean) -> Unit): android.app.AlertDialog {
        val dark = Theme.dark(ctx)
        val cb = android.widget.CheckBox(ctx).apply { text = L.t(R.string.s_dont_ask_again); setTextColor(if (dark) 0xFFEDEEF3.toInt() else 0xFF1B1D2A.toInt()) }
        return android.app.AlertDialog.Builder(ctx).setTitle(L.f(R.string.sf_ungroup_group_q, name))
            .setMessage(L.t(R.string.s_ungroup_confirm_msg)).setView(cb)
            .setPositiveButton(L.t(R.string.s_ungroup)) { _, _ -> onUngroup(cb.isChecked) }
            .setNegativeButton(L.t(R.string.s_cancel), null).create()
    }


    /** Top row of the full-screen tab grid: new-tab button, Tabs/Private switcher, three-dot button. The switcher shares the row equally; a label that does not fit wraps to a second line (label and count both stay visible, the row grows) instead of clipping. */
    fun tabHeader(ctx: Context, ink: Int, cardBg: Int, showPrivate: Boolean, plusDesc: String, normalLabel: String, privLabel: String?, overflow: View,
                  onPlus: () -> Unit, onNormal: () -> Unit, onPriv: () -> Unit): LinearLayout {
        fun px(v: Int) = px(ctx, v)
        fun round(fill: Int, r: Int) = GradientDrawable().apply { setColor(fill); cornerRadius = px(r).toFloat() }
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(8), px(10), px(8), px(6)) }
        head.addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_plus); setColorFilter(0xFFFFFFFF.toInt()); setPadding(px(10), px(10), px(10), px(10)); background = round(Look.accentFill(ctx), 18)
            contentDescription = plusDesc; isClickable = true; isFocusable = true; setOnClickListener { onPlus() } }, LinearLayout.LayoutParams(px(52), px(52)))
        fun seg(label: String, on: Boolean, tap: () -> Unit) = TextView(ctx).apply {
            text = label; setTypeface(typeface, android.graphics.Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(if (on) 0xFFFFFFFF.toInt() else ink); background = round(if (on) Look.accentFill(ctx) else 0x00000000, 16)
            setPadding(px(4), 0, px(4), 0); contentDescription = label; isClickable = true; isFocusable = true; setOnClickListener { tap() }
            textSize = if (privLabel != null) 13f else 15f; minHeight = px(40) }
        val segBox = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; background = round(cardBg, 20); setPadding(px(4), px(4), px(4), px(4)) }
        if (privLabel != null) {
            segBox.addView(seg(normalLabel, !showPrivate, onNormal), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            segBox.addView(seg(privLabel, showPrivate, onPriv), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            head.addView(segBox, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(px(8), 0, px(8), 0) })
        } else {
            segBox.addView(seg(normalLabel, !showPrivate, onNormal).apply { setPadding(px(16), 0, px(16), 0) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, px(40)))
            head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f)); head.addView(segBox); head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        }
        head.addView(overflow, LinearLayout.LayoutParams(px(52), px(52)))
        return head
    }


    /** The dropdown under the address bar: up to a handful of matching bookmarks and history pages. Each row opens its page. Same card style as the sheets (Fresh or Original). */
    fun suggestionList(ctx: Context, priv: Boolean, hits: List<Suggest.Hit>, calc: Pair<String, String>? = null, onCalc: (String) -> Unit = {}, tabs: List<Suggest.TabSrc> = emptyList(), onTab: (Int) -> Unit = {}, onPick: (String) -> Unit): LinearLayout {
        val c = card(ctx, priv, true)
        c.setPadding(px(ctx, 8), px(ctx, 4), px(ctx, 8), px(ctx, 4))
        if (calc != null) c.addView(row(ctx, priv, "@ic_info", "= " + calc.second, calc.first + "  ·  " + L.t(R.string.s_tap_to_copy), { onCalc(calc.second) }))
        for (t in tabs) c.addView(row(ctx, priv, "@ic_tabs", t.title.ifBlank { t.url }, L.t(R.string.s_switch_to_tab) + "  ·  " + (TabTools.hostOf(t.url) ?: t.url), { onTab(t.index) }))
        for (h in hits) c.addView(row(ctx, priv, if (h.bookmark) "@ic_bookmark" else "@ic_history", h.title, h.url, { onPick(h.url) }))
        return c
    }


    /** Body of the QR sheet: the code (black on white, with its quiet zone, so any camera reads it in dark mode too), a short hint and the address. Null when the address does not fit a code. */
    fun qrView(ctx: Context, priv: Boolean, url: String): LinearLayout? {
        fun px(v: Int) = px(ctx, v)
        val bmp = Qr.bitmap(url, 8) ?: return null
        val dark = priv || Theme.dark(ctx)
        val ink = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val sub = if (dark) Theme.pc(priv, 0xFFB4B6C4.toInt()) else 0xFF6B7280.toInt()
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(px(8), px(8), px(8), px(8)) }
        col.addView(ImageView(ctx).apply { setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(0xFFFFFFFF.toInt()); contentDescription = L.t(R.string.s_show_qr); setPadding(px(6), px(6), px(6), px(6))
            background = GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = px(12).toFloat() } }, LinearLayout.LayoutParams(px(280), px(280)))
        col.addView(text(ctx, L.t(R.string.s_qr_hint), 13f, sub).apply { gravity = Gravity.CENTER; maxLines = 2 }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(10) })
        col.addView(text(ctx, url, 12f, ink).apply { gravity = Gravity.CENTER; maxLines = 3 }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(4) })
        return col
    }

    /** One member card inside the group overlay: same look as a normal tab card (title + close X + preview or host label). */
    /** One tab card of the full-screen tab grid: title row (pin, title, close or tick), preview, host label. The caller adds click, long-press and swipe. */
    fun tabCard(ctx: Context, dark: Boolean, priv: Boolean, cardBg: Int, radiusDp: Int, title: String, pinned: Boolean, isCurrent: Boolean, groupColor: Int?, selecting: Boolean, isSelected: Boolean,
                thumb: android.graphics.Bitmap?, hostLabel: String, onClose: () -> Unit): LinearLayout {
        fun px(v: Int) = px(ctx, v)
        fun round(fill: Int, r: Int) = GradientDrawable().apply { setColor(fill); cornerRadius = px(r).toFloat() }
        val ink = if (dark) Theme.pc(priv, 0xFFFFFFFF.toInt()) else 0xFF1B1C22.toInt()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(px(6), px(6), px(6), px(6))
            background = round(cardBg, radiusDp).apply { if (isCurrent || (selecting && isSelected)) setStroke(px(3), Look.accentFill(ctx)) else if (groupColor != null) setStroke(px(3), groupColor) }
        }
        val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        if (pinned) top.addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_pin); setColorFilter(Look.accentFill(ctx)); setPadding(px(4), px(8), px(2), px(8)); contentDescription = L.t(R.string.s_pinned) }, LinearLayout.LayoutParams(px(26), px(32)))
        top.addView(TextView(ctx).apply { text = title; setTextColor(ink); textSize = 14f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(px(8), 0, 0, 0) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (selecting) top.addView(TextView(ctx).apply { text = "\u2713"; textSize = 16f; gravity = Gravity.CENTER; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else ink)
            background = round(if (isSelected) Look.accentFill(ctx) else 0x00000000, 20).apply { if (!isSelected) setStroke(px(2), ink) }
            contentDescription = L.t(R.string.s_select_tabs) }, LinearLayout.LayoutParams(px(40), px(40)))
        else top.addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_close); setColorFilter(ink); setPadding(px(8), px(8), px(8), px(8)); contentDescription = L.t(R.string.s_close_tab)
            isClickable = true; isFocusable = true; setOnClickListener { onClose() } }, LinearLayout.LayoutParams(px(40), px(40)))
        card.addView(top)
        val img = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = round(if (dark) Theme.pc(priv, 0xFF34344A.toInt()) else 0xFFFFFFFF.toInt(), 14); clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, px(14).toFloat()) } }
        }
        if (thumb != null) img.setImageBitmap(thumb)
        card.addView(img, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(190)).apply { topMargin = px(4) })
        if (thumb == null) card.addView(TextView(ctx).apply { text = hostLabel; setTextColor(0xFF80838F.toInt()); textSize = 12f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(px(8), px(4), 0, 0) })
        return card
    }

    fun groupMemberCard(ctx: Context, dark: Boolean, title: String, thumb: android.graphics.Bitmap?, hostLabel: String, isCurrent: Boolean,
                        onTap: () -> Unit, onLong: () -> Unit, onClose: () -> Unit): LinearLayout {
        fun px(v: Int) = px(ctx, v)
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
        val cardBg = if (dark) 0xFF262638.toInt() else 0xFFFFFFFF.toInt()
        fun round(fill: Int, r: Int) = GradientDrawable().apply { setColor(fill); cornerRadius = px(r).toFloat() }
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(px(6), px(6), px(6), px(6))
            background = round(cardBg, 20).apply { if (isCurrent) setStroke(px(3), Look.accentFill(ctx)) }
            isClickable = true; isFocusable = true
            setOnClickListener { onTap() }
            setOnLongClickListener { onLong(); true } }
        val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(ctx).apply { text = title; setTextColor(ink); textSize = 14f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(px(8), 0, 0, 0) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_close); setColorFilter(ink); setPadding(px(8), px(8), px(8), px(8)); contentDescription = L.t(R.string.s_close_tab)
            isClickable = true; isFocusable = true; setOnClickListener { onClose() } }, LinearLayout.LayoutParams(px(40), px(40)))
        card.addView(top)
        val img = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = round(if (dark) 0xFF34344A.toInt() else 0xFFFFFFFF.toInt(), 14); clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, px(14).toFloat()) } } }
        if (thumb != null) img.setImageBitmap(thumb)
        card.addView(img, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(190)).apply { topMargin = px(4) })
        if (thumb == null) card.addView(TextView(ctx).apply { text = hostLabel; setTextColor(0xFF80838F.toInt()); textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(px(8), px(4), 0, 0) })
        return card
    }

    class OverlayParts(val root: LinearLayout, val title: android.widget.EditText, val body: LinearLayout)
    /** Chrome-style group overlay frame: back arrow, colour dot, editable title, + and overflow on top; empty scrolling body below (filled with member rows). */
    fun groupOverlay(ctx: Context, dark: Boolean, name: String, color: Int, onBack: () -> Unit, onAdd: () -> Unit, onMore: () -> Unit): OverlayParts {
        fun px(v: Int) = px(ctx, v)
        val ink = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1C22.toInt()
        val pageBg = if (dark) 0xFF171724.toInt() else 0xFFF8F8FC.toInt()
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable().apply { setColor(pageBg); cornerRadius = px(28).toFloat() } }
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(8), px(10), px(8), px(4)) }
        fun icon(res: Int, desc: String, tap: () -> Unit) = ImageView(ctx).apply { setImageResource(res); setColorFilter(ink); setPadding(px(8), px(8), px(8), px(8))
            contentDescription = desc; isClickable = true; isFocusable = true; setOnClickListener { tap() } }
        head.addView(icon(R.drawable.ic_back, L.t(R.string.s_back), onBack), LinearLayout.LayoutParams(px(40), px(40)))
        head.addView(View(ctx).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) } },
            LinearLayout.LayoutParams(px(14), px(14)).apply { setMargins(px(4), 0, px(4), 0) })
        val title = android.widget.EditText(ctx).apply { setText(name); setSingleLine(); setTextColor(ink); textSize = 17f; setTypeface(typeface, Typeface.BOLD); background = null
            filters = arrayOf(android.text.InputFilter.LengthFilter(30)); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE }
        head.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(icon(R.drawable.ic_plus, L.t(R.string.s_add_tab_to_group), onAdd), LinearLayout.LayoutParams(px(40), px(40)))
        head.addView(icon(R.drawable.ic_more, L.t(R.string.s_group_name), onMore), LinearLayout.LayoutParams(px(40), px(40)))
        root.addView(head)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(px(8), px(4), px(8), px(36)) }   // bottom room so the last row's label is never clipped
        root.addView(android.widget.ScrollView(ctx).apply { clipToPadding = false; addView(body) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return OverlayParts(root, title, body)
    }
}
