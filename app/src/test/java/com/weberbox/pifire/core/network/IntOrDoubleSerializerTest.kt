package com.weberbox.pifire.core.network

import com.weberbox.pifire.feature.dashboard.data.model.DashDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntOrDoubleSerializerTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Serializable
    private data class Holder(
        @Serializable(with = IntOrDoubleSerializer::class)
        val value: Int? = null,
        @Serializable(with = IntOrDoubleListSerializer::class)
        val values: List<Int>? = null,
    )

    private fun decode(raw: String): Holder = json.decodeFromString(Holder.serializer(), raw)

    @Test
    fun `decodes whole numbers`() {
        assertEquals(225, decode("""{"value": 225}""").value)
    }

    @Test
    fun `rounds decimals`() {
        assertEquals(108, decode("""{"value": 107.6}""").value)
    }

    @Test
    fun `out of range values become null`() {
        assertNull(decode("""{"value": 3104511278}""").value)
        assertNull(decode("""{"value": -3104511278}""").value)
        assertNull(decode("""{"value": 3.1e12}""").value)
    }

    @Test
    fun `non numeric values become null`() {
        assertNull(decode("""{"value": "abc"}""").value)
        assertNull(decode("""{"value": null}""").value)
        assertNull(decode("""{"value": {}}""").value)
    }

    @Test
    fun `list becomes null when any entry is not an int`() {
        assertEquals(listOf(1, 3), decode("""{"values": [1, 2.6]}""").values)
        assertNull(decode("""{"values": [1, 3104511278]}""").values)
    }

    @Test
    fun `probe with out of range eta still decodes`() {
        val raw = """{"foodProbes": [{"label": "Meater", "eta": 3104511278, "temp": 37, "setTemp": 0}]}"""

        val probe = json.decodeFromString(DashDto.serializer(), raw).foodProbes?.single()

        assertEquals("Meater", probe?.label)
        assertNull(probe?.eta)
        assertEquals(37.0, probe?.temp)
    }
}
