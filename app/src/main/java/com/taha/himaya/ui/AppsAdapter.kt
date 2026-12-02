package com.taha.himaya.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.taha.himaya.R
import com.taha.himaya.core.AppRisk
import com.taha.himaya.core.RiskLevel

/** Renders the "start here" list: apps ranked by how much power they hold. */
class AppsAdapter : RecyclerView.Adapter<AppsAdapter.Holder>() {

    private val items = mutableListOf<AppRisk>()

    fun submit(newItems: List<AppRisk>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val labelView: TextView = view.findViewById(R.id.app_label)
        private val packageView: TextView = view.findViewById(R.id.app_package)
        private val scoreView: TextView = view.findViewById(R.id.app_score)
        private val reasonsView: TextView = view.findViewById(R.id.app_reasons)

        fun bind(app: AppRisk) {
            val context = itemView.context
            labelView.text = app.label
            packageView.text = app.packageName
            scoreView.text = "${app.score}"
            scoreView.setTextColor(ContextCompat.getColor(context, color(app.risk)))
            reasonsView.text = app.reasons.joinToString("\n") { "• $it" }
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
