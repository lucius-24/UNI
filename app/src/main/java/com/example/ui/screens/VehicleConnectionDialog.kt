package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.telemetry.Reading
import com.example.telemetry.VehicleDataState
import com.example.telemetry.VehicleDataViewModel
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun VehicleConnectionDialog(
    state: VehicleDataState,
    vm: VehicleDataViewModel,
    onDismiss: () -> Unit
) {
    var showSms by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    LaunchedEffect(state.connected) { if (state.connected) showSms = false }
    if (showSms) {
        VehicleConnectDialog(state, vm, onDismiss = { showSms = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("车辆管理") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when {
                    state.saved -> "已连接 · 会话已在本机加密保存"
                    state.connected -> "已连接 · 当前进程会话"
                    else -> "用车辆绑定手机号授权读取车况。"
                })
                if (state.vehicleCount > 1) VehiclePicker(state, vm::selectVehicle)
                if (state.canRenew) {
                    TextButton(enabled = !state.busy && !state.paused, onClick = vm::renew) { Text("续期会话") }
                }
                if (state.saved) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("桌面显示实车车况", modifier = Modifier.weight(1f))
                        Switch(checked = state.desktopReadings, onCheckedChange = vm::setDesktopReadings)
                    }
                }
                if (state.connected) {
                    SourceLine("基础车况", state.base)
                    SourceLine("引力域能源", state.energy)
                    TextButton(enabled = !state.busy, onClick = { confirmDisconnect = true }) { Text("断开车辆连接") }
                }
                state.notice?.let { Text(it) }
            }
        },
        confirmButton = {
            if (state.connected) {
                Button(
                    enabled = !state.busy && !state.paused && (state.vehicleCount <= 1 || state.selected >= 0),
                    onClick = { vm.refresh(); onDismiss() }
                ) { Text("刷新车况") }
            } else {
                Button(enabled = !state.busy && !state.paused, onClick = { showSms = true }) { Text("连接长安车况") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("断开车辆连接？") },
            text = { Text("将清除本机保存的车辆会话和车况读数。") },
            confirmButton = {
                TextButton(onClick = { confirmDisconnect = false; vm.disconnect() }) { Text("断开连接") }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun SourceLine(name: String, reading: Reading<*>) {
    val received = if (reading.receivedAt == 0L) "未收到读数" else {
        (if (reading.restored) "上次收到 " else "本机收到 ") +
            SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(reading.receivedAt))
    }
    val status = reading.problem?.let {
        if (reading.value == null) it else "保留上次 · $it"
    }
    Text(listOfNotNull(name, received, status).joinToString(" · "), color = InkSecondary, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun VehiclePicker(state: VehicleDataState, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        TextButton(enabled = !state.busy, onClick = { open = true }) {
            Text(if (state.selected >= 0) "车辆 ${state.selected + 1} · 切换" else "选择车辆")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            repeat(state.vehicleCount) { index ->
                DropdownMenuItem(
                    text = { Text("车辆 ${index + 1}") },
                    onClick = { open = false; onSelect(index) }
                )
            }
        }
    }
}

@Composable
private fun VehicleConnectDialog(state: VehicleDataState, vm: VehicleDataViewModel, onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    Dialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("连接长安车况", style = MaterialTheme.typography.titleLarge)
                Text("使用车辆绑定手机号验证。验证码仅用于本次授权。", color = InkSecondary)
                OutlinedTextField(
                    phone, { phone = it.filter { char -> char in '0'..'9' }.take(11) },
                    label = { Text("手机号") }, enabled = !state.busy, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                OutlinedTextField(
                    code, { code = it.filter { char -> char in '0'..'9' }.take(8) },
                    label = { Text("短信验证码") }, enabled = !state.busy, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                state.notice?.let { Text(it, color = InkSecondary) }
                val validPhone = phone.matches(Regex("1[0-9]{10}"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(enabled = validPhone && !state.busy && !state.paused, onClick = { vm.sendCode(phone) }) {
                        Text("获取验证码")
                    }
                    Button(enabled = validPhone && code.length >= 4 && !state.busy && !state.paused, onClick = { vm.connect(phone, code) }) {
                        Text("授权")
                    }
                }
                TextButton(enabled = !state.busy, onClick = onDismiss) { Text("取消") }
            }
        }
    }
}
