package io.opentelemetry.kotlin.metrics

import io.opentelemetry.kotlin.attributes.AttributesModel
import io.opentelemetry.kotlin.attributes.NO_ATTRIBUTE_LIMIT

/**
 * Creates the attributes of a metric measurement. Metric attributes are exempt from attribute
 * limits, because dropping one would change the identity of the time series it is recorded in:
 * https://github.com/open-telemetry/opentelemetry-specification/blob/cce6e119648b7148e8482af24f3281002503b2f7/specification/metrics/sdk.md#attribute-limits
 *
 * Every measurement, whether from an observable callback or a synchronous instrument, should
 * build its attributes here.
 */
internal fun metricAttributesModel(): AttributesModel = AttributesModel(attributeLimit = NO_ATTRIBUTE_LIMIT)
