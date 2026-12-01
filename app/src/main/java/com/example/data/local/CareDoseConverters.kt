package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.AlertChannel
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertType
import com.example.data.model.ConnectionType
import com.example.data.model.DoseAlertStatus
import com.example.data.model.DoseStatus
import com.example.data.model.PairingStatus
import org.json.JSONArray

class CareDoseConverters {
    @TypeConverter
    fun fromStringList(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toStringList(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return try {
            val array = JSONArray(value)
            List(array.length()) { idx -> array.getString(idx) }
        } catch (_: Exception) {
            value.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    @TypeConverter fun fromConnectionType(v: ConnectionType): String = v.name
    @TypeConverter fun toConnectionType(v: String): ConnectionType = ConnectionType.valueOf(v)

    @TypeConverter fun fromPairingStatus(v: PairingStatus): String = v.name
    @TypeConverter fun toPairingStatus(v: String): PairingStatus = PairingStatus.valueOf(v)

    @TypeConverter fun fromDoseStatus(v: DoseStatus): String = v.name
    @TypeConverter fun toDoseStatus(v: String): DoseStatus = DoseStatus.valueOf(v)

    @TypeConverter fun fromDoseAlertStatus(v: DoseAlertStatus): String = v.name
    @TypeConverter fun toDoseAlertStatus(v: String): DoseAlertStatus = DoseAlertStatus.valueOf(v)

    @TypeConverter fun fromAlertType(v: AlertType): String = v.name
    @TypeConverter fun toAlertType(v: String): AlertType = AlertType.valueOf(v)

    @TypeConverter fun fromAlertDeliveryStatus(v: AlertDeliveryStatus): String = v.name
    @TypeConverter fun toAlertDeliveryStatus(v: String): AlertDeliveryStatus = AlertDeliveryStatus.valueOf(v)

    @TypeConverter fun fromAlertChannel(v: AlertChannel): String = v.name
    @TypeConverter fun toAlertChannel(v: String): AlertChannel = AlertChannel.valueOf(v)
}
