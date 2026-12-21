package com.example.taxsim

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

data class TaxRecord(
    var id: String,
    var month: String,
    var category: String,          // 工资薪金 / 劳务报酬
    var subCategory: String,       // 正常工资薪金 / 全年一次性奖金收入 / 一般劳务报酬所得 / 其他连续劳务报酬
    var income: Double,
    var tax: Double,
    var specialDeduction: Double,  // 工资薪金专项扣除（五险一金）
    var company: String,
    var taxId: String,
    var authority: String,
    var channel: String = "其他",
    var declareDate: String = ""
)

data class TaxCalcResult(
    val taxableIncome: Double,
    val rate: Double,          // e.g. 0.20 = 20%
    val quickDeduction: Double,
    val tax: Double
)

data class CumulativeSummary(
    val monthsCount: Int,
    val cumIncome: Double,
    val cumExempt: Double,
    val cumBasicDeduction: Double,
    val cumSpecialDeduction: Double,
    val cumTaxable: Double,
    val rate: Double,
    val quickDeduction: Double,
    val cumTax: Double,
    val prevPaidTax: Double,
    val currentMonthTax: Double
)

object TaxCalc {

    const val DEFAULT_COMPANY = "北京华创汇翔科技有限公司"
    const val DEFAULT_TAX_ID = "91110105599600415M"
    const val DEFAULT_AUTHORITY = "国家税务总局北京市朝阳区税务局"
    const val DEFAULT_SPECIAL_DEDUCTION_15K = 3378.00 // 养老1200 + 医疗303 + 失业75 + 公积金1800

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun fmt(value: Double): String = String.format(Locale.US, "%.2f", round2(value))

    fun fmtYuan(value: Double): String = "${fmt(value)}元"

    fun truncateCompany(name: String): String {
        return if (name.length > 9) "${name.take(9)}..." else name
    }

    fun nextMonthDate(month: String, day: Int = 15): String {
        val parts = month.split("-")
        if (parts.size != 2) return "$month-15"
        val y = parts[0].toIntOrNull() ?: return "$month-15"
        val m = parts[1].toIntOrNull() ?: return "$month-15"
        val (ny, nm) = if (m >= 12) (y + 1) to 1 else y to (m + 1)
        return String.format(Locale.US, "%04d-%02d-%02d", ny, nm, day)
    }

    /** 全年一次性奖金单独计税（奖金÷12查月度税率表） */
    fun calcBonusTax(bonus: Double): TaxCalcResult {
        val taxable = max(0.0, round2(bonus))
        val monthly = taxable / 12.0
        val (rate, quick) = when {
            monthly <= 3000.0 -> 0.03 to 0.0
            monthly <= 12000.0 -> 0.10 to 210.0
            monthly <= 25000.0 -> 0.20 to 1410.0
            monthly <= 35000.0 -> 0.25 to 2660.0
            monthly <= 55000.0 -> 0.30 to 4410.0
            monthly <= 80000.0 -> 0.35 to 7160.0
            else -> 0.45 to 15160.0
        }
        val tax = max(0.0, round2(taxable * rate - quick))
        return TaxCalcResult(taxable, rate, quick, tax)
    }

    /** 一般劳务报酬预扣预缴 */
    fun calcLaborTax(income: Double): TaxCalcResult {
        val deduction = if (income <= 4000.0) 800.0 else income * 0.20
        val taxable = max(0.0, round2(income - deduction))
        val (rate, quick) = when {
            taxable <= 20000.0 -> 0.20 to 0.0
            taxable <= 50000.0 -> 0.30 to 2000.0
            else -> 0.40 to 7000.0
        }
        val tax = max(0.0, round2(taxable * rate - quick))
        return TaxCalcResult(taxable, rate, quick, tax)
    }

    /** 综合所得累计预扣率表 */
    fun annualBracket(cumTaxable: Double): Pair<Double, Double> {
        return when {
            cumTaxable <= 36000.0 -> 0.03 to 0.0
            cumTaxable <= 144000.0 -> 0.10 to 2520.0
            cumTaxable <= 300000.0 -> 0.20 to 16920.0
            cumTaxable <= 420000.0 -> 0.25 to 31920.0
            cumTaxable <= 660000.0 -> 0.30 to 52920.0
            cumTaxable <= 960000.0 -> 0.35 to 85920.0
            else -> 0.45 to 181920.0
        }
    }

    /** 重算某一年同一公司正常工资薪金的累计预扣税额 */
    fun recalculateSalaryYear(records: MutableList<TaxRecord>, year: String, company: String) {
        val salaryItems = records
            .filter { it.month.startsWith(year) && it.subCategory == "正常工资薪金" && it.company == company }
            .sortedBy { it.month }

        var cumIncome = 0.0
        var cumSpecial = 0.0
        var prevCumTax = 0.0

        for ((index, r) in salaryItems.withIndex()) {
            val count = index + 1
            cumIncome = round2(cumIncome + r.income)
            cumSpecial = round2(cumSpecial + r.specialDeduction)
            val cumBasic = 5000.0 * count
            val cumTaxable = max(0.0, round2(cumIncome - cumBasic - cumSpecial))
            val (rate, quick) = annualBracket(cumTaxable)
            val cumTax = max(0.0, round2(cumTaxable * rate - quick))
            val monthTax = max(0.0, round2(cumTax - prevCumTax))
            r.tax = monthTax
            prevCumTax = cumTax
        }
    }

    /** 计算截至某条正常工资薪金记录的累计详情（供“查看税款计算”弹窗展示） */
    fun getCumulativeSummary(allRecords: List<TaxRecord>, target: TaxRecord): CumulativeSummary {
        val year = target.month.take(4)
        val salaryItems = allRecords
            .filter {
                it.month.startsWith(year) &&
                    it.subCategory == "正常工资薪金" &&
                    it.company == target.company &&
                    it.month <= target.month
            }
            .sortedBy { it.month }

        var cumIncome = 0.0
        var cumSpecial = 0.0
        var prevCumTax = 0.0
        var rate = 0.03
        var quick = 0.0
        var cumTax = 0.0
        var cumTaxable = 0.0
        var curTax = target.tax

        for ((index, r) in salaryItems.withIndex()) {
            val count = index + 1
            cumIncome = round2(cumIncome + r.income)
            cumSpecial = round2(cumSpecial + r.specialDeduction)
            val cumBasic = 5000.0 * count
            cumTaxable = max(0.0, round2(cumIncome - cumBasic - cumSpecial))
            val b = annualBracket(cumTaxable)
            rate = b.first
            quick = b.second
            cumTax = max(0.0, round2(cumTaxable * rate - quick))
            curTax = max(0.0, round2(cumTax - prevCumTax))
            if (index < salaryItems.lastIndex) {
                prevCumTax = cumTax
            }
        }

        val count = max(1, salaryItems.size)
        return CumulativeSummary(
            monthsCount = count,
            cumIncome = cumIncome,
            cumExempt = 0.0,
            cumBasicDeduction = 5000.0 * count,
            cumSpecialDeduction = cumSpecial,
            cumTaxable = cumTaxable,
            rate = rate,
            quickDeduction = quick,
            cumTax = cumTax,
            prevPaidTax = prevCumTax,
            currentMonthTax = curTax
        )
    }

    /** 构建 2020-08 样本及 2024–2026 精确计算后的初始数据 */
    fun buildDefaultRecords(): MutableList<TaxRecord> {
        val list = mutableListOf<TaxRecord>()

        // 2020-08 截图原始奖金样本
        val bonus2020 = calcBonusTax(35724.00)
        list.add(
            TaxRecord(
                id = UUID.randomUUID().toString(),
                month = "2020-08",
                category = "工资薪金",
                subCategory = "全年一次性奖金收入",
                income = 35724.00,
                tax = bonus2020.tax,
                specialDeduction = 0.0,
                company = DEFAULT_COMPANY,
                taxId = DEFAULT_TAX_ID,
                authority = DEFAULT_AUTHORITY,
                channel = "其他",
                declareDate = "2020-09-15"
            )
        )

        val laborTax = calcLaborTax(3000.00).tax // 440.00

        // 2024年（1-12月）与 2025年（1-12月）与 2026年（1-11月）
        val yearMaxMonth = listOf(2024 to 12, 2025 to 12, 2026 to 11)
        for ((year, maxM) in yearMaxMonth) {
            for (m in 1..maxM) {
                val monthStr = String.format(Locale.US, "%04d-%02d", year, m)
                val declareDay = if (monthStr == "2026-11") 16 else 15
                val dDate = nextMonthDate(monthStr, declareDay)

                // 每月正常工资薪金 15,000.00元
                list.add(
                    TaxRecord(
                        id = UUID.randomUUID().toString(),
                        month = monthStr,
                        category = "工资薪金",
                        subCategory = "正常工资薪金",
                        income = 15000.00,
                        tax = 0.0,
                        specialDeduction = DEFAULT_SPECIAL_DEDUCTION_15K,
                        company = DEFAULT_COMPANY,
                        taxId = DEFAULT_TAX_ID,
                        authority = DEFAULT_AUTHORITY,
                        channel = "其他",
                        declareDate = dDate
                    )
                )

                // 每月另一笔收入 3,000.00元（默认按一般劳务报酬所得预扣 440.00元）
                list.add(
                    TaxRecord(
                        id = UUID.randomUUID().toString(),
                        month = monthStr,
                        category = "劳务报酬",
                        subCategory = "一般劳务报酬所得",
                        income = 3000.00,
                        tax = laborTax,
                        specialDeduction = 0.0,
                        company = DEFAULT_COMPANY,
                        taxId = DEFAULT_TAX_ID,
                        authority = DEFAULT_AUTHORITY,
                        channel = "其他",
                        declareDate = dDate
                    )
                )
            }
            recalculateSalaryYear(list, year.toString(), DEFAULT_COMPANY)
        }

        // 2025-03 全年一次性奖金 155,000.00元（税额 29,590.00元）
        val bonus2025 = calcBonusTax(155000.00)
        list.add(
            TaxRecord(
                id = UUID.randomUUID().toString(),
                month = "2025-03",
                category = "工资薪金",
                subCategory = "全年一次性奖金收入",
                income = 155000.00,
                tax = bonus2025.tax,
                specialDeduction = 0.0,
                company = DEFAULT_COMPANY,
                taxId = DEFAULT_TAX_ID,
                authority = DEFAULT_AUTHORITY,
                channel = "其他",
                declareDate = "2025-04-15"
            )
        )

        // 2026-03 全年一次性奖金 185,000.00元（税额 35,590.00元）
        val bonus2026 = calcBonusTax(185000.00)
        list.add(
            TaxRecord(
                id = UUID.randomUUID().toString(),
                month = "2026-03",
                category = "工资薪金",
                subCategory = "全年一次性奖金收入",
                income = 185000.00,
                tax = bonus2026.tax,
                specialDeduction = 0.0,
                company = DEFAULT_COMPANY,
                taxId = DEFAULT_TAX_ID,
                authority = DEFAULT_AUTHORITY,
                channel = "其他",
                declareDate = "2026-04-15"
            )
        )

        return list
    }
}

object TaxStore {
    private const val PREF_NAME = "tax_sim_prefs"
    private const val KEY_RECORDS = "records_json_v2"

    fun load(context: Context): MutableList<TaxRecord> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECORDS, null)
        if (raw.isNullOrEmpty()) {
            val defaults = TaxCalc.buildDefaultRecords()
            save(context, defaults)
            return defaults
        }

        val list = mutableListOf<TaxRecord>()
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                TaxRecord(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    month = obj.getString("month"),
                    category = obj.optString("category", "工资薪金"),
                    subCategory = obj.optString("subCategory", "正常工资薪金"),
                    income = obj.getDouble("income"),
                    tax = obj.getDouble("tax"),
                    specialDeduction = obj.optDouble("specialDeduction", 0.0),
                    company = obj.optString("company", TaxCalc.DEFAULT_COMPANY),
                    taxId = obj.optString("taxId", TaxCalc.DEFAULT_TAX_ID),
                    authority = obj.optString("authority", TaxCalc.DEFAULT_AUTHORITY),
                    channel = obj.optString("channel", "其他"),
                    declareDate = obj.optString("declareDate", TaxCalc.nextMonthDate(obj.getString("month")))
                )
            )
        }
        return list
    }

    fun save(context: Context, list: List<TaxRecord>) {
        val arr = JSONArray()
        for (r in list) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("month", r.month)
                put("category", r.category)
                put("subCategory", r.subCategory)
                put("income", r.income)
                put("tax", r.tax)
                put("specialDeduction", r.specialDeduction)
                put("company", r.company)
                put("taxId", r.taxId)
                put("authority", r.authority)
                put("channel", r.channel)
                put("declareDate", r.declareDate)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS, arr.toString())
            .apply()
    }

    fun reset(context: Context): MutableList<TaxRecord> {
        val defaults = TaxCalc.buildDefaultRecords()
        save(context, defaults)
        return defaults
    }
}

object UiUtils {
    fun dp(context: Context, value: Float): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    fun roundedBg(
        context: Context,
        fillHex: String,
        radiusDp: Float,
        strokeHex: String? = null,
        strokeWidthDp: Float = 0f
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(context, radiusDp).toFloat()
            if (strokeHex != null && strokeWidthDp > 0f) {
                setStroke(dp(context, strokeWidthDp), Color.parseColor(strokeHex))
            }
        }
    }

    fun gradientBg(
        context: Context,
        colorsHex: List<String>,
        radiusDp: Float,
        orientation: GradientDrawable.Orientation = GradientDrawable.Orientation.TOP_BOTTOM
    ): GradientDrawable {
        return GradientDrawable(
            orientation,
            colorsHex.map { Color.parseColor(it) }.toIntArray()
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
        }
    }

    fun applyStatusBar(activity: Activity, colorHex: String, darkIcons: Boolean) {
        activity.window.statusBarColor = Color.parseColor(colorHex)
        WindowInsetsControllerCompat(activity.window, activity.window.decorView)
            .isAppearanceLightStatusBars = darkIcons
    }

    fun setRoundBg(view: View, fillHex: String, radiusDp: Float) {
        view.background = roundedBg(view.context, fillHex, radiusDp)
    }
}
