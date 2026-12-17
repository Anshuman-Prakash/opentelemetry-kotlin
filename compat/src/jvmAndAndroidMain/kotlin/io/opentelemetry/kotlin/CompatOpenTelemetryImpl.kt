package io.opentelemetry.kotlin

import io.opentelemetry.kotlin.aliases.OtelJavaContextPropagators
import io.opentelemetry.kotlin.aliases.OtelJavaOpenTelemetry
import io.opentelemetry.kotlin.config.ConfigProvider
import io.opentelemetry.kotlin.error.SdkErrorHandler
import io.opentelemetry.kotlin.export.MutableShutdownState
import io.opentelemetry.kotlin.export.OperationResultCode
import io.opentelemetry.kotlin.export.TelemetryCloseable
import io.opentelemetry.kotlin.export.batchExportOperationConcurrent
import io.opentelemetry.kotlin.logging.LoggerProvider
import io.opentelemetry.kotlin.logging.LoggerProviderAdapter
import io.opentelemetry.kotlin.metrics.MeterProvider
import io.opentelemetry.kotlin.metrics.MeterProviderAdapter
import io.opentelemetry.kotlin.propagation.TextMapPropagator
import io.opentelemetry.kotlin.propagation.toOtelJavaTextMapPropagator
import io.opentelemetry.kotlin.tracing.TracerProvider
import io.opentelemetry.kotlin.tracing.TracerProviderAdapter

internal class CompatOpenTelemetryImpl(
    override val tracerProvider: TracerProvider,
    override val loggerProvider: LoggerProvider,
    override val meterProvider: MeterProvider,
    override val clock: Clock,
    override val propagator: TextMapPropagator,
    internal val sdkErrorHandler: SdkErrorHandler,
    private val processWideState: CompatProcessWideState? = null,
    private val timeoutMs: Long = COMPAT_DEFAULT_TIMEOUT_MS,
    private val javaOpenTelemetry: OtelJavaOpenTelemetry? = null,
) : OpenTelemetrySdk {

    /**
     * The opentelemetry-java instance this SDK delegates to: the instance passed to
     * [toOtelKotlinApi], or one built from the Java providers that [createCompatOpenTelemetry]
     * created. Null if a provider is not backed by opentelemetry-java.
     */
    internal val otelJava: OtelJavaOpenTelemetry? by lazy {
        javaOpenTelemetry ?: delegatedOtelJava()
    }

    private fun delegatedOtelJava(): OtelJavaOpenTelemetry? {
        val tracer = (tracerProvider as? TracerProviderAdapter)?.tracerProvider ?: return null
        val logger = (loggerProvider as? LoggerProviderAdapter)?.impl ?: return null
        val meter = (meterProvider as? MeterProviderAdapter)?.impl ?: return null
        return OtelJavaOpenTelemetrySdk(
            tracer,
            logger,
            meter,
            OtelJavaContextPropagators.create(propagator.toOtelJavaTextMapPropagator()),
        )
    }

    // TODO: delegate to opentelemetry-java once it ships the Instrumentation Configuration API.
    override val configProvider: ConfigProvider = NoopOpenTelemetry.configProvider

    private val shutdownState: MutableShutdownState = MutableShutdownState()

    private val closeables = listOfNotNull(
        tracerProvider as? TelemetryCloseable,
        loggerProvider as? TelemetryCloseable,
        meterProvider as? TelemetryCloseable,
    )

    override suspend fun forceFlush(): OperationResultCode = when {
        shutdownState.isShutdown -> OperationResultCode.Success
        else -> batchExportOperationConcurrent(closeables, sdkErrorHandler, timeoutMs, TelemetryCloseable::forceFlush)
    }

    override suspend fun shutdown(): OperationResultCode = shutdownState.shutdown(timeoutMs) {
        try {
            batchExportOperationConcurrent(closeables, sdkErrorHandler, timeoutMs, TelemetryCloseable::shutdown)
        } finally {
            processWideState?.release()
        }
    }
}
