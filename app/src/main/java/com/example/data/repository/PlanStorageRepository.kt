package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BlueprintTheme
import com.example.data.model.CustomRoomSpec
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.GlobalOpeningSizes
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.OpeningItem
import com.example.data.model.OpeningKind
import com.example.data.model.OpeningPreset
import com.example.data.model.RoomAnchor
import com.example.data.model.RoomSizeOverride
import com.example.data.model.RoomType
import com.example.data.model.SavedPlanEntry
import com.example.data.model.Setbacks
import com.example.data.model.StaircasePlacement
import com.example.data.model.WallSide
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
            put("roomSizeOverrides", JSONObject().apply {
                c.roomSizeOverrides.forEach { (id, sz) ->
                    put(id, JSONObject().apply {
                        put("widthFt", sz.widthFt.toDouble())
                        put("lengthFt", sz.lengthFt.toDouble())
                    })
                }
            })
            put("customRooms", JSONArray().apply {
                c.customRooms.forEach { room ->
                    put(JSONObject().apply {
                        put("id", room.id)
                        put("name", room.name)
                        put("type", room.type.name)
                        put("widthFt", room.widthFt.toDouble())
                        put("lengthFt", room.lengthFt.toDouble())
                        put("anchor", room.anchor.name)
                    })
                }
            })
            put("globalOpenings", JSONObject().apply {
                val g = c.globalOpenings
                put("mainDoorWidthFt", g.mainDoorWidthFt.toDouble())
                put("mainDoorHeightFt", g.mainDoorHeightFt.toDouble())
                put("roomDoorWidthFt", g.roomDoorWidthFt.toDouble())
                put("roomDoorHeightFt", g.roomDoorHeightFt.toDouble())
                put("bathDoorWidthFt", g.bathDoorWidthFt.toDouble())
                put("bathDoorHeightFt", g.bathDoorHeightFt.toDouble())
                put("standardWindowWidthFt", g.standardWindowWidthFt.toDouble())
                put("standardWindowHeightFt", g.standardWindowHeightFt.toDouble())
                put("kitchenWindowWidthFt", g.kitchenWindowWidthFt.toDouble())
                put("kitchenWindowHeightFt", g.kitchenWindowHeightFt.toDouble())
                put("ventilatorWidthFt", g.ventilatorWidthFt.toDouble())
                put("ventilatorHeightFt", g.ventilatorHeightFt.toDouble())
            })
            put("customOpeningPresets", JSONArray().apply {
                c.customOpeningPresets.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("label", p.label)
                        put("kind", p.kind.name)
                        put("widthFt", p.widthFt.toDouble())
                        put("heightFt", p.heightFt.toDouble())
                    })
                }
            })
            put("roomOpeningsOverrides", JSONObject().apply {
                c.roomOpeningsOverrides.forEach { (roomId, list) ->
                    put(roomId, JSONArray().apply {
                        list.forEach { o ->
                            put(JSONObject().apply {
                                put("id", o.id)
                                put("kind", o.kind.name)
                                put("side", o.side.name)
                                put("widthFt", o.widthFt.toDouble())
                                put("heightFt", o.heightFt.toDouble())
                                put("offsetRatio", o.offsetRatio.toDouble())
                                if (o.label != null) put("label", o.label)
                            })
                        }
                    })
                }
            })
        }

        fun decodeConfigOrDefault(raw: String): FloorPlanConfig = try {
            decodeConfig(JSONObject(raw))
        } catch (_: Exception) {
            FloorPlanConfig()
        }

        private fun decodeConfig(o: JSONObject): FloorPlanConfig {
            val sb = o.optJSONObject("setbacks")

            val customNames = mutableMapOf<String, String>()
            o.optJSONObject("customRoomNames")?.let { namesObj ->
                val keys = namesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = namesObj.optString(k)
                    if (v.isNotBlank()) customNames[k] = v
                }
            }

            val sizeOverrides = mutableMapOf<String, RoomSizeOverride>()
            o.optJSONObject("roomSizeOverrides")?.let { szObj ->
                val keys = szObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val entry = szObj.optJSONObject(k) ?: continue
                    sizeOverrides[k] = RoomSizeOverride(
                        widthFt = entry.optDouble("widthFt", 10.0).toFloat(),
                        lengthFt = entry.optDouble("lengthFt", 10.0).toFloat()
                    )
                }
            }

            val customRooms = buildList {
                val arr = o.optJSONArray("customRooms")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val r = arr.optJSONObject(i) ?: continue
                        add(
                            CustomRoomSpec(
                                id = r.optString("id"),
                                name = r.optString("name", "Custom Room"),
                                type = enumOrDefault(r.optString("type"), RoomType.OTHER),
                                widthFt = r.optDouble("widthFt", 10.0).toFloat(),
                                lengthFt = r.optDouble("lengthFt", 10.0).toFloat(),
                                anchor = enumOrDefault(r.optString("anchor"), RoomAnchor.AUTO)
                            )
                        )
                    }
                }
            }

            val go = o.optJSONObject("globalOpenings")
            val globalOpenings = if (go != null) {
                GlobalOpeningSizes(
                    mainDoorWidthFt = go.optDouble("mainDoorWidthFt", 3.5).toFloat(),
                    mainDoorHeightFt = go.optDouble("mainDoorHeightFt", 7.0).toFloat(),
                    roomDoorWidthFt = go.optDouble("roomDoorWidthFt", 3.0).toFloat(),
                    roomDoorHeightFt = go.optDouble("roomDoorHeightFt", 7.0).toFloat(),
                    bathDoorWidthFt = go.optDouble("bathDoorWidthFt", 2.5).toFloat(),
                    bathDoorHeightFt = go.optDouble("bathDoorHeightFt", 7.0).toFloat(),
                    standardWindowWidthFt = go.optDouble("standardWindowWidthFt", 4.0).toFloat(),
                    standardWindowHeightFt = go.optDouble("standardWindowHeightFt", 4.0).toFloat(),
                    kitchenWindowWidthFt = go.optDouble("kitchenWindowWidthFt", 3.0).toFloat(),
                    kitchenWindowHeightFt = go.optDouble("kitchenWindowHeightFt", 3.0).toFloat(),
                    ventilatorWidthFt = go.optDouble("ventilatorWidthFt", 2.0).toFloat(),
                    ventilatorHeightFt = go.optDouble("ventilatorHeightFt", 1.5).toFloat()
                )
            } else GlobalOpeningSizes()

            val presets = buildList {
                val arr = o.optJSONArray("customOpeningPresets")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        add(
                            OpeningPreset(
                                id = p.optString("id"),
                                label = p.optString("label", "Custom"),
                                kind = enumOrDefault(p.optString("kind"), OpeningKind.WINDOW),
                                widthFt = p.optDouble("widthFt", 4.0).toFloat(),
                                heightFt = p.optDouble("heightFt", 4.0).toFloat()
                            )
                        )
                    }
                }
            }

            val openingOverrides = mutableMapOf<String, List<OpeningItem>>()
            o.optJSONObject("roomOpeningsOverrides")?.let { mapObj ->
                val keys = mapObj.keys()
                while (keys.hasNext()) {
                    val roomId = keys.next()
                    val arr = mapObj.optJSONArray(roomId) ?: continue
                    openingOverrides[roomId] = buildList {
                        for (i in 0 until arr.length()) {
                            val itObj = arr.optJSONObject(i) ?: continue
                            add(
                                OpeningItem(
                                    id = itObj.optString("id"),
                                    kind = enumOrDefault(itObj.optString("kind"), OpeningKind.WINDOW),
                                    side = enumOrDefault(itObj.optString("side"), WallSide.BOTTOM),
                                    widthFt = itObj.optDouble("widthFt", 3.0).toFloat(),
                                    heightFt = itObj.optDouble("heightFt", 4.0).toFloat(),
                                    offsetRatio = itObj.optDouble("offsetRatio", 0.5).toFloat(),
                                    label = itObj.optString("label").takeIf { s -> s.isNotBlank() }
                                )
                            )
                        }
                    }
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
                customRoomNames = customNames,
                roomSizeOverrides = sizeOverrides,
                customRooms = customRooms,
                globalOpenings = globalOpenings,
                customOpeningPresets = presets,
                roomOpeningsOverrides = openingOverrides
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
