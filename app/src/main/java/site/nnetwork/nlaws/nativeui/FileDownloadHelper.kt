package site.nnetwork.nlaws.nativeui

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.widget.Toast
import androidx.core.content.FileProvider
import site.nnetwork.nlaws.R
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

object FileDownloadHelper {
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun downloadHttpFile(
        context: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        onFallbackExternal: (Uri) -> Unit
    ) {
        try {
            val parsed = Uri.parse(url)
            val safeMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            val fileName = sanitizeFileName(URLUtil.guessFileName(url, contentDisposition, safeMime))
            val request = DownloadManager.Request(parsed)

            val cookies = CookieManager.getInstance().getCookie(url)
            if (!cookies.isNullOrEmpty()) {
                request.addRequestHeader("Cookie", cookies)
            }
            if (userAgent.isNotBlank()) {
                request.addRequestHeader("User-Agent", userAgent)
            }
            request.setMimeType(safeMime)
            request.setTitle(fileName)
            request.setDescription("NLaws — Đang tải xuống")
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, context.getString(R.string.download_started), Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            onFallbackExternal(Uri.parse(url))
        }
    }

    /**
     * Lưu tệp xuất từ client (blob:/data: base64 — VD: Hợp đồng DOCX, PDF từ Soạn thảo AI)
     * vào thư mục Downloads và mở trực tiếp bằng ứng dụng xem PDF/Word trên máy.
     */
    fun saveBase64AndOpen(
        context: Context,
        base64Payload: String,
        rawFileName: String,
        rawMimeType: String?
    ) {
        val appContext = context.applicationContext
        ioExecutor.execute {
            try {
                val cleanedBase64 = base64Payload.substringAfter("base64,", base64Payload).trim()
                val bytes = Base64.decode(cleanedBase64, Base64.DEFAULT)
                val safeName = sanitizeFileName(rawFileName.ifBlank { "nlaws-document.pdf" })
                val mime = resolveMimeType(safeName, rawMimeType)

                // 1. Lưu bản chính vào thư mục Downloads công khai
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/NLaws")
                    }
                    val resolver = appContext.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    if (!downloadsDir.exists()) downloadsDir.mkdirs()
                    val outFile = File(downloadsDir, safeName)
                    FileOutputStream(outFile).use { it.write(bytes) }
                }

                // 2. Tạo bản tạm trong cache để mở ngay qua FileProvider an toàn (PDF/DOCX)
                val cacheDir = File(appContext.cacheDir, "downloads")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val previewFile = File(cacheDir, safeName)
                FileOutputStream(previewFile).use { it.write(bytes) }

                val contentUri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    previewFile
                )

                mainHandler.post {
                    Toast.makeText(
                        context,
                        "${context.getString(R.string.download_saved)}: $safeName",
                        Toast.LENGTH_SHORT
                    ).show()
                    openDocumentUri(context, contentUri, mime)
                }
            } catch (_: Exception) {
                mainHandler.post {
                    Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openDocumentUri(context: Context, uri: Uri, mimeType: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Nếu máy chưa cài app đọc Word/PDF, người dùng vẫn đã có file trong Downloads
        }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_").trim()
        return cleaned.ifBlank { "nlaws-file" }.take(120)
    }

    private fun resolveMimeType(fileName: String, rawMime: String?): String {
        if (!rawMime.isNullOrBlank() && rawMime != "application/octet-stream") {
            return rawMime
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "csv" -> "text/csv"
            "txt" -> "text/plain"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }
}
