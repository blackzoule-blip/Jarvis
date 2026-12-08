package com.jarvis.assistant

import com.jarvis.assistant.ai.ActionParser
import com.jarvis.assistant.ai.AssistantAction
import com.jarvis.assistant.ai.PromptBuilder
import com.jarvis.assistant.memory.MemoryService
import com.jarvis.assistant.ui.tools.Calc
import com.jarvis.assistant.ui.tools.fmtNum
import com.jarvis.assistant.voice.TextChunker
import com.jarvis.assistant.weather.WeatherService
import org.junit.Assert.*
import org.junit.Test

class CalcTest {
    @Test fun precedence() = assertEquals(14.0, Calc.eval("2+3*4"), 1e-9)
    @Test fun brackets() = assertEquals(20.0, Calc.eval("(2+3)*4"), 1e-9)
    @Test fun division() = assertEquals(2.5, Calc.eval("10÷4"), 1e-9)
    @Test fun unaryAndMinus() { assertEquals(2.0, Calc.eval("-3+5"), 1e-9); assertEquals(-6.0, Calc.eval("2×−3"), 1e-9) }
    @Test fun powerIsRightAssociative() = assertEquals(512.0, Calc.eval("2^3^2"), 1e-9)
    @Test fun percent() = assertEquals(0.5, Calc.eval("50%"), 1e-9)
    @Test fun functions() { assertEquals(4.0, Calc.eval("sqrt(16)"), 1e-9); assertEquals(1.0, Calc.eval("sin(90)"), 1e-9); assertEquals(Math.PI, Calc.eval("π"), 1e-9) }
    @Test(expected = ArithmeticException::class) fun divideByZero() { Calc.eval("1/0") }
    @Test(expected = IllegalArgumentException::class) fun missingBracket() { Calc.eval("(1+2") }
    @Test(expected = IllegalArgumentException::class) fun trailingGarbage() { Calc.eval("2 3") }
    @Test fun formatting() { assertEquals("0.3", fmtNum(0.1 + 0.2)); assertEquals("1000", fmtNum(1000.0)) }
}

class TextChunkerTest {
    @Test fun mergesShortSentences() = assertEquals(listOf("Hello there. How are you? I am fine."), TextChunker.split("Hello there. How are you? I am fine."))
    @Test fun stripsMarkdown() = assertEquals(listOf("Bold text"), TextChunker.split("**Bold** text"))
    @Test fun emptyAndPunctuationOnly() { assertTrue(TextChunker.split("").isEmpty()); assertTrue(TextChunker.split("...!!").isEmpty()) }
    @Test fun neverExceedsMax() {
        val chunks = TextChunker.split("a".repeat(700))
        assertTrue(chunks.isNotEmpty()); assertTrue(chunks.all { it.length <= 280 })
        assertEquals(700, chunks.sumOf { it.length })
    }
    @Test fun tamilTextIsKept() = assertEquals(listOf("வணக்கம் நண்பா."), TextChunker.split("வணக்கம் நண்பா."))
}

class ActionParserTest {
    private val open = """[[ACTION {"type":"open_app","app":"YouTube"}]]"""
    @Test fun hidesTag() = assertEquals("Opening YouTube now.", ActionParser.visible("Opening YouTube now.\n$open"))
    @Test fun hidesHalfStreamedTag() { assertEquals("Opening", ActionParser.visible("Opening [[ACT")); assertEquals("Hi", ActionParser.visible("Hi [")) }
    @Test fun parsesOpenApp() = assertEquals(AssistantAction.OpenApp("YouTube"), ActionParser.parse("Sure.\n$open"))
    @Test fun parsesCall() = assertEquals(AssistantAction.Call("Ravi"), ActionParser.parse("""[[ACTION {"type":"call","contact":"Ravi"}]]"""))
    @Test fun parsesSms() = assertEquals(AssistantAction.Sms("Ravi", "Running late"), ActionParser.parse("""[[ACTION {"type":"sms","contact":"Ravi","body":"Running late"}]]"""))
    @Test fun parsesSettings() = assertEquals(AssistantAction.SettingsPage("wifi"), ActionParser.parse("""[[ACTION {"type":"settings","page":"wifi"}]]"""))
    @Test fun parsesReminder() = assertEquals(AssistantAction.Reminder("Call mom", "2026-12-08T10:00"), ActionParser.parse("""[[ACTION {"type":"reminder","title":"Call mom","time":"2026-12-08T10:00"}]]"""))
    @Test fun parsesRemember() = assertEquals(AssistantAction.Remember("Prefers Tamil"), ActionParser.parse("""[[ACTION {"type":"remember","text":"Prefers Tamil"}]]"""))
    @Test fun rejectsBadInput() {
        assertNull(ActionParser.parse("no action here"))
        assertNull(ActionParser.parse("""[[ACTION {"type":"open_app"}]]"""))
        assertNull(ActionParser.parse("""[[ACTION {"type":"launch_missiles"}]]"""))
        assertNull(ActionParser.parse("[[ACTION {broken]]"))
    }
}

class MiscTest {
    @Test fun detectsTamilScript() { assertTrue(PromptBuilder.containsTamil("வணக்கம்")); assertFalse(PromptBuilder.containsTamil("hello inniku weather epdi")) }
    @Test fun sensitiveHeuristic() {
        assertTrue(MemoryService.looksSensitive("my password is abc"))
        assertTrue(MemoryService.looksSensitive("call 9876543210"))
        assertTrue(MemoryService.looksSensitive("my pin is 1234"))
        assertFalse(MemoryService.looksSensitive("I prefer Tamil replies"))
        assertFalse(MemoryService.looksSensitive("likes pineapple"))
    }
    @Test fun weatherCodes() { assertEquals("Partly cloudy", WeatherService.describe(2)); assertEquals("Unknown", WeatherService.describe(1234)) }
}
