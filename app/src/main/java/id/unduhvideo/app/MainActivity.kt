package id.unduhvideo.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    private val vm: DownloadViewModel by viewModels()

    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        handleShare(intent)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                MainScreen(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Link yang dibagikan dari aplikasi YouTube/TikTok/FB/IG langsung diisi ke kolom. */
    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                vm.url = extractUrl(text) ?: text
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: DownloadViewModel) {
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val engineReady by App.engineReady.collectAsState()
    val engineError by App.engineError.collectAsState()
    val platform = detectPlatform(vm.url)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Unduh Video", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = vm::updateEngine, enabled = !vm.busy && engineReady) {
                        Text("Update yt-dlp")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "YouTube • Facebook Reels • TikTok • Instagram • dan situs lain",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = vm.url,
                onValueChange = { vm.url = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Link video") },
                placeholder = { Text("https://…") },
                singleLine = true,
                enabled = !vm.busy,
                leadingIcon = { Icon(Icons.Default.Link, null) },
                trailingIcon = {
                    if (vm.url.isEmpty()) {
                        IconButton(onClick = {
                            clipboard.getText()?.text?.let { vm.url = extractUrl(it) ?: it }
                        }) { Icon(Icons.Default.ContentPaste, "Tempel") }
                    } else {
                        IconButton(onClick = { vm.url = "" }, enabled = !vm.busy) {
                            Icon(Icons.Default.Clear, "Hapus")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.download() })
            )

            if (platform != Platform.KOSONG) {
                AssistChip(onClick = {}, label = { Text("Terdeteksi: ${platform.label}") })
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !vm.audioOnly,
                    onClick = { vm.audioOnly = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    enabled = !vm.busy,
                    icon = { Icon(Icons.Default.Movie, null) }
                ) { Text("Video MP4") }
                SegmentedButton(
                    selected = vm.audioOnly,
                    onClick = { vm.audioOnly = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    enabled = !vm.busy,
                    icon = { Icon(Icons.Default.MusicNote, null) }
                ) { Text("Audio MP3") }
            }

            if (vm.busy) {
                OutlinedButton(onClick = vm::cancel, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Default.Close, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Batalkan")
                }
                if (vm.progress > 0f) {
                    LinearProgressIndicator(progress = { vm.progress }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            } else {
                Button(
                    onClick = { focus.clearFocus(); vm.download() },
                    enabled = engineReady && vm.url.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Default.Download, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (engineReady) "Unduh" else "Menyiapkan mesin…")
                }
            }

            Text(
                engineError ?: vm.status,
                color = if (vm.isError || engineError != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium
            )

            if (vm.results.isNotEmpty()) {
                HorizontalDivider()
                Text("Tersimpan di Download/${DownloadViewModel.FOLDER}", fontWeight = FontWeight.SemiBold)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(vm.results) { name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Text(
                "Tip: dari aplikasi YouTube/TikTok/FB/IG tekan Bagikan → Unduh Video.\n" +
                    "Unduh hanya konten milik sendiri atau yang diizinkan pemiliknya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
    }
}
