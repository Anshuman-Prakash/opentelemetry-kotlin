package io.opentelemetry.kotlin.metrics

import io.opentelemetry.kotlin.attributes.AttributesModel
import io.opentelemetry.kotlin.attributes.AttributesMutator
import io.opentelemetry.kotlin.error.FakeSdkErrorHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class CallbackRegistryTest {

    private val attributeCount = 200
    private val errorHandler = FakeSdkErrorHandler()
    private val registry = CallbackRegistry(errorHandler)
    private val writer = RecordingWriter()

    @Test
    fun testLongMeasurementKeepsEveryAttribute() {
        val counter = ObservableLongCounterImpl("long", null, null, registry)
        counter.registerCallback { measurement ->
            measurement.record(1) { setManyAttributes("a") }
            measurement.record(2) { setManyAttributes("b") }
        }
        registry.collect(mapOf(counter to writer), 0)
        assertAllAttributesRecorded()
    }

    @Test
    fun testDoubleMeasurementKeepsEveryAttribute() {
        val counter = ObservableDoubleCounterImpl("double", null, null, registry)
        counter.registerCallback { measurement ->
            measurement.record(1.0) { setManyAttributes("a") }
            measurement.record(2.0) { setManyAttributes("b") }
        }
        registry.collect(mapOf(counter to writer), 0)
        assertAllAttributesRecorded()
    }

    /**
     * Sets [attributeCount] attributes, where the last one (beyond the default limit of 128) is the
     * only one that differs between the two measurements.
     */
    private fun AttributesMutator.setManyAttributes(last: String) {
        repeat(attributeCount - 1) { setLongAttribute("key$it", it.toLong()) }
        setStringAttribute("key${attributeCount - 1}", last)
    }

    private fun assertAllAttributesRecorded() {
        assertTrue(errorHandler.errors.isEmpty())
        assertEquals(2, writer.recorded.size)
        writer.recorded.forEach { assertEquals(attributeCount, it.attributes.size) }
        val (first, second) = writer.recorded
        assertEquals("a", first.attributes["key${attributeCount - 1}"])
        assertEquals("b", second.attributes["key${attributeCount - 1}"])
        assertNotEquals(first, second)
    }

    private class RecordingWriter : ObservableStorageWriter {
        val recorded = mutableListOf<AttributesModel>()

        override fun recordLong(value: Long, attributes: AttributesModel, timestampEpochNanos: Long) {
            recorded.add(attributes)
        }

        override fun recordDouble(value: Double, attributes: AttributesModel, timestampEpochNanos: Long) {
            recorded.add(attributes)
        }
    }
}
