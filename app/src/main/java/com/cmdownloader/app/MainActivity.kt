package com.cmdownloader.app

import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.graphics.Typeface
import android.provider.MediaStore
import android.text.InputType
import android.view.View
import android.widget.*
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.ffmpeg.FFmpeg
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val cancellation = AtomicBoolean(false)
    @Volatile private var runningId: String? = null
    private lateinit var link: EditText
    private lateinit var format: Spinner
    private lateinit var quality: Spinner
    private lateinit var download: Button
    private lateinit var cancel: Button
    private lateinit var update: Button
    private lateinit var status: TextView
    private lateinit var detail: TextView
    private lateinit var progress: ProgressBar
    private val accent = Color.parseColor("#45D6AB")
    private val white = Color.parseColor("#E7EEF4")
    private val muted = Color.parseColor("#A6B8C5")
    private val panel = Color.parseColor("#243440")
    private var initialized = false

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 14f, color: Int = white) =
        TextView(this).apply { text = value; textSize = size; setTextColor(color) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            setBackgroundColor(Color.parseColor("#101820"))
        }
        fun add(view: View, top: Int = 8) {
            body.addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
        }
        add(text("CM DOWNLOADER", 30f, accent).apply { setTypeface(null, Typeface.BOLD) }, 0)
        add(text("Vídeos e áudio • Android • v1.1", 15f, muted))
        add(text("LINK DO VÍDEO", 12f, muted), 28)
        link = EditText(this).apply {
            hint = "https://..."
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setTextColor(white)
            setHintTextColor(muted)
        }
        add(link)
        add(Button(this).apply {
            text = "Colar link"
            setOnClickListener {
                val cb = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cb.primaryClip
                if (clip != null && clip.itemCount > 0) link.setText(clip.getItemAt(0).coerceToText(this@MainActivity))
            }
        })
        add(text("FORMATO", 12f, muted), 20)
        format = spinner(arrayOf("MP4 — Vídeo", "MP3 — Áudio"))
        add(format)
        add(text("QUALIDADE MÁXIMA", 12f, muted), 14)
        quality = spinner(arrayOf("Melhor disponível", "1080p", "720p", "480p", "360p"))
        quality.setSelection(2)
        add(quality)
        format.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                quality.isEnabled = position == 0 && runningId == null
            }
        }
        add(text("DESTINO", 12f, muted), 20)
        add(text("Downloads/CM Downloader", 16f))
        download = Button(this).apply {
            text = "BAIXAR AGORA"
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent))
            setTextColor(Color.parseColor("#101820"))
            setOnClickListener { startDownload() }
        }
        add(download, 22)
        cancel = Button(this).apply {
            text = "Cancelar"
            isEnabled = false
            setOnClickListener { requestCancellation() }
        }
        add(cancel)
        update = Button(this).apply {
            text = "Atualizar motor de download"
            setOnClickListener { manualUpdate() }
        }
        add(update)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        add(progress, 16)
        status = text("Pronto para baixar.", 16f)
        add(status)
        detail = text("", 12f, muted).apply { setTextIsSelectable(true) }
        add(detail)
        add(text("Use apenas links autorizados, sem DRM. Plataformas de filmes e séries são excluídas.", 12f, muted), 24)
        scroll.addView(body)
        setContentView(scroll)
        acceptIntent(intent)
    }

    private fun spinner(items: Array<String>) = Spinner(this).apply {
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        setPadding(dp(8), dp(8), dp(8), dp(8))
        setBackgroundColor(panel)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        acceptIntent(intent)
    }
    private fun acceptIntent(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND && runningId == null) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { incoming ->
                val url = Regex("https://[^\\s]+").find(incoming)?.value
                link.setText(url ?: incoming.trim())
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        download.isEnabled = !busy
        update.isEnabled = !busy
        cancel.isEnabled = busy
        link.isEnabled = !busy
        format.isEnabled = !busy
        quality.isEnabled = !busy && format.selectedItemPosition == 0
    }

    private fun requestCancellation() {
        val id = runningId ?: return
        cancellation.set(true)
        cancel.isEnabled = false
        status.text = "Cancelando…"
        Thread { runCatching { YoutubeDL.getInstance().destroyProcessById(id) } }.start()
    }

    private fun ensureInitialized() {
        if (!initialized) {
            YoutubeDL.getInstance().init(applicationContext)
            FFmpeg.getInstance().init(applicationContext)
            initialized = true
        }
    }

    // Called only on the single worker thread, never while a download is executing.
    private fun updateEngine(force: Boolean): String? {
        val prefs = getSharedPreferences("engine", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_success", 0L)
        if (!force && now >= last && now - last < 24L * 60 * 60 * 1000) return null
        val result = YoutubeDL.getInstance().updateYoutubeDL(
            applicationContext, YoutubeDL.UpdateChannel.STABLE
        )
        prefs.edit().putLong("last_success", now).apply()
        return result.toString()
    }

    private fun manualUpdate() {
        if (runningId != null || !download.isEnabled) return
        setBusy(true)
        cancel.isEnabled = false
        progress.progress = 0
        status.text = "Atualizando motor de download…"
        detail.text = ""
        worker.execute {
            try {
                ensureInitialized()
                val result = updateEngine(true)
                runOnUiThread {
                    status.text = "Verificação de atualização concluída."
                    detail.text = result.orEmpty()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Não foi possível atualizar o motor."
                    detail.text = (e.message ?: e.javaClass.simpleName).takeLast(12000)
                }
            } finally {
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private fun isYoutube(raw: String): Boolean {
        val host = Uri.parse(raw).host?.lowercase(java.util.Locale.ROOT)?.trimEnd('.') ?: return false
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
    }

    private fun normalizeYoutube(raw: String): String {
        if (!isYoutube(raw)) return raw
        val uri = Uri.parse(raw)
        val host = uri.host?.lowercase(java.util.Locale.ROOT)?.trimEnd('.')
        val parts = uri.pathSegments
        val id = when {
            host == "youtu.be" && parts.size == 1 -> parts[0]
            uri.path == "/watch" -> uri.getQueryParameter("v")
            parts.size == 2 && parts[0] in listOf("shorts", "live") -> parts[1]
            else -> null
        }
        return if (id != null && Regex("[A-Za-z0-9_-]{11}").matches(id))
            "https://www.youtube.com/watch?v=$id" else raw
    }

    private fun startDownload() {
        if (runningId != null) return
        val raw = link.text.toString().trim()
        LinkPolicy.error(raw)?.let { status.text = it; return }
        val url = normalizeYoutube(raw)
        LinkPolicy.error(url)?.let { status.text = it; return }
        link.setText(url)
        val audio = format.selectedItemPosition == 1
        val height = arrayOf("", "1080", "720", "480", "360")[quality.selectedItemPosition.coerceIn(0, 4)]
        val id = UUID.randomUUID().toString()
        runningId = id
        cancellation.set(false)
        setBusy(true)
        progress.progress = 0
        status.text = "Preparando componentes…"
        detail.text = ""
        worker.execute {
            val folder = File(cacheDir, "jobs/$id")
            var saved = 0
            var updateWarning: String? = null
            try {
                check(folder.mkdirs()) { "Não foi possível criar a pasta temporária." }
                ensureInitialized()
                check(!cancellation.get()) { "Cancelado." }
                if (isYoutube(url)) {
                    runOnUiThread { status.text = "Verificando atualização do yt-dlp…" }
                    try {
                        updateEngine(false)
                    } catch (e: Exception) {
                        updateWarning = "Falha ao atualizar: " + (e.message ?: e.javaClass.simpleName)
                    }
                }
                check(!cancellation.get()) { "Cancelado." }
                val request = YoutubeDLRequest(url)
                request.addOption("--ignore-config")
                request.addOption("--no-playlist")
                request.addOption("--playlist-items", "1")
                request.addOption("--restrict-filenames")
                request.addOption("--no-mtime")
                request.addOption("--newline")
                request.addOption("-o", File(folder, "%(title).100s-%(id)s.%(ext)s").absolutePath)
                if (audio) {
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                    request.addOption("--audio-quality", "0")
                } else {
                    val cap = if (height.isEmpty()) "" else "[height<=$height]"
                    request.addOption("-f", "bv*[ext=mp4]$cap+ba[ext=m4a]/b[ext=mp4]$cap")
                    request.addOption("--merge-output-format", "mp4")
                }
                runOnUiThread { status.text = "Baixando…" }
                YoutubeDL.getInstance().execute(request, id) { percent, _, line ->
                    if (cancellation.get()) {
                        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
                    }
                    runOnUiThread {
                        if (runningId == id && !cancellation.get()) {
                            if (percent >= 0) progress.progress = percent.toInt().coerceIn(0, 99)
                            detail.text = line.takeLast(600)
                        }
                    }
                }
                check(!cancellation.get()) { "Cancelado." }
                val extension = if (audio) "mp3" else "mp4"
                val outputs = folder.listFiles().orEmpty().filter {
                    it.isFile && it.extension.equals(extension, ignoreCase = true) && it.length() > 0
                }
                check(outputs.isNotEmpty()) { "Nenhum arquivo final encontrado." }
                runOnUiThread { status.text = "Salvando em Downloads…" }
                outputs.forEach {
                    check(!cancellation.get()) { "Cancelado." }
                    saveToDownloads(it, audio)
                    saved++
                }
                runOnUiThread {
                    progress.progress = 100
                    status.text = "Concluído! $saved arquivo(s) em Downloads/CM Downloader."
                    detail.text = ""
                }
            } catch (e: Exception) {
                runOnUiThread {
                    val message = e.message ?: e.javaClass.simpleName
                    status.text = when {
                        cancellation.get() -> "Cancelado."
                        isYoutube(url) && (message.contains("HTTP Error 400", true) ||
                            message.contains("Precondition check failed", true)) ->
                            "YouTube recusou a solicitação (HTTP 400)."
                        else -> "Não foi possível baixar."
                    }
                    detail.text = if (cancellation.get()) "$saved arquivo(s) já salvo(s)." else
                        listOfNotNull(
                            updateWarning,
                            message.takeLast(12000),
                            "Se o erro persistir, copie esta mensagem e verifique a compatibilidade do vídeo e do motor."
                        ).joinToString("\n\n")
                }
            } finally {
                folder.deleteRecursively()
                runOnUiThread {
                    runningId = null
                    setBusy(false)
                }
            }
        }
    }

    private fun saveToDownloads(file: File, audio: Boolean) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, if (audio) "audio/mpeg" else "video/mp4")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/CM Downloader")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Não foi possível criar o arquivo em Downloads.")
        try {
            val output = contentResolver.openOutputStream(uri) ?: error("Não foi possível gravar o arquivo.")
            output.use { target ->
                file.inputStream().use { source ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        check(!cancellation.get()) { "Cancelado." }
                        val count = source.read(buffer)
                        if (count < 0) break
                        target.write(buffer, 0, count)
                    }
                }
            }
            check(!cancellation.get()) { "Cancelado." }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            check(contentResolver.update(uri, done, null, null) > 0) { "Falha ao publicar arquivo." }
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            throw e
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            cancellation.set(true)
            runningId?.let { id ->
                Thread { runCatching { YoutubeDL.getInstance().destroyProcessById(id) } }.start()
            }
            worker.shutdown()
        }
        super.onDestroy()
    }
}
