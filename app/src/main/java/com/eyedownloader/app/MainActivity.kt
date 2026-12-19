package com.eyedownloader.app

import android.app.DownloadManager
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class MainActivity : android.app.Activity() {
    private lateinit var manager: DownloadManager
    private lateinit var urlInput: EditText
    private lateinit var list: LinearLayout
    private lateinit var emptyLabel: TextView
    private val prefs by lazy { getSharedPreferences("eye_downloads", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val ids = mutableSetOf<Long>()

    private val refreshTask = object : Runnable {
        override fun run() {
            refreshDownloads()
            handler.postDelayed(this, 1200)
        }
    }

    private val completedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshDownloads()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        ids.addAll(prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() })
        buildUi()
        registerReceiver(completedReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        refreshDownloads()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshTask)
        try { unregisterReceiver(completedReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        handler.post(refreshTask)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshTask)
        super.onPause()
    }

    private fun buildUi() {
        val bg = Color.rgb(13, 20, 19)
        val panel = Color.rgb(25, 35, 33)
        val mint = Color.rgb(24, 183, 160)
        val white = Color.WHITE
        val muted = Color.rgb(158, 174, 169)

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(12))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.eye_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(panel, 14)
            clipToOutline = true
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(54), dp(54)))
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        titleBox.addView(label("EYE DOWNLOADER", 19f, white, true))
        titleBox.addView(label("Fast download manager", 12f, muted, false))
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        outer.addView(header)

        val section = label("Tambah unduhan", 16f, white, true)
        section.setPadding(0, dp(28), 0, dp(10))
        outer.addView(section)

        urlInput = EditText(this).apply {
            hint = "Tempel tautan HTTP atau HTTPS"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panel, 12)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        outer.addView(urlInput, LinearLayout.LayoutParams(-1, dp(52)))

        val addButton = Button(this).apply {
            text = "MULAI DOWNLOAD"
            setTextColor(Color.BLACK)
            textSize = 13f
            isAllCaps = false
            backgroundTintList = android.content.res.ColorStateList.valueOf(mint)
            setOnClickListener { startDownload() }
        }
        val buttonParams = LinearLayout.LayoutParams(-1, dp(50))
        buttonParams.topMargin = dp(10)
        outer.addView(addButton, buttonParams)

        val downloadsTitle = label("Unduhan", 17f, white, true)
        downloadsTitle.setPadding(0, dp(28), 0, dp(12))
        outer.addView(downloadsTitle)

        emptyLabel = label("Belum ada unduhan. Tambahkan tautan untuk memulai.", 13f, muted, false)
        emptyLabel.setPadding(dp(14), dp(18), dp(14), dp(18))
        emptyLabel.background = rounded(panel, 12)
        outer.addView(emptyLabel)

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
    }

    private fun startDownload() {
        val raw = urlInput.text.toString().trim()
        val uri = try { Uri.parse(raw) } catch (_: Exception) { null }
        if (uri == null || uri.scheme?.lowercase() !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            Toast.makeText(this, "Masukkan URL HTTP/HTTPS yang valid.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val request = DownloadManager.Request(uri)
                .setTitle(uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: "Eye Downloader file")
                .setDescription("Diunduh oleh Eye Downloader")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    safeFileName(uri.lastPathSegment ?: "download")
                )
            val id = manager.enqueue(request)
            ids.add(id)
            prefs.edit().putStringSet("ids", ids.map { it.toString() }.toSet()).apply()
            urlInput.text.clear()
            Toast.makeText(this, "Unduhan ditambahkan.", Toast.LENGTH_SHORT).show()
            refreshDownloads()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal memulai: ${e.localizedMessage ?: "kesalahan sistem"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun safeFileName(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").take(120).ifBlank { "download" }

    private fun refreshDownloads() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val found = ids.mapNotNull { id -> query(id) }
        emptyLabel.visibility = if (found.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        found.forEach { item -> list.addView(downloadCard(item)) }
    }

    private data class DownloadItem(
        val id: Long, val title: String, val status: Int, val downloaded: Long,
        val total: Long, val reason: Int
    )

    private fun query(id: Long): DownloadItem? {
        val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            fun long(column: String) = it.getLong(it.getColumnIndexOrThrow(column))
            fun string(column: String) = it.getString(it.getColumnIndexOrThrow(column)) ?: "File"
            return DownloadItem(
                id, string(DownloadManager.COLUMN_TITLE),
                long(DownloadManager.COLUMN_STATUS).toInt(),
                long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                long(DownloadManager.COLUMN_REASON).toInt()
            )
        }
    }

    private fun downloadCard(item: DownloadItem): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
            background = rounded(Color.rgb(25, 35, 33), 12)
        }
        val name = label(item.title, 14f, Color.WHITE, true)
        card.addView(name)
        val statusText = when (item.status) {
            DownloadManager.STATUS_PENDING -> "Menunggu"
            DownloadManager.STATUS_RUNNING -> "Mengunduh"
            DownloadManager.STATUS_PAUSED -> "Dijeda oleh sistem"
            DownloadManager.STATUS_SUCCESSFUL -> "Selesai"
            DownloadManager.STATUS_FAILED -> "Gagal (kode ${item.reason})"
            else -> "Status tidak diketahui"
        }
        val status = label(statusText, 12f, Color.rgb(158, 174, 169), false)
        val statusParams = LinearLayout.LayoutParams(-1, -2)
        statusParams.topMargin = dp(5)
        card.addView(status, statusParams)

        if (item.total > 0) {
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = ((item.downloaded.toDouble() / item.total) * 1000).toInt().coerceIn(0, 1000)
                progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(24, 183, 160))
            }
            val p = LinearLayout.LayoutParams(-1, dp(5))
            p.topMargin = dp(10)
            card.addView(progress, p)
            card.addView(label("${formatBytes(item.downloaded)} / ${formatBytes(item.total)}", 11f, Color.LTGRAY, false))
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        if (item.status == DownloadManager.STATUS_SUCCESSFUL) {
            val open = smallButton("BUKA") {
                try {
                    val fileUri = manager.getUriForDownloadedFile(item.id)
                    if (fileUri != null) {
                        val mime = contentResolver.getType(fileUri) ?: "*/*"
                        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(fileUri, mime)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    } else Toast.makeText(this@MainActivity, "File tidak ditemukan.", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Tidak ada aplikasi untuk membuka file ini.", Toast.LENGTH_SHORT).show()
                }
            }
            actions.addView(open)
        }
        actions.addView(smallButton("HAPUS") {
            manager.remove(item.id)
            ids.remove(item.id)
            prefs.edit().putStringSet("ids", ids.map { it.toString() }.toSet()).apply()
            refreshDownloads()
        })
        card.addView(actions)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(10)
        card.layoutParams = params
        return card
    }

    private fun smallButton(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 10f
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun rounded(color: Int, radius: Int) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "—"
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
