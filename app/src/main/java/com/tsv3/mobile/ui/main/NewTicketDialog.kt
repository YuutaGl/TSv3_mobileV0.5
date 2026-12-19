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
import kotlinx.coroutines.launch

class NewTicketDialog : DialogFragment() {
    private var _binding: DialogNewTicketBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(state: Bundle?): Dialog {
        _binding = DialogNewTicketBinding.inflate(LayoutInflater.from(requireContext()))
        val view = binding.root
        lifecycleScope.launch {
            runCatching { (requireActivity().application as App).tickets.catalogs() }
                .onSuccess { cat ->
                    binding.category.adapter = ArrayAdapter(requireContext(),
                        android.R.layout.simple_spinner_item, cat.categories).apply {
                        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
                }
                .onFailure { Toast.makeText(requireContext(), it.message, Toast.LENGTH_SHORT).show() }
        }
        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.new_ticket)
            .setView(view)
            .setPositiveButton(R.string.create, null)
            .setNegativeButton(R.string.detail_close, null)
            .create().apply {
                setOnShowListener { d ->
                    getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val category = binding.category.selectedItem?.toString().orEmpty()
                        val address = binding.address.text.toString().trim()
                        val description = binding.description.text.toString().trim()
                        if (category.isBlank() || address.isBlank() || description.isBlank()) {
                            Toast.makeText(requireContext(), "Заполните категорию, адрес и описание", Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        lifecycleScope.launch {
                            try {
                                val t = (requireActivity().application as App).tickets.createTicket(
                                    category, address, description, "Новая")
                                Toast.makeText(requireContext(), getString(R.string.created_ok, t.number), Toast.LENGTH_LONG).show()
                                (requireActivity() as MainActivity).requestRefresh()
                                d.dismiss()
                            } catch (e: Exception) {
                                Toast.makeText(requireContext(), e.message ?: getString(R.string.error_generic), Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
    }

    override fun onDestroyView() { _binding = null; super.onDestroyView() }
}
