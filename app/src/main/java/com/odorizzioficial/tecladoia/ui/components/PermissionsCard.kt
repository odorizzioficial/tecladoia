package com.odorizzioficial.tecladoia.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.service.AccessibilityStatus
import com.odorizzioficial.tecladoia.service.KeyboardOverlayService
import android.os.Build
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.odorizzioficial.tecladoia.shizuku.ShizukuManager
import com.odorizzioficial.tecladoia.shizuku.ShizukuState
import kotlinx.coroutines.launch

/**
 * Bloco de permissoes reutilizado na aba Assistente e no menu Ajustes >
 * Permissoes. Cada item mostra o estado real e um botao que resolve na hora:
 * microfone pelo dialogo do sistema, bateria e acessibilidade pelas telas do
 * Android. Nada e pedido em segundo plano.
 */
@Composable
fun PermissionsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun micGranted(): Boolean = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    fun batteryFree(): Boolean {
        val power = context.getSystemService(PowerManager::class.java) ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun enabledInSettings(): Boolean =
        runCatching { AccessibilityStatus.isEnabled(context) }.getOrDefault(false)

    // Antes do Android 13 notificacao nao pede permissao: a linha nem aparece.
    val asksNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun notificationsGranted(): Boolean = !asksNotifications ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    // Fotos e videos: o teclado oferece o print novo para colar (lê so a galeria, nada sai do aparelho).
    val mediaPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE
    fun mediaGranted(): Boolean = context.checkSelfPermission(mediaPermission) == PackageManager.PERMISSION_GRANTED
    var media by remember { mutableStateOf(mediaGranted()) }
    var notifications by remember { mutableStateOf(notificationsGranted()) }
    var mic by remember { mutableStateOf(micGranted()) }
    var enabledSetting by remember { mutableStateOf(enabledInSettings()) }
    var battery by remember { mutableStateOf(batteryFree()) }
    val accessibility by KeyboardOverlayService.connected.collectAsStateWithLifecycle()

    // Shizuku (opcional): ativa todas as permissoes de uma vez.
    val scope = rememberCoroutineScope()
    val shizuku = remember { ShizukuManager(context.applicationContext) }
    val shizukuState by shizuku.state.collectAsStateWithLifecycle()
    var shizukuBusy by remember { mutableStateOf(false) }
    var shizukuDone by remember { mutableStateOf(false) }
    DisposableEffect(shizuku) {
        runCatching { shizuku.register() }
        onDispose { runCatching { shizuku.unregister() } }
    }

    fun refreshAll() {
        media = mediaGranted()
        mic = micGranted()
        notifications = notificationsGranted()
        battery = batteryFree()
        enabledSetting = enabledInSettings()
    }

    fun grantAll() {
        if (shizukuBusy) return
        shizukuBusy = true
        scope.launch {
            val ok = runCatching { shizuku.grantEverything() }.getOrDefault(false)
            shizukuDone = ok
            kotlinx.coroutines.delay(600)
            refreshAll()
            shizukuBusy = false
        }
    }

    // Assim que o Shizuku fica pronto, concede tudo sozinho (uma vez por abertura da tela).
    LaunchedEffect(shizukuState) {
        if (shizukuState == ShizukuState.READY && !shizukuDone) grantAll()
    }

    // Voltando das telas do sistema, os estados sao relidos.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                media = mediaGranted()
                mic = micGranted()
                notifications = notificationsGranted()
                battery = batteryFree()
                enabledSetting = enabledInSettings()
                runCatching { shizuku.refresh() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> mic = granted }

    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        media = granted
        com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs.putBool(context, "shot_offer", granted)
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifications = granted }

    AppCard(modifier = modifier) {
        Column {
            PermissionRow(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.perm_shizuku),
                detail = stringResource(
                    when (shizukuState) {
                        ShizukuState.NOT_INSTALLED -> R.string.perm_shizuku_install
                        ShizukuState.NOT_RUNNING -> R.string.perm_shizuku_start
                        ShizukuState.PERMISSION_REQUIRED -> R.string.perm_shizuku_auth
                        ShizukuState.READY -> if (shizukuDone) R.string.perm_shizuku_done else R.string.perm_shizuku_ready
                    }
                ),
                granted = shizukuState == ShizukuState.READY && shizukuDone,
                actionLabel = stringResource(
                    when (shizukuState) {
                        ShizukuState.NOT_INSTALLED -> R.string.perm_shizuku_act_install
                        ShizukuState.NOT_RUNNING -> R.string.common_open
                        ShizukuState.PERMISSION_REQUIRED -> R.string.perm_shizuku_act_auth
                        ShizukuState.READY -> R.string.perm_shizuku_act_all
                    }
                ),
                onAction = {
                    when (shizukuState) {
                        ShizukuState.NOT_INSTALLED -> runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        ShizukuState.NOT_RUNNING -> {
                            val launch = shizuku.installedManagerPackage()
                                ?.let { context.packageManager.getLaunchIntentForPackage(it) }
                                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (launch != null) runCatching { context.startActivity(launch) }
                        }
                        ShizukuState.PERMISSION_REQUIRED -> shizuku.requestPermission()
                        ShizukuState.READY -> grantAll()
                    }
                }
            )
            RowDivider()
            PermissionRow(
                icon = Icons.Rounded.Accessibility,
                title = stringResource(R.string.perm_accessibility),
                // Ligado nos Ajustes mas sem conexao: o Android parou o servico
                // (comum em Xiaomi e Oppo) e so volta desligando e ligando.
                detail = stringResource(
                    if (!accessibility && enabledSetting) {
                        R.string.perm_accessibility_stalled
                    } else {
                        R.string.perm_accessibility_sub
                    }
                ),
                granted = accessibility,
                actionLabel = stringResource(if (accessibility) R.string.common_open else R.string.common_activate),
                onAction = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            )
            RowDivider()
            PermissionRow(
                icon = Icons.Rounded.Mic,
                title = stringResource(R.string.perm_mic),
                detail = stringResource(R.string.perm_mic_sub),
                granted = mic,
                actionLabel = stringResource(if (mic) R.string.common_manage else R.string.common_allow),
                onAction = {
                    if (mic) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )
            RowDivider()
            PermissionRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.perm_photos),
                detail = stringResource(R.string.perm_photos_sub),
                granted = media,
                actionLabel = stringResource(if (media) R.string.common_manage else R.string.common_allow),
                onAction = {
                    if (media) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } else {
                        mediaLauncher.launch(mediaPermission)
                    }
                }
            )
            RowDivider()
            if (asksNotifications) {
                PermissionRow(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.perm_notifications),
                    detail = stringResource(R.string.perm_notifications_sub),
                    granted = notifications,
                    actionLabel = stringResource(
                        if (notifications) R.string.common_manage else R.string.common_allow
                    ),
                    onAction = {
                        if (notifications) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        } else {
                            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                RowDivider()
            }
            PermissionRow(
                icon = Icons.Rounded.BatteryAlert,
                title = stringResource(R.string.perm_battery),
                detail = stringResource(R.string.perm_battery_sub),
                granted = battery,
                actionLabel = stringResource(if (battery) R.string.common_manage else R.string.common_release),
                onAction = {
                    val direct = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(direct) }
                        .onFailure { context.startActivity(fallback) }
                }
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = stringResource(if (granted) R.string.perm_granted else R.string.perm_pending),
                    tint = if (granted) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        PillChip(
            text = actionLabel,
            onClick = onAction,
            selected = !granted
        )
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
    )
}
