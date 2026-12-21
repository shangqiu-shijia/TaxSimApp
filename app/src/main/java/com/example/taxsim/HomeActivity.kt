package com.example.taxsim

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class HomeActivity : AppCompatActivity() {

    private val years = arrayOf("2026", "2025", "2024", "2023")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        findViewById<LinearLayout>(R.id.cardTaxDetail).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("选择纳税年度")
                .setItems(years.map { "${it}年" }.toTypedArray()) { _, which ->
                    val intent = Intent(this, MainActivity::class.java)
                    intent.putExtra("selected_year", years[which])
                    startActivity(intent)
                }
                .show()
        }
    }
}
