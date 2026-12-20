package com.tsv3.mobile.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.databinding.FragmentTicketsListBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.data.network.dto.TicketItem
import com.tsv3.mobile.data.network.dto.TicketStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class TicketsListFragment : Fragment() {
    private var _binding: FragmentTicketsListBinding? = null
    private val binding get() = _binding!!
    private var loadJob: Job? = null
    private var page = 1
    private var totalPages = 1
    private val items = mutableListOf<TicketItem>()
    private val adapter = TicketAdapter(items) { openDetails(it) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?) =
        FragmentTicketsListBinding.inflate(inflater, container, false).root.also {
            _binding = FragmentTicketsListBinding.bind(it)
        }

    override fun onViewCreated(view: View, state: Bundle?) {
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter
        binding.refresh.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.accent))
        binding.refresh.setOnRefreshListener { page = 1; load() }
        binding.loadMore.setOnClickListener { if (page < totalPages) { page++; load() } }

        val host = requireActivity() as MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            val catalogs = try {
                (host.application as App).tickets.catalogs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.tsv3.mobile.data.network.dto.Catalogs(TicketStatus.ALL, TicketStatus.ALL)
            }
            val b = _binding ?: return@launch
            FilterPanel(b.filters.root).setup(catalogs, host.filters.value ?: com.tsv3.mobile.data.repository.TicketFilters()) {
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
                val result = app.tickets.tickets(f, page = page)
                val cur = _binding ?: return@launch
                totalPages = result.pages.coerceAtLeast(1)
                if (page == 1) items.clear()
                items.addAll(result.items)
                cur.empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                cur.loadMore.visibility = if (page < totalPages) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _binding?.empty?.let {
                    it.visibility = View.VISIBLE
                    it.text = e.message ?: getString(R.string.error_generic)
                }
                if (e is UnauthorizedException) host.handleError(e)
            } finally {
                _binding?.progress?.visibility = View.GONE
                _binding?.refresh?.isRefreshing = false
            }
        }
    }

    private fun openDetails(item: TicketItem) {
        TicketDetailsDialog.newInstance(item.number, item.status, item.address,
            item.category, item.createdAt, item.description, item.assignee)
            .show(childFragmentManager, "ticket_details")
    }

    override fun onDestroyView() {
        loadJob?.cancel(); _binding = null; super.onDestroyView()
    }

    private class TicketAdapter(private val data: List<TicketItem>, private val onClick: (TicketItem) -> Unit) :
        RecyclerView.Adapter<TicketAdapter.Holder>() {
        class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val number: TextView = v.findViewById(R.id.number)
            val address: TextView = v.findViewById(R.id.address)
            val status: TextView = v.findViewById(R.id.status)
            val category: TextView = v.findViewById(R.id.category)
            val createdAt: TextView = v.findViewById(R.id.createdAt)
            val sla: TextView = v.findViewById(R.id.sla)
        }
        override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(
            LayoutInflater.from(p.context).inflate(R.layout.item_ticket, p, false))
        override fun onBindViewHolder(h: Holder, pos: Int) {
            val i = data[pos]
            h.number.text = i.number.ifBlank { "Заявка" }
            h.address.text = i.address.ifBlank { "Адрес не указан" }
            h.status.text = i.status
            h.category.text = i.category.ifBlank { "Без категории" }
            h.createdAt.text = i.createdAt
            h.sla.text = listOfNotNull(
                i.slaLabel.takeIf { it.isNotBlank() }?.let { "SLA: $it" },
                i.overdueLabel.takeIf { it.isNotBlank() }?.let { "Просрочка: $it" },
                i.deadlineFull.takeIf { it.isNotBlank() }?.let { "Срок: $it" }
            ).joinToString(" · ")
            h.status.setBackgroundResource(when (TicketStatus.tone(i.status)) {
                "new" -> R.drawable.bg_status_new
                "work" -> R.drawable.bg_status_work
                "done" -> R.drawable.bg_status_done
                else -> R.drawable.bg_badge
            })
            h.itemView.setOnClickListener { onClick(i) }
        }
        override fun getItemCount() = data.size
    }
}
