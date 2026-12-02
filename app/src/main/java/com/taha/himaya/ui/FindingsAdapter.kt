package com.taha.himaya.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.taha.himaya.R
import com.taha.himaya.core.Finding
import com.taha.himaya.core.RiskLevel

/** Renders one card per finding, worst first. */
class FindingsAdapter : RecyclerView.Adapter<FindingsAdapter.Holder>() {

    private val items = mutableListOf<Finding>()

    fun submit(newItems: List<Finding>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_finding, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val riskView: TextView = view.findViewById(R.id.finding_risk)
        private val titleView: TextView = view.findViewById(R.id.finding_title)
        private val detailView: TextView = view.findViewById(R.id.finding_detail)
        private val adviceView: TextView = view.findViewById(R.id.finding_advice)

        fun bind(finding: Finding) {
            val context = itemView.context
            riskView.text = label(finding.risk)
            riskView.setTextColor(ContextCompat.getColor(context, color(finding.risk)))
            titleView.text = finding.title
            detailView.text = finding.detail
            adviceView.text = finding.advice
            adviceView.visibility = if (finding.advice.isBlank()) View.GONE else View.VISIBLE
        }

        private fun label(risk: RiskLevel): String = when (risk) {
            RiskLevel.CRITICAL -> "خطر شديد"
            RiskLevel.HIGH -> "خطر عالي"
            RiskLevel.MEDIUM -> "متوسط"
            RiskLevel.LOW -> "منخفض"
            RiskLevel.INFO -> "معلومة"
        }

        private fun color(risk: RiskLevel): Int = when (risk) {
            RiskLevel.CRITICAL -> R.color.risk_critical
            RiskLevel.HIGH -> R.color.risk_high
            RiskLevel.MEDIUM -> R.color.risk_medium
            RiskLevel.LOW -> R.color.risk_low
            RiskLevel.INFO -> R.color.risk_info
        }
    }
}
