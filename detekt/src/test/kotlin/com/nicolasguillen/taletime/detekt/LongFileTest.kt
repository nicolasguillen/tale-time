package com.nicolasguillen.taletime.detekt

import dev.detekt.test.TestConfig
import dev.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LongFileTest {
    private val rule = LongFile(TestConfig("allowedLines" to 3))

    /** A file of [count] lines, each one a declaration, ending with a newline as files do. */
    private fun lines(count: Int) = (1..count).joinToString("") { "val v$it = $it\n" }

    @Test
    fun aFileAtTheLimitPasses() {
        assertTrue(rule.lint(lines(3)).isEmpty())
    }

    @Test
    fun aFileOverTheLimitIsReported() {
        val findings = rule.lint(lines(4))
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("4 lines"))
    }

    @Test
    fun aLastLineWithoutANewlineCounts() {
        assertEquals(1, rule.lint(lines(4).trimEnd()).size)
    }
}
