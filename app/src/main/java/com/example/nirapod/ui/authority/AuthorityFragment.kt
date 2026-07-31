package com.example.nirapod.ui.authority

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nirapod.NirapodApplication
import com.example.nirapod.R
import com.example.nirapod.data.model.ReportStatus
import com.example.nirapod.data.model.SosAlert
import com.example.nirapod.databinding.FragmentAuthorityBinding
import com.example.nirapod.ui.common.NirapodViewModelFactory
import com.example.nirapod.ui.report.ReportViewModel
import com.example.nirapod.ui.reports.ReportAdapter
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class AuthorityFragment : Fragment() {
    private var _binding: FragmentAuthorityBinding? = null
    private val binding get() = _binding!!
    private val app by lazy { requireActivity().application as NirapodApplication }
    private val reportsViewModel: ReportViewModel by viewModels { NirapodViewModelFactory(app) }
    private val sosViewModel: SosViewModel by viewModels { NirapodViewModelFactory(app) }
    private val adapter = ReportAdapter { report ->
        findNavController().navigate(R.id.action_authority_to_detail, bundleOf("reportId" to report.id))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAuthorityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerReports.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerReports.adapter = adapter
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    reportsViewModel.reports.collect { list ->
                        adapter.submitList(list)
                        val pending = list.count { it.status != ReportStatus.RESOLVED.name && it.status != ReportStatus.REJECTED.name }
                        val critical = list.count { it.severity == "CRITICAL" || it.severity == "HIGH" }
                        binding.tvSummary.text = "${list.size} total reports • $pending open • $critical high/critical"
                    }
                }
                launch {
                    sosViewModel.alerts.collect(::renderSos)
                }
            }
        }
    }

    private fun renderSos(alerts: List<SosAlert>) {
        binding.sosContainer.removeAllViews()
        if (alerts.isEmpty()) {
            binding.sosContainer.addView(TextView(requireContext()).apply { text = "No active prototype SOS alerts" })
            return
        }
        alerts.forEach { alert ->
            val card = MaterialCardView(requireContext()).apply {
                setContentPadding(14, 12, 14, 12)
                val content = android.widget.LinearLayout(context).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    addView(TextView(context).apply {
                        text = "SOS: ${alert.userName.ifBlank { alert.userId }}"
                        textSize = 17f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                    })
                    addView(TextView(context).apply {
                        text = "%.6f, %.6f • %s".format(alert.latitude, alert.longitude, DateFormat.getDateTimeInstance().format(Date(alert.createdAt)))
                    })
                    addView(MaterialButton(context).apply {
                        text = "Mark resolved"
                        setOnClickListener { sosViewModel.resolve(alert.id) }
                    })
                }
                addView(content)
            }
            binding.sosContainer.addView(card)
        }
    }

    override fun onDestroyView() {
        binding.recyclerReports.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
