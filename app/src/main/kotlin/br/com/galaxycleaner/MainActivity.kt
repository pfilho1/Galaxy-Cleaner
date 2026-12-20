package br.com.galaxycleaner

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import br.com.galaxycleaner.core.*
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future

class MainActivity : Activity() {
    private val ink = Color.rgb(239, 246, 248)
    private val muted = Color.rgb(174, 192, 201)
    private val mint = Color.rgb(143, 229, 203)
    private val panel = Color.rgb(26, 43, 53)
    private val cleaner by lazy { Cleaner(Environment.getExternalStorageDirectory()) }
    private val worker = Executors.newSingleThreadExecutor()
    private val previews = Executors.newSingleThreadExecutor()
    private var task: Future<*>? = null
    private var generation = 0
    private var busy = false
    private var deleting = false
    private var all = emptyList<Candidate>()
    private var visible = emptyList<Candidate>()
    private val selected = linkedSetOf<String>()
    private var days = 30
    private var category: Category? = null
    private var warnings = emptyList<String>()
    private lateinit var root: LinearLayout
    private lateinit var hero: LinearLayout
    private lateinit var amount: TextView
    private lateinit var count: TextView
    private lateinit var status: TextView
    private lateinit var permission: Button
    private lateinit var scan: Button
    private lateinit var erase: Button
    private lateinit var selection: TextView
    private lateinit var ages: Spinner
    private lateinit var categories: Spinner
    private lateinit var list: ListView
    private val rows = FileRows()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        days = state?.getInt("days", 30) ?: 30
        category = state?.getInt("category", -1)?.takeIf { it >= 0 }?.let { Category.entries.getOrNull(it) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(16, 27, 34))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            view.setPadding(dp(18) + bars.left, dp(8) + bars.top, dp(18) + bars.right, dp(8) + bars.bottom)
            insets
        }
        setContentView(root)
        root.requestApplyInsets()
        val heading = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("Galaxy Cleaner", 25, ink, true), LinearLayout.LayoutParams(0, dp(46), 1f))
        heading.addView(label("LOCAL", 11, mint, true).apply { setPadding(dp(12), dp(7), dp(12), dp(7)); background = rounded(panel) })
        root.addView(heading)
        hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel)
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        hero.addView(label("ARQUIVOS PARA REVISAR", 11, mint, true))
        amount = label("—", 31, ink, true)
        count = label("Faça uma análise para começar", 12, muted)
        hero.addView(amount)
        hero.addView(count)
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        permission = button("Permitir acesso aos arquivos") { requestAccess() }
        root.addView(permission, LinearLayout.LayoutParams(-1, dp(48)))
        val filters = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        ages = spinner(listOf("Mais de 30 dias", "Mais de 90 dias", "Mais de 180 dias", "Todas as datas"))
        categories = spinner(listOf("Todas as categorias") + Category.entries.map { it.label })
        filters.addView(ages, LinearLayout.LayoutParams(0, dp(48), 1f))
        filters.addView(categories, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(filters)
        ages.setSelection(listOf(30, 90, 180, 0).indexOf(days).coerceAtLeast(0))
        categories.setSelection(category?.ordinal?.plus(1) ?: 0)
        ages.onItemSelectedListener = onSelected { index ->
            val next = listOf(30, 90, 180, 0)[index]
            if (next != days) { days = next; selected.clear(); applyFilter() }
        }
        categories.onItemSelectedListener = onSelected { index ->
            val next = Category.entries.getOrNull(index - 1)
            if (next != category) { category = next; selected.clear(); applyFilter() }
        }
        scan = button("Analisar WhatsApp e Downloads") { if (busy && !deleting) cancelScan() else analyze() }
        root.addView(scan, LinearLayout.LayoutParams(-1, dp(48)))
        status = label("Você escolhe o que apagar. Nada é selecionado automaticamente.", 12, muted).apply {
            setPadding(dp(2), dp(6), dp(2), dp(6))
            setOnClickListener { if (warnings.isNotEmpty()) message("Detalhes da análise", warnings.joinToString("\n\n")) }
        }
        root.addView(status)
        val frame = FrameLayout(this)
        list = ListView(this).apply {
            adapter = rows
            divider = android.graphics.drawable.ColorDrawable(Color.rgb(41, 60, 70))
            dividerHeight = dp(1)
        }
        val empty = label("Os arquivos encontrados aparecerão aqui.\n\nSomente WhatsApp e Downloads.\nBackups ficam protegidos.", 15, muted).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        frame.addView(list, FrameLayout.LayoutParams(-1, -1))
        frame.addView(empty, FrameLayout.LayoutParams(-1, -1))
        list.emptyView = empty
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        selection = label("Nenhum arquivo selecionado", 13, muted).apply { setPadding(0, dp(8), 0, dp(4)) }
        root.addView(selection)
        erase = button("Revisar exclusão", danger = true) { confirmDeletion() }
        root.addView(erase, LinearLayout.LayoutParams(-1, dp(50)))
        root.addView(button("Fotos, documentos, backups e outras pastas") {
            if (!busy && Environment.isExternalStorageManager()) startActivity(Intent(this, StorageActivity::class.java))
            else if (!busy) requestAccess()
        }, LinearLayout.LayoutParams(-1, dp(48)))
        compactLayout()
        updateControls()
    }

    override fun onResume() {
        super.onResume()
        if (::permission.isInitialized) {
            if (!Environment.isExternalStorageManager()) { selected.clear(); all = emptyList(); applyFilter() }
            updateControls()
        }
    }
    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("days", days)
        out.putInt("category", category?.ordinal ?: -1)
        super.onSaveInstanceState(out)
    }
    override fun onConfigurationChanged(config: Configuration) { super.onConfigurationChanged(config); compactLayout() }
    private fun compactLayout() { hero.visibility = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) View.GONE else View.VISIBLE }
    override fun onDestroy() { generation++; worker.shutdownNow(); previews.shutdownNow(); super.onDestroy() }

    private fun requestAccess() {
        message("Acesso aos arquivos", "Para localizar mídias do WhatsApp e arquivos em Downloads, ative “Permitir acesso para gerenciar todos os arquivos” para o Galaxy Cleaner.\n\nO aplicativo usa apenas essas pastas. Nenhum arquivo é enviado pela internet.", "Abrir configurações") {
            try { startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))) }
            catch (_: ActivityNotFoundException) {
                try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                catch (_: ActivityNotFoundException) { message("Acesso indisponível", "Abra Configurações > Aplicativos > Acesso especial > Gerenciar todos os arquivos e procure Galaxy Cleaner.") }
            }
        }
    }
    private fun analyze() {
        if (!Environment.isExternalStorageManager()) { requestAccess(); return }
        busy = true
        selected.clear()
        all = emptyList()
        warnings = emptyList()
        applyFilter()
        status.text = "Analisando as pastas… Nenhum arquivo será apagado."
        updateControls()
        val ticket = ++generation
        task = worker.submit {
            try {
                val result = cleaner.scan()
                runOnUiThread {
                    if (ticket != generation || isDestroyed) return@runOnUiThread
                    busy = false
                    if (!Environment.isExternalStorageManager()) {
                        all = emptyList()
                        status.text = "O acesso foi removido. Permita o acesso e analise novamente."
                    } else {
                        all = result.files
                        warnings = result.warnings + if (result.truncated) listOf("Análise limitada a 50.000 arquivos. Outras pastas podem não ter sido analisadas.") else emptyList()
                        status.text = if (warnings.isEmpty()) "Análise concluída. Use Ver para conferir o conteúdo." else "Análise parcial: ${warnings.size} aviso(s). Toque aqui para ver."
                    }
                    applyFilter(); updateControls()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (ticket != generation || isDestroyed) return@runOnUiThread
                    busy = false
                    status.text = "Não foi possível concluir a análise. Verifique o acesso e tente novamente."
                    updateControls()
                }
            }
        }
    }
    private fun cancelScan() {
        generation++
        task?.cancel(true)
        busy = false
        status.text = "Análise cancelada. Nenhum arquivo foi apagado."
        updateControls()
    }
    private fun applyFilter() {
        visible = visibleFiles(all, days, category, System.currentTimeMillis())
        amount.text = size(visible.sumOf { it.size })
        count.text = "${visible.size} arquivo(s) no filtro atual · não significa lixo"
        rows.notifyDataSetChanged()
        updateSelection()
    }
    private fun updateSelection() {
        val files = visible.filter { it.path in selected }
        selection.text = if (files.isEmpty()) "Nenhum arquivo selecionado" else "${files.size} selecionado(s) · ${size(files.sumOf { it.size })}"
        if (::erase.isInitialized) erase.isEnabled = !busy && files.isNotEmpty() && Environment.isExternalStorageManager()
    }
    private fun updateControls() {
        val allowed = Environment.isExternalStorageManager()
        permission.visibility = if (allowed) View.GONE else View.VISIBLE
        permission.isEnabled = !busy
        scan.isEnabled = !deleting
        scan.text = when { deleting -> "Excluindo arquivos selecionados…"; busy -> "Cancelar análise"; else -> "Analisar WhatsApp e Downloads" }
        ages.isEnabled = !busy
        categories.isEnabled = !busy
        list.isEnabled = !busy
        rows.notifyDataSetChanged()
        updateSelection()
    }
    private fun confirmDeletion() {
        val snapshot = visible.filter { it.path in selected }.toList()
        if (snapshot.isEmpty() || busy) return
        val names = snapshot.take(6).joinToString("\n") { "• ${it.name}" }
        AlertDialog.Builder(this)
            .setTitle("Excluir ${snapshot.size} arquivo(s)?")
            .setMessage("${size(snapshot.sumOf { it.size })} selecionados\n\n$names${if (snapshot.size > 6) "\n… e mais ${snapshot.size - 6}" else ""}\n\nA exclusão é permanente, sem lixeira. Mídias apagadas podem deixar de abrir nas conversas do WhatsApp. A data é a última modificação, não o último uso.\n\nConfirme somente os arquivos que você revisou.")
            .setNegativeButton("Voltar à revisão", null)
            .setPositiveButton("Excluir permanentemente") { _, _ -> deleteReviewed(snapshot) }
            .show()
    }
    private fun deleteReviewed(snapshot: List<Candidate>) {
        busy = true; deleting = true; updateControls()
        task = worker.submit {
            val result = try {
                if (Environment.isExternalStorageManager()) cleaner.delete(snapshot, confirmed = true) else DeleteResult(emptyList(), snapshot)
            } catch (_: Exception) { DeleteResult(emptyList(), snapshot) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                busy = false; deleting = false
                val removed = result.deleted.map { it.path }.toSet()
                all = all.filterNot { it.path in removed }
                selected.clear(); applyFilter(); updateControls()
                status.text = "${result.deleted.size} excluído(s) · ${size(result.deleted.sumOf { it.size })} removidos."
                val failures = if (result.failed.isEmpty()) "" else "\n\n${result.failed.size} arquivo(s) não foram apagados por alteração, falta de acesso ou indisponibilidade. Analise novamente antes de tentar.\n\n" + result.failed.take(8).joinToString("\n") { it.name }
                message("Resultado da exclusão", "${result.deleted.size} arquivo(s) excluído(s).\n${size(result.deleted.sumOf { it.size })} em arquivos removidos.$failures")
            }
        }
    }
    private fun preview(item: Candidate) {
        val file = File(item.path)
        if (!Environment.isExternalStorageManager() || !cleaner.isAllowed(file)) {
            message("Arquivo indisponível", "O arquivo mudou de lugar ou o acesso foi removido. Faça uma nova análise."); return
        }
        val mime = PreviewProvider.mime(file)
        if (mime.startsWith("image/")) {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(8)) }
            val image = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = item.name }
            box.addView(image, LinearLayout.LayoutParams(-1, dp(280)))
            val info = label("Carregando prévia…", 13, muted)
            box.addView(info)
            val dialog = AlertDialog.Builder(this).setTitle(item.name).setView(box).setPositiveButton("Fechar", null).show()
            previews.submit {
                val bitmap = try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(item.path, bounds)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = 1
                        while (bounds.outWidth / inSampleSize > 1400 || bounds.outHeight / inSampleSize > 1400) inSampleSize *= 2
                    }
                    BitmapFactory.decodeFile(item.path, options)
                } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }
                runOnUiThread {
                    if (!isDestroyed && dialog.isShowing) {
                        image.setImageBitmap(bitmap)
                        info.text = "${size(item.size)} · ${date(item.modified)}\n${item.path}\n${if (bitmap == null) "Prévia indisponível." else "Prévia estática; animações podem não ser exibidas."}"
                    } else bitmap?.recycle()
                }
            }
        } else {
            val uri = Uri.Builder().scheme("content").authority("$packageName.preview").appendPath("file").appendQueryParameter("file", item.path).build()
            try {
                startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            } catch (_: ActivityNotFoundException) {
                message(item.name, "${size(item.size)} · ${date(item.modified)}\n\n${item.path}\n\nNão há aplicativo compatível para visualizar este tipo de arquivo.")
            } catch (_: SecurityException) { message("Não foi possível abrir", "Verifique o acesso aos arquivos e tente uma nova análise.") }
        }
    }

    private inner class FileRows : BaseAdapter() {
        override fun getCount() = visible.size
        override fun getItem(position: Int) = visible[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val row = recycled as? LinearLayout ?: LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
                addView(CheckBox(this@MainActivity), LinearLayout.LayoutParams(dp(44), dp(48)))
                val text = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label("", 15, ink, true).apply { maxLines = 2 })
                    addView(label("", 12, muted))
                    addView(label("", 11, mint))
                }
                addView(text, LinearLayout.LayoutParams(0, -2, 1f))
                addView(button("Ver") {}, LinearLayout.LayoutParams(dp(60), dp(44)))
            }
            val item = getItem(position)
            val check = row.getChildAt(0) as CheckBox
            val text = row.getChildAt(1) as LinearLayout
            val open = row.getChildAt(2) as Button
            (text.getChildAt(0) as TextView).text = item.name
            (text.getChildAt(1) as TextView).text = "${size(item.size)} · ${date(item.modified)}"
            (text.getChildAt(2) as TextView).text = item.category.label
            check.setOnCheckedChangeListener(null)
            check.isChecked = item.path in selected
            check.contentDescription = "Selecionar ${item.name}"
            check.isEnabled = !busy
            check.setOnCheckedChangeListener { _, checked ->
                if (checked) selected.add(item.path) else selected.remove(item.path)
                updateSelection()
            }
            text.setOnClickListener { if (!busy) check.isChecked = !check.isChecked }
            open.isEnabled = !busy
            open.contentDescription = "Ver ${item.name}"
            open.setOnClickListener { preview(item) }
            row.setOnLongClickListener { message(item.name, "${item.path}\n\n${size(item.size)} · ${date(item.modified)}"); true }
            return row
        }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
    private fun label(text: String, sp: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = sp.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun button(title: String, danger: Boolean = false, click: () -> Unit) = Button(this).apply {
        text = title; isAllCaps = false; textSize = 14f
        setTextColor(if (danger) Color.rgb(255, 213, 207) else mint)
        backgroundTintList = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf()), intArrayOf(if (danger) Color.rgb(76, 40, 43) else panel, Color.rgb(34, 44, 49)))
        setOnClickListener { click() }
    }
    private fun spinner(items: List<String>) = Spinner(this).apply {
        adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_item, items) {
            init { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View = super.getView(position, convertView, parent).apply { (this as TextView).setTextColor(ink); textSize = 12f }
        }
        contentDescription = items.first()
    }
    private fun onSelected(action: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = action(position)
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
    private fun size(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024; var index = 0
        while (value >= 1024 && index < units.lastIndex) { value /= 1024; index++ }
        return String.format(Locale.forLanguageTag("pt-BR"), "%.1f %s", value, units[index])
    }
    private fun date(value: Long): String = if (value <= 0) "data desconhecida" else DateFormat.getDateFormat(this).format(Date(value))
    private fun message(title: String, body: String, positive: String = "Entendi", action: (() -> Unit)? = null) {
        AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton(positive) { _, _ -> action?.invoke() }
            .apply { if (action != null) setNegativeButton("Agora não", null) }.show()
    }
}
