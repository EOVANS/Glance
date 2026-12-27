@file:Suppress("DEPRECATION")
package dev.standplay

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import java.util.UUID

internal fun validBattery(raw: Int): Int? = raw.takeIf { it in 0..100 }
private const val BATTERY_EVENT = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
private const val BATTERY_EXTRA = "android.bluetooth.device.extra.BATTERY_LEVEL"
private val serviceId = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
private val levelId = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

internal fun Context.bluetoothAllowed() = Build.VERSION.SDK_INT < 31 ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

// Listen while the activity is visible. Classic headsets often report a level only on connection or change.
internal val LocalLevels = compositionLocalOf { mutableStateMapOf<String, Int>() }
@Composable
internal fun rememberLevels(resumed: Boolean): androidx.compose.runtime.snapshots.SnapshotStateMap<String,Int> {
    val context = LocalContext.current
    val levels = remember { mutableStateMapOf<String,Int>() }
    val access = context.bluetoothAllowed()
    DisposableEffect(resumed, access) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val address = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)?.address ?: return
                val n = validBattery(i.getIntExtra(BATTERY_EXTRA, -1))
                if (i.action == BATTERY_EVENT && n != null) levels[address] = n else levels.remove(address)
            }
        }
        if (resumed && access) ContextCompat.registerReceiver(context, receiver, IntentFilter(BATTERY_EVENT).apply {
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }, "android.permission.BLUETOOTH_PRIVILEGED", null, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            if (resumed && access) context.unregisterReceiver(receiver)
            levels.clear()
        }
    }
    return levels
}

private data class Accessory(val id: String, val name: String, val watch: Boolean, val audio: Boolean)

@SuppressLint("MissingPermission")
@Composable
internal fun Devices(wide: Boolean, s: Dp, ink: Color, active: Boolean) {
    val context = LocalContext.current
    val levels = LocalLevels.current
    val manager = context.getSystemService(BluetoothManager::class.java)
    val adapter = manager?.adapter
    var retry by remember { mutableIntStateOf(0) }
    var devices by remember { mutableStateOf(emptyList<Accessory>()) }
    var message by remember { mutableStateOf(tr("正在读取已连接的设备…", "Reading connected devices…", "接続中のデバイスを読み取り中…")) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { retry++ }
    val allowed = context.bluetoothAllowed()
    DisposableEffect(active, allowed, retry) {
        val handler = Handler(Looper.getMainLooper())
        val profiles = mutableMapOf<Int, BluetoothProfile>()
        val gatt = mutableMapOf<String, BluetoothGatt>()
        val queried = mutableMapOf<String,Long>()
        var closed = false
        fun finish(connection: BluetoothGatt) {
            if (gatt[connection.device.address] === connection) {
                gatt.remove(connection.device.address)
                runCatching { connection.close() }
            }
        }
        fun read(device: BluetoothDevice) {
            val address = device.address
            val time = SystemClock.elapsedRealtime()
            if (address in gatt || time - (queried[address] ?: -60000L) < 60000L) return
            queried[address] = time
            val cb = object : BluetoothGattCallback() {
                fun onMain(c: BluetoothGatt, block: () -> Unit) {
                    handler.post { if (!closed && gatt[address] === c) runCatching { block() }.onFailure { finish(c) } }
                }
                override fun onConnectionStateChange(c: BluetoothGatt, status: Int, state: Int) = onMain(c) {
                    if (status != 0 || state != BluetoothProfile.STATE_CONNECTED || !c.discoverServices()) finish(c)
                }
                override fun onServicesDiscovered(c: BluetoothGatt, status: Int) = onMain(c) {
                    val ch = c.getService(serviceId)?.getCharacteristic(levelId)
                    if (status != 0 || ch == null || !c.readCharacteristic(ch)) finish(c)
                }
                @Deprecated("API 32")
                override fun onCharacteristicRead(c: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) =
                    receive(c, ch.value, status)
                override fun onCharacteristicRead(c: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray, status: Int) =
                    receive(c, value, status)
                fun receive(c: BluetoothGatt, bytes: ByteArray?, status: Int) = onMain(c) {
                    if (status == 0) bytes?.firstOrNull()?.let { validBattery(it.toInt()) }?.let { levels[address] = it }
                    finish(c)
                }
            }
            val c = device.connectGatt(context, false, cb, BluetoothDevice.TRANSPORT_LE) ?: return
            gatt[address] = c
            handler.postDelayed({ finish(c) }, 9000)
        }
        fun reload() {
            if (closed || manager == null || adapter == null) return
            try {
                if (!adapter.isEnabled) {
                    message = tr("蓝牙已关闭", "Bluetooth is off", "Bluetooth がオフです")
                    devices = emptyList()
                    levels.clear()
                    return
                }
                val ble = listOf(BluetoothProfile.GATT, BluetoothProfile.GATT_SERVER)
                    .flatMap { runCatching { manager.getConnectedDevices(it) }.getOrDefault(emptyList()) }.toMutableSet()
                val audio = profiles.values.flatMap { runCatching { it.connectedDevices }.getOrDefault(emptyList()) }.toSet()
                val all = audio.toMutableSet()
                if (Build.VERSION.SDK_INT >= 37) for (d in adapter.bondedDevices) {
                    if (d.isConnected(BluetoothDevice.TRANSPORT_LE)) ble.add(d)
                    if (d.isConnected(BluetoothDevice.TRANSPORT_BREDR)) all.add(d)
                }
                all.addAll(ble)
                devices = all.map { d ->
                    val kind = d.bluetoothClass?.majorDeviceClass
                    Accessory(d.address, d.name ?: tr("蓝牙设备", "Bluetooth device", "Bluetooth デバイス"), kind == BluetoothClass.Device.Major.WEARABLE,
                        d in audio || kind == BluetoothClass.Device.Major.AUDIO_VIDEO)
                }
                message = tr("暂无已连接的蓝牙设备", "No Bluetooth devices connected", "接続中の Bluetooth デバイスはありません")
                val ids = all.map { it.address }.toSet()
                queried.keys.retainAll(ids)
                gatt.values.toList().filter { it.device.address !in ids }.forEach { finish(it) }
                ble.forEach { runCatching { read(it) } }
            } catch (_: SecurityException) { message = tr("请允许访问附近的设备", "Allow Nearby devices access", "近くのデバイスへのアクセスを許可してください"); devices = emptyList() }
        }
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (closed) { adapter?.closeProfileProxy(profile, proxy); return }
                profiles[profile] = proxy
                reload()
            }
            override fun onServiceDisconnected(profile: Int) { profiles.remove(profile); reload() }
        }
        val refresh = object : Runnable {
            override fun run() { if (!closed) { reload(); handler.postDelayed(this, 5000) } }
        }
        if (active && adapter != null && allowed) {
            val ids = mutableListOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP)
            if (Build.VERSION.SDK_INT >= 29) ids.add(BluetoothProfile.HEARING_AID)
            if (Build.VERSION.SDK_INT >= 33) ids.add(BluetoothProfile.LE_AUDIO)
            ids.forEach { runCatching { adapter.getProfileProxy(context, listener, it) } }
            refresh.run()
        }
        onDispose {
            closed = true
            handler.removeCallbacksAndMessages(null)
            profiles.forEach { (id, p) -> runCatching { adapter?.closeProfileProxy(id, p) } }
            gatt.values.toList().forEach { finish(it) }
        }
    }
    SecondaryTheme {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (adapter == null || !allowed || devices.isEmpty()) {
                    SubText(when { adapter == null -> tr("手机不支持蓝牙", "Bluetooth not supported", "Bluetooth 非対応"); !allowed -> tr("允许访问附近的设备以读取耳机、手表电量", "Allow Nearby devices access to read headphone and watch battery", "イヤホンや時計のバッテリーを読み取るには近くのデバイスへのアクセスを許可してください"); else -> message },
                        Modifier.padding(horizontal = 24.dp), kind = SubTextKind.Title, color = ink, textAlign = TextAlign.Center)
                } else {
                    @Composable fun item(d: Accessory) {
                        val level = levels[d.id]
                        Column(Modifier.width(s * .54f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Gauge(level ?: 0, when { d.watch -> Icons.Rounded.Watch; d.audio -> Icons.Rounded.Headphones; else -> Icons.Rounded.Bluetooth },
                                ink, s * .29f)
                            SubText(level?.let { "$it%" } ?: tr("未上报", "Not reported", "未報告"), kind = SubTextKind.Title, color = ink)
                            SubText(d.name, kind = SubTextKind.Summary, color = Color.White, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    if (wide) Row(Modifier.horizontalScroll(rememberScrollState())) { devices.forEach { item(it) } }
                    else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        devices.forEach { item(it) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!allowed && Build.VERSION.SDK_INT >= 31) Choice(tr("允许访问", "Allow access", "アクセスを許可"), primary = true) { permission.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                else Choice(tr("刷新电量", "Refresh battery", "バッテリーを更新")) { retry++ }
                Choice(tr("蓝牙设置", "Bluetooth settings", "Bluetooth 設定")) { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            }
        }
    }
}
