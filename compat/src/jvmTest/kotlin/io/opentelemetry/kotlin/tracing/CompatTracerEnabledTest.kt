package io.opentelemetry.kotlin.tracing

import io.opentelemetry.kotlin.ExperimentalApi
import io.opentelemetry.kotlin.createCompatOpenTelemetry
import io.opentelemetry.kotlin.framework.SdkTracker
import io.opentelemetry.kotlin.tracing.export.FakeSpanProcessor
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalApi::class)
internal class CompatTracerEnabledTest {

    private val sdks = SdkTracker()

    @AfterTest
    fun tearDown() = sdks.shutdownAll()

    @Test
    fun `enabled is false when no span processor is configured`() {
        val api = createCompatOpenTelemetry { }.also(sdks::track)
        assertFalse(api.tracerProvider.getTracer("test").enabled())
    }

    @Test
    fun `enabled is false when the tracer provider block configures no export`() {
        val api = createCompatOpenTelemetry {
            tracerProvider { serviceName = "test" }
        }.also(sdks::track)
        assertFalse(api.tracerProvider.getTracer("test").enabled())
    }

    @Test
    fun `enabled is true with one span processor`() {
        val api = createCompatOpenTelemetry {
            tracerProvider { export { FakeSpanProcessor() } }
        }.also(sdks::track)
        assertTrue(api.tracerProvider.getTracer("test").enabled())
    }

    @Test
    fun `enabled is false after shutdown`() = runTest {
        val api = createCompatOpenTelemetry {
            tracerProvider { export { FakeSpanProcessor() } }
        }.also(sdks::track)
        val tracer = api.tracerProvider.getTracer("test")
        assertTrue(tracer.enabled())

        api.shutdown()

        assertFalse(tracer.enabled())
        assertFalse(api.tracerProvider.getTracer("other").enabled())
    }
}
