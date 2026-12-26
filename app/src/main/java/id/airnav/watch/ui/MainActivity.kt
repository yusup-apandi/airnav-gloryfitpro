package id.airnav.watch.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import id.airnav.watch.data.RelayState
import id.airnav.watch.data.SettingsStore
import id.airnav.watch.data.UiRelaySnapshot
import id.airnav.watch.model.ArrowStyle
import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.service.MapsNotificationListener
import id.airnav.watch.service.MediaBridge
import id.airnav.watch.service.NotificationRepublisher
import id.airnav.watch.ui.theme.AccentAmber
import id.airnav.watch.ui.theme.AccentEmerald
import id.airnav.watch.ui.theme.AccentRose
import id.airnav.watch.ui.theme.AccentSky
import id.airnav.watch.ui.theme.AirNavTheme
import id.airnav.watch.ui.theme.BgDeep
import id.airnav.watch.ui.theme.BorderSubtle
import id.airnav.watch.ui.theme.SurfaceCard
import id.airnav.watch.ui.theme.SurfaceElevated
import id.airnav.watch.ui.theme.TextPrimary
import id.airnav.watch.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsStore.init(this)
        NotificationRepublisher.ensureChannel(this)

        setContent {
            AirNavTheme {
                AirNavScreen()
            }
        }
    }
}

private const val GLORYFIT_PRO_PACKAGE = "com.yc.gloryfitpro"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AirNavScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by SettingsStore.settings.collectAsState()
    val snapshot by RelayState.snapshot.collectAsState()

    var hasPostPermission by remember { mutableStateOf(NotificationRepublisher.hasPostPermission(context)) }
    var hasListenerAccess by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var isBatteryUnrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var showLogs by remember { mutableStateOf(true) }

    val postPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPostPermission = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPostPermission = NotificationRepublisher.hasPostPermission(context)
                hasListenerAccess = isNotificationListenerEnabled(context)
                isBatteryUnrestricted = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allCoreReady = hasPostPermission && hasListenerAccess

    Scaffold(
        containerColor = BgDeep
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderCard(
                settings = settings,
                allReady = allCoreReady,
                snapshot = snapshot,
                onToggleEnabled = { enabled ->
                    SettingsStore.update(context) { it.copy(enabled = enabled) }
                    if (!enabled) MediaBridge.clear(context)
                }
            )

            WatchPreviewCard(
                settings = settings,
                snapshot = snapshot
            )

            QuickActionsRow(
                musicActive = snapshot.musicActive,
                onTestMusic = {
                    val (title, _) = MediaBridge.sendTestSample(context, settings.arrowStyle)
                    toast(context, "Mode Musik aktif: $title — buka menu Musik di jam!")
                },
                onSendTest = {
                    val sent = NotificationRepublisher.sendTestProbe(
                        context,
                        settings.arrowStyle,
                        settings.cancelPreviousNotification
                    )
                    if (sent != null) {
                        RelayState.onPublished(sent, "Tombol Kirim Tes")
                        toast(context, "Tes notif terkirim! Cek layar jam")
                    } else {
                        toast(context, "Izinkan notifikasi AirNav dulu ya")
                    }
                },
                onTestGlyphs = {
                    val sent = NotificationRepublisher.sendGlyphMatrixTest(
                        context,
                        settings.arrowStyle,
                        settings.cancelPreviousNotification
                    )
                    if (sent != null) {
                        RelayState.onPublished(sent, "Tombol Tes Panah")
                        toast(context, "Tes karakter panah terkirim ke jam")
                    } else {
                        toast(context, "Izinkan notifikasi AirNav dulu ya")
                    }
                },
                onClearAll = {
                    NotificationRepublisher.cancelAll(context)
                    MediaBridge.clear(context)
                    RelayState.log("STATUS", "Notifikasi & sesi musik dihentikan")
                    toast(context, "Notifikasi & mode musik dihentikan")
                }
            )

            SetupChecklistCard(
                hasPostPermission = hasPostPermission,
                hasListenerAccess = hasListenerAccess,
                isBatteryUnrestricted = isBatteryUnrestricted,
                onRequestPostPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        postPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onOpenListenerSettings = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                onRequestBatteryUnrestricted = {
                    openBatteryOptimizationSettings(context)
                },
                onOpenGloryFitPro = {
                    openGloryFitPro(context)
                }
            )

            SettingsCard(
                settings = settings,
                onUpdate = { transform ->
                    SettingsStore.update(context, transform)
                    if (!SettingsStore.settings.value.enabled || !SettingsStore.settings.value.musicModeEnabled) {
                        MediaBridge.clear(context)
                    }
                }
            )

            DiagnosticsCard(
                snapshot = snapshot,
                expanded = showLogs,
                onToggleExpand = { showLogs = !showLogs },
                onClearLogs = { RelayState.clearLogs() }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HeaderCard(
    settings: NavSettings,
    allReady: Boolean,
    snapshot: UiRelaySnapshot,
    onToggleEnabled: (Boolean) -> Unit
) {
    val (statusLabel, statusColor) = when {
        !settings.enabled -> "NONAKTIF" to TextSecondary
        !allReady -> "PERLU IZIN" to AccentAmber
        snapshot.navigationActive -> "NAVIGASI AKTIF" to AccentEmerald
        snapshot.listenerConnected -> "SIAP MENERIMA" to AccentSky
        else -> "MENUNGGU SERVICE" to AccentAmber
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(AccentSky.copy(alpha = 0.25f), AccentEmerald.copy(alpha = 0.18f))
                            )
                        )
                        .border(1.dp, AccentSky.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = null,
                        tint = AccentSky,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "AirNav",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Google Maps → GloryFitPro",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }

            Switch(
                checked = settings.enabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AccentSky,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceElevated
                )
            )
        }
    }
}

@Composable
private fun WatchPreviewCard(
    settings: NavSettings,
    snapshot: UiRelaySnapshot
) {
    val showMusic = settings.musicModeEnabled
    val arrow = Maneuver.TURN_RIGHT.glyphFor(settings.arrowStyle)
    val street = if (settings.stripJalanPrefix) "Sudirman" else "Jl. Sudirman"

    val previewTitle = when {
        showMusic -> snapshot.lastMusicTitle ?: "$arrow 200 m • $street"
        else -> snapshot.lastPublished?.title ?: "$arrow 200 m"
    }
    val previewSub = when {
        showMusic -> snapshot.lastMusicArtist ?: if (settings.showEtaInBody) "12 mnt • 14:25" else "Belok kanan"
        else -> snapshot.lastPublished?.body ?: buildString {
            append(street)
            if (settings.showEtaInBody) append(" • 12 mnt • 14:25")
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (showMusic) Icons.Rounded.MusicNote else Icons.Rounded.Watch,
                        contentDescription = null,
                        tint = if (showMusic) AccentEmerald else AccentSky,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showMusic) "Pratinjau Layar Musik (Standby)" else "Pratinjau Notifikasi Jam",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                }
                Text(
                    text = when {
                        snapshot.musicActive -> "Musik Aktif"
                        snapshot.lastPublished != null -> "Notif ${snapshot.publishedCount}"
                        else -> "Contoh"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapshot.musicActive) AccentEmerald else TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Round smartwatch bezel simulation matching Citijungle GPS Air 1.32" AMOLED
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .clip(CircleShape)
                    .background(
                        if (showMusic) {
                            Brush.radialGradient(
                                listOf(Color(0xFF1F2B57), Color(0xFF060B18))
                            )
                        } else {
                            Brush.radialGradient(
                                listOf(Color(0xFF050A14), Color(0xFF030712))
                            )
                        }
                    )
                    .border(
                        width = 6.dp,
                        color = Color(0xFF475569),
                        shape = CircleShape
                    )
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showMusic) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = previewTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = previewSub,
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(22.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                tint = AccentSky,
                                modifier = Modifier.size(44.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Tetap standby walau layar mati",
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            color = AccentSky.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "AirNav",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = AccentSky,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = previewTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = previewSub,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = Color(0xFFCBD5E1),
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Notif terkirim: ${snapshot.publishedCount} • Filter anti-spam: ${snapshot.suppressedCount}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun QuickActionsRow(
    musicActive: Boolean,
    onTestMusic: () -> Unit,
    onSendTest: () -> Unit,
    onTestGlyphs: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onTestMusic,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentEmerald,
                contentColor = Color(0xFF04261B)
            )
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (musicActive) "Ganti Contoh Mode Musik (Standby)" else "Tes Mode Layar Musik (Standby)",
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSendTest,
                modifier = Modifier.weight(1.25f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentSky, contentColor = Color(0xFF062133))
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tes Notif", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            OutlinedButton(
                onClick = onTestGlyphs,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle)
            ) {
                Text("Tes Panah", color = TextPrimary, maxLines = 1)
            }
            IconButton(
                onClick = onClearAll,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Hapus Notifikasi & Stop Musik",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SetupChecklistCard(
    hasPostPermission: Boolean,
    hasListenerAccess: Boolean,
    isBatteryUnrestricted: Boolean,
    onRequestPostPermission: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onOpenGloryFitPro: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Langkah Setup (Wajib Sekali Saja)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            ChecklistRow(
                done = hasPostPermission,
                title = "1. Izin Kirim Notifikasi",
                subtitle = if (hasPostPermission) "Aktif" else "Ketuk untuk mengizinkan (Android 13+)",
                onClick = onRequestPostPermission
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            ChecklistRow(
                done = hasListenerAccess,
                title = "2. Akses Notifikasi (Baca Maps)",
                subtitle = if (hasListenerAccess) "Aktif" else "Aktifkan 'AirNav Google Maps Bridge'",
                onClick = onOpenListenerSettings
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            ChecklistRow(
                done = isBatteryUnrestricted,
                title = "3. Bebas Optimasi Baterai",
                subtitle = if (isBatteryUnrestricted) "Aktif (tidak dibatasi)" else "Agar tidak dimatikan di latar belakang",
                icon = Icons.Rounded.BatteryChargingFull,
                onClick = onRequestBatteryUnrestricted
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenGloryFitPro)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = AccentSky,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "4. Pengaturan di GloryFitPro",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Perangkat → Notifikasi Aplikasi → Aktifkan AirNav (atau Lainnya), matikan Google Maps agar tidak dobel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Buka GloryFitPro",
                    tint = AccentSky,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    done: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                done -> Icons.Rounded.CheckCircle
                icon != null -> icon
                else -> Icons.Rounded.ErrorOutline
            },
            contentDescription = null,
            tint = if (done) AccentEmerald else AccentAmber,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (done) AccentEmerald else TextSecondary
            )
        }
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard(
    settings: NavSettings,
    onUpdate: ((NavSettings) -> NavSettings) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Mode Pengiriman ke Jam",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingSwitchRow(
                label = "Mode Layar Musik (Standby terus)",
                checked = settings.musicModeEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(musicModeEnabled = v) } }
            )
            SettingSwitchRow(
                label = "Mode Notifikasi (getar tiap belokan)",
                checked = settings.notificationModeEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(notificationModeEnabled = v) } }
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 10.dp))

            Text(
                text = "Pengaturan Tampilan Jam",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Gaya Panah (ganti ke Teks jika muncul kotak □)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArrowStyle.entries.forEach { style ->
                    val selected = settings.arrowStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdate { it.copy(arrowStyle = style) } },
                        label = { Text(style.example) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentSky.copy(alpha = 0.22f),
                            selectedLabelColor = AccentSky,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = AccentSky
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Peringatan Pra-Belok (getar kedua sebelum belok)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            val preTurnOptions = listOf(0 to "Mati", 100 to "100 m", 150 to "150 m", 200 to "200 m")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                preTurnOptions.forEach { (meters, label) ->
                    val selected = settings.preTurnAlertMeters == meters
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdate { it.copy(preTurnAlertMeters = meters) } },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentSky.copy(alpha = 0.22f),
                            selectedLabelColor = AccentSky,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = AccentSky
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Auto-Refresh \"Standby\" (kirim ulang biar muncul lagi)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                text = "Layar notif Citijungle otomatis balik ke jam dalam beberapa detik (aturan firmware). Aktifkan jika ingin instruksi muncul ulang otomatis saat navigasi.",
                fontSize = 11.sp,
                color = TextSecondary.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            val refreshOptions = listOf(0 to "Mati", 10 to "10 dtk", 15 to "15 dtk", 20 to "20 dtk", 30 to "30 dtk")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                refreshOptions.forEach { (secs, label) ->
                    val selected = settings.standbyRefreshSeconds == secs
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdate { it.copy(standbyRefreshSeconds = secs) } },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = AccentEmerald,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = AccentEmerald
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                label = "Hapus \"Jl.\" di nama jalan",
                checked = settings.stripJalanPrefix,
                onCheckedChange = { v -> onUpdate { it.copy(stripJalanPrefix = v) } }
            )
            SettingSwitchRow(
                label = "Tampilkan ETA di baris kedua",
                checked = settings.showEtaInBody,
                onCheckedChange = { v -> onUpdate { it.copy(showEtaInBody = v) } }
            )
            SettingSwitchRow(
                label = "Hapus notifikasi lama saat belokan baru",
                checked = settings.cancelPreviousNotification,
                onCheckedChange = { v -> onUpdate { it.copy(cancelPreviousNotification = v) } }
            )
            SettingSwitchRow(
                label = "Rekam log diagnostik mentah",
                checked = settings.includeDebugLog,
                onCheckedChange = { v -> onUpdate { it.copy(includeDebugLog = v) } }
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AccentSky,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceElevated
            )
        )
    }
}

@Composable
private fun DiagnosticsCard(
    snapshot: UiRelaySnapshot,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onClearLogs: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Log Diagnostik (${snapshot.logs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (snapshot.logs.isNotEmpty()) {
                        Text(
                            text = "Bersihkan",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentSky,
                            modifier = Modifier
                                .clickable(onClick = onClearLogs)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                if (snapshot.logs.isEmpty()) {
                    Text(
                        text = "Belum ada aktivitas. Mulai navigasi di Google Maps atau tekan \"Kirim Tes\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    snapshot.logs.take(12).forEach { entry ->
                        val badgeColor = when (entry.kind) {
                            "KIRIM" -> AccentEmerald
                            "MUSIK" -> AccentSky
                            "FILTER" -> TextSecondary
                            "WARN" -> AccentRose
                            "RAW" -> AccentAmber
                            else -> AccentSky
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.kind,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                                Text(
                                    text = entry.timeText,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            if (entry.detail.isNotBlank()) {
                                Text(
                                    text = entry.detail,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
    val componentName = ComponentName(context, MapsNotificationListener::class.java).flattenToString()
    return flat.split(':').any { it.equals(componentName, ignoreCase = true) }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun openBatteryOptimizationSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (_: Throwable) {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun openGloryFitPro(context: Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(GLORYFIT_PRO_PACKAGE)
    if (launchIntent != null) {
        context.startActivity(launchIntent)
    } else {
        toast(context, "Aplikasi GloryFitPro tidak ditemukan. Buka manual dari layar utama.")
    }
}

private fun toast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
