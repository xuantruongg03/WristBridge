package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.content.Intent
import android.net.Uri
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
    private val model by viewModels<BridgeModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                model.refresh()
            }
            BridgeScreen(
                state = state,
                choose = model::choose,
                probe = model::probe,
                cancel = model::cancel,
                refresh = model::refresh,
                permission = {
                    if (Build.VERSION.SDK_INT >= 31) {
                        request.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                },
                openSettings = {
                    val intent = if (state.devices?.access == Access.NEED_PERMISSION) {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                    } else Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                    if (intent.resolveActivity(packageManager) != null) startActivity(intent)
                    else startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.cancel()
        super.onStop()
    }
}
