package io.opentelemetry.kotlin.smoketest

import io.opentelemetry.kotlin.ExperimentalApi
import io.opentelemetry.kotlin.OpenTelemetrySdk
import io.opentelemetry.kotlin.createCompatOpenTelemetry
import io.opentelemetry.kotlin.createOpenTelemetry
import io.opentelemetry.kotlin.framework.SdkTracker
import io.opentelemetry.kotlin.init.OpenTelemetryConfigDsl
import io.opentelemetry.kotlin.init.ResourceConfigDsl
import io.opentelemetry.kotlin.logging.export.FakeLogRecordExporter
import io.opentelemetry.kotlin.logging.export.simpleLogRecordProcessor
import io.opentelemetry.kotlin.tracing.export.FakeSpanExporter
import io.opentelemetry.kotlin.tracing.export.simpleSpanProcessor
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Asserts that a signal's `serviceName` wins over a `service.name` set with `resource { }` on the
 * same signal, whichever is called first, and that the `implementation` and `compat` backends
 * agree. Compat ignores Kotlin metric readers, so the meter provider is covered by
 * `CompatMeterServiceNameTest` and `MeterProviderConfigImplTest` instead.
 */
@OptIn(ExperimentalApi::class)
internal class ServiceNameCrossCheckTest {

    private val sdks = SdkTracker()

    @AfterTest
    fun tearDown() = sdks.shutdownAll()

    @Test
    fun `tracer serviceName wins over a later resource`() = assertTracer(serviceNameFirst = true)

    @Test
    fun `tracer serviceName wins over an earlier resource`() = assertTracer(serviceNameFirst = false)

    @Test
    fun `logger serviceName wins over a later resource`() = assertLogger(serviceNameFirst = true)

    @Test
    fun `logger serviceName wins over an earlier resource`() = assertLogger(serviceNameFirst = false)

    private fun ResourceConfigDsl.configure(serviceNameFirst: Boolean) {
        if (serviceNameFirst) {
            serviceName = EXPECTED
            resource(mapOf(SERVICE_NAME_KEY to OTHER))
        } else {
            resource(mapOf(SERVICE_NAME_KEY to OTHER))
            serviceName = EXPECTED
        }
    }

    private fun assertTracer(serviceNameFirst: Boolean) = assertBothModes { create ->
        val exporter = FakeSpanExporter()
        val otel = create {
            tracerProvider {
                configure(serviceNameFirst)
                export { simpleSpanProcessor(exporter) }
            }
        }
        otel.tracerProvider.getTracer("test").startSpan("span").end()
        runBlocking { otel.forceFlush() }
        exporter.exports.single().resource.attributes[SERVICE_NAME_KEY]
    }

    private fun assertLogger(serviceNameFirst: Boolean) = assertBothModes { create ->
        val exporter = FakeLogRecordExporter()
        val otel = create {
            loggerProvider {
                configure(serviceNameFirst)
                export { simpleLogRecordProcessor(exporter) }
            }
        }
        otel.loggerProvider.getLogger("test").emit("log")
        runBlocking { otel.forceFlush() }
        exporter.logs.single().resource.attributes[SERVICE_NAME_KEY]
    }

    private fun assertBothModes(
        serviceNameOf: ((OpenTelemetryConfigDsl.() -> Unit) -> OpenTelemetrySdk) -> Any?,
    ) {
        val impl = serviceNameOf { config -> createOpenTelemetry(config).also(sdks::track) }
        val compat = serviceNameOf { config -> createCompatOpenTelemetry(config).also(sdks::track) }
        assertEquals(EXPECTED, impl)
        assertEquals(EXPECTED, compat)
    }

    private companion object {
        const val EXPECTED = "checkout"
        const val OTHER = "other"
        const val SERVICE_NAME_KEY = "service.name"
    }
}
