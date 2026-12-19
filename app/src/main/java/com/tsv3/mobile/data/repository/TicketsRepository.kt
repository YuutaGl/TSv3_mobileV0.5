package com.tsv3.mobile.data.repository

import com.tsv3.mobile.data.network.ApiClient
import com.tsv3.mobile.data.network.dto.Analytics
import com.tsv3.mobile.data.network.dto.Catalogs
import com.tsv3.mobile.data.network.dto.MapConfig
import com.tsv3.mobile.data.network.dto.MapPoint
import com.tsv3.mobile.data.network.dto.MapPointsResponse
import com.tsv3.mobile.data.network.dto.OverdueItem
import com.tsv3.mobile.data.network.dto.Profile
import com.tsv3.mobile.data.network.dto.TicketItem
import com.tsv3.mobile.data.network.dto.TicketPage
import org.json.JSONObject
import java.net.URLEncoder

// Все 125 заявок должны быть видны сразу: лимит сервера 2000, запас с запасом.
private const val MAX_POINTS = 2000
private const val MAX_QUERY = 200

/** Фильтры, общие для вкладок «Заявки», «Просрочки» и «Аналитика». */
data class TicketFilters(
    val category: String = "",
    val status: String = "",
    val dateFrom: String = "",
    val dateTo: String = "",
    val query: String = ""
)

class TicketsRepository(private val api: ApiClient) {

    suspend fun catalogs(): Catalogs = Catalogs.fromJson(api.get("/api/catalogs"))

    suspend fun tickets(f: TicketFilters, page: Int = 1, perPage: Int = 50): TicketPage {
        val params = mutableListOf("page" to page.toString(), "per_page" to perPage.toString())
        if (f.category.isNotBlank()) params.add("category" to f.category)
        if (f.status.isNotBlank()) params.add("status" to f.status)
        if (f.dateFrom.isNotBlank()) params.add("date_from" to f.dateFrom)
        if (f.dateTo.isNotBlank()) params.add("date_to" to f.dateTo)
        if (f.query.length >= 2) params.add("q" to f.query.take(MAX_QUERY))
        val qs = params.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
        return TicketPage.fromJson(api.get("/api/tickets?$qs"))
    }

    /** Лента с листанием: загружаем все страницы, а не только первые 50. */
    suspend fun ticketsAll(f: TicketFilters, maxPages: Int = 40): TicketPage {
        val first = tickets(f, page = 1)
        val all = first.items.toMutableList()
        for (page in 2..first.pages.coerceAtMost(maxPages)) {
            all.addAll(tickets(f, page = page).items)
        }
        return TicketPage(all, first.total, 1, 1)
    }

    suspend fun createTicket(
        category: String, address: String, description: String, status: String
    ): TicketItem {
        val body = org.json.JSONObject()
            .put("category", category)
            .put("address", address)
            .put("description", description)
            .put("status", status)
        val response = api.postJson("/api/tickets/new", body)
        val item = response.optJSONObject("ticket")
            ?: throw IllegalStateException("Сервер не вернул созданную заявку")
        return TicketItem.fromJson(item)
    }

    suspend fun quickSearch(query: String) = api.get("/api/quick-search?q=${encode(query.take(MAX_QUERY))}")
        .optJSONArray("items")?.let { arr ->
            (0 until arr.length()).map { i ->
                com.tsv3.mobile.data.network.dto.TicketItem.fromJson(arr.getJSONObject(i))
            }
        } ?: emptyList()

    suspend fun overdue(f: TicketFilters): List<OverdueItem> {
        val qs = if (f.category.isNotBlank()) "?category=${encode(f.category)}" else ""
        val arr = api.get("/api/overdue$qs").optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).map { i -> OverdueItem.fromJson(arr.getJSONObject(i)) }
    }

    suspend fun analytics(f: TicketFilters): Analytics {
        val params = mutableListOf<String>()
        if (f.dateFrom.isNotBlank()) params.add("date_from=${encode(f.dateFrom)}")
        if (f.dateTo.isNotBlank()) params.add("date_to=${encode(f.dateTo)}")
        if (f.category.isNotBlank()) params.add("category=${encode(f.category)}")
        val qs = if (params.isEmpty()) "" else "?" + params.joinToString("&")
        return Analytics.fromJson(api.get("/api/analytics$qs"))
    }

    suspend fun profile(): Profile = Profile.fromJson(api.get("/api/profile"))

    suspend fun updateProfile(action: String, payload: Map<String, String>): JSONObject {
        val body = JSONObject().put("action", action)
        payload.forEach { (k, v) -> body.put(k, v) }
        return api.postJson("/api/profile", body)
    }

    suspend fun mapConfig(): MapConfig = MapConfig.fromJson(api.get("/api/map/config"))

    suspend fun points(
        west: Double, south: Double, east: Double, north: Double, zoom: Int,
        status: String = "", category: String = "", query: String = "", dateFrom: String = "", dateTo: String = ""
    ): MapPointsResponse {
        require(west.isFinite() && south.isFinite() && east.isFinite() && north.isFinite())
        require(east > west && north > south) { "Перевёрнутая область карты" }
        val params = mutableListOf(
            "west" to west.toString(), "south" to south.toString(),
            "east" to east.toString(), "north" to north.toString(),
            "zoom" to zoom.coerceIn(1, 22).toString(), "mode" to "points",
            "limit" to MAX_POINTS.toString()
        )
        if (status.isNotBlank()) params.add("status" to status)
        if (category.isNotBlank()) params.add("category" to category)
        if (query.length >= 2) params.add("q" to query.take(MAX_QUERY))
        if (dateFrom.isNotBlank()) params.add("date_from" to dateFrom)
        if (dateTo.isNotBlank()) params.add("date_to" to dateTo)
        val qs = params.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
        return MapPointsResponse.fromJson(api.get("/api/map/points?$qs"))
    }

    suspend fun pointByNumber(number: String): MapPoint? {
        val clean = number.trim()
        if (clean.isEmpty()) return null
        val r = points(
            west = -180.0, south = -85.0, east = 180.0, north = 85.0,
            zoom = 12, query = clean
        )
        return r.points.firstOrNull { it.number.equals(clean, true) }
    }

    private companion object {
        fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    }
}
