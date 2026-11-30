package com.droid.whaly.ghost

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.droid.whaly.ButtonFlow
import com.droid.whaly.gadgets.MdnsPhantom
import com.droid.whaly.gadgets.SsdpPhantom
import com.droid.whaly.offensive.FindMySpoofSpam

/**
 * Ghost Mode: things that reach other people's phones from across a room without putting
 * this phone's name, model or address on the wire.
 *
 * Every radio payload here omits the local name. The LAN phantoms invent device names.
 * The ultrasonic tone carries no identity at all.
 */
@Composable
fun GhostModeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val stormRunning by GhostSpam.running.collectAsState()
    val stormCount by GhostSpam.count.collectAsState()
    val castRunning by MdnsPhantom.running.collectAsState()
    val castSent by MdnsPhantom.sent.collectAsState()
    val upnpRunning by SsdpPhantom.running.collectAsState()
    val upnpSent by SsdpPhantom.sent.collectAsState()
    val toneRunning by UltrasonicTroll.running.collectAsState()
    val toneMode by UltrasonicTroll.mode.collectAsState()
    val toneStatus by UltrasonicTroll.status.collectAsState()

    var findMyRunning by remember { mutableStateOf(false) }
    val findMy = remember { FindMySpoofSpam() }

    val bleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) {
            findMy.start()
            findMyRunning = true
        }
    }

    fun toggleFindMy() {
        if (findMyRunning) {
            findMy.stop()
            findMyRunning = false
            return
        }
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            emptyList()
        }.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isEmpty()) {
            findMy.start()
            findMyRunning = true
        } else {
            bleLauncher.launch(needed.toTypedArray())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Ghost Mode", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Range trolls with no name, no model and no address on the wire",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            GhostCard(
                "Popup storm",
                "Fast Pair, Swift Pair and Continuity in rotation, 500 ms apart. Android, " +
                    "Windows and iPhone raise a device sheet from the payload alone. No local " +
                    "name is transmitted, so the popup shows a product, not this phone.",
            ) {
                Text(
                    if (stormRunning) "$stormCount advertisement(s) sent" else "idle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                ButtonFlow {
                    Button(onClick = {
                        if (stormRunning) GhostSpam.stop() else GhostSpam.start(GhostSpam.Flavour.MIXED)
                    }) { Text(if (stormRunning) "Stop" else "Start") }
                    OutlinedButton(onClick = {
                        GhostSpam.stop()
                        GhostSpam.start(GhostSpam.Flavour.APPLE)
                    }) { Text("Apple only") }
                }
            }
        }

        item {
            GhostCard(
                "Tracker alert",
                "Apple Find My frames with rotating keys. Every iPhone in range treats the " +
                    "phone as an unknown tracker and raises an alert. The keys rotate, so the " +
                    "alert never resolves to a device.",
            ) {
                Text(
                    if (findMyRunning) "broadcasting" else "idle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Button(onClick = { toggleFindMy() }) {
                    Text(if (findMyRunning) "Stop" else "Start")
                }
            }
        }

        item {
            GhostCard(
                "Cast troll",
                "Announces a Chromecast, an AirPlay TV, an AirPlay speaker and a Spotify " +
                    "Connect endpoint on the LAN. They appear in every cast menu in the room " +
                    "and answer nothing. Names are invented.",
            ) {
                Text(
                    if (castRunning) "$castSent announcement(s)" else "idle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                ButtonFlow {
                    Button(onClick = {
                        if (castRunning) {
                            MdnsPhantom.stop()
                        } else {
                            MdnsPhantom.start(
                                listOf(
                                    MdnsPhantom.Service.CHROMECAST,
                                    MdnsPhantom.Service.AIRPLAY,
                                    MdnsPhantom.Service.RAOP,
                                    MdnsPhantom.Service.SPOTIFY,
                                ),
                            )
                        }
                    }) { Text(if (castRunning) "Stop" else "Start") }
                    OutlinedButton(onClick = {
                        MdnsPhantom.stop()
                        MdnsPhantom.start(
                            listOf(MdnsPhantom.Service.PRINTER, MdnsPhantom.Service.AIRPRINT),
                        )
                    }) { Text("Printer instead") }
                }
            }
        }

        item {
            GhostCard(
                "UPnP troll",
                "Fake media renderers and gateways over SSDP. Windows Explorer lists them " +
                    "under Network, media players offer them as targets, and nothing opens.",
            ) {
                Text(
                    if (upnpRunning) "$upnpSent notification(s)" else "idle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Button(onClick = {
                    if (upnpRunning) SsdpPhantom.stop() else SsdpPhantom.start()
                }) { Text(if (upnpRunning) "Stop" else "Start") }
            }
        }

        item {
            GhostCard(
                "Ultrasonic tone",
                "17-20 kHz. Inaudible to most adults, clearly audible to children and " +
                    "teenagers. No radio, no identity, no pairing. Speaker roll-off means the " +
                    "range depends on the phone.",
            ) {
                Text(
                    if (toneRunning) "$toneStatus" else "idle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                ButtonFlow {
                    Button(onClick = {
                        if (toneRunning) UltrasonicTroll.stop() else UltrasonicTroll.start(UltrasonicTroll.Mode.STEADY)
                    }) { Text(if (toneRunning) "Stop" else "Start") }
                    OutlinedButton(onClick = {
                        UltrasonicTroll.stop()
                        UltrasonicTroll.start(UltrasonicTroll.Mode.SWEEP)
                    }) { Text("Sweep") }
                    OutlinedButton(onClick = {
                        UltrasonicTroll.stop()
                        UltrasonicTroll.start(UltrasonicTroll.Mode.PULSE)
                    }) { Text("Pulse") }
                }
                Text(
                    "mode: ${toneMode.label}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            GhostCard(
                "What is not on the wire",
                "No adapter name, no Build.MODEL, no serial, no ANDROID_ID, no IMEI. The BLE " +
                    "payloads carry a product model ID or manufacturer bytes; the LAN phantoms " +
                    "carry invented names; the tone carries nothing.",
            ) {
                Text(
                    "adapter writes: none · local name: omitted",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun GhostCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
