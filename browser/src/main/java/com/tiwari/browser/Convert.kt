package com.tiwari.browser

/** Unit conversion for the address bar: "5 km to miles", "72 f in c", "2.5 kg to lb". Same family of quick answers as [Calc]; pure logic, nothing stored or sent. Null unless the text is exactly "number unit to/in unit" with two known units of the same kind. */
object Convert {
    private class U(val kind: String, val factor: Double)   // factor to the kind's base unit
    private val units: Map<String, U> = HashMap<String, U>().apply {
        fun add(kind: String, f: Double, vararg names: String) { for (n in names) put(n, U(kind, f)) }
        add("len", 1.0, "m", "meter", "meters", "metre", "metres")
        add("len", 1000.0, "km", "kilometer", "kilometers", "kilometre", "kilometres")
        add("len", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres")
        add("len", 0.001, "mm", "millimeter", "millimeters")
        add("len", 1609.344, "mi", "mile", "miles")
        add("len", 0.9144, "yd", "yard", "yards")
        add("len", 0.3048, "ft", "foot", "feet")
        add("len", 0.0254, "in", "inch", "inches")
        add("mass", 1.0, "kg", "kilogram", "kilograms", "kilo", "kilos")
        add("mass", 0.001, "g", "gram", "grams")
        add("mass", 0.45359237, "lb", "lbs", "pound", "pounds")
        add("mass", 0.028349523125, "oz", "ounce", "ounces")
        add("vol", 1.0, "l", "liter", "liters", "litre", "litres")
        add("vol", 0.001, "ml", "milliliter", "milliliters", "millilitre", "millilitres")
        add("vol", 3.785411784, "gal", "gallon", "gallons")
        add("data", 1.0, "b", "byte", "bytes")
        add("data", 1024.0, "kb")
        add("data", 1048576.0, "mb")
        add("data", 1073741824.0, "gb")
        add("data", 1099511627776.0, "tb")
        add("temp", 1.0, "c", "celsius"); add("temp", 2.0, "f", "fahrenheit"); add("temp", 3.0, "k", "kelvin")
    }
    private val PAT = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*([a-z]+)\\s+(?:to|in)\\s+([a-z]+)$")

    /** "5 km to miles" gives "5 km = 3.107 mi" style text: the value and unit, or null. */
    fun eval(typed: String): String? {
        val m = PAT.matchEntire(typed.trim().lowercase()) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        val a = units[m.groupValues[2]] ?: return null; val b = units[m.groupValues[3]] ?: return null
        if (a.kind != b.kind || m.groupValues[2] == m.groupValues[3]) return null
        val r = if (a.kind == "temp") {
            val c = when (a.factor.toInt()) { 1 -> v; 2 -> (v - 32) * 5 / 9; else -> v - 273.15 }
            when (b.factor.toInt()) { 1 -> c; 2 -> c * 9 / 5 + 32; else -> c + 273.15 }
        } else v * a.factor / b.factor
        val t = Calc.fmt(r) ?: return null
        return t + " " + m.groupValues[3]
    }
}
