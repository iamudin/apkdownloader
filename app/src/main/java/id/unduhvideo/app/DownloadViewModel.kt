package id.unduhvideo.app

import android.app.Application
import android.content.ContentValues
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

enum class Platform(val label: String) {
    YOUTUBE("YouTube"), FACEBOOK("Facebook"), TIKTOK("TikTok"),
    INSTAGRAM("Instagram"), LAINNYA("Situs lain"), KOSONG("")
}

fun detectPlatform(url: String): Platform {
    val u = url.lowercase()
    return when {
        u.isBlank() -> Platform.KOSONG
        "youtube.com" in u || "youtu.be" in u -> Platform.YOUTUBE
        "facebook.com" in u || "fb.watch" in u || "fb.com" in u -> Platform.FACEBOOK
        "tiktok.com" in u -> Platform.TIKTOK
        "instagram.com" in u -> Platform.INSTAGRAM
        else -> Platform.LAINNYA
    }
}

/** Ambil URL pertama dari teks (teks "Bagikan" sering berisi judul + link). */
fun extractUrl(text: String): String? =
    Regex("""https?://\S+""").find(text)?.value?.trimEnd('.', ',', ')', ']')

class DownloadViewModel(app: Application) : AndroidViewModel(app) {

    var url by mutableStateOf("")
    var audioOnly by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var status by mutableStateOf("Tempel link video lalu tekan Unduh")
    var isError by mutableStateOf(false)
    val results = mutableStateListOf<String>()

    private val ctx get() = getApplication<Application>()
    private val processId = "unduh-video"

    fun download() {
        val link = extractUrl(url) ?: url.trim()
        if (link.isBlank() || !link.startsWith("http")) {
            setStatus("Link belum valid. Contoh: https://youtu.be/xxxx", error = true)
            return
        }
        if (!App.engineReady.value) {
            setStatus("Mesin downloader masih disiapkan, tunggu sebentar…", error = true)
            return
        }

        busy = true
        progress = 0f
        setStatus("Menganalisis link ${detectPlatform(link).label}…")

        viewModelScope.launch(Dispatchers.IO) {
            val tmpDir = File(ctx.cacheDir, "unduhan").apply { deleteRecursively(); mkdirs() }
            try {
                val req = YoutubeDLRequest(link).apply {
                    addOption("-o", "${tmpDir.absolutePath}/%(title).70s [%(id)s].%(ext)s")
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    if (audioOnly) {
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                    } else {
                        // Utamakan MP4 (video+audio digabung ffmpeg) agar bisa diputar di galeri
                        addOption("-f", "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b")
                        addOption("--merge-output-format", "mp4")
                    }
                }

                YoutubeDL.getInstance().execute(req, processId) { p, eta, _ ->
                    if (p > 0f) {
                        progress = p / 100f
                        setStatus("Mengunduh ${p.toInt()}%" + if (eta > 0) " • sisa ±${eta} detik" else "")
                    }
                }

                setStatus("Menyimpan ke galeri…")
                val files = tmpDir.listFiles()?.filter { it.isFile && it.length() > 0 }.orEmpty()
                if (files.isEmpty()) error("File hasil unduhan tidak ditemukan")
                files.forEach { results.add(0, saveToDownloads(it)) }

                progress = 1f
                setStatus("Selesai! Tersimpan di folder Download/$FOLDER")
            } catch (e: YoutubeDL.CanceledException) {
                setStatus("Unduhan dibatalkan", error = true)
            } catch (e: Exception) {
                setStatus(friendlyError(e.message), error = true)
            } finally {
                tmpDir.deleteRecursively()
                busy = false
            }
        }
    }

    fun cancel() {
        YoutubeDL.getInstance().destroyProcessById(processId)
    }

    fun updateEngine() {
        busy = true
        setStatus("Memperbarui yt-dlp…")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = YoutubeDL.getInstance().updateYoutubeDL(ctx, YoutubeDL.UpdateChannel.STABLE)
                setStatus(
                    if (res == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) "yt-dlp sudah versi terbaru"
                    else "yt-dlp berhasil diperbarui"
                )
            } catch (e: Exception) {
                setStatus("Gagal update: ${e.message}", error = true)
            } finally {
                busy = false
            }
        }
    }

    private fun setStatus(msg: String, error: Boolean = false) {
        status = msg
        isError = error
    }

    private fun friendlyError(raw: String?): String {
        val m = raw.orEmpty()
        return when {
            "login" in m.lowercase() || "cookies" in m.lowercase() ->
                "Video ini butuh login (privat/terbatas). Coba video publik."
            "Unsupported URL" in m -> "Link tidak didukung."
            "Unable to resolve host" in m || "Failed to resolve" in m -> "Tidak ada koneksi internet."
            "Sign in to confirm" in m || "HTTP Error 403" in m ->
                "Diblokir sementara oleh server. Coba tombol 'Update yt-dlp' lalu ulangi."
            else -> "Gagal: " + m.lineSequence().lastOrNull { it.contains("ERROR") }.orEmpty()
                .ifBlank { m.take(200) }
        }
    }

    /** Pindahkan file dari cache ke Download/UnduhVideo agar tampil di galeri / file manager. */
    private fun saveToDownloads(file: File): String {
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Tidak bisa membuat file di folder Download")
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)
            dir.mkdirs()
            val dest = File(dir, file.name)
            file.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(ctx, arrayOf(dest.absolutePath), arrayOf(mime), null)
        }
        return file.name
    }

    companion object {
        const val FOLDER = "UnduhVideo"
    }
}
