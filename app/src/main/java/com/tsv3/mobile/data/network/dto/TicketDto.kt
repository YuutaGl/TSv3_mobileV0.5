package com.tsv3.mobile.data.network.dto

import org.json.JSONObject

/** Статусы портала — строго как в БД (db.VALID_STATUSES). */
object TicketStatus {
    const val NEW = "Новая"
    const val WORK = "В работе"
    const val DONE = "Завершена"
    val ALL = listOf(NEW, WORK, DONE)

    fun tone(status: String): String = when (status) {
        NEW -> "new"
        WORK -> "work"
        DONE -> "done"
        else -> "other"
    }
}

data class TicketItem(
    val number: String,
    val address: String,
    val category: String,
    val status: String,
    val createdAt: String,
    val description: String = "",
    val assignee: String = "",
    val slaLabel: String = "",
    val deadlineFull: String = "",
    val overdueLabel: String = "",
    val closedAtFull: String = ""
) {
    val statusTone: String get() = TicketStatus.tone(status)

    companion object {
        fun fromJson(json: JSONObject) = TicketItem(
            number = json.optString("number"),
            address = json.optString("address"),
            category = json.optString("category"),
            status = json.optString("status"),
            createdAt = json.optString("created_at"),
            description = json.optString("description"),
            assignee = json.optString("assignee"),
            slaLabel = json.optString("sla_label"),
            deadlineFull = json.optString("deadline_full"),
            overdueLabel = json.optString("overdue_label"),
            closedAtFull = json.optString("closed_at_full")
        )
    }
}

data class MapPoint(
    val number: String,
    val lat: Double,
    val lon: Double,
    val category: String,
    val status: String,
    val address: String,
    val accuracy: String,
    val accuracyLabel: String,
    val createdAt: String,
    val description: String
) {
    val statusTone: String get() = TicketStatus.tone(status)
    val isUsable: Boolean get() = !lat.isNaN() && !lon.isNaN() &&
            lat in -85.0..85.0 && lon in -180.0..180.0

    companion object {
        fun fromJson(json: JSONObject) = MapPoint(
            number = json.optString("number"),
            lat = json.optDouble("lat", Double.NaN),
            lon = json.optDouble("lon", Double.NaN),
            category = json.optString("category"),
            status = json.optString("status"),
            address = json.optString("address"),
            accuracy = json.optString("accuracy"),
            accuracyLabel = json.optString("accuracy_label"),
            createdAt = json.optString("created_at"),
            description = json.optString("description")
        )
    }
}

data class MapPointsResponse(
    val points: List<MapPoint>,
    val totalInView: Int,
    val truncated: Boolean,
    val west: Double, val south: Double, val east: Double, val north: Double
) {
    companion object {
        fun fromJson(json: JSONObject): MapPointsResponse {
            val arr = json.optJSONArray("points")
            val pts = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val p = MapPoint.fromJson(arr.getJSONObject(i))
                if (p.isUsable) p else null
            }
            val bbox = json.optJSONObject("bbox")
            return MapPointsResponse(
                points = pts,
                totalInView = json.optInt("total_in_view", pts.size),
                truncated = json.optBoolean("truncated", false),
                west = bbox?.optDouble("west", Double.NaN) ?: Double.NaN,
                south = bbox?.optDouble("south", Double.NaN) ?: Double.NaN,
                east = bbox?.optDouble("east", Double.NaN) ?: Double.NaN,
                north = bbox?.optDouble("north", Double.NaN) ?: Double.NaN
            )
        }
    }
}

data class TicketPage(
    val items: List<TicketItem>, val total: Int, val page: Int, val pages: Int
) {
    companion object {
        fun fromJson(json: JSONObject): TicketPage {
            val arr = json.optJSONArray("items")
            val items = if (arr == null) emptyList() else (0 until arr.length()).map { i ->
                TicketItem.fromJson(arr.getJSONObject(i))
            }
            return TicketPage(
                items = items,
                total = json.optInt("total"),
                page = json.optInt("page", 1),
                pages = json.optInt("pages", 1)
            )
        }
    }
}

data class OverdueItem(
    val number: String, val address: String, val category: String,
    val status: String, val service: String, val createdAt: String, val overdueDays: Int,
    val slaLabel: String = "", val deadlineFull: String = "",
    val overdueLabel: String = "", val closedAtFull: String = ""
) {
    companion object {
        fun fromJson(json: JSONObject) = OverdueItem(
            number = json.optString("number"), address = json.optString("address"),
            category = json.optString("category"), status = json.optString("status"),
            service = json.optString("service"), createdAt = json.optString("created_at"),
            overdueDays = json.optInt("overdue_days"),
            slaLabel = json.optString("sla_label"),
            deadlineFull = json.optString("deadline_full"),
            overdueLabel = json.optString("overdue_label"),
            closedAtFull = json.optString("closed_at_full")
        )
    }
}

data class BarItem(val label: String, val count: Int, val percent: Double) {
    companion object {
        fun fromJson(json: JSONObject) = BarItem(
            label = json.optString("label"), count = json.optInt("count"),
            percent = json.optDouble("percent")
        )
    }
}

data class PercentBar(
    val service: String, val total: Int, val overdue: Int, val percent: Double
) {
    companion object {
        fun fromJson(json: JSONObject) = PercentBar(
            service = json.optString("service"), total = json.optInt("total"),
            overdue = json.optInt("overdue"), percent = json.optDouble("percent")
        )
    }
}

/** Зеркало словаря calculate_stats из analytics.py. */
data class Analytics(
    val total: Int, val newCount: Int, val inProgress: Int, val completed: Int,
    val completedPercent: Double, val overdue: Int, val avgDays: Double?,
    val avgBasis: Int,
    val topCategories: List<BarItem>, val byAssignee: List<BarItem>,
    val byMonth: List<BarItem>, val overdueByService: List<BarItem>,
    val overduePercent: List<PercentBar>
) {
    companion object {
        fun fromJson(json: JSONObject): Analytics {
            fun bars(key: String): List<BarItem> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { i -> BarItem.fromJson(arr.getJSONObject(i)) }
            }
            fun pairs(key: String): List<BarItem> {
                val obj = json.optJSONObject(key) ?: return emptyList()
                val max = obj.keys().asSequence().map { obj.optInt(it) }.maxOrNull() ?: 0
                return obj.keys().asSequence().map { k ->
                    val c = obj.optInt(k)
                    BarItem(k, c, if (max > 0) c * 100.0 / max else 0.0)
                }.sortedByDescending { it.count }.toList()
            }
            val rawAvg = json.opt("avg_resolution_days")
            val avg = if (rawAvg == null || rawAvg == JSONObject.NULL) null else json.optDouble("avg_resolution_days")
            val pctArr = json.optJSONArray("overdue_percent_by_service")
            val pcts = if (pctArr == null) emptyList() else (0 until pctArr.length()).map { i ->
                PercentBar.fromJson(pctArr.getJSONObject(i))
            }
            return Analytics(
                total = json.optInt("total"), newCount = json.optInt("new"),
                inProgress = json.optInt("in_progress"), completed = json.optInt("completed"),
                completedPercent = json.optDouble("completed_percent"),
                overdue = json.optInt("overdue"), avgDays = avg, avgBasis = json.optInt("avg_basis"),
                topCategories = bars("top_5_categories"),
                byAssignee = pairs("by_assignee"), byMonth = pairs("by_month"),
                overdueByService = pairs("overdue_by_service"), overduePercent = pcts
            )
        }
    }
}

data class Profile(val username: String, val displayName: String, val avatar: String) {
    companion object {
        fun fromJson(json: JSONObject) = Profile(
            username = json.optString("username"),
            displayName = json.optString("display_name"),
            avatar = json.optString("avatar")
        )
    }
}

data class Catalogs(val categories: List<String>, val statuses: List<String>) {
    companion object {
        fun fromJson(json: JSONObject): Catalogs {
            fun strings(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { arr.optString(it) }
            }
            return Catalogs(strings("categories"), strings("statuses"))
        }
    }
}

data class MapConfig(
    val centerLat: Double, val centerLon: Double, val zoom: Double,
    val tiles: Map<String, String>,
    val west: Double = 56.95, val south: Double = 50.12,
    val east: Double = 57.36, val north: Double = 50.42
) {
    companion object {
        fun fromJson(json: JSONObject): MapConfig {
            val center = json.optJSONArray("center")
            val tilesJson = json.optJSONObject("tiles")
            val tiles = mutableMapOf<String, String>()
            tilesJson?.keys()?.forEach { key -> tiles[key] = tilesJson.optString(key) }
            val bounds = json.optJSONObject("bounds")
            return MapConfig(
                centerLat = center?.optDouble(0, 50.2839) ?: 50.2839,
                centerLon = center?.optDouble(1, 57.167) ?: 57.167,
                zoom = json.optDouble("zoom", 12.0),
                tiles = tiles,
                west = bounds?.optDouble("west", 56.95) ?: 56.95,
                south = bounds?.optDouble("south", 50.12) ?: 50.12,
                east = bounds?.optDouble("east", 57.36) ?: 57.36,
                north = bounds?.optDouble("north", 50.42) ?: 50.42
            )
        }
    }
}
