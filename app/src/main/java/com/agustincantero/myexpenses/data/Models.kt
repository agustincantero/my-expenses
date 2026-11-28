package com.agustincantero.myexpenses.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

@Serializable
enum class MovementType {
    @SerialName("expense")
    EXPENSE,

    @SerialName("adjustment")
    ADJUSTMENT,
}

@Serializable
data class Movement(
    val id: String,
    @Serializable(with = LocalDateSerializer::class) val date: LocalDate,
    val type: MovementType,
    val category: String,
    val amountCents: Long,
)

@Serializable
data class MonthData(val movements: List<Movement>, val totalCents: Long)

@Serializable
data class YearTotal(val year: Int, val totalCents: Long)

@Serializable
data class MonthTotal(val year: Int, val month: Int, val totalCents: Long)

@Serializable
data class Summary(val years: List<YearTotal>, val months: List<MonthTotal>)

data class Credentials(val url: String, val key: String)

// The script sends and receives dates as "2026-11-28".
object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
