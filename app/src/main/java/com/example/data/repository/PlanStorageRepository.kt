package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BlueprintTheme
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.SavedPlanEntry
import com.example.data.model.Setbacks
import com.example.data.model.StaircasePlacement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.nakshaDataStore: DataStore<Preferences> by preferencesDataStore(name = "naksha_plans")

class PlanStorageRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_CONFIG = stringPreferencesKey("active_config_json")
        val SAVED_PLANS = stringPreferencesKey("saved_plans_json")
    }

    val activeConfigFlow: Flow<FloorPlanConfig> = context.nakshaDataStore.data.map { prefs ->
        val raw = prefs[Keys.ACTIVE_CONFIG]
        if (raw.isNullOrBlank()) FloorPlanConfig() else decodeConfigOrDefault(raw)
    }

    val savedPlansFlow: Flow<List<SavedPlanEntry>> = context.nakshaDataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_PLANS]
        if (raw.isNullOrBlank()) emptyList() else decodeSavedList(raw)
    }

    suspend fun saveActiveConfig(config: FloorPlanConfig) {
        context.nakshaDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CONFIG] = encodeConfig(config).toString()
        }
    }

    suspend fun upsertSavedPlan(entry: SavedPlanEntry) {
        context.nakshaDataStore.edit { prefs ->
            val current = decodeSavedList(prefs[Keys.SAVED_PLANS]).toMutableList()
            val existingIdx = current.indexOfFirst { it.id == entry.id }
            if (existingIdx >= 0) {
                current[existingIdx] = entry
            } else {
                current.add(0, entry)
            }
            current.sortByDescending { it.updatedAtMillis }
            prefs[Keys.SAVED_PLANS] = encodeSavedList(current).toString()
        }
    }

    suspend fun deleteSavedPlan(planId: String) {
        context.nakshaDataStore.edit { prefs ->
            val updated = decodeSavedList(prefs[Keys.SAVED_PLANS]).filterNot { it.id == planId }
            prefs[Keys.SAVED_PLANS] = encodeSavedList(updated).toString()
        }
    }

    companion object {
        fun encodeConfig(c: FloorPlanConfig): JSONObject = JSONObject().apply {
            put("planId", c.planId)
            put("planTitle", c.planTitle)
            put("plotWidthFt", c.plotWidthFt.toDouble())
            put("plotLengthFt", c.plotLengthFt.toDouble())
            put("facing", c.facing.name)
            put("vastuEnabled", c.vastuEnabled)
            put("setbacks", JSONObject().apply {
                put("frontFt", c.setbacks.frontFt.toDouble())
                put("backFt", c.setbacks.backFt.toDouble())
                put("leftFt", c.setbacks.leftFt.toDouble())
                put("rightFt", c.setbacks.rightFt.toDouble())
            })
            put("layoutPreset", c.layoutPreset.name)
            put("includeLiving", c.includeLiving)
            put("bedroomCount", c.bedroomCount)
            put("attachedBathEnabled", c.attachedBathEnabled)
            put("commonBathEnabled", c.commonBathEnabled)
            put("kitchenType", c.kitchenType.name)
            put("staircasePlacement", c.staircasePlacement.name)
            put("includeParking", c.includeParking)
            put("includePooja", c.includePooja)
            put("includeStore", c.includeStore)
            put("includeOts", c.includeOts)
            put("showFurniture", c.showFurniture)
            put("showGrid", c.showGrid)
            put("blueprintTheme", c.blueprintTheme.name)
            put("costRatePerSqFt", c.costRatePerSqFt.toDouble())
            put("customRoomNames", JSONObject().apply {
                c.customRoomNames.forEach { (k, v) -> put(k, v) }
            })
        }

        fun decodeConfigOrDefault(raw: String): FloorPlanConfig = try {
            val o = JSONObject(raw)
            decodeConfig(o)
        } catch (_: Exception) {
            FloorPlanConfig()
        }

        private fun decodeConfig(o: JSONObject): FloorPlanConfig {
            val sb = o.optJSONObject("setbacks")
            val customMap = mutableMapOf<String, String>()
            val namesObj = o.optJSONObject("customRoomNames")
            if (namesObj != null) {
                val keys = namesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = namesObj.optString(k)
                    if (v.isNotBlank()) customMap[k] = v
                }
            }
            return FloorPlanConfig(
                planId = o.optString("planId", "default_20x60"),
                planTitle = o.optString("planTitle", "20×60 Indian Family Home"),
                plotWidthFt = o.optDouble("plotWidthFt", 20.0).toFloat().coerceIn(12f, 100f),
                plotLengthFt = o.optDouble("plotLengthFt", 60.0).toFloat().coerceIn(20f, 120f),
                facing = enumOrDefault(o.optString("facing"), FacingDirection.NORTH),
                vastuEnabled = o.optBoolean("vastuEnabled", true),
                setbacks = Setbacks(
                    frontFt = sb?.optDouble("frontFt", 3.0)?.toFloat() ?: 3f,
                    backFt = sb?.optDouble("backFt", 2.0)?.toFloat() ?: 2f,
                    leftFt = sb?.optDouble("leftFt", 0.0)?.toFloat() ?: 0f,
                    rightFt = sb?.optDouble("rightFt", 0.0)?.toFloat() ?: 0f
                ),
                layoutPreset = enumOrDefault(o.optString("layoutPreset"), LayoutPreset.TWO_BHK),
                includeLiving = o.optBoolean("includeLiving", true),
                bedroomCount = o.optInt("bedroomCount", 2).coerceIn(1, 2),
                attachedBathEnabled = o.optBoolean("attachedBathEnabled", true),
                commonBathEnabled = o.optBoolean("commonBathEnabled", true),
                kitchenType = enumOrDefault(o.optString("kitchenType"), KitchenType.OPEN),
                staircasePlacement = enumOrDefault(o.optString("staircasePlacement"), StaircasePlacement.OUTSIDE_PARKING),
                includeParking = o.optBoolean("includeParking", true),
                includePooja = o.optBoolean("includePooja", true),
                includeStore = o.optBoolean("includeStore", false),
                includeOts = o.optBoolean("includeOts", true),
                showFurniture = o.optBoolean("showFurniture", true),
                showGrid = o.optBoolean("showGrid", true),
                blueprintTheme = enumOrDefault(o.optString("blueprintTheme"), BlueprintTheme.WHITE),
                costRatePerSqFt = o.optDouble("costRatePerSqFt", 1850.0).toFloat().coerceIn(1200f, 3500f),
                customRoomNames = customMap
            )
        }

        private fun encodeSavedList(list: List<SavedPlanEntry>): JSONArray = JSONArray().apply {
            list.forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("title", entry.title)
                    put("updatedAtMillis", entry.updatedAtMillis)
                    put("config", encodeConfig(entry.config))
                })
            }
        }

        private fun decodeSavedList(raw: String?): List<SavedPlanEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val cfgObj = obj.optJSONObject("config") ?: continue
                        add(
                            SavedPlanEntry(
                                id = obj.optString("id"),
                                title = obj.optString("title", "Saved Plan"),
                                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                                config = decodeConfig(cfgObj)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
            return enumValues<T>().firstOrNull { it.name == name } ?: default
        }
    }
}
