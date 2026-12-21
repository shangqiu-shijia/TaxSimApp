package com.example.taxsim

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class DetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)

        findViewById<TextView>(R.id.btnDetailBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnAppeal).setOnClickListener {
            Toast.makeText(this, "如需申诉请核对扣缴义务人信息", Toast.LENGTH_SHORT).show()
        }

        val month = intent.getStringExtra("month") ?: "2026-11"
        val income = intent.getDoubleExtra("income", 0.0)
        val tax = intent.getDoubleExtra("tax", 0.0)
        val company = intent.getStringExtra("company") ?: ""
        val taxId = intent.getStringExtra("taxId") ?: ""
        val authority = intent.getStringExtra("authority") ?: ""

        val detailInfo = findViewById<LinearLayout>(R.id.detailInfoContainer)
        addRow(detailInfo, "收入", String.format(Locale.US, "%.2f元", income))
        addRow(detailInfo, "已申报税额", String.format(Locale.US, "%.2f元", tax))
        addRow(detailInfo, "税款所属期", month)
        addRow(detailInfo, "所得项目小类", "正常工资薪金")
        addRow(detailInfo, "扣缴义务人名称", company)
        addRow(detailInfo, "扣缴义务人纳税人识别号", taxId)
        addRow(detailInfo, "主管税务机关", authority)
        addRow(detailInfo, "申报渠道", "自然人电子税务局(扣缴端)")
        addRow(detailInfo, "申报日期", "${month}-15", isLast = true)

        val deduction = findViewById<LinearLayout>(R.id.deductionContainer)
        addRow(deduction, "本期收入", String.format(Locale.US, "%.2f元", income))
        addRow(deduction, "本期免税收入", "0.00元")
        addRow(deduction, "本期减除费用", "5000.00元")
        addRow(deduction, "本期专项扣除", "2650.00元")
        addRow(deduction, "本期其他扣除", "0.00元", isLast = true)
    }

    private fun addRow(container: LinearLayout, label: String, value: String, isLast: Boolean = false) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 32, 0, 32)
            gravity = Gravity.CENTER_VERTICAL
        }

        val tvLabel = TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#6B7280"))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvValue = TextView(this).apply {
            text = value
            setTextColor(Color.parseColor("#111827"))
            textSize = 14f
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
        }

        row.addView(tvLabel)
        row.addView(tvValue)
        container.addView(row)

        if (!isLast) {
            val divider = View(this).apply {
                setBackgroundColor(Color.parseColor("#F3F4F6"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2)
            }
            container.addView(divider)
        }
    }
}
