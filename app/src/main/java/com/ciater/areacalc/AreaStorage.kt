package com.ciater.areacalc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedAreaRecord(
    val fileName: String,
    val title: String,
    val timestamp: String,
    val areaSqM: Double,
    val points: List<GeoPointItem>
)

object AreaStorage {
    private const val FOLDER_NAME = "saved_areas"

    private fun getStorageDir(context: Context): File {
        val dir = File(context.filesDir, FOLDER_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun saveArea(context: Context, title: String, areaSqM: Double, points: List<GeoPointItem>): File {
        val dir = getStorageDir(context)
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Area" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val readableDate = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(Date())
        val file = File(dir, "${safeTitle}_${stamp}.json")

        val jsonRoot = JSONObject().apply {
            put("title", title.ifBlank { "Area $stamp" })
            put("timestamp", readableDate)
            put("areaSqM", areaSqM)
            val arr = JSONArray()
            for (pt in points) {
                arr.put(JSONObject().apply {
                    put("lat", pt.latitude)
                    put("lon", pt.longitude)
                    put("src", pt.source)
                })
            }
            put("points", arr)
        }

        file.writeText(jsonRoot.toString(2))
        return file
    }

    fun listSavedAreas(context: Context): List<SavedAreaRecord> {
        val dir = getStorageDir(context)
        val files = dir.listFiles { f -> f.extension == "json" }?.sortedByDescending { it.lastModified() }
            ?: return emptyList()

        val result = ArrayList<SavedAreaRecord>(files.size)
        for (file in files) {
            try {
                val obj = JSONObject(file.readText())
                val title = obj.optString("title", file.nameWithoutExtension)
                val timestamp = obj.optString("timestamp", "-")
                val areaSqM = obj.optDouble("areaSqM", 0.0)
                val arr = obj.getJSONArray("points")
                val pts = ArrayList<GeoPointItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val pObj = arr.getJSONObject(i)
                    pts.add(
                        GeoPointItem(
                            latitude = pObj.getDouble("lat"),
                            longitude = pObj.getDouble("lon"),
                            source = pObj.optString("src", "SAVED")
                        )
                    )
                }
                result.add(SavedAreaRecord(file.name, title, timestamp, areaSqM, pts))
            } catch (_: Exception) {
                // Lewati file yang rusak
            }
        }
        return result
    }

    fun deleteArea(context: Context, fileName: String): Boolean {
        val file = File(getStorageDir(context), fileName)
        return if (file.exists()) file.delete() else false
    }

    fun formatAsCsv(record: SavedAreaRecord): String {
        val sb = StringBuilder()
        sb.appendLine("# Nama Area: ${record.title}")
        sb.appendLine("# Tanggal: ${record.timestamp}")
        sb.appendLine(String.format(Locale.US, "# Luas: %.2f m2 (%.4f ha)", record.areaSqM, record.areaSqM / 10000.0))
        sb.appendLine("No,Latitude,Longitude,Sumber")
        record.points.forEachIndexed { idx, p ->
            sb.appendLine(String.format(Locale.US, "%d,%.7f,%.7f,%s", idx + 1, p.latitude, p.longitude, p.source))
        }
        return sb.toString()
    }
}
