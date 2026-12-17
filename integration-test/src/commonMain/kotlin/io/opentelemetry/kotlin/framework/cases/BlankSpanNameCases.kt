package io.opentelemetry.kotlin.framework.cases

import io.opentelemetry.kotlin.context.Context
import io.opentelemetry.kotlin.framework.OtelKotlinTestRule
import io.opentelemetry.kotlin.tracing.Span

/**
 * Blank span name cases shared by the Kotlin SDK and compat mode, so both modes give the result
 * that SPEC_NOTES.md describes: a warning, and a non-recording span that keeps the parent's span
 * context. Each case expects a fresh [OtelKotlinTestRule].
 */
object BlankSpanNameCases {

    /**
     * Names that are empty or blank.
     */
    val blankNames: List<String> = listOf("", " ", "\t\n")

    /**
     * Starting a root span with [name] gives an invalid, non-recording span, reports one warning
     * and exports nothing.
     */
    fun startRootSpan(rule: OtelKotlinTestRule, name: String) {
        val span = rule.tracer.startSpan(name)
        check(!span.isRecording()) { "Expected a non-recording span for name '$name'" }
        check(!span.spanContext.isValid) { "Expected an invalid span context for name '$name'" }
        span.end()

        rule.assertSpans(expectedCount = 0)
        rule.assertSingleApiMisuse("Tracer.startSpan")
    }

    /**
     * Starting a child span with [name] gives a non-recording span with the parent's span context,
     * so the trace isn't broken. Only the parent is exported.
     */
    fun startChildSpan(rule: OtelKotlinTestRule, name: String) {
        val parent = rule.tracer.startSpan("parent")
        val ctx = Span.storeInContext(Context.root(), parent)
        val span = rule.tracer.startSpan(name, parentContext = ctx)
        check(!span.isRecording()) { "Expected a non-recording span for name '$name'" }
        check(span.spanContext == parent.spanContext) {
            "Expected the parent's span context ${parent.spanContext}, but found ${span.spanContext}"
        }
        span.end()
        parent.end()

        rule.assertSpans(expectedCount = 1) { spans ->
            check(spans.single().name == "parent") { "Expected only the parent span to be exported" }
        }
        rule.assertSingleApiMisuse("Tracer.startSpan")
    }

    /**
     * Setting a blank name keeps the old name and reports a warning for each call.
     */
    fun setBlankName(rule: OtelKotlinTestRule) {
        val span = rule.tracer.startSpan("original")
        blankNames.forEach(span::setName)
        span.end()

        rule.assertSpans(expectedCount = 1) { spans ->
            val name = spans.single().name
            check(name == "original") { "Expected the name 'original', but found '$name'" }
        }
        val errors = rule.sdkErrorHandler.errors
        val misuses = rule.sdkErrorHandler.apiMisuses
        check(errors.size == blankNames.size && misuses.all { it.api == "Span.setName" }) {
            "Expected ${blankNames.size} Span.setName warnings, but found $errors"
        }
    }

    private fun OtelKotlinTestRule.assertSingleApiMisuse(api: String) {
        val errors = sdkErrorHandler.errors
        check(errors.size == 1 && sdkErrorHandler.apiMisuses.singleOrNull()?.api == api) {
            "Expected one $api warning, but found $errors"
        }
    }
}
