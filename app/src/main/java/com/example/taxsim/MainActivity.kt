package com.example.taxsim

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private var records = mutableListOf<TaxRecord>()
    private var currentYear = "2026"
    private var selectedTypes = arrayListOf("工资薪金", "劳务报酬", "稿酬", "特许权使用费")

    private lateinit var listContainer: LinearLayout
    private lateinit var tvTotalIncome: TextView
    private lateinit var tvTotalTax: TextView
    private lateinit var tvSummaryIncomeLabel: TextView
    private lateinit var tvSummaryTaxLabel: TextView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        UiUtils.applyStatusBar(this, "#FFFFFF", true)

        currentYear = intent.getStringExtra("selected_year") ?: "2026"
        intent.getStringArrayListExtra("selected_types")?.let {
            if (it.isNotEmpty()) selectedTypes = it
        }

        listContainer = findViewById(R.id.listContainer)
        tvTotalIncome = findViewById(R.id.tvTotalIncome)
        tvTotalTax = findViewById(R.id.tvTotalTax)
        tvSummaryIncomeLabel = findViewById(R.id.tvSummaryIncomeLabel)
        tvSummaryTaxLabel = findViewById(R.id.tvSummaryTaxLabel)
        tvEmpty = findViewById(R.id.tvEmpty)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnIncomeTip).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("提示")
                .setMessage("该合计金额为当前所选纳税年度与所得类型下已申报记录的收入及税额之和。")
                .setPositiveButton("知道了", null)
                .show()
        }

        // 隐藏入口：长按顶部标题或长按“批量申诉”可新增记录或恢复默认计算数据
        findViewById<View>(R.id.tvTitle).setOnLongClickListener {
            showQuickMenu()
            true
        }
        findViewById<View>(R.id.btnBatchAppeal).setOnClickListener {
            Toast.makeText(this, "当前无可批量申诉记录", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.btnBatchAppeal).setOnLongClickListener {
            showQuickMenu()
            true
        }

        records = TaxStore.load(this)
        renderList()
    }

    override fun onResume() {
        super.onResume()
        records = TaxStore.load(this)
        renderList()
    }

    private fun renderList() {
        val yearInt = currentYear.toIntOrNull() ?: 2026
        if (yearInt >= 2024) {
            tvSummaryIncomeLabel.text = "个人所得税申报收入 "
            tvSummaryTaxLabel.text = "已申报个人所得税额："
        } else {
            tvSummaryIncomeLabel.text = "收入合计 "
            tvSummaryTaxLabel.text = "已申报税额合计："
        }

        listContainer.removeAllViews()

        val filtered = records
            .filter { it.month.startsWith(currentYear) && selectedTypes.contains(it.category) }
            .sortedWith(
                compareByDescending<TaxRecord> { it.month }
                    .thenBy {
                        when {
                            it.subCategory == "全年一次性奖金收入" -> 0
                            it.category == "劳务报酬" -> 1
                            else -> 2
                        }
                    }
            )

        var sumIncome = 0.0
        var sumTax = 0.0

        val inflater = LayoutInflater.from(this)
        for (record in filtered) {
            sumIncome = TaxCalc.round2(sumIncome + record.income)
            sumTax = TaxCalc.round2(sumTax + record.tax)

            val itemView = inflater.inflate(R.layout.item_tax_record, listContainer, false)
            itemView.findViewById<TextView>(R.id.tvCategory).text = record.category
            itemView.findViewById<TextView>(R.id.tvMonth).text = record.month
            itemView.findViewById<TextView>(R.id.tvSubCategory).text = "所得项目小类：${record.subCategory}"
            itemView.findViewById<TextView>(R.id.tvCompany).text =
                "扣缴义务人：${TaxCalc.truncateCompany(record.company)}"
            itemView.findViewById<TextView>(R.id.tvIncome).text = "收入：${TaxCalc.fmtYuan(record.income)}"
            itemView.findViewById<TextView>(R.id.tvTax).text = "已申报税额：${TaxCalc.fmtYuan(record.tax)}"

            itemView.setOnClickListener {
                val intent = Intent(this, DetailActivity::class.java).apply {
                    putExtra("record_id", record.id)
                }
                startActivity(intent)
            }

            itemView.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle("${record.month} · ${record.subCategory}")
                    .setItems(
                        arrayOf(
                            "编辑这条记录",
                            "新增一条记录",
                            "按公式重算本年工资个税",
                            "删除这条记录",
                            "恢复默认精确数据"
                        )
                    ) { _, which ->
                        when (which) {
                            0 -> showEditDialog(record)
                            1 -> showEditDialog(null)
                            2 -> {
                                TaxCalc.recalculateSalaryYear(records, currentYear, record.company)
                                TaxStore.save(this, records)
                                renderList()
                                Toast.makeText(this, "已重算 $currentYear 年累计预扣税额", Toast.LENGTH_SHORT).show()
                            }
                            3 -> {
                                records.removeAll { it.id == record.id }
                                if (record.subCategory == "正常工资薪金") {
                                    TaxCalc.recalculateSalaryYear(records, currentYear, record.company)
                                }
                                TaxStore.save(this, records)
                                renderList()
                            }
                            4 -> confirmReset()
                        }
                    }
                    .show()
                true
            }

            listContainer.addView(itemView)
        }

        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        tvTotalIncome.text = TaxCalc.fmtYuan(sumIncome)
        tvTotalTax.text = TaxCalc.fmtYuan(sumTax)
    }

    private fun showQuickMenu() {
        AlertDialog.Builder(this)
            .setTitle("数据管理")
            .setItems(arrayOf("新增一条记录", "重算当前年度工资薪金税额", "恢复默认精确数据（2024-2026及2020）")) { _, which ->
                when (which) {
                    0 -> showEditDialog(null)
                    1 -> {
                        val companies = records
                            .filter { it.month.startsWith(currentYear) && it.subCategory == "正常工资薪金" }
                            .map { it.company }
                            .distinct()
                        companies.forEach { TaxCalc.recalculateSalaryYear(records, currentYear, it) }
                        TaxStore.save(this, records)
                        renderList()
                        Toast.makeText(this, "重算完成", Toast.LENGTH_SHORT).show()
                    }
                    2 -> confirmReset()
                }
            }
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("恢复默认数据")
            .setMessage("确定重置为默认计算好的 2024-2026 月度收入（15000+3000）、2025/2026 奖金及 2020 样本吗？")
            .setPositiveButton("确定") { _, _ ->
                records = TaxStore.reset(this)
                renderList()
                Toast.makeText(this, "已恢复默认数据", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showEditDialog(existing: TaxRecord?) {
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }
        scroll.addView(layout)

        fun addLabel(text: String) {
            layout.addView(TextView(this).apply {
                this.text = text
                textSize = 12f
                setTextColor(android.graphics.Color.parseColor("#666666"))
                setPadding(0, 14, 0, 2)
            })
        }

        val subTypes = arrayOf("正常工资薪金", "全年一次性奖金收入", "一般劳务报酬所得", "其他连续劳务报酬")
        addLabel("所得项目小类")
        val spSub = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, subTypes)
            val idx = if (existing != null) subTypes.indexOf(existing.subCategory).coerceAtLeast(0) else 0
            setSelection(idx)
        }
        layout.addView(spSub)

        addLabel("税款所属期（格式 YYYY-MM）")
        val etMonth = EditText(this).apply {
            setText(existing?.month ?: "$currentYear-12")
        }
        layout.addView(etMonth)

        addLabel("收入金额（元）")
        val etIncome = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) TaxCalc.fmt(existing.income) else "")
        }
        layout.addView(etIncome)

        addLabel("本期专项扣除（仅工资薪金有效，如 3378.00）")
        val etSpecial = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) TaxCalc.fmt(existing.specialDeduction) else "3378.00")
        }
        layout.addView(etSpecial)

        addLabel("已申报税额（留空则自动按实际公式计算）")
        val etTax = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) TaxCalc.fmt(existing.tax) else "")
        }
        layout.addView(etTax)

        addLabel("扣缴义务人名称")
        val etCompany = EditText(this).apply {
            setText(existing?.company ?: TaxCalc.DEFAULT_COMPANY)
        }
        layout.addView(etCompany)

        addLabel("纳税人识别号")
        val etTaxId = EditText(this).apply {
            setText(existing?.taxId ?: TaxCalc.DEFAULT_TAX_ID)
        }
        layout.addView(etTaxId)

        addLabel("主管税务机关")
        val etAuth = EditText(this).apply {
            setText(existing?.authority ?: TaxCalc.DEFAULT_AUTHORITY)
        }
        layout.addView(etAuth)

        addLabel("申报日期（留空默认次月15日）")
        val etDeclare = EditText(this).apply {
            setText(existing?.declareDate ?: "")
        }
        layout.addView(etDeclare)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "新增明细记录" else "编辑 ${existing.month} 记录")
            .setView(scroll)
            .setPositiveButton("保存") { _, _ ->
                val sub = subTypes[spSub.selectedItemPosition]
                val category = if (sub.contains("劳务")) "劳务报酬" else "工资薪金"
                val month = etMonth.text.toString().trim()
                val income = etIncome.text.toString().toDoubleOrNull() ?: 0.0
                val special = if (sub == "正常工资薪金") etSpecial.text.toString().toDoubleOrNull() ?: 0.0 else 0.0
                val manualTax = etTax.text.toString().trim().toDoubleOrNull()
                val company = etCompany.text.toString().trim().ifEmpty { TaxCalc.DEFAULT_COMPANY }
                val taxId = etTaxId.text.toString().trim().ifEmpty { TaxCalc.DEFAULT_TAX_ID }
                val auth = etAuth.text.toString().trim().ifEmpty { TaxCalc.DEFAULT_AUTHORITY }
                val declareDate = etDeclare.text.toString().trim().ifEmpty { TaxCalc.nextMonthDate(month) }

                if (month.isEmpty()) return@setPositiveButton

                val target = if (existing != null) {
                    existing.month = month
                    existing.category = category
                    existing.subCategory = sub
                    existing.income = income
                    existing.specialDeduction = special
                    existing.company = company
                    existing.taxId = taxId
                    existing.authority = auth
                    existing.declareDate = declareDate
                    existing
                } else {
                    val item = TaxRecord(
                        id = UUID.randomUUID().toString(),
                        month = month,
                        category = category,
                        subCategory = sub,
                        income = income,
                        tax = 0.0,
                        specialDeduction = special,
                        company = company,
                        taxId = taxId,
                        authority = auth,
                        channel = "其他",
                        declareDate = declareDate
                    )
                    records.add(item)
                    item
                }

                if (manualTax != null) {
                    target.tax = TaxCalc.round2(manualTax)
                } else {
                    when (sub) {
                        "全年一次性奖金收入" -> target.tax = TaxCalc.calcBonusTax(income).tax
                        "一般劳务报酬所得" -> target.tax = TaxCalc.calcLaborTax(income).tax
                        "其他连续劳务报酬" -> target.tax = 0.0
                        else -> TaxCalc.recalculateSalaryYear(records, month.take(4), company)
                    }
                }

                TaxStore.save(this, records)
                currentYear = month.take(4)
                renderList()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
