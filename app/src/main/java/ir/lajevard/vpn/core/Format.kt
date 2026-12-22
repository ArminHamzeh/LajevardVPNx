package ir.lajevard.vpn.core

import java.util.Locale

object Format {
    fun fa(s: String): String = buildString { s.forEach { append(if (it in '0'..'9') '۰' + (it - '0') else it) } }
    fun fa(n: Int) = fa(n.toString())

    fun duration(ms: Long): String {
        val s = ms / 1000
        return fa(String.format(Locale.US, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60))
    }

    fun speed(bytesPerSecond: Long?): String =
        if (bytesPerSecond == null) "—" else fa(String.format(Locale.US, "%.2f", bytesPerSecond / 1_048_576.0))

    fun size(bytes: Long): String {
        val (v, u) = when {
            bytes >= 1L shl 30 -> bytes / 1073741824.0 to "گیگابایت"
            bytes >= 1L shl 20 -> bytes / 1048576.0 to "مگابایت"
            else -> bytes / 1024.0 to "کیلوبایت"
        }
        return fa(String.format(Locale.US, "%.1f", v)) + " " + u
    }

    /** Country is taken only from a flag emoji that the provider put in the name. Never guessed. */
    fun countryFromName(name: String): String? {
        val points = ArrayList<Int>()
        var i = 0
        while (i < name.length) {
            val p = name.codePointAt(i)
            points.add(p)
            i += Character.charCount(p)
        }
        for (k in 0 until points.size - 1) {
            val a = points[k] - 0x1F1E6
            val b = points[k + 1] - 0x1F1E6
            if (a in 0..25 && b in 0..25) return "${'A' + a}${'A' + b}"
        }
        return null
    }

    fun flag(code: String?): String =
        if (code == null) "🌐" else code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

    fun countryName(code: String?): String =
        if (code == null) "کشور نامشخص" else Locale("fa", code).getDisplayCountry(Locale("fa"))

    private val europe = "AL AD AT BY BE BA BG HR CY CZ DK EE FI FR DE GR HU IS IE IT LV LI LT LU MT MD MC ME NL MK NO PL PT RO RU SM RS SK SI ES SE CH UA GB VA".split(" ").toSet()
    private val asia = "AF AM AZ BH BD BT BN KH CN GE HK IN ID IR IQ IL JP JO KZ KW KG LA LB MO MY MV MN MM NP KP OM PK PS PH QA SA SG KR LK SY TW TJ TH TL TR TM AE UZ VN YE".split(" ").toSet()
    fun isEurope(code: String?) = code in europe
    fun isAsia(code: String?) = code in asia
}
