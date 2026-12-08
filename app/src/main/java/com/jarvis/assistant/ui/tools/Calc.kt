package com.jarvis.assistant.ui.tools

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.*

fun fmtNum(d: Double): String {
    if (d.isNaN() || d.isInfinite()) throw ArithmeticException("Invalid result")
    return BigDecimal(d).round(MathContext(12)).stripTrailingZeros().toPlainString()
}

/** Small recursive-descent evaluator: + - * / ^ % ( ), unary minus, pi, e, sqrt sin cos tan (degrees) ln log abs. */
object Calc {
    fun eval(src: String): Double {
        val p = Parser(src.replace('×', '*').replace('÷', '/').replace('−', '-').replace("π", "pi"))
        val v = p.expr()
        p.finish()
        return v
    }

    private class Parser(val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i] == ' ') i++ }
        fun eat(c: Char): Boolean { ws(); return if (i < s.length && s[i] == c) { i++; true } else false }
        fun finish() { ws(); if (i < s.length) throw IllegalArgumentException("Unexpected '${s[i]}'") }

        fun expr(): Double {
            var v = term()
            while (true) { v = if (eat('+')) v + term() else if (eat('-')) v - term() else return v }
        }
        fun term(): Double {
            var v = unary()
            while (true) {
                if (eat('*')) v *= unary()
                else if (eat('/')) { val d = unary(); if (d == 0.0) throw ArithmeticException("Division by zero"); v /= d }
                else return v
            }
        }
        fun unary(): Double = if (eat('-')) -unary() else if (eat('+')) unary() else power()
        fun power(): Double { val b = postfix(); return if (eat('^')) b.pow(unary()) else b }
        fun postfix(): Double { var v = primary(); while (eat('%')) v /= 100; return v }

        fun primary(): Double {
            ws()
            if (eat('(')) { val v = expr(); if (!eat(')')) throw IllegalArgumentException("Missing )"); return v }
            if (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                return s.substring(st, i).toDoubleOrNull() ?: throw IllegalArgumentException("Bad number")
            }
            if (i < s.length && s[i].isLetter()) {
                val st = i
                while (i < s.length && s[i].isLetter()) i++
                val name = s.substring(st, i)
                if (name == "pi") return PI
                if (name == "e") return E
                if (!eat('(')) throw IllegalArgumentException("Unknown '$name'")
                val a = expr()
                if (!eat(')')) throw IllegalArgumentException("Missing )")
                return when (name) {
                    "sqrt" -> sqrt(a)
                    "sin" -> sin(Math.toRadians(a)); "cos" -> cos(Math.toRadians(a)); "tan" -> tan(Math.toRadians(a))
                    "ln" -> ln(a); "log" -> log10(a); "abs" -> abs(a)
                    else -> throw IllegalArgumentException("Unknown function '$name'")
                }
            }
            throw IllegalArgumentException("Unexpected input")
        }
    }
}
