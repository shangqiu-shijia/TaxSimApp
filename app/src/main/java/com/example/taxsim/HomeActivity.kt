package com.example.taxsim

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class HomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        UiUtils.applyStatusBar(this, "#1E74F2", false)

        // 顶部渐变与卡片圆角还原
        findViewById<LinearLayout>(R.id.headerBlue).background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                android.graphics.Color.parseColor("#1E74F2"),
                android.graphics.Color.parseColor("#7EB5FF"),
                android.graphics.Color.parseColor("#F5F7FA")
            )
        )
        UiUtils.setRoundBg(findViewById(R.id.searchBox), "#6EA8F8", 19f)
        UiUtils.setRoundBg(findViewById(R.id.noticeBar), "#FDF6E5", 8f)
        findViewById<View>(R.id.bannerCard).background = UiUtils.gradientBg(
            this,
            listOf("#F8FBFF", "#DCEBFF"),
            12f,
            GradientDrawable.Orientation.TL_BR
        )
        UiUtils.setRoundBg(findViewById(R.id.btnEnterTopic), "#3C82F6", 20f)

        findViewById<View>(R.id.promoBlueCard).background = UiUtils.gradientBg(
            this,
            listOf("#569EFA", "#4188F6"),
            12f,
            GradientDrawable.Orientation.TL_BR
        )
        UiUtils.setRoundBg(findViewById(R.id.btnFillNow), "#FFFFFF", 22f)

        // 快捷卡片圆角与图标底色
        UiUtils.setRoundBg(findViewById(R.id.cardYearSettle), "#FFFFFF", 10f)
        UiUtils.setRoundBg(findViewById(R.id.cardTaxDetail), "#FFFFFF", 10f)
        UiUtils.setRoundBg(findViewById(R.id.cardTaxRecord), "#FFFFFF", 10f)
        UiUtils.setRoundBg(findViewById(R.id.cardMore), "#FFFFFF", 10f)

        UiUtils.setRoundBg(findViewById(R.id.iconSettle), "#2E7CF6", 8f)
        UiUtils.setRoundBg(findViewById(R.id.iconDetail), "#8E63EB", 8f)
        UiUtils.setRoundBg(findViewById(R.id.iconRecord), "#25C09D", 8f)
        UiUtils.setRoundBg(findViewById(R.id.iconMore), "#327FF6", 8f)

        UiUtils.setRoundBg(findViewById(R.id.tagDeclare), "#EBF2FF", 11f)
        UiUtils.setRoundBg(findViewById(R.id.tagQuery), "#F2ECFC", 11f)
        UiUtils.setRoundBg(findViewById(R.id.tagIssue), "#E8F8F4", 11f)

        findViewById<View>(R.id.pensionCard).background = UiUtils.gradientBg(
            this,
            listOf("#F8CA6F", "#E3A741"),
            12f,
            GradientDrawable.Orientation.LEFT_RIGHT
        )

        findViewById<View>(R.id.bottomNavPill).background = UiUtils.roundedBg(
            this,
            "#FFFFFF",
            30f,
            "#ECEEF2",
            0.8f
        )

        // 点击「收入纳税明细」进入查询筛选页
        findViewById<LinearLayout>(R.id.cardTaxDetail).setOnClickListener {
            startActivity(Intent(this, QueryActivity::class.java))
        }

        // 其他占位点击
        val tip = { msg: String ->
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.btnEnterTopic).setOnClickListener { tip("2025年度汇算已结束") }
        findViewById<View>(R.id.btnFillNow).setOnClickListener { tip("请先查询收入纳税明细") }
        findViewById<View>(R.id.cardYearSettle).setOnClickListener { tip("请先查询收入纳税明细") }
        findViewById<View>(R.id.cardTaxRecord).setOnClickListener { tip("请先查询收入纳税明细") }
        findViewById<View>(R.id.cardMore).setOnClickListener { tip("已展示常用功能") }
        findViewById<View>(R.id.tabService).setOnClickListener {
            startActivity(Intent(this, QueryActivity::class.java))
        }
        findViewById<TextView>(R.id.btnPolicy).setOnClickListener { tip("暂无更多政策提示") }
    }
}
