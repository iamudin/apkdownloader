package id.unduhvideo.app

import android.app.Application
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        // Inisialisasi yt-dlp + ffmpeg (pertama kali agak lama karena extract python)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                YoutubeDL.getInstance().init(this@App)
                FFmpeg.getInstance().init(this@App)
                engineReady.value = true
            } catch (e: Exception) {
                engineError.value = e.message ?: "Gagal menyiapkan mesin downloader"
            }
        }
    }

    companion object {
        val engineReady = MutableStateFlow(false)
        val engineError = MutableStateFlow<String?>(null)
    }
}
