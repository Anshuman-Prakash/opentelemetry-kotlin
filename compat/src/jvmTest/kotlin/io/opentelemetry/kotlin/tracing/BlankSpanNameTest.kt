package io.opentelemetry.kotlin.tracing

import io.opentelemetry.kotlin.framework.cases.BlankSpanNameCases
import io.opentelemetry.kotlin.framework.OtelKotlinHarness
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

internal class BlankSpanNameTest {

    @Test
    fun testBlankNameGivesNonRecordingRootSpan() = runTest {
        BlankSpanNameCases.blankNames.forEach { name ->
            withHarness { BlankSpanNameCases.startRootSpan(it, name) }
        }
    }

    @Test
    fun testBlankNameKeepsParentSpanContext() = runTest {
        BlankSpanNameCases.blankNames.forEach { name ->
            withHarness { BlankSpanNameCases.startChildSpan(it, name) }
        }
    }

    @Test
    fun testSetBlankNameKeepsOldName() = runTest {
        withHarness(BlankSpanNameCases::setBlankName)
    }

    private fun TestScope.withHarness(block: (OtelKotlinHarness) -> Unit) {
        val harness = OtelKotlinHarness(testScheduler)
        try {
            block(harness)
        } finally {
            harness.shutdown()
        }
    }
}
