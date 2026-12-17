package io.opentelemetry.kotlin.init

import io.opentelemetry.kotlin.behavior.OpenTelemetryBehavior
import io.opentelemetry.kotlin.clock.FakeClock
import io.opentelemetry.kotlin.export.OperationResultCode
import io.opentelemetry.kotlin.export.TelemetryCloseable
import io.opentelemetry.kotlin.metrics.export.FakeMetricExporter
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

internal class CompatMeterServiceNameTest {

    @Test
    fun `serviceName wins over a later resource`() = assertServiceName(serviceNameFirst = true)

    @Test
    fun `serviceName wins over an earlier resource`() = assertServiceName(serviceNameFirst = false)

    private fun assertServiceName(serviceNameFirst: Boolean) = runBlocking {
        val exporter = FakeMetricExporter()
        val config = CompatOpenTelemetryConfig()
        config.meterProvider {
            if (serviceNameFirst) {
                serviceName = EXPECTED
                resource(mapOf(SERVICE_NAME_KEY to OTHER))
            } else {
                resource(mapOf(SERVICE_NAME_KEY to OTHER))
                serviceName = EXPECTED
            }
        }
        config.meterProviderConfig.addMetricReader(exporter, intervalMs = TimeUnit.DAYS.toMillis(1))
        val provider = CompatSdkConfigFactory(config, OpenTelemetryBehavior(), FakeClock()).buildMeterProvider()
        val lifecycle = provider as TelemetryCloseable
        try {
            provider.getMeter("test").createLongUpDownCounter("counter").add(1)
            assertEquals(OperationResultCode.Success, lifecycle.forceFlush())
            val metric = exporter.exportCalls.single().single()
            assertEquals(EXPECTED, metric.resource.attributes[SERVICE_NAME_KEY])
        } finally {
            assertEquals(OperationResultCode.Success, lifecycle.shutdown())
        }
    }

    private companion object {
        const val EXPECTED = "checkout"
        const val OTHER = "other"
        const val SERVICE_NAME_KEY = "service.name"
    }
}
