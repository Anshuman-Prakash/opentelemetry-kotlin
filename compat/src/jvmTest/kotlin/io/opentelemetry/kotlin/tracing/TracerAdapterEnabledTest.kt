package io.opentelemetry.kotlin.tracing

import io.opentelemetry.kotlin.aliases.OtelJavaSpanBuilder
import io.opentelemetry.kotlin.aliases.OtelJavaTracer
import io.opentelemetry.kotlin.error.FakeSdkErrorHandler
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TracerAdapterEnabledTest {

    private val errorHandler = FakeSdkErrorHandler()

    @Test
    fun `enabled delegates to enabled java tracer`() {
        assertTrue(createTracer { true }.enabled())
        assertFalse(errorHandler.hasErrors())
    }

    @Test
    fun `enabled delegates to disabled java tracer`() {
        assertFalse(createTracer { false }.enabled())
        assertFalse(errorHandler.hasErrors())
    }

    @Test
    fun `enabled is false when the provider is not active`() {
        assertFalse(createTracer(isActive = { false }) { true }.enabled())
        assertFalse(errorHandler.hasErrors())
    }

    private fun createTracer(isActive: () -> Boolean = { true }, isEnabled: () -> Boolean): Tracer =
        TracerAdapter(
            FakeOtelJavaTracer(isEnabled),
            errorHandler,
            isActive,
        )

    private class FakeOtelJavaTracer(private val isEnabled: () -> Boolean) : OtelJavaTracer {
        override fun spanBuilder(spanName: String): OtelJavaSpanBuilder =
            throw UnsupportedOperationException()

        override fun isEnabled(): Boolean = isEnabled.invoke()
    }
}
