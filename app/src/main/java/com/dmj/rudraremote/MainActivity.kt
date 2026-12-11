package com.dmj.rudraremote

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

private val BackgroundTop = Color(0xFF111827)
private val BackgroundBottom = Color(0xFF070B13)
private val SurfaceGlass = Color(0xFF182235)
private val SurfaceRaised = Color(0xFF223149)
private val Accent = Color(0xFF70A7FF)
private val AccentBright = Color(0xFF9BC2FF)
private val PrimaryText = Color(0xFFF4F7FC)
private val SecondaryText = Color(0xFF9AAAC0)
private val Success = Color(0xFF43D69A)
private val StopRed = Color(0xFFFF5364)

class MainActivity : ComponentActivity() {
    private var socket: BluetoothSocket? = null
    private val adapter: BluetoothAdapter? get() = BluetoothAdapter.getDefaultAdapter()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 24, 39)
        window.navigationBarColor = android.graphics.Color.rgb(7, 11, 19)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    onPrimary = Color(0xFF07111F),
                    background = BackgroundTop,
                    surface = SurfaceGlass,
                    onSurface = PrimaryText
                )
            ) {
                RudraRemoteScreen(
                    getPairedDevices = { pairedDevices() },
                    connectDevice = { device -> connect(device) },
                    sendCommand = { command -> send(command) },
                    disconnect = { disconnect() }
                )
            }
        }
        requestBluetoothPermissionIfNeeded()
    }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    @SuppressLint("MissingPermission")
    private fun pairedDevices(): List<BluetoothDevice> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        return adapter?.bondedDevices
            ?.sortedBy { it.name ?: it.address }
            ?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    private suspend fun connect(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        try {
            disconnect()
            val newSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            adapter?.cancelDiscovery()
            newSocket.connect()
            socket = newSocket
            true
        } catch (_: Exception) {
            try { socket?.close() } catch (_: Exception) { }
            socket = null
            false
        }
    }

    @Synchronized
    private fun send(command: Char) {
        try {
            socket?.outputStream?.write(command.code)
            socket?.outputStream?.flush()
        } catch (_: Exception) {
            disconnect()
        }
    }

    @Synchronized
    private fun disconnect() {
        try { socket?.close() } catch (_: Exception) { }
        socket = null
    }

    override fun onDestroy() {
        send('S')
        disconnect()
        super.onDestroy()
    }
}

@Composable
private fun RudraRemoteScreen(
    getPairedDevices: () -> List<BluetoothDevice>,
    connectDevice: suspend (BluetoothDevice) -> Boolean,
    sendCommand: (Char) -> Unit,
    disconnect: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var devices by remember { mutableStateOf(emptyList<BluetoothDevice>()) }
    var selected by remember { mutableStateOf<BluetoothDevice?>(null) }
    var connected by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Pair your ESP32 in Android Bluetooth settings") }
    var speed by remember { mutableFloatStateOf(100f) }
    var commandedSpeed by remember { mutableIntStateOf(100) }
    var deviceMenu by remember { mutableStateOf(false) }

    fun refreshDevices() {
        devices = getPairedDevices()
        if (selected == null) {
            selected = devices.firstOrNull { it.name == "ESP32_DUAL_MOTOR" } ?: devices.firstOrNull()
        }
    }

    LaunchedEffect(Unit) { refreshDevices() }

    Surface(modifier = Modifier.fillMaxSize(), color = BackgroundBottom) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF6DA7FF), Color(0xFF315A9A)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("R", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("RUDRA", color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("ROBOT CONTROL SYSTEM", color = SecondaryText, fontSize = 9.sp, letterSpacing = 2.sp)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (connected) Color(0x223DD99A) else Color(0x22A8B4C5))
                            .border(1.dp, if (connected) Color(0x6654DDA5) else Color(0x335F6C80), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(Modifier.size(7.dp).background(if (connected) Success else SecondaryText, CircleShape))
                        Text(if (connected) "ONLINE" else "OFFLINE", color = if (connected) Success else SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }

                // Bluetooth connection card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xCC182438))
                        .border(1.dp, Color(0xFF2B3A51), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (connected) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            selected?.name ?: "Select paired device",
                            color = PrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(status, color = SecondaryText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        OutlinedButton(
                            onClick = { refreshDevices(); deviceMenu = true },
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF40516A))
                        ) {
                            Text("DEVICES", fontSize = 9.sp, letterSpacing = 1.sp)
                            Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(15.dp))
                        }
                        DropdownMenu(expanded = deviceMenu, onDismissRequest = { deviceMenu = false }) {
                            devices.forEach { device ->
                                DropdownMenuItem(
                                    text = { Text("${device.name ?: "Unknown"}  ·  ${device.address}", fontSize = 12.sp) },
                                    onClick = { selected = device; deviceMenu = false }
                                )
                            }
                            if (devices.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No paired devices. Pair ESP32 in Settings.", fontSize = 12.sp) },
                                    onClick = { deviceMenu = false }
                                )
                            }
                        }
                    }
                    Button(
                        enabled = !connected && !connecting && selected != null,
                        onClick = {
                            val device = selected ?: return@Button
                            scope.launch {
                                connecting = true
                                status = "Connecting over Bluetooth…"
                                connected = connectDevice(device)
                                connecting = false
                                status = if (connected) "Secure local serial link established" else "Connection failed — check pairing and power"
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 10.dp)
                    ) {
                        if (connecting) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("CONNECT", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                    if (connected) {
                        IconButton(
                            onClick = {
                                sendCommand('S')
                                disconnect()
                                connected = false
                                status = "Disconnected"
                            },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF2A3548))
                        ) {
                            Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Disconnect", tint = StopRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Control areas
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    ControlPanel(
                        modifier = Modifier.weight(1.08f).fillMaxHeight(),
                        title = "DRIVE & PIVOT",
                        subtitle = "Dual motor differential control"
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            GameKey("↑", "F", "Z", connected, sendCommand, Modifier.size(68.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                GameKey("←", "L", "Z", connected, sendCommand, Modifier.size(68.dp))
                                GameKey("■", "S", "S", connected, sendCommand, Modifier.size(54.dp), isStop = true)
                                GameKey("→", "R", "Z", connected, sendCommand, Modifier.size(68.dp))
                            }
                            GameKey("↓", "B", "Z", connected, sendCommand, Modifier.size(68.dp))
                        }
                        Text("PIVOT LEFT / RIGHT", color = SecondaryText, fontSize = 9.sp, letterSpacing = 1.5.sp)
                    }

                    ControlPanel(
                        modifier = Modifier.weight(0.92f).fillMaxHeight(),
                        title = "PHYSICAL STEERING",
                        subtitle = "Independent steering motor"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GameKey("←", "Q", "T", connected, sendCommand, Modifier.size(86.dp), large = true)
                            Spacer(Modifier.width(18.dp))
                            GameKey("→", "E", "T", connected, sendCommand, Modifier.size(86.dp), large = true)
                        }
                        Text("STEERING LEFT / RIGHT", color = SecondaryText, fontSize = 9.sp, letterSpacing = 1.5.sp)
                    }
                }

                // Speed and emergency stop row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color(0xCC182438))
                            .border(1.dp, Color(0xFF2B3A51), RoundedCornerShape(17.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = Accent, modifier = Modifier.size(21.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("DRIVE POWER", color = SecondaryText, fontSize = 9.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                                Text("${speed.toInt()} / 150", color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = speed,
                                onValueChange = { speed = it },
                                enabled = connected,
                                valueRange = 50f..150f,
                                onValueChangeFinished = {
                                    val target = (speed / 10f).toInt() * 10
                                    val steps = (target - commandedSpeed) / 10
                                    repeat(kotlin.math.abs(steps)) {
                                        sendCommand(if (steps > 0) '+' else '-')
                                    }
                                    commandedSpeed = (commandedSpeed + steps * 10).coerceIn(50, 150)
                                    speed = commandedSpeed.toFloat()
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = AccentBright,
                                    activeTrackColor = Accent,
                                    inactiveTrackColor = Color(0xFF35445A)
                                )
                            )
                        }
                    }
                    Button(
                        onClick = { if (connected) sendCommand('S') },
                        enabled = connected,
                        modifier = Modifier.height(58.dp).width(220.dp),
                        shape = RoundedCornerShape(17.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF9F293A),
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF49313A),
                            disabledContentColor = Color(0xFFB7A5A8)
                        )
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(9.dp))
                        Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("EMERGENCY STOP", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                            Text("ALL MOTORS", fontSize = 8.sp, letterSpacing = 1.4.sp, color = Color(0xFFFFD7DC))
                        }
                    }
                }
                Text(
                    "HOLD TO MOVE  ·  RELEASE TO STOP  ·  TEST WITH WHEELS CLEAR OF GROUND",
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF718198),
                    fontSize = 8.sp,
                    letterSpacing = 1.1.sp
                )
            }
        }
    }
}

@Composable
private fun ControlPanel(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(23.dp))
            .background(Brush.verticalGradient(listOf(Color(0xE6213048), Color(0xE6121D2D))))
            .border(1.dp, Color(0xFF30425C), RoundedCornerShape(23.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Text(subtitle, color = SecondaryText, fontSize = 9.sp)
        }
        content()
    }
}

@Composable
private fun GameKey(
    label: String,
    press: String,
    release: String,
    enabled: Boolean,
    send: (Char) -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    isStop: Boolean = false
) {
    val keyColor = when {
        isStop -> Color(0xFF6F2938)
        !enabled -> Color(0xFF283447)
        else -> Color(0xFF304966)
    }

    // Compose owns the repeat loop. The pointer-input scope only tracks press/release,
    // so no CoroutineScope.launch call is needed inside AwaitPointerEventScope.
    var isPressed by remember(press, release) { mutableStateOf(false) }

    LaunchedEffect(isPressed, enabled, press) {
        if (enabled && isPressed) {
            while (true) {
                send(press[0])
                kotlinx.coroutines.delay(180)
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (large) 23.dp else 19.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (enabled && !isStop) Color(0xFF46688D) else keyColor,
                        keyColor
                    )
                )
            )
            .border(
                1.dp,
                if (enabled) Color(0xFF617F9F) else Color(0xFF3A4658),
                RoundedCornerShape(if (large) 23.dp else 19.dp)
            )
            .pointerInput(enabled, press, release) {
                if (enabled) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        try {
                            var held = true
                            while (held) {
                                val event = awaitPointerEvent()
                                held = event.changes.any { it.pressed }
                            }
                        } finally {
                            isPressed = false
                            send(release[0])
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) Color.White else Color(0xFF8794A8),
            fontSize = if (large) 34.sp else 27.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
