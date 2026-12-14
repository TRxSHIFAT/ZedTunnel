@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import org.jetbrains.compose.resources.StringResource

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import dev.cluvex.zedsecure.domain.config.PayloadPreset
import kotlin.random.Random
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.core.SshHostKeys
import dev.cluvex.zedsecure.domain.config.SshProfile
import dev.cluvex.zedsecure.ui.components.PickerField
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll

@Composable
fun SshSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, SshProfile) -> Unit,
    initial: SshProfile? = null,
    initialName: String = "",
    presets: List<PayloadPreset> = emptyList(),
    onSavePreset: (PayloadPreset) -> Unit = {},
    onDeletePreset: (String) -> Unit = {},
) {
    var name by remember { mutableStateOf(initialName) }
    var host by remember { mutableStateOf(initial?.host ?: "") }
    var port by remember { mutableStateOf((initial?.port ?: 22).toString()) }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var authType by remember { mutableStateOf(initial?.authType ?: SshProfile.AUTH_PASSWORD) }
    var password by remember { mutableStateOf(initial?.password ?: "") }
    var privateKey by remember { mutableStateOf(initial?.privateKey ?: "") }
    var passphrase by remember { mutableStateOf(initial?.keyPassphrase ?: "") }
    var serverKey by remember { mutableStateOf(initial?.hostKey ?: "") }

    var mode by remember { mutableStateOf(initial?.payloadMode ?: SshProfile.PAYLOAD_NONE) }
    var payload by remember { mutableStateOf(initial?.payload ?: "") }
    var delayMs by remember { mutableStateOf((initial?.payloadDelayMs ?: 200).toString()) }
    var proxyHost by remember { mutableStateOf(initial?.proxyHost ?: "") }
    var proxyPort by remember { mutableStateOf((initial?.proxyPort ?: 8080).toString()) }
    var sni by remember { mutableStateOf(initial?.sni ?: "") }
    var responseMode by remember { mutableStateOf(initial?.responseMode ?: SshProfile.RESPONSE_AUTO) }
    var naming by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var presetMenu by remember { mutableStateOf(false) }

    val isKey = authType == SshProfile.AUTH_KEY

    ModalBottomSheet(
        onDismissRequest = onDismiss,

        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier.fillMaxWidth().appVerticalScroll(rememberScrollState()).imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.ssh_add_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            F(name, Res.string.manual_remark) { name = it }
            F(host, Res.string.ssh_host, "example.com") { host = it }
            F(port, Res.string.ssh_port, numeric = true) { port = it }
            F(username, Res.string.ssh_username) { username = it }
            PickerField(
                label = stringResource(Res.string.ssh_auth),
                options = listOf(
                    SshProfile.AUTH_PASSWORD to stringResource(Res.string.ssh_auth_password),
                    SshProfile.AUTH_KEY to stringResource(Res.string.ssh_auth_key),
                ),
                selected = authType,
                onSelect = { authType = it },
            )
            if (isKey) {
                F(privateKey, Res.string.ssh_private_key, minLines = 4) { privateKey = it }
                F(passphrase, Res.string.ssh_passphrase) { passphrase = it }
            } else {
                F(password, Res.string.manual_password) { password = it }
            }
            SshServerKey(SshHostKeys.placeOf(host, port.toIntOrNull() ?: 22), serverKey) { serverKey = it }

            Text(stringResource(Res.string.ssh_section_payload), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { presetMenu = true }, enabled = presets.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.ssh_preset_load))
                    }
                    DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                        presets.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset.name) },
                                onClick = {
                                    mode = preset.payloadMode
                                    payload = preset.payload
                                    delayMs = preset.payloadDelayMs.toString()
                                    proxyHost = preset.proxyHost
                                    proxyPort = preset.proxyPort.toString()
                                    sni = preset.sni
                                    responseMode = preset.responseMode
                                    presetMenu = false
                                },
                                trailingIcon = {
                                    TextButton(onClick = { onDeletePreset(preset.id) }) { Text("✕") }
                                },
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { naming = true }) { Text(stringResource(Res.string.ssh_preset_save)) }
            }
            PickerField(
                label = stringResource(Res.string.ssh_payload_mode),
                options = listOf(
                    SshProfile.PAYLOAD_NONE to stringResource(Res.string.ssh_payload_none),
                    SshProfile.PAYLOAD_DIRECT to stringResource(Res.string.ssh_payload_direct),
                    SshProfile.PAYLOAD_PROXY to stringResource(Res.string.ssh_payload_proxy),
                ),
                selected = mode,
                onSelect = { mode = it },
            )
            if (mode != SshProfile.PAYLOAD_NONE) {
                if (mode == SshProfile.PAYLOAD_PROXY) {
                    F(proxyHost, Res.string.ssh_proxy_host) { proxyHost = it }
                    F(proxyPort, Res.string.ssh_proxy_port, numeric = true) { proxyPort = it }
                }
                F(payload, Res.string.ssh_payload, minLines = 4) { payload = it }
                Text(stringResource(Res.string.ssh_payload_hint), style = MaterialTheme.typography.bodySmall)
                F(delayMs, Res.string.ssh_payload_delay, numeric = true) { delayMs = it }
                F(sni, Res.string.ssh_sni) { sni = it }
                PickerField(
                    label = stringResource(Res.string.ssh_response_mode),
                    options = listOf(
                        SshProfile.RESPONSE_AUTO to stringResource(Res.string.ssh_response_auto),
                        SshProfile.RESPONSE_NONE to stringResource(Res.string.ssh_response_none),
                        SshProfile.RESPONSE_STRICT to stringResource(Res.string.ssh_response_strict),
                    ),
                    selected = responseMode,
                    onSelect = { responseMode = it },
                )
            }
            if (naming) {
                AlertDialog(
                    onDismissRequest = { naming = false },
                    title = { Text(stringResource(Res.string.ssh_preset_save)) },
                    text = { F(presetName, Res.string.ssh_preset_name) { presetName = it } },
                    confirmButton = {
                        TextButton(
                            enabled = presetName.isNotBlank(),
                            onClick = {
                                onSavePreset(
                                    PayloadPreset(
                                        id = Random.nextLong().toString(16),
                                        name = presetName.trim(),
                                        payloadMode = mode,
                                        payload = payload,
                                        payloadDelayMs = delayMs.toIntOrNull() ?: 200,
                                        proxyHost = proxyHost.trim(),
                                        proxyPort = proxyPort.toIntOrNull() ?: 8080,
                                        sni = sni.trim(),
                                        responseMode = responseMode,
                                    ),
                                )
                                naming = false
                            },
                        ) { Text(stringResource(Res.string.action_save)) }
                    },
                )
            }

            Button(
                enabled = SshHostKeys.isFingerprint(serverKey),
                onClick = {
                    onSave(
                        name.trim(),
                        SshProfile(
                            host = host.trim(),
                            port = port.toIntOrNull() ?: 22,
                            username = username.trim(),
                            authType = authType,
                            password = password,
                            privateKey = privateKey.trim(),
                            keyPassphrase = passphrase,
                            hostKey = SshHostKeys.pinsOf(serverKey).joinToString(","),
                            payloadMode = mode,
                            payload = payload,
                            payloadDelayMs = delayMs.toIntOrNull() ?: 200,
                            proxyHost = proxyHost.trim(),
                            proxyPort = proxyPort.toIntOrNull() ?: 8080,
                            sni = sni.trim(),
                            responseMode = responseMode,
                        ),
                    )
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) { Text(stringResource(Res.string.action_save), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun F(value: String, labelRes: StringResource, placeholder: String? = null, minLines: Int = 1, numeric: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(if (numeric) it.filter { c -> c.isDigit() } else it) },
        label = { Text(stringResource(labelRes)) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = minLines == 1,
        minLines = minLines,
        modifier = Modifier.fillMaxWidth(),
    )
}
