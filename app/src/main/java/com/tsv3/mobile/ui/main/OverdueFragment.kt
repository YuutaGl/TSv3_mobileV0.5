package com.tsv3.mobile.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.databinding.FragmentOverdueBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.data.network.dto.OverdueItem
import com.tsv3.mobile.data.network.dto.TicketStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OverdueFragment : Fragment() {
    private var _binding: FragmentOverdueBinding? = null
    private val binding get() = _binding!!
    private var loadJob: Job? = null
    private val items = mutableListOf<OverdueItem>()
    private val adapter = OverdueAdapter(items)

    override fun onCreateView(inflater: LayoutInflater, c: ViewGroup?, s: Bundle?) =
        FragmentOverdueBinding.inflate(inflater, c, false).root.also { _binding = FragmentOverdueBinding.bind(it) }

    override fun onViewCreated(view: View, state: Bundle?) {
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter
        val host = requireActivity() as MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            val cat = try {
                (host.application as App).tickets.catalogs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.tsv3.mobile.data.network.dto.Catalogs(TicketStatus.ALL, TicketStatus.ALL)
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
                val result = app.tickets.overdue(f)
                val cur = _binding ?: return@launch
                items.clear(); items.addAll(result)
                cur.empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _binding?.empty?.let {
                    it.visibility = View.VISIBLE
                    if (e !is UnauthorizedException) it.text = e.message ?: getString(R.string.error_generic)
                }
                if (e is UnauthorizedException) host.handleError(e)
            } finally {
                _binding?.progress?.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() { loadJob?.cancel(); _binding = null; super.onDestroyView() }

    private class OverdueAdapter(private val data: List<OverdueItem>) :
        RecyclerView.Adapter<OverdueAdapter.Holder>() {
        class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val number: TextView = v.findViewById(R.id.number)
            val days: TextView = v.findViewById(R.id.days)
            val category: TextView = v.findViewById(R.id.category)
            val address: TextView = v.findViewById(R.id.address)
            val service: TextView = v.findViewById(R.id.service)
            val timer: TextView = v.findViewById(R.id.timer)
            val closed: TextView = v.findViewById(R.id.closed)
        }
        override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(
            LayoutInflater.from(p.context).inflate(R.layout.item_overdue, p, false))
        override fun onBindViewHolder(h: Holder, pos: Int) {
            val i = data[pos]
            h.number.text = i.number
            h.days.text = "${i.overdueDays} дн."
            h.category.text = listOfNotNull(
                i.category,
                i.slaLabel.takeIf { it.isNotBlank() }?.let { "SLA: $it" }
            ).joinToString(" · ")
            h.address.text = i.address.ifBlank { "Адрес не указан" }
            h.timer.text = listOfNotNull(
                i.overdueLabel.takeIf { it.isNotBlank() },
                i.deadlineFull.takeIf { it.isNotBlank() }?.let { "Срок: $it" }
            ).joinToString(" · ")
            h.closed.text = i.closedAtFull.takeIf { it.isNotBlank() }?.let { "Закрыта: $it" }.orEmpty()
            h.service.text = i.service
        }
        override fun getItemCount() = data.size
    }
}
