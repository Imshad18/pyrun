package com.imshad.pyrun

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.imshad.pyrun.databinding.ActivityLearnBinding
import java.io.File

/** Lessons from assets/learn/<level>/NN_name.py. First line: "# Title | description". */
class LearnActivity : AppCompatActivity() {

    sealed class Row {
        class Header(val title: String, val count: Int, val color: Int) : Row()
        class Lesson(val asset: String, val num: String, val title: String, val desc: String, val color: Int) : Row()
    }

    private val rows = ArrayList<Row>()
    private lateinit var b: ActivityLearnBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        b = ActivityLearnBinding.inflate(layoutInflater)
        setContentView(b.root)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            insets
        }
        b.btnBack.setOnClickListener { finish() }
        load()
        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = Adapter()
    }

    override fun onResume() {
        super.onResume()
        b.list.adapter?.notifyDataSetChanged()
    }

    private fun load() {
        val levels = (assets.list("learn") ?: emptyArray()).sorted()
        for (level in levels) {
            val name = level.substringAfter('_').replaceFirstChar { it.uppercase() }
            val color = ContextCompat.getColor(
                this, when {
                    level.contains("basic") -> R.color.lime
                    level.contains("inter") -> R.color.yellow
                    else -> R.color.pink
                }
            )
            val files = (assets.list("learn/$level") ?: emptyArray()).filter { it.endsWith(".py") }.sorted()
            rows.add(Row.Header(name, files.size, color))
            for (f in files) {
                val path = "learn/$level/$f"
                val first = assets.open(path).bufferedReader().use { it.readLine() ?: "" }.removePrefix("#").trim()
                val title = first.substringBefore('|').trim().ifEmpty { f }
                val desc = first.substringAfter('|', "").trim()
                rows.add(Row.Lesson(path, f.substringBefore('_'), title, desc, color))
            }
        }
    }

    private fun open(asset: String, reset: Boolean) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_LESSON, asset)
                .putExtra(MainActivity.EXTRA_RESET, reset)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }

    private fun opened(asset: String) = File(Workspace(this).root, asset).exists()

    private inner class Adapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemViewType(position: Int) = if (rows[position] is Row.Header) 0 else 1
        override fun getItemCount() = rows.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val layout = if (viewType == 0) R.layout.item_learn_header else R.layout.item_learn
            return object : RecyclerView.ViewHolder(LayoutInflater.from(parent.context).inflate(layout, parent, false)) {}
        }

        override fun onBindViewHolder(h: RecyclerView.ViewHolder, position: Int) {
            val v = h.itemView
            when (val r = rows[position]) {
                is Row.Header -> {
                    v.findViewById<TextView>(R.id.title).text = r.title
                    v.findViewById<TextView>(R.id.count).text = "${r.count} lessons"
                    v.findViewById<View>(R.id.bar).setBackgroundColor(r.color)
                }
                is Row.Lesson -> {
                    val num = v.findViewById<TextView>(R.id.num)
                    num.text = r.num
                    num.setTextColor(r.color)
                    num.backgroundTintList = ColorStateList.valueOf(r.color and 0x00FFFFFF or 0x22000000)
                    v.findViewById<TextView>(R.id.title).text = r.title
                    v.findViewById<TextView>(R.id.desc).text = r.desc
                    v.findViewById<View>(R.id.opened).visibility = if (opened(r.asset)) View.VISIBLE else View.INVISIBLE
                    v.setOnClickListener { open(r.asset, false) }
                    v.setOnLongClickListener {
                        MaterialAlertDialogBuilder(this@LearnActivity)
                            .setTitle("Reset \"${r.title}\"?")
                            .setMessage("Your changes to this lesson file will be replaced with the original.")
                            .setPositiveButton("reset") { _, _ -> open(r.asset, true) }
                            .setNegativeButton("cancel", null)
                            .show()
                        true
                    }
                }
            }
        }
    }
}
