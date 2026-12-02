package com.taha.himaya.ui

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.taha.himaya.R
import com.taha.himaya.guard.GuardLog

/** Local history of sensor signals and explicit coverage limitations. */
class GuardLogActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_guard_log)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val text = findViewById<TextView>(R.id.log_text)
        render(text)

        findViewById<TextView>(R.id.log_clear).setOnClickListener {
            GuardLog.clear(this)
            render(text)
        }
    }

    private fun render(text: TextView) {
        val entries = GuardLog.read(this)
        text.text = if (entries.isEmpty()) {
            "لا توجد إشارات مسجلة. ملاحظة: Android لا يتيح لتطبيق عادي ضمان رصد استخدام التطبيقات الأخرى؛ راجع مؤشر الخصوصية ولوحة الخصوصية في النظام."
        } else {
            entries.joinToString("\n")
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
