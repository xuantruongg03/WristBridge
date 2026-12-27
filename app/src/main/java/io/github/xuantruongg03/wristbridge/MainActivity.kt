package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val journeyRequest = androidx.compose.runtime.mutableIntStateOf(0)
    private val model by viewModels<BridgeModel>()
    private val client by viewModels<WristKitClient>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == OPEN_JOURNEY) journeyRequest.intValue++
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                model.refresh()
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), model::selectRpk)
            val zip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), model::selectZip)
            BridgeScreen(
                journeyRequest = journeyRequest.intValue,
                client = client,
                pickZip = {
                    if (model.beginZip()) {
                        zip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                    }
                },
                dismissZip = model::dismissZip,
                pickFile = {
                    if (model.beginRpk()) {
                        try {
                            picker.launch(arrayOf("*/*"))
                        } catch (_: ActivityNotFoundException) {
                            model.selectRpk(null)
                            android.widget.Toast.makeText(this, "Không mở được trình chọn tệp.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                acceptFace = model::acceptFace,
                installKit = { id -> client.stop(); model.installKit(id) },
                reload = model::reloadApps,
                install = { file, id, first -> client.stop(); model.install(file, id, first) },
                state = state,
                choose = model::choose,
                probe = { client.stop(); model.probe() },
                configure = model::configure,
                cancel = model::cancel,
                saveKey = model::saveKey,
                deleteKey = model::deleteKey,
                refresh = model::refresh,
                permission = {
                    if (Build.VERSION.SDK_INT >= 31) {
                        request.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                    }
                },
                openSettings = {
                    val intent = if (state.devices?.access == Access.NEED_PERMISSION) {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
                    } else Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                    try {
                        startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_JOURNEY) journeyRequest.intValue++
    }

    override fun onResume() {
        super.onResume()
        model.visibility(true)
        model.refresh()
        (application as BridgeApp).reminders.resumeLink()
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.visibility(false)
        super.onStop()
    }
}
