package com.tsv3.mobile.ui.main

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.databinding.DialogNewTicketBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class NewTicketDialog : DialogFragment() {
    private var _binding: DialogNewTicketBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(state: Bundle?): Dialog {
        _binding = DialogNewTicketBinding.inflate(LayoutInflater.from(requireContext()))
        val view = binding.root
        val host = activity as? MainActivity
        val app = host?.application as? App

        if (host != null && app != null) {
            lifecycleScope.launch {
                val cat = try {
                    app.tickets.catalogs()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    host.let { Toast.makeText(it, e.message ?: it.getString(R.string.error_generic), Toast.LENGTH_SHORT).show() }
                    return@launch
                }
                val b = _binding ?: return@launch
                val ctx = b.root.context
                b.category.adapter = ArrayAdapter(ctx,
                    android.R.layout.simple_spinner_item, cat.categories).apply {
                    setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                }
            }
        }

        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.new_ticket)
            .setView(view)
            .setPositiveButton(R.string.create, null)
            .setNegativeButton(R.string.detail_close, null)
            .create().apply {
                setOnShowListener { d ->
                    getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val b = _binding ?: return@setOnClickListener
                        val act = activity as? MainActivity ?: return@setOnClickListener
                        val ap = act.application as? App ?: return@setOnClickListener
                        val category = b.category.selectedItem?.toString().orEmpty()
                        val address = b.address.text.toString().trim()
                        val description = b.description.text.toString().trim()
                        if (category.isBlank() || address.isBlank() || description.isBlank()) {
                            Toast.makeText(act, "Заполните категорию, адрес и описание", Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        val vm = viewLifecycleOwner
                        vm.lifecycleScope.launch {
                            try {
                                val t = ap.tickets.createTicket(category, address, description, "Новая")
                                if (activity == null) return@launch
                                Toast.makeText(act, act.getString(R.string.created_ok, t.number), Toast.LENGTH_LONG).show()
                                act.requestRefresh()
                                if (isAdded) d.dismiss()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (activity != null) {
                                    Toast.makeText(act, e.message ?: act.getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
            }
    }

    override fun onDestroyView() { _binding = null; super.onDestroyView() }
}
