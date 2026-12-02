package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.models.InvoiceItem
import com.example.data.models.PrescriptionItem
import org.json.JSONArray
import org.json.JSONObject

class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        if (value == null) return "[]"
        val array = JSONArray()
        value.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<String>()
        val array = JSONArray(value)
        for (i in 0 until array.length()) {
            list.add(array.getString(i))
        }
        return list
    }

    @TypeConverter
    fun fromPrescriptionItemList(value: List<PrescriptionItem>?): String {
        if (value == null) return "[]"
        val array = JSONArray()
        value.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("medicineName", item.medicineName)
                put("genericName", item.genericName)
                put("dosage", item.dosage)
                put("frequency", item.frequency)
                put("timing", item.timing)
                put("duration", item.duration)
                put("instructions", item.instructions)
                put("warningNote", item.warningNote ?: "")
            }
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toPrescriptionItemList(value: String?): List<PrescriptionItem> {
        if (value.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<PrescriptionItem>()
        val array = JSONArray(value)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                PrescriptionItem(
                    id = obj.optString("id"),
                    medicineName = obj.optString("medicineName"),
                    genericName = obj.optString("genericName"),
                    dosage = obj.optString("dosage"),
                    frequency = obj.optString("frequency"),
                    timing = obj.optString("timing"),
                    duration = obj.optString("duration"),
                    instructions = obj.optString("instructions"),
                    warningNote = obj.optString("warningNote").ifEmpty { null }
                )
            )
        }
        return list
    }

    @TypeConverter
    fun fromInvoiceItemList(value: List<InvoiceItem>?): String {
        if (value == null) return "[]"
        val array = JSONArray()
        value.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("description", item.description)
                put("quantity", item.quantity)
                put("unitPrice", item.unitPrice)
                put("gstRatePercent", item.gstRatePercent)
            }
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toInvoiceItemList(value: String?): List<InvoiceItem> {
        if (value.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<InvoiceItem>()
        val array = JSONArray(value)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                InvoiceItem(
                    id = obj.optString("id"),
                    description = obj.optString("description"),
                    quantity = obj.optInt("quantity", 1),
                    unitPrice = obj.optDouble("unitPrice", 0.0),
                    gstRatePercent = obj.optDouble("gstRatePercent", 0.0)
                )
            )
        }
        return list
    }
}
