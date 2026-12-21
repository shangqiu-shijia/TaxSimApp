package com.example.taxsim

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class TaxRecord(
    val month: String,
    val income: Double,
    val tax: Double,
    val company: String,
    val taxId: String,
    val authority: String
)

class MainActivity : AppCompatActivity() {

    private val records = mutableListOf<TaxRecord>()
    private val years = arrayOf("2026", "2025", "2024", "2023")
    private var currentYear = "2026"

    private lateinit var listContainer: LinearLayout
    private lateinit var tvTotalIncome: TextView
    private lateinit var tvTotalTax: TextView
    private lateinit var tvCurrentYear: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentYear = intent.getStringExtra("selected_year") ?: "2026"

        listContainer = findViewById(R.id.listContainer)
        tvTotalIncome = findViewById(R.id.tvTotalIncome)
        tvTotalTax = findViewById(R.id.tvTotalTax)
        tvCurrentYear = findViewById(R.id.tvCurrentYear)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnBatchAppeal).setOnClickListener {
            Toast.makeText(this, "当前无可批量申诉记录", Toast.LENGTH_SHORT).show()
        }

        // 点击年度栏弹出年度筛选弹窗
        findViewById<LinearLayout>(R.id.btnYearFilter).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("选择纳税年度")
                .setItems(years.map { "${it}年" }.toTypedArray()) { _, which ->
                    currentYear = years[which]
                    renderList()
                }
                .show()
        }

        // 隐藏入口：长按顶部标题“收入纳税明细”弹出数据编辑面板
        findViewById<TextView>(R.id.tvTitle).setOnLongClickListener {
            showManageDialog()
            true
        }

        loadRecords()
        renderList()
    }

    private fun loadRecords() {
        val prefs = getSharedPreferences("tax_sim_prefs", Context.MODE_PRIVATE)
        val savedJson = prefs.getString("records_json", null)
        records.clear()

        if (savedJson != null) {
            val arr = JSONArray(savedJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                records.add(
                    TaxRecord(
                        month = obj.getString("month"),
                        income = obj.getDouble("income"),
                        tax = obj.getDouble("tax"),
                        company = obj.getString("company"),
                        taxId = obj.optString("taxId", "91110108MA01888888"),
                        authority = obj.optString("authority", "国家税务总局北京市海淀区税务局")
                    )
                )
            }
        } else {
            val c = "北京示例科技有限公司"
            val id = "91110108MA01888888"
            val auth = "国家税务总局北京市海淀区税务局"
            records.add(TaxRecord("2026-11", 18500.00, 415.00, c, id, auth))
            records.add(TaxRecord("2026-10", 18500.00, 415.00, c, id, auth))
            records.add(TaxRecord("2026-09", 18500.00, 415.00, c, id, auth))
            records.add(TaxRecord("2025-12", 18000.00, 390.00, c, id, auth))
            saveRecords()
        }
    }

    private fun saveRecords() {
        val arr = JSONArray()
        for (r in records) {
            val obj = JSONObject().apply {
                put("month", r.month)
                put("income", r.income)
                put("tax", r.tax)
                put("company", r.company)
                put("taxId", r.taxId)
                put("authority", r.authority)
            }
            arr.put(obj)
        }
        getSharedPreferences("tax_sim_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("records_json", arr.toString())
            .apply()
    }

    private fun renderList() {
        tvCurrentYear.text = "${currentYear}年 ▾"
        listContainer.removeAllViews()

        val filtered = records.filter { it.month.startsWith(currentYear) }
        var sumIncome = 0.0
        var sumTax = 0.0

        val inflater = LayoutInflater.from(this)
        for (record in filtered) {
            sumIncome += record.income
            sumTax += record.tax

            val itemView = inflater.inflate(R.layout.item_tax_record, listContainer, false)
            itemView.findViewById<TextView>(R.id.tvMonth).text = record.month
            itemView.findViewById<TextView>(R.id.tvCompany).text = "扣缴义务人：${record.company}"
            itemView.findViewById<TextView>(R.id.tvIncome).text =
                String.format(Locale.US, "收入：%.2f元", record.income)
            itemView.findViewById<TextView>(R.id.tvTax).text =
                String.format(Locale.US, "已申报税额：%.2f元", record.tax)

            itemView.setOnClickListener {
                val intent = Intent(this, DetailActivity::class.java).apply {
                    putExtra("month", record.month)
                    putExtra("income", record.income)
                    putExtra("tax", record.tax)
                    putExtra("company", record.company)
                    putExtra("taxId", record.taxId)
                    putExtra("authority", record.authority)
                }
                startActivity(intent)
            }

            itemView.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle("删除该月记录")
                    .setMessage("确定删除 ${record.month} 的记录吗？")
                    .setPositiveButton("删除") { _, _ ->
                        records.remove(record)
                        saveRecords()
                        renderList()
                    }
                    .setNegativeButton("取消", null)
                    .show()
                true
            }

            listContainer.addView(itemView)
        }

        tvTotalIncome.text = String.format(Locale.US, "%.2f元", sumIncome)
        tvTotalTax.text = String.format(Locale.US, "%.2f元", sumTax)
    }

    private fun showManageDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }

        val last = records.firstOrNull()
        val etMonth = EditText(this).apply {
            hint = "月份（如 ${currentYear}-12）"
            setText("${currentYear}-12")
        }
        val etIncome = EditText(this).apply {
            hint = "收入金额（如 20000）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etTax = EditText(this).apply {
            hint = "已申报税额（如 450）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etCompany = EditText(this).apply {
            hint = "扣缴义务人（公司全称）"
            setText(last?.company ?: "北京示例科技有限公司")
        }
        val etTaxId = EditText(this).apply {
            hint = "纳税人识别号"
            setText(last?.taxId ?: "91110108MA01888888")
        }
        val etAuth = EditText(this).apply {
            hint = "主管税务机关"
            setText(last?.authority ?: "国家税务总局北京市海淀区税务局")
        }

        layout.addView(etMonth)
        layout.addView(etIncome)
        layout.addView(etTax)
        layout.addView(etCompany)
        layout.addView(etTaxId)
        layout.addView(etAuth)

        AlertDialog.Builder(this)
            .setTitle("新增月份明细（长按列表项可删除）")
            .setView(layout)
            .setPositiveButton("添加") { _, _ ->
                val month = etMonth.text.toString().trim()
                val income = etIncome.text.toString().toDoubleOrNull() ?: 0.0
                val tax = etTax.text.toString().toDoubleOrNull() ?: 0.0
                val company = etCompany.text.toString().trim().ifEmpty { "示例科技有限公司" }
                val taxId = etTaxId.text.toString().trim().ifEmpty { "91110108MA01888888" }
                val auth = etAuth.text.toString().trim().ifEmpty { "国家税务总局北京市海淀区税务局" }

                if (month.isNotEmpty()) {
                    records.add(0, TaxRecord(month, income, tax, company, taxId, auth))
                    saveRecords()
                    renderList()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
