package me.weishu.kernelsu.ui.screen.scriptrun

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.script.ParamError
import me.weishu.kernelsu.data.script.ScriptParam
import me.weishu.kernelsu.data.script.ScriptOutcome
import me.weishu.kernelsu.ui.viewmodel.ScriptRunViewModel
import me.weishu.kernelsu.ui.util.ShellHighlightColors
import me.weishu.kernelsu.ui.util.rememberShellHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Destination<RootGraph>
fun ScriptRunScreen(navigator: DestinationsNavigator, arg: ScriptRunArg) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val viewModel = viewModel<ScriptRunViewModel>(key = "script-run-${arg.uri}-${arg.registryId}")
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val visit = rememberSaveable { UUID.randomUUID().toString() }
    var confirmRun by remember { mutableStateOf(false) }
    var showSource by rememberSaveable { mutableStateOf(false) }
    val running = state.phase == ScriptRunPhase.RUNNING
    val saveLog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val content = synchronized(viewModel.logContent) { viewModel.logContent.toString() }
            scope.launch(Dispatchers.IO) {
                val result = runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                        ?: error("Cannot open the selected file")
                    context.getString(R.string.script_log_saved)
                }
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        context,
                        result.getOrElse { it.message ?: context.getString(R.string.script_error_generic, "") },
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(arg, visit) { viewModel.load(arg, visit) }
    DisposableEffect(viewModel) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.leave()
        }
    }
    BackHandler(enabled = running) { }

    if (confirmRun) {
        AlertDialog(
            onDismissRequest = { confirmRun = false },
            title = { Text(stringResource(R.string.script_run_title)) },
            text = { Text(stringResource(R.string.script_run_confirm, state.prepared?.manifest?.name.orEmpty())) },
            confirmButton = {
                TextButton(onClick = { confirmRun = false; viewModel.run() }) {
                    Text(stringResource(R.string.script_run))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRun = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (state.phase) {
                            ScriptRunPhase.RUNNING -> stringResource(R.string.script_run_title)
                            ScriptRunPhase.FINISHED -> stringResource(R.string.script_run_title)
                            else -> stringResource(R.string.script_run_title)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (!running) navigator.popBackStack() }, enabled = !running) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(android.R.string.cancel))
                    }
                },
                actions = {
                    if (state.phase == ScriptRunPhase.FINISHED) {
                        IconButton(onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault()).format(Date())
                            saveLog.launch("MamboSU_script_log_$stamp.log")
                        }) {
                            Icon(Icons.Filled.Save, contentDescription = stringResource(R.string.save_log))
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state.phase) {
            ScriptRunPhase.PREPARING -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { Text(stringResource(R.string.script_preparing)) }

            ScriptRunPhase.FAILED -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.script_error_title), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                if (arg.offerInstall) {
                    TextButton(onClick = { navigator.navigate(com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination(me.weishu.kernelsu.ui.screen.FlashIt.FlashModules(listOf(arg.uri)))) {
                        launchSingleTop = true
                    } }) { Text(stringResource(R.string.script_install_anyway)) }
                }
            }

            ScriptRunPhase.READY -> {
                val prepared = state.prepared
                if (prepared == null) return@Scaffold
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(prepared.manifest.name, style = MaterialTheme.typography.titleLarge)
                    Text(scriptSubtitle(prepared.manifest.id, prepared.manifest.version, prepared.manifest.versionCode), style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (arg.offerInstall) stringResource(R.string.script_local_notice)
                        else stringResource(R.string.script_notice),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (prepared.manifest.author.isNotBlank()) Text("${stringResource(R.string.module_author)}: ${prepared.manifest.author}")
                    if (prepared.manifest.description.isNotBlank()) Text(prepared.manifest.description)
                    state.lastRun?.let { lastRun ->
                        val time = remember(lastRun.time) {
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(lastRun.time))
                        }
                        val versionCode = lastRun.versionCode
                        Text(
                            if (versionCode != null) {
                                stringResource(R.string.script_last_run_version, time, versionCode, lastRun.exitCode)
                            } else {
                                stringResource(R.string.script_last_run, time, lastRun.exitCode)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } ?: Text(stringResource(R.string.script_never_run), style = MaterialTheme.typography.bodySmall)
                    if (prepared.params.params.isNotEmpty()) {
                        Text(stringResource(R.string.script_params), style = MaterialTheme.typography.titleMedium)
                        prepared.params.params.forEach { param ->
                            val value = state.values[param.key] ?: param.defaultValue
                            val error = state.errors[param.key]
                            ScriptParameter(param, value, error) { viewModel.setValue(param.key, it) }
                        }
                    }
                    TextButton(onClick = { showSource = !showSource }) {
                        Text(stringResource(R.string.script_source))
                    }
                    if (showSource) {
                        SelectionContainer {
                            Text(
                                rememberShellHighlight(
                                    prepared.actionSource,
                                    ShellHighlightColors.forBackground(MaterialTheme.colorScheme.surface),
                                ),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (prepared.actionSourceTruncated) Text(stringResource(R.string.script_source_truncated), color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = { confirmRun = true },
                        enabled = state.canRun,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(stringResource(R.string.script_run), modifier = Modifier.padding(start = 8.dp))
                    }
                    if (arg.offerInstall) {
                        TextButton(
                            onClick = {
                                navigator.navigate(
                                    com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination(
                                        me.weishu.kernelsu.ui.screen.FlashIt.FlashModules(listOf(arg.uri))
                                    )
                                ) { launchSingleTop = true }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.script_install_anyway))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            ScriptRunPhase.RUNNING, ScriptRunPhase.FINISHED -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.phase == ScriptRunPhase.FINISHED) {
                    val result = when (ScriptOutcome.of(state.exitCode ?: 1)) {
                        ScriptOutcome.SUCCESS -> stringResource(R.string.script_result_success)
                        ScriptOutcome.NOT_APPLICABLE -> stringResource(R.string.script_result_not_applicable)
                        ScriptOutcome.FAILURE -> stringResource(R.string.script_result_failed, state.exitCode ?: 1)
                    }
                    Text(result, style = MaterialTheme.typography.titleMedium)
                }
                SelectionContainer {
                    Text(state.output, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
                if (state.phase == ScriptRunPhase.FINISHED) {
                    TextButton(onClick = { navigator.popBackStack() }) { Text(stringResource(android.R.string.ok)) }
                }
            }
        }
    }
}

@Composable
private fun ScriptParameter(
    param: ScriptParam,
    value: String,
    error: ParamError?,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (param) {
            is ScriptParam.Bool -> Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(param.label, style = MaterialTheme.typography.titleSmall)
                    param.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                Switch(checked = value == "true", onCheckedChange = { onValueChange(it.toString()) })
            }
            is ScriptParam.Choice -> {
                var expanded by remember { mutableStateOf(false) }
                Text(param.label, style = MaterialTheme.typography.titleSmall)
                param.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = { expanded = true }) { Text(param.options.firstOrNull { it.value == value }?.label ?: value) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    param.options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label ?: option.value) },
                            onClick = { expanded = false; onValueChange(option.value) },
                        )
                    }
                }
            }
            is ScriptParam.Text -> {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    label = { Text(param.label) },
                    supportingText = { Text(param.description.orEmpty()) },
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is ScriptParam.Integer -> {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    label = { Text(param.label) },
                    supportingText = { Text(param.description.orEmpty()) },
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (error != null) Text(paramErrorMessage(error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun paramErrorMessage(error: ParamError): String = when (error) {
    ParamError.REQUIRED -> stringResource(R.string.script_param_required)
    ParamError.TOO_LONG -> stringResource(R.string.script_param_invalid)
    ParamError.INVALID_CHARACTERS -> stringResource(R.string.script_param_invalid_characters)
    ParamError.NOT_AN_INTEGER -> stringResource(R.string.script_param_not_integer)
    ParamError.BELOW_MIN, ParamError.ABOVE_MAX, ParamError.INVALID_OPTION, ParamError.INVALID_BOOLEAN -> stringResource(R.string.script_param_invalid)
}

private fun scriptSubtitle(id: String, version: String, versionCode: Int?): String = buildString {
    append("ID: ").append(id)
    if (version.isNotBlank()) append(" · ").append(version)
    if (versionCode != null) append(" (").append(versionCode).append(')')
}
