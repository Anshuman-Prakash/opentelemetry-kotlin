package io.opentelemetry.kotlin

import io.opentelemetry.kotlin.aliases.OtelJavaOpenTelemetrySdk
import io.opentelemetry.kotlin.aliases.OtelJavaSdkLoggerProvider
import io.opentelemetry.kotlin.aliases.OtelJavaSdkMeterProvider
import io.opentelemetry.kotlin.aliases.OtelJavaSdkTracerProvider
import io.opentelemetry.kotlin.fakes.otel.java.FakeOtelJavaMetricReader
import io.opentelemetry.kotlin.framework.SdkTracker
import io.opentelemetry.kotlin.logging.FakeLoggerProvider
import io.opentelemetry.kotlin.metrics.FakeMeterProvider
import io.opentelemetry.kotlin.tracing.FakeTracerProvider
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(ExperimentalApi::class)
internal class OtelJavaApiRoundTripTest {

    private val sdks = SdkTracker()

    @AfterTest
    fun tearDown() {
        sdks.shutdownAll()
    }

    @Test
    fun `toOtelJavaApi returns the java instance passed to toOtelKotlinApi`() {
        val reader = FakeOtelJavaMetricReader()
        val java = OtelJavaOpenTelemetrySdk.builder()
            .setMeterProvider(OtelJavaSdkMeterProvider.builder().registerMetricReader(reader).build())
            .build()

        val roundTripped = java.toOtelKotlinApi().also(sdks::track).toOtelJavaApi()
        assertSame(java, roundTripped)

        val meter = roundTripped.meterProvider.get("meter")
        meter.counterBuilder("counter").build().add(3)
        meter.histogramBuilder("histogram").build().record(2.5)

        val metrics = reader.collect().associateBy { it.name }
        assertEquals(3, metrics.getValue("counter").longSumData.points.single().value)
        val histogram = metrics.getValue("histogram").histogramData.points.single()
        assertEquals(1, histogram.count)
        assertEquals(2.5, histogram.sum)
    }

    @Test
    fun `toOtelJavaApi returns the java providers that createCompatOpenTelemetry built`() {
        val otel = createCompatOpenTelemetry().also(sdks::track)

        val java = otel.toOtelJavaApi()
        assertIs<OtelJavaSdkTracerProvider>(java.tracerProvider)
        assertIs<OtelJavaSdkLoggerProvider>(java.logsBridge)
        assertIs<OtelJavaSdkMeterProvider>(java.meterProvider)
        assertSame(java, otel.toOtelJavaApi())
    }

    @Test
    fun `toOtelJavaApi wraps an SDK that is not backed by opentelemetry-java`() {
        val otel = object : OpenTelemetry by NoopOpenTelemetry {
            override val tracerProvider = FakeTracerProvider()
            override val loggerProvider = FakeLoggerProvider()
            override val meterProvider = FakeMeterProvider()
        }

        assertIs<io.opentelemetry.kotlin.OtelJavaOpenTelemetrySdk>(otel.toOtelJavaApi())
    }
}
