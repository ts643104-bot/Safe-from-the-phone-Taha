package com.taha.himaya.ui

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.taha.himaya.R
import com.taha.himaya.core.AppRiskAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ranked list of the apps on this phone that hold the most power. */
class AppsActivity : AppCompatActivity() {

    private val adapter = AppsAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_apps)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val list = findViewById<RecyclerView>(R.id.apps_list)
        val progress = findViewById<ProgressBar>(R.id.apps_progress)
        val empty = findViewById<TextView>(R.id.apps_empty)

        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        lifecycleScope.launch {
            val apps = withContext(Dispatchers.IO) {
                runCatching { AppRiskAnalyzer(this@AppsActivity).analyze() }.getOrDefault(emptyList())
            }
            progress.visibility = View.GONE
            empty.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
            adapter.submit(apps)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
