package com.nspf001.retailermanager

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class Retailer(val account: String, val agent: String, val business: String)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("nspf001_data", MODE_PRIVATE) }
    private val rows = mutableListOf<Retailer>()
    private lateinit var root: LinearLayout
    private lateinit var recordsBox: LinearLayout
    private lateinit var countText: TextView
    private lateinit var accountInput: EditText
    private lateinit var agentInput: EditText
    private lateinit var businessInput: EditText
    private lateinit var searchInput: EditText
    private val navy = Color.rgb(16, 42, 86)
    private val blue = Color.rgb(37, 99, 235)
    private val pale = Color.rgb(242, 246, 252)
    private var pendingAction = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadData()
        buildScreen()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int = Color.DKGRAY, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun button(label: String, color: Int = blue, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13f
            isAllCaps = false
            backgroundTintList = android.content.res.ColorStateList.valueOf(color)
            setOnClickListener { action() }
        }

    private fun field(hint: String): EditText = EditText(this).apply {
        this.hint = hint
        textSize = 15f
        setSingleLine(true)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.rgb(220, 228, 240))
        }
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pale)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(20))
            setBackgroundColor(navy)
        }
        header.addView(text("NSPF001", 13f, Color.rgb(190, 211, 255), true))
        header.addView(text("Retailer Manager", 25f, Color.WHITE, true))
        header.addView(text("Manage retailer records • Offline & secure", 13f, Color.rgb(220, 230, 248)))
        root.addView(header)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(26))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val formCard = card()
        formCard.addView(text("Add retailer", 19f, navy, true))
        formCard.addView(text("Franchise: NSPF001 (fixed)", 12f, Color.GRAY))
        accountInput = field("Retailer Account Number")
        agentInput = field("Agent ID")
        businessInput = field("Business Name")
        listOf(accountInput, agentInput, businessInput).forEach {
            formCard.addView(it, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        }
        formCard.addView(button("＋  Add retailer") { addRecord() }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(14) })
        content.addView(formCard)

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(18), dp(4), dp(8))
        }
        stats.addView(text("Saved retailers", 18f, navy, true), LinearLayout.LayoutParams(0, -2, 1f))
        countText = text("0 records", 13f, Color.GRAY)
        stats.addView(countText)
        content.addView(stats)

        searchInput = field("Search account, agent or business…")
        content.addView(searchInput, LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(10) })
        recordsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(recordsBox)
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderRecords() }
            override fun afterTextChanged(s: Editable?) {}
        })

        val exportCard = card()
        exportCard.addView(text("Reports & data", 18f, navy, true))
        exportCard.addView(text("Export or move your records between devices.", 12f, Color.GRAY))
        val excel = button("Export Excel (.xlsx)") { chooseFile("excel") }
        val pdf = button("Export PDF") { chooseFile("pdf") }
        val backup = button("Backup data") { chooseFile("backup") }
        val restore = button("Restore backup", Color.rgb(71, 85, 105)) { chooseFile("restore") }
        listOf(excel, pdf, backup, restore).forEach {
            exportCard.addView(it, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        }
        val clear = button("Clear all application data", Color.rgb(185, 28, 28)) { confirmClear() }
        exportCard.addView(clear, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(14) })
        content.addView(exportCard)
        root.addView(text("Your records stay on this phone unless you export or back them up.", 11f, Color.GRAY).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(12))
        })
        setContentView(root)
        renderRecords()
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(18).toFloat()
        }
        elevation = dp(2).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
    }

    private fun addRecord() {
        val a = accountInput.text.toString().trim()
        val g = agentInput.text.toString().trim()
        val b = businessInput.text.toString().trim()
        if (a.isEmpty() || g.isEmpty() || b.isEmpty()) {
            Toast.makeText(this, "Please fill all three fields.", Toast.LENGTH_SHORT).show(); return
        }
        if (rows.any { it.account.equals(a, true) }) {
            Toast.makeText(this, "This retailer account number already exists.", Toast.LENGTH_LONG).show(); return
        }
        rows.add(0, Retailer(a, g, b))
        saveData(); accountInput.text.clear(); agentInput.text.clear(); businessInput.text.clear()
        renderRecords()
        Toast.makeText(this, "Retailer saved.", Toast.LENGTH_SHORT).show()
    }

    private fun renderRecords() {
        if (!::recordsBox.isInitialized) return
        recordsBox.removeAllViews()
        val q = if (::searchInput.isInitialized) searchInput.text.toString().trim() else ""
        val shown = rows.filter { it.account.contains(q, true) || it.agent.contains(q, true) || it.business.contains(q, true) }
        countText.text = "${rows.size} records"
        if (shown.isEmpty()) {
            recordsBox.addView(text(if (rows.isEmpty()) "No retailers added yet. Add your first record above." else "No matching records found.", 14f, Color.GRAY).apply {
                gravity = Gravity.CENTER; setPadding(dp(12), dp(22), dp(12), dp(22))
            })
        }
        shown.forEach { item ->
            val c = card()
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(text(item.business, 16f, navy, true), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(text("NSPF001", 10f, blue, true))
            c.addView(top)
            c.addView(text("Account: ${item.account}", 13f).apply { setPadding(0, dp(8), 0, 0) })
            c.addView(text("Agent ID: ${item.agent}", 13f, Color.DKGRAY))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(button("Edit", Color.rgb(71, 85, 105)) { editRecord(item) }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) })
            actions.addView(button("Delete", Color.rgb(185, 28, 28)) { deleteRecord(item) }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(6) })
            c.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            recordsBox.addView(c)
        }
    }

    private fun editRecord(item: Retailer) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        val a = field("Retailer Account Number"); a.setText(item.account)
        val g = field("Agent ID"); g.setText(item.agent)
        val b = field("Business Name"); b.setText(item.business)
        listOf(a, g, b).forEach { box.addView(it, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) }) }
        AlertDialog.Builder(this).setTitle("Edit retailer").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                val na = a.text.toString().trim(); val ng = g.text.toString().trim(); val nb = b.text.toString().trim()
                if (na.isEmpty() || ng.isEmpty() || nb.isEmpty()) { Toast.makeText(this, "All fields are required.", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                if (rows.any { it !== item && it.account.equals(na, true) }) { Toast.makeText(this, "Account number already exists.", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                val index = rows.indexOf(item)
                if (index >= 0) rows[index] = Retailer(na, ng, nb)
                saveData(); renderRecords()
            }.show()
    }

    private fun deleteRecord(item: Retailer) {
        AlertDialog.Builder(this).setTitle("Delete retailer?")
            .setMessage("Delete ${item.business} (${item.account})?")
            .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                rows.remove(item); saveData(); renderRecords()
            }.show()
    }

    private fun saveData() {
        val arr = JSONArray()
        rows.forEach { arr.put(JSONObject().put("account", it.account).put("agent", it.agent).put("business", it.business)) }
        prefs.edit().putString("records", arr.toString()).apply()
    }

    private fun loadData() {
        rows.clear()
        val arr = try { JSONArray(prefs.getString("records", "[]")) } catch (_: Exception) { JSONArray() }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            rows.add(Retailer(o.optString("account"), o.optString("agent"), o.optString("business")))
        }
    }

    private fun chooseFile(action: String) {
        pendingAction = action
        val intent = when (action) {
            "restore" -> Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json" }
            "excel" -> Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; putExtra(Intent.EXTRA_TITLE, "NSPF001_Retailers.xlsx") }
            "pdf" -> Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/pdf"; putExtra(Intent.EXTRA_TITLE, "NSPF001_Retailers.pdf") }
            else -> Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "NSPF001_Backup.json") }
        }
        startActivityForResult(intent, 101)
    }

    @Deprecated("Use Activity Result APIs")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 101 || resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            when (pendingAction) {
                "restore" -> {
                    val raw = contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                    val arr = JSONObject(raw).getJSONArray("records")
                    rows.clear()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        rows.add(Retailer(o.getString("account"), o.getString("agent"), o.getString("business")))
                    }
                    saveData(); renderRecords()
                    Toast.makeText(this, "Backup restored.", Toast.LENGTH_LONG).show()
                }
                "backup" -> contentResolver.openOutputStream(uri)!!.use { it.write(backupJson().toByteArray(Charsets.UTF_8)) }
                "excel" -> contentResolver.openOutputStream(uri)!!.use { writeXlsx(it) }
                "pdf" -> contentResolver.openOutputStream(uri)!!.use { writePdf(it) }
            }
            if (pendingAction != "restore") Toast.makeText(this, "File exported successfully.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not process file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun backupJson() = JSONObject().put("franchise", "NSPF001").put("records", JSONArray().apply {
        rows.forEach { put(JSONObject().put("account", it.account).put("agent", it.agent).put("business", it.business)) }
    }).toString(2)

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    private fun writeXlsx(out: OutputStream) {
        val zip = ZipOutputStream(out)
        fun entry(name: String, body: String) { zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
        entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
        entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Retailers" sheetId="1" r:id="rId1"/></sheets></workbook>""")
        entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
        val all = mutableListOf(listOf("Franchise", "Retailer Account Number", "Agent ID", "Business Name"))
        rows.forEach { all.add(listOf("NSPF001", it.account, it.agent, it.business)) }
        val sheet = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        all.forEachIndexed { ri, cells ->
            sheet.append("<row r=\"${ri + 1}\">")
            cells.forEachIndexed { ci, value ->
                val col = ('A'.code + ci).toChar()
                sheet.append("<c r=\"$col${ri + 1}\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xml(value)}</t></is></c>")
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")
        entry("xl/worksheets/sheet1.xml", sheet.toString())
        zip.finish(); zip.flush()
    }

    private fun writePdf(out: OutputStream) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val paint = android.graphics.Paint().apply { color = navy; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val normal = android.graphics.Paint().apply { color = Color.DKGRAY; textSize = 10f }
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 48f
        fun startNewPage() {
            pdf.finishPage(page); pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas; y = 48f
            canvas.drawText("NSPF001 Retailer Report (continued)", 36f, y, paint); y += 30f
        }
        canvas.drawText("NSPF001 Retailer Report", 36f, y, paint); y += 24f
        normal.textSize = 11f
        canvas.drawText("Total retailers: ${rows.size}", 36f, y, normal); y += 28f
        paint.textSize = 10f
        canvas.drawText("Business Name", 36f, y, paint)
        canvas.drawText("Account Number", 230f, y, paint)
        canvas.drawText("Agent ID", 430f, y, paint)
        y += 12f
        canvas.drawLine(36f, y, 559f, y, normal); y += 18f
        rows.forEach { r ->
            if (y > 790f) startNewPage()
            normal.textSize = 9f
            canvas.drawText(r.business.take(30), 36f, y, normal)
            canvas.drawText(r.account.take(28), 230f, y, normal)
            canvas.drawText(r.agent.take(18), 430f, y, normal)
            y += 20f
        }
        pdf.finishPage(page)
        pdf.writeTo(out); pdf.close()
    }

    private fun confirmClear() {
        val input = EditText(this).apply { hint = "Type DELETE ALL to confirm"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Clear all application data")
            .setMessage("This permanently deletes every retailer record stored on this phone. Export a backup first if needed.")
            .setView(input).setNegativeButton("Cancel", null).setPositiveButton("Delete everything") { _, _ ->
                if (input.text.toString().trim() == "DELETE ALL") {
                    rows.clear(); prefs.edit().clear().apply(); renderRecords()
                    Toast.makeText(this, "All app data cleared.", Toast.LENGTH_LONG).show()
                } else Toast.makeText(this, "Confirmation text did not match. Nothing was deleted.", Toast.LENGTH_LONG).show()
            }.show()
    }
}
