package com.example.taxsim

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class DetailActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout
    private lateinit var allRecords: MutableList<TaxRecord>
    private lateinit var record: TaxRecord
    private var showSpecialBreakdown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        UiUtils.applyStatusBar(this, "#FFFFFF", true)

        content = findViewById(R.id.detailScrollContent)
        findViewById<View>(R.id.btnDetailBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnAppeal).setOnClickListener {
            Toast.makeText(this, "如需申诉请核对扣缴义务人信息", Toast.LENGTH_SHORT).show()
        }

        allRecords = TaxStore.load(this)
        val recordId = intent.getStringExtra("record_id")
        record = allRecords.firstOrNull { it.id == recordId } ?: allRecords.first()

        renderDetail()
    }

    private fun renderDetail() {
        content.removeAllViews()

        // 1. 纳税明细信息
        addSectionHeader("纳税明细信息")
        val cardTop = addWhiteCard()
        addKvRow(cardTop, "收入：", TaxCalc.fmtYuan(record.income), valueDark = true, divider = true)
        addKvRow(
            cardTop,
            "已申报税额：",
            TaxCalc.fmtYuan(record.tax),
            valueDark = true,
            divider = record.subCategory == "正常工资薪金"
        )
        if (record.subCategory == "正常工资薪金") {
            val linkRow = TextView(this).apply {
                text = "查看税款计算 ›"
                setTextColor(Color.parseColor("#2E7BF6"))
                textSize = 14f
                gravity = Gravity.END
                setPadding(0, UiUtils.dp(this@DetailActivity, 12f), 0, UiUtils.dp(this@DetailActivity, 12f))
                setOnClickListener { showCumulativeDialog() }
            }
            cardTop.addView(linkRow)
        }

        // 2. 纳税明细-基础情况
        addSectionHeader("纳税明细-基础情况")
        val cardBase = addWhiteCard()
        addKvRow(cardBase, "所得项目小类：", record.subCategory, valueDark = true, divider = true)
        addKvRow(cardBase, "扣缴义务人名称：", record.company, valueDark = true, divider = true)
        addKvRow(cardBase, "扣缴义务人纳税人识别号：", record.taxId, valueDark = true, divider = true)
        addKvRow(cardBase, "主管税务机关：", record.authority, valueDark = true, divider = true)
        addKvRow(cardBase, "申报渠道：", record.channel, valueDark = true, divider = true)
        addKvRow(cardBase, "申报日期：", record.declareDate, valueDark = true, divider = true)
        addKvRow(cardBase, "税款所属期：", record.month, valueDark = true, divider = false)

        // 3. 按所得类型渲染下半部分
        when (record.subCategory) {
            "全年一次性奖金收入" -> renderBonusBottom()
            "一般劳务报酬所得" -> renderLaborBottom()
            else -> renderNormalSalaryBottom()
        }
    }

    private fun renderNormalSalaryBottom() {
        // 温馨提示浅蓝条
        val tipBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F6FE"))
            setPadding(
                UiUtils.dp(this@DetailActivity, 14f),
                UiUtils.dp(this@DetailActivity, 12f),
                UiUtils.dp(this@DetailActivity, 14f),
                UiUtils.dp(this@DetailActivity, 12f)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = UiUtils.dp(this@DetailActivity, 10f)
            }
        }
        val tvTip = TextView(this).apply {
            text = "温馨提示：专项附加扣除和个人养老金已体现在税款计算过程中，在本期数据中不予显示。您可在“税款计算-累计收入与扣除详情”中查看。 "
            setTextColor(Color.parseColor("#596273"))
            textSize = 13f
            setLineSpacing(UiUtils.dp(this@DetailActivity, 3f).toFloat(), 1f)
        }
        val tvTipLink = TextView(this).apply {
            text = "查看税款计算"
            setTextColor(Color.parseColor("#2E7BF6"))
            textSize = 13f
            setPadding(0, UiUtils.dp(this@DetailActivity, 4f), 0, 0)
            setOnClickListener { showCumulativeDialog() }
        }
        tipBox.addView(tvTip)
        tipBox.addView(tvTipLink)
        content.addView(tipBox)

        // 本期收入与扣除详情
        addSectionHeader("本期收入与扣除详情")
        val cardDeduct = addWhiteCard()
        addKvRow(cardDeduct, "本期收入：", TaxCalc.fmtYuan(record.income), valueDark = true, divider = true)
        addKvRow(cardDeduct, "本期免税收入：", "0.00元", valueDark = true, divider = true)
        addKvRow(cardDeduct, "本期减除费用：", "5000.00元", valueDark = true, divider = true)

        val arrow = if (showSpecialBreakdown) "▴" else "▾"
        addKvRow(
            cardDeduct,
            "本期专项扣除：",
            "${TaxCalc.fmtYuan(record.specialDeduction)} $arrow",
            valueDark = true,
            divider = true,
            onClick = {
                showSpecialBreakdown = !showSpecialBreakdown
                renderDetail()
            }
        )

        if (showSpecialBreakdown) {
            val pension = if (record.specialDeduction == TaxCalc.DEFAULT_SPECIAL_DEDUCTION_15K) 1200.0 else TaxCalc.round2(record.specialDeduction * 0.3552)
            val medical = if (record.specialDeduction == TaxCalc.DEFAULT_SPECIAL_DEDUCTION_15K) 303.0 else TaxCalc.round2(record.specialDeduction * 0.0897)
            val unemp = if (record.specialDeduction == TaxCalc.DEFAULT_SPECIAL_DEDUCTION_15K) 75.0 else TaxCalc.round2(record.specialDeduction * 0.0222)
            val housing = TaxCalc.round2(record.specialDeduction - pension - medical - unemp)

            addSubRow(cardDeduct, "基本养老保险：", TaxCalc.fmtYuan(pension))
            addSubRow(cardDeduct, "基本医疗保险：", TaxCalc.fmtYuan(medical))
            addSubRow(cardDeduct, "失业保险：", TaxCalc.fmtYuan(unemp))
            addSubRow(cardDeduct, "住房公积金：", TaxCalc.fmtYuan(housing))
        }

        addKvRow(cardDeduct, "本期其他扣除：", "0.00元", valueDark = true, divider = true)
        addKvRow(cardDeduct, "本期准予扣除的捐赠项目：", "0.00元", valueDark = true, divider = false)
    }

    private fun renderBonusBottom() {
        val calc = TaxCalc.calcBonusTax(record.income)

        addSectionHeader("收入与扣除详情")
        val card1 = addWhiteCard()
        addKvRow(card1, "收入：", TaxCalc.fmtYuan(record.income), valueDark = true, divider = true)
        addKvRow(card1, "免税收入：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "减除费用：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "专项扣除：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "其他扣除：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "准予扣除的捐赠额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "应纳税所得额：", TaxCalc.fmtYuan(calc.taxableIncome), labelDark = true, valueDark = true, divider = false)

        addSectionHeader("税款计算")
        val card2 = addWhiteCard()
        addKvRow(card2, "应纳税所得额：", TaxCalc.fmtYuan(calc.taxableIncome), valueDark = true, divider = true)
        addKvRow(card2, "税率/预扣率：", "${TaxCalc.fmt(calc.rate * 100)}%", valueDark = true, divider = true)
        addKvRow(card2, "速算扣除数：", TaxCalc.fmtYuan(calc.quickDeduction), valueDark = true, divider = true)
        addKvRow(card2, "应纳税额：", TaxCalc.fmtYuan(record.tax), valueDark = true, divider = true)
        addKvRow(card2, "减免税额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card2, "已缴税额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card2, "申报税额：", TaxCalc.fmtYuan(record.tax), labelDark = true, valueDark = true, divider = false)

        val footerLink = TextView(this).apply {
            text = "查看政策说明"
            setTextColor(Color.parseColor("#2E7BF6"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, UiUtils.dp(this@DetailActivity, 20f), 0, UiUtils.dp(this@DetailActivity, 12f))
            setOnClickListener {
                AlertDialog.Builder(this@DetailActivity)
                    .setTitle("政策说明")
                    .setMessage("居民个人取得全年一次性奖金，以全年一次性奖金收入除以12个月得到的数额，按照按月换算后的综合所得税率表，确定适用税率和速算扣除数，单独计算纳税（该优惠政策延续至2027年12月31日）。")
                    .setPositiveButton("知道了", null)
                    .show()
            }
        }
        content.addView(footerLink)
    }

    private fun renderLaborBottom() {
        val calc = TaxCalc.calcLaborTax(record.income)
        val deductFee = if (record.income <= 4000.0) 800.0 else TaxCalc.round2(record.income * 0.20)

        addSectionHeader("收入与扣除详情")
        val card1 = addWhiteCard()
        addKvRow(card1, "收入：", TaxCalc.fmtYuan(record.income), valueDark = true, divider = true)
        addKvRow(card1, "免税收入：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "减除费用：", TaxCalc.fmtYuan(deductFee), valueDark = true, divider = true)
        addKvRow(card1, "专项扣除：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "其他扣除：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "准予扣除的捐赠额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card1, "应纳税所得额：", TaxCalc.fmtYuan(calc.taxableIncome), labelDark = true, valueDark = true, divider = false)

        addSectionHeader("税款计算")
        val card2 = addWhiteCard()
        addKvRow(card2, "应纳税所得额：", TaxCalc.fmtYuan(calc.taxableIncome), valueDark = true, divider = true)
        addKvRow(card2, "税率/预扣率：", "${TaxCalc.fmt(calc.rate * 100)}%", valueDark = true, divider = true)
        addKvRow(card2, "速算扣除数：", TaxCalc.fmtYuan(calc.quickDeduction), valueDark = true, divider = true)
        addKvRow(card2, "应纳税额：", TaxCalc.fmtYuan(record.tax), valueDark = true, divider = true)
        addKvRow(card2, "减免税额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card2, "已缴税额：", "0.00元", valueDark = true, divider = true)
        addKvRow(card2, "申报税额：", TaxCalc.fmtYuan(record.tax), labelDark = true, valueDark = true, divider = false)
    }

    private fun showCumulativeDialog() {
        val c = TaxCalc.getCumulativeSummary(allRecords, record)
        val msg = """
            累计期数：第 ${c.monthsCount} 个月（截至 ${record.month}）
            累计收入：${TaxCalc.fmtYuan(c.cumIncome)}
            累计减除费用：${TaxCalc.fmtYuan(c.cumBasicDeduction)}
            累计专项扣除：${TaxCalc.fmtYuan(c.cumSpecialDeduction)}
            累计应纳税所得额：${TaxCalc.fmtYuan(c.cumTaxable)}
            适用预扣率：${TaxCalc.fmt(c.rate * 100)}%
            速算扣除数：${TaxCalc.fmtYuan(c.quickDeduction)}
            累计应纳税额：${TaxCalc.fmtYuan(c.cumTax)}
            减：已预缴税额：${TaxCalc.fmtYuan(c.prevPaidTax)}
            本期应补（退）税额：${TaxCalc.fmtYuan(c.currentMonthTax)}
        """.trimIndent()
        AlertDialog.Builder(this)
            .setTitle("税款计算-累计收入与扣除详情")
            .setMessage(msg)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun addSectionHeader(title: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                UiUtils.dp(this@DetailActivity, 14f),
                UiUtils.dp(this@DetailActivity, 14f),
                UiUtils.dp(this@DetailActivity, 14f),
                UiUtils.dp(this@DetailActivity, 10f)
            )
        }
        val bar = View(this).apply {
            background = UiUtils.roundedBg(this@DetailActivity, "#3A7EF5", 2f)
            layoutParams = LinearLayout.LayoutParams(
                UiUtils.dp(this@DetailActivity, 3f),
                UiUtils.dp(this@DetailActivity, 15f)
            )
        }
        val tv = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#1F2329"))
            textSize = 15f
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = UiUtils.dp(this@DetailActivity, 8f)
            }
        }
        row.addView(bar)
        row.addView(tv)
        content.addView(row)
    }

    private fun addWhiteCard(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(
                UiUtils.dp(this@DetailActivity, 16f),
                0,
                UiUtils.dp(this@DetailActivity, 16f),
                0
            )
        }
        content.addView(card)
        return card
    }

    private fun addKvRow(
        container: LinearLayout,
        label: String,
        value: String,
        labelDark: Boolean = false,
        valueDark: Boolean = true,
        divider: Boolean = true,
        onClick: (() -> Unit)? = null
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(
                0,
                UiUtils.dp(this@DetailActivity, 12f),
                0,
                UiUtils.dp(this@DetailActivity, 12f)
            )
            if (onClick != null) setOnClickListener { onClick() }
        }
        val tvLabel = TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(if (labelDark) "#222222" else "#8A8F99"))
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(
                UiUtils.dp(this@DetailActivity, 128f),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val tvValue = TextView(this).apply {
            text = value
            setTextColor(Color.parseColor(if (valueDark) "#222222" else "#8A8F99"))
            textSize = 15f
            gravity = Gravity.END
            fontFeatureSettings = "tnum"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = UiUtils.dp(this@DetailActivity, 8f)
            }
        }
        row.addView(tvLabel)
        row.addView(tvValue)
        container.addView(row)

        if (divider) {
            container.addView(View(this).apply {
                setBackgroundColor(Color.parseColor("#ECEEF1"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            })
        }
    }

    private fun addSubRow(container: LinearLayout, label: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#FAFAFC"))
            setPadding(
                UiUtils.dp(this@DetailActivity, 12f),
                UiUtils.dp(this@DetailActivity, 7f),
                UiUtils.dp(this@DetailActivity, 4f),
                UiUtils.dp(this@DetailActivity, 7f)
            )
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#8A8F99"))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(TextView(this).apply {
            text = value
            setTextColor(Color.parseColor("#596273"))
            textSize = 13f
            fontFeatureSettings = "tnum"
        })
        container.addView(row)
    }
}
