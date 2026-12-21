package com.example.taxsim

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class QueryActivity : AppCompatActivity() {

    private val years = arrayOf("2026", "2025", "2024", "2023", "2022", "2021", "2020", "2019")
    private var selectedYear = "2026"
    private var isPitSelected = true

    private var selSalary = true
    private var selLabor = true
    private var selAuthor = true
    private var selRoyalty = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_query)
        UiUtils.applyStatusBar(this, "#FFFFFF", true)

        UiUtils.setRoundBg(findViewById(R.id.barYear), "#3A7EF5", 2f)
        UiUtils.setRoundBg(findViewById(R.id.barTaxType), "#3A7EF5", 2f)
        UiUtils.setRoundBg(findViewById(R.id.barIncomeType), "#3A7EF5", 2f)
        UiUtils.setRoundBg(findViewById(R.id.btnQuery), "#3B82F6", 5f)

        val tvYear = findViewById<TextView>(R.id.tvYear)
        tvYear.text = selectedYear

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.rowYear).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("选择纳税年度")
                .setItems(years) { _, which ->
                    selectedYear = years[which]
                    tvYear.text = selectedYear
                }
                .show()
        }

        val ivPit = findViewById<ImageView>(R.id.ivPit)
        val ivVat = findViewById<ImageView>(R.id.ivVat)
        fun refreshTaxType() {
            ivPit.setImageResource(if (isPitSelected) R.drawable.ic_check_circle_blue else R.drawable.ic_uncheck_circle)
            ivVat.setImageResource(if (!isPitSelected) R.drawable.ic_check_circle_blue else R.drawable.ic_uncheck_circle)
        }
        findViewById<View>(R.id.rowPit).setOnClickListener {
            isPitSelected = true
            refreshTaxType()
        }
        findViewById<View>(R.id.rowVat).setOnClickListener {
            isPitSelected = false
            refreshTaxType()
        }

        val ivSalary = findViewById<ImageView>(R.id.ivSalary)
        val ivLabor = findViewById<ImageView>(R.id.ivLabor)
        val ivAuthor = findViewById<ImageView>(R.id.ivAuthor)
        val ivRoyalty = findViewById<ImageView>(R.id.ivRoyalty)

        fun setToggle(iv: ImageView, checked: Boolean) {
            iv.setImageResource(if (checked) R.drawable.ic_check_circle_blue else R.drawable.ic_uncheck_circle)
        }

        findViewById<View>(R.id.rowSalary).setOnClickListener {
            selSalary = !selSalary
            setToggle(ivSalary, selSalary)
        }
        findViewById<View>(R.id.rowLabor).setOnClickListener {
            selLabor = !selLabor
            setToggle(ivLabor, selLabor)
        }
        findViewById<View>(R.id.rowAuthor).setOnClickListener {
            selAuthor = !selAuthor
            setToggle(ivAuthor, selAuthor)
        }
        findViewById<View>(R.id.rowRoyalty).setOnClickListener {
            selRoyalty = !selRoyalty
            setToggle(ivRoyalty, selRoyalty)
        }

        findViewById<View>(R.id.tvOtherTypes).setOnClickListener {
            Toast.makeText(this, "当前已包含全部常用综合所得类型", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnQuery).setOnClickListener {
            if (!isPitSelected) {
                Toast.makeText(this, "当前年度暂无增值税及附加税费申报记录", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val selectedTypes = arrayListOf<String>()
            if (selSalary) selectedTypes.add("工资薪金")
            if (selLabor) selectedTypes.add("劳务报酬")
            if (selAuthor) selectedTypes.add("稿酬")
            if (selRoyalty) selectedTypes.add("特许权使用费")

            if (selectedTypes.isEmpty()) {
                Toast.makeText(this, "请至少选择一种所得类型", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra("selected_year", selectedYear)
                putStringArrayListExtra("selected_types", selectedTypes)
            }
            startActivity(intent)
        }
    }
}
