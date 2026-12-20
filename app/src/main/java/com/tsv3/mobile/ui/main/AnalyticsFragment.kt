package com.tsv3.mobile.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.databinding.FragmentAnalyticsBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.data.network.dto.BarItem
import com.tsv3.mobile.data.network.dto.Catalogs
import com.tsv3.mobile.data.network.dto.TicketStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AnalyticsFragment : Fragment() {
    private var _binding: FragmentAnalyticsBinding? = null
    private val binding get() = _binding!!
    private var loadJob: Job? = null

    override fun onCreateView(inflater: LayoutInflater, c: ViewGroup?, s: Bundle?) =
        FragmentAnalyticsBinding.inflate(inflater, c, false).root.also { _binding = FragmentAnalyticsBinding.bind(it) }

    override fun onViewCreated(view: View, state: Bundle?) {
        val host = requireActivity() as MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            val cat = try {
                (host.application as App).tickets.catalogs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Catalogs(TicketStatus.ALL, TicketStatus.ALL)
            }
            val b = _binding ?: return@launch
            FilterPanel(b.filters.root).setup(cat, host.filters.value ?: com.tsv3.mobile.data.repository.TicketFilters()) {
                host.applyFilters(it)
            }
        }
        host.filters.observe(viewLifecycleOwner) { load() }
        host.refreshTick.observe(viewLifecycleOwner) { load() }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        val host = activity as? MainActivity ?: return
        val app = host.application as? App ?: return
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val b = _binding ?: return@launch
            b.progress.visibility = View.VISIBLE
            try {
                val f = host.filters.value ?: com.tsv3.mobile.data.repository.TicketFilters()
                val s = app.tickets.analytics(f)
                val cur = _binding ?: return@launch
                cur.kpiTotal.text = s.total.toString()
                cur.kpiOverdue.text = s.overdue.toString()
                cur.kpiDone.text = "Завершено: ${s.completed} (${s.completedPercent}%)"
                cur.kpiAvg.text = "Средний срок: ${s.avgDays ?: "—"} дн."
                cur.kpiSub.text = "Новые: ${s.newCount} · В работе: ${s.inProgress}"
                cur.donut.set(
                    listOf(
                        s.completed.toFloat() to ContextCompat.getColor(requireContext(), R.color.tone_done),
                        s.inProgress.toFloat() to ContextCompat.getColor(requireContext(), R.color.tone_work),
                        s.newCount.toFloat() to ContextCompat.getColor(requireContext(), R.color.tone_new),
                        s.overdue.toFloat() to ContextCompat.getColor(requireContext(), R.color.tone_overdue)
                    ),
                    "${s.completedPercent}%"
                )
                cur.trend.set(s.byMonth.map { it.count })
                cur.sections.removeAllViews()
                addSection("Топ-5 категорий по количеству заявок", s.topCategories, R.color.accent)
                addSection("Просроченные заявки по службам", s.overdueByService, R.color.tone_overdue)
                addSection("Доля просроченных по службам, %",
                    s.overduePercent.map { BarItem(it.service, it.overdue, it.percent) }, R.color.tone_overdue)
                addSection("Заявки по исполнителям", s.byAssignee, R.color.accent)
                addSection("Заявки по месяцам", s.byMonth, R.color.accent)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _binding?.kpiSub?.text = e.message ?: getString(R.string.error_generic)
                if (e is UnauthorizedException) host.handleError(e)
            } finally {
                _binding?.progress?.visibility = View.GONE
            }
        }
    }

    private fun addSection(title: String, bars: List<BarItem>, colorRes: Int) {
        val b = _binding ?: return
        val ctx = context ?: return
        val section = LayoutInflater.from(ctx).inflate(R.layout.item_section, b.sections, false)
        section.findViewById<TextView>(R.id.sectionTitle).text = title
        val container = section.findViewById<LinearLayout>(R.id.sectionBars)
        if (bars.isEmpty()) {
            container.addView(TextView(ctx).apply {
                text = getString(R.string.no_data)
                setTextColor(ContextCompat.getColor(ctx, R.color.muted))
                textSize = 13f
            })
        }
        val color = ContextCompat.getColor(ctx, colorRes)
        bars.take(20).forEach { bar ->
            val row = LayoutInflater.from(ctx).inflate(R.layout.item_bar, container, false)
            row.findViewById<TextView>(R.id.barLabel).text = bar.label
            row.findViewById<TextView>(R.id.barValue).text = "${bar.count} · ${bar.percent.toInt()}%"
            row.findViewById<ProgressBar>(R.id.barTrack).apply {
                progress = bar.percent.toInt().coerceIn(0, 100)
                progressTintList = android.content.res.ColorStateList.valueOf(color)
            }
            container.addView(row)
        }
        b.sections.addView(section)
    }

    override fun onDestroyView() { loadJob?.cancel(); _binding = null; super.onDestroyView() }
}
