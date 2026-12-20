package com.tsv3.mobile.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.databinding.FragmentHomeBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.data.network.dto.TicketItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private var job: Job? = null
    private var page = 1
    private var pages = 1
    private val items = mutableListOf<TicketItem>()
    private val adapter = FeedAdapter(items) { openDetails(it) }

    override fun onCreateView(inflater: LayoutInflater, c: ViewGroup?, s: Bundle?) =
        FragmentHomeBinding.inflate(inflater, c, false).root.also { _binding = FragmentHomeBinding.bind(it) }

    override fun onViewCreated(view: View, state: Bundle?) {
        binding.feedList.layoutManager = LinearLayoutManager(requireContext())
        binding.feedList.adapter = adapter
        binding.newTicket.setOnClickListener { NewTicketDialog().show(childFragmentManager, "new_ticket") }
        binding.feedPrev.setOnClickListener { if (page > 1) { page--; load() } }
        binding.feedNext.setOnClickListener { if (page < pages) { page++; load() } }
        load()
    }

    private fun load() {
        job?.cancel()
        val host = activity as? MainActivity ?: return
        val app = host.application as? App ?: return
        job = viewLifecycleOwner.lifecycleScope.launch {
            val b = _binding ?: return@launch
            b.progress.visibility = View.VISIBLE
            try {
                val filters = host.filters.value ?: return@launch
                val stats = app.tickets.analytics(filters)
                val total = stats.total.coerceAtLeast(1)
                val result = app.tickets.tickets(filters, page = page, perPage = 20)
                val cur = _binding ?: return@launch
                cur.ringTotal.set(stats.total.toString(), 1f)
                cur.ringDone.set("${stats.completedPercent}%", (stats.completedPercent / 100.0).toFloat())
                cur.ringOverdue.set(stats.overdue.toString(), (stats.overdue.toDouble() / total).toFloat())
                pages = result.pages.coerceAtLeast(1)
                items.clear(); items.addAll(result.items)
                adapter.notifyDataSetChanged()
                cur.feedCount.text = getString(R.string.feed_count, result.total)
                cur.feedPage.text = getString(R.string.feed_page, page, pages)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _binding?.feedCount?.text = e.message ?: getString(R.string.error_generic)
                if (e is UnauthorizedException) host.handleError(e)
            } finally {
                _binding?.progress?.visibility = View.GONE
            }
        }
    }

    private fun openDetails(item: TicketItem) {
        TicketDetailsDialog.newInstance(item.number, item.status, item.address, item.category,
            item.createdAt, item.description, item.assignee).show(childFragmentManager, "home_details")
    }

    override fun onDestroyView() { job?.cancel(); _binding = null; super.onDestroyView() }

    private class FeedAdapter(private val data: List<TicketItem>, private val onClick: (TicketItem) -> Unit) :
        androidx.recyclerview.widget.RecyclerView.Adapter<FeedAdapter.Holder>() {
        class Holder(v: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(v) {
            val number: android.widget.TextView = v.findViewById(R.id.number)
            val address: android.widget.TextView = v.findViewById(R.id.address)
            val status: android.widget.TextView = v.findViewById(R.id.status)
            val category: android.widget.TextView = v.findViewById(R.id.category)
            val createdAt: android.widget.TextView = v.findViewById(R.id.createdAt)
        }
        override fun onCreateViewHolder(p: ViewGroup, t: Int) = Holder(
            LayoutInflater.from(p.context).inflate(R.layout.item_ticket, p, false))
        override fun onBindViewHolder(h: Holder, pos: Int) {
            val i = data[pos]
            h.number.text = i.number
            h.address.text = i.address
            h.status.text = i.status
            h.category.text = i.category
            h.createdAt.text = i.createdAt
            h.itemView.setOnClickListener { onClick(i) }
        }
        override fun getItemCount() = data.size
    }
}
