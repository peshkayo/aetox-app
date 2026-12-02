package com.detox.app.domain.math

/**
 * A quadratic equation `a*x^2 + b*x + c = 0` with `a != 0`.
 *
 * In the MVP the user is asked to compute only the discriminant `D = b^2 - 4ac`.
 */
data class QuadraticEquation(
    val a: Int,
    val b: Int,
    val c: Int,
) {
    init {
        require(a != 0) { "Coefficient 'a' must not be zero" }
    }

    /** Discriminant computed with 64-bit arithmetic to avoid overflow. */
    fun discriminant(): Long =
        b.toLong() * b - 4L * a * c

    /** Stable key used to avoid showing the same equation twice in a row. */
    fun key(): String = "$a|$b|$c"

    /** Human-readable rendering, e.g. `−2x² + 3x − 5 = 0`. Coefficients of ±1
     *  before a variable are omitted per usual math notation. */
    override fun toString(): String {
        val sb = StringBuilder()
        var first = true

        fun term(coeff: Int, symbol: String) {
            if (coeff == 0) return
            val abs = kotlin.math.abs(coeff)
            val magnitude = if (abs == 1 && symbol.isNotEmpty()) "" else abs.toString()
            when {
                first -> {
                    if (coeff < 0) sb.append('−')
                    sb.append(magnitude).append(symbol)
                    first = false
                }
                coeff < 0 -> sb.append(" − ").append(magnitude).append(symbol)
                else -> sb.append(" + ").append(magnitude).append(symbol)
            }
        }

        term(a, "x²")
        term(b, "x")
        term(c, "")
        if (first) return "0 = 0"
        return "$sb = 0"
    }
}
