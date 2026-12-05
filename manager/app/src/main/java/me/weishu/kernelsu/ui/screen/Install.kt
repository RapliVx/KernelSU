package me.weishu.kernelsu.ui.screen

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.coroutines.launch
import com.maxkeppeker.sheets.core.models.base.Header
import com.maxkeppeker.sheets.core.models.base.rememberUseCaseState
import com.maxkeppeler.sheets.list.ListDialog
import com.maxkeppeler.sheets.list.models.ListOption
import com.maxkeppeler.sheets.list.models.ListSelection
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import me.weishu.kernelsu.R
import me.weishu.kernelsu.getKernelVersion
import me.weishu.kernelsu.ui.component.DialogHandle
import me.weishu.kernelsu.ui.component.ExpressiveCheckboxItem
import me.weishu.kernelsu.ui.component.ExpressiveDropdownItem
import me.weishu.kernelsu.ui.component.ExpressiveList
import me.weishu.kernelsu.ui.component.ExpressiveListItem
import me.weishu.kernelsu.ui.component.ExpressiveRadioItem
import me.weishu.kernelsu.ui.component.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.rememberCustomDialog
import me.weishu.kernelsu.ui.util.LkmSelection
import me.weishu.kernelsu.ui.util.getAvailablePartitions
import me.weishu.kernelsu.ui.util.getCurrentKmi
import me.weishu.kernelsu.ui.util.getDefaultPartition
import me.weishu.kernelsu.ui.util.getSlotSuffix
import me.weishu.kernelsu.ui.util.getSupportedKmis
import me.weishu.kernelsu.ui.util.isAbDevice
import me.weishu.kernelsu.ui.util.probeRemoteBootPartitions
import me.weishu.kernelsu.ui.util.rootAvailable

/**
 * @author weishu
 * @date 2024/3/12.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun InstallScreen(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    var installMethod by remember {
        mutableStateOf<InstallMethod?>(null)
    }

    var lkmSelection by remember {
        mutableStateOf<LkmSelection>(LkmSelection.KmiNone)
    }

    var partitionSelectionIndex by remember { mutableIntStateOf(0) }
    var partitionsState by remember { mutableStateOf<List<String>>(emptyList()) }
    var hasCustomSelected by remember { mutableStateOf(false) }
    var allowShell by remember { mutableStateOf(false) }
    var enableAdb by remember { mutableStateOf(false) }
    var forceBackup by remember { mutableStateOf(false) }
    var downloadDialogShown by remember { mutableStateOf(false) }
    var downloadUrl by remember { mutableStateOf("") }
    var remotePartitions by remember { mutableStateOf<List<String>>(emptyList()) }
    var remotePartitionSelectionIndex by remember { mutableIntStateOf(0) }
    var remoteProbeLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val dpiScale = 1.0f

    val onInstall = {
        installMethod?.let { method ->
            if (method is InstallMethod.AnyKernel) {
                method.uri?.let {
                    navigator.navigate(FlashScreenDestination(FlashIt.FlashAnyKernel(it)))
                }
                return@let
            }

            if (method is InstallMethod.DownloadFile) {
                val partition = method.partition ?: remotePartitions.getOrNull(remotePartitionSelectionIndex)
                if (method.url != null && partition != null) {
                    navigator.navigate(
                        FlashScreenDestination(
                            FlashIt.DownloadBoot(
                                url = method.url,
                                partition = partition,
                                lkm = lkmSelection,
                                allowShell = allowShell,
                                enableAdb = enableAdb,
                            )
                        )
                    )
                }
                return@let
            }

            val isOta = method is InstallMethod.DirectInstallToInactiveSlot
            val partitionSelection = partitionsState.getOrNull(partitionSelectionIndex)
            val flashIt = FlashIt.FlashBoot(
                boot = if (method is InstallMethod.SelectFile) method.uri else null,
                lkm = lkmSelection,
                ota = isOta,
                partition = partitionSelection,
                allowShell = allowShell,
                enableAdb = enableAdb,
                backup = method is InstallMethod.SelectFile && forceBackup,
            )
            navigator.navigate(FlashScreenDestination(flashIt))
        }
    }

    val currentKmi by produceState(initialValue = "") { value = getCurrentKmi() }

    val selectKmiDialog = rememberSelectKmiDialog { kmi ->
        kmi?.let {
            lkmSelection = LkmSelection.KmiString(it)
            onInstall()
        }
    }

    val onClickNext = {
        when (installMethod) {
            is InstallMethod.AnyKernel -> {
                onInstall()
            }

            is InstallMethod.DownloadFile -> onInstall()

            else -> {
                if (lkmSelection == LkmSelection.KmiNone && currentKmi.isBlank()) {
                    // no lkm file selected and cannot get current kmi
                    selectKmiDialog.show()
                } else {
                    if (lkmSelection == LkmSelection.KmiNone && currentKmi.isNotBlank()) {
                        lkmSelection = LkmSelection.KmiString(currentKmi)
                    }
                    onInstall()
                }
            }
        }
    }

    val selectLkmLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) {
                it.data?.data?.let { uri ->
                    val isKo = isKoFile(context, uri)
                    if (isKo) {
                        lkmSelection = LkmSelection.LkmUri(uri)
                    } else {
                        lkmSelection = LkmSelection.KmiNone
                        Toast.makeText(
                            context,
                            R.string.install_only_support_ko_file,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

    val onLkmUpload = {
        selectLkmLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "application/octet-stream"
        })
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    val systemDensity = LocalDensity.current
    val customDensity = remember(systemDensity, dpiScale) {
        Density(
            density = systemDensity.density * dpiScale,
            fontScale = systemDensity.fontScale * dpiScale
        )
    }

    CompositionLocalProvider(
        LocalDensity provides customDensity
    ) {
        Scaffold(
            topBar = {
                TopBar(
                    onBack = dropUnlessResumed { navigator.popBackStack() },
                    scrollBehavior = scrollBehavior
                )
            },
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(rememberScrollState())
            ) {
                SelectInstallMethod { method ->
                    installMethod = method
                    if (method !is InstallMethod.SelectFile) forceBackup = false
                    if (method is InstallMethod.DownloadFile) {
                        downloadUrl = method.url.orEmpty()
                        downloadDialogShown = true
                    }
                }
                val isOta = installMethod is InstallMethod.DirectInstallToInactiveSlot
                val suffix = produceState(initialValue = "", isOta) {
                    value = getSlotSuffix(isOta)
                }.value
                val partitions = produceState(initialValue = emptyList()) {
                    value = getAvailablePartitions()
                }.value
                val defaultPartition = produceState(initialValue = "") {
                    value = getDefaultPartition()
                }.value
                partitionsState = partitions
                val displayPartitions = partitions.map { name ->
                    if (defaultPartition == name) "$name (default)" else name
                }
                val isRemoteDownload = installMethod is InstallMethod.DownloadFile
                val remoteDisplayPartitions = remotePartitions.map { name ->
                    if (defaultPartition == name) "$name (default)" else name
                }
                val selectedPartitions = if (isRemoteDownload) remoteDisplayPartitions else displayPartitions
                val selectedPartitionIndex = if (isRemoteDownload) remotePartitionSelectionIndex else partitionSelectionIndex
                val defaultIndex = partitions.indexOf(defaultPartition).takeIf { it >= 0 } ?: 0
                if (!hasCustomSelected) partitionSelectionIndex = defaultIndex
                val showOptions = installMethod != null && installMethod !is InstallMethod.AnyKernel
                AnimatedVisibility(
                    visible = showOptions,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        ExpressiveList(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            content = listOf(
                                {
                                    if (selectedPartitions.isNotEmpty()) {
                                        ExpressiveDropdownItem(
                                            enabled = isRemoteDownload || installMethod is InstallMethod.DirectInstall || installMethod is InstallMethod.DirectInstallToInactiveSlot,
                                            items = selectedPartitions,
                                            selectedIndex = selectedPartitionIndex,
                                            title = "${stringResource(R.string.install_select_partition)} (${suffix})",
                                            onItemSelected = { index ->
                                                if (isRemoteDownload) {
                                                    remotePartitionSelectionIndex = index
                                                    (installMethod as? InstallMethod.DownloadFile)?.let { method ->
                                                        installMethod = method.copy(partition = remotePartitions.getOrNull(index))
                                                    }
                                                } else {
                                                    hasCustomSelected = true
                                                    partitionSelectionIndex = index
                                                }
                                            },
                                            icon = Icons.Filled.Edit
                                        )
                                    }
                                },
                                {
                                    ExpressiveCheckboxItem(
                                        title = stringResource(id = R.string.allow_shell),
                                        summary = stringResource(id = R.string.allow_shell_summary),
                                        checked = allowShell,
                                        onCheckedChange = { allowShell = it }
                                    )
                                },
                                {
                                    ExpressiveCheckboxItem(
                                        title = stringResource(id = R.string.enable_adb),
                                        summary = stringResource(id = R.string.enable_adb_summary),
                                        checked = enableAdb,
                                        onCheckedChange = { enableAdb = it }
                                    )
                                },
                                {
                                    if (installMethod is InstallMethod.SelectFile) {
                                        ExpressiveCheckboxItem(
                                            title = stringResource(R.string.install_force_backup),
                                            summary = stringResource(R.string.install_force_backup_summary),
                                            checked = forceBackup,
                                            onCheckedChange = { forceBackup = it },
                                        )
                                    }
                                }
                            )
                        )

                        ExpressiveList(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            content = listOf {
                                ExpressiveListItem(
                                    leadingContent = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
                                    headlineContent = { Text(stringResource(id = R.string.custom_kernel_module)) },
                                    supportingContent = {
                                        val selectedLkm = (lkmSelection as? LkmSelection.LkmUri)?.uri?.lastPathSegment
                                        Text(
                                            selectedLkm?.let { stringResource(R.string.selected_lkm, it) }
                                                ?: stringResource(R.string.custom_kernel_module_summary)
                                        )
                                    },
                                    trailingContent = {
                                        Text(stringResource(R.string.choose_file), color = MaterialTheme.colorScheme.primary)
                                    },
                                    onClick = { onLkmUpload() }
                                )
                            }
                        )
                    }
                }
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    enabled = installMethod != null,
                    onClick = { onClickNext() }
                ) { Text(stringResource(id = R.string.install_next)) }

                if (downloadDialogShown) {
                    AlertDialog(
                        onDismissRequest = {
                            if (!remoteProbeLoading) {
                                downloadDialogShown = false
                                installMethod = null
                            }
                        },
                        title = { Text(stringResource(R.string.download_dialog_title)) },
                        text = {
                            Column {
                                Text(stringResource(R.string.download_dialog_msg))
                                OutlinedTextField(
                                    value = downloadUrl,
                                    onValueChange = { downloadUrl = it },
                                    label = { Text("URL") },
                                    singleLine = true,
                                    enabled = !remoteProbeLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (remoteProbeLoading) {
                                    CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !remoteProbeLoading && downloadUrl.isNotBlank(),
                                onClick = {
                                    val url = downloadUrl.trim()
                                    remoteProbeLoading = true
                                    scope.launch {
                                        try {
                                            val result = probeRemoteBootPartitions(url)
                                            if (result.partitions.isEmpty()) {
                                                Toast.makeText(context, R.string.download_no_boot_partition, Toast.LENGTH_LONG).show()
                                            } else {
                                                remotePartitions = result.partitions
                                                val defaultRemoteIndex = result.partitions.indexOf(defaultPartition).coerceAtLeast(0)
                                                remotePartitionSelectionIndex = defaultRemoteIndex
                                                installMethod = InstallMethod.DownloadFile(
                                                    url = url,
                                                    partition = result.partitions[defaultRemoteIndex],
                                                )
                                                downloadDialogShown = false
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.download_probe_failed, e.message.orEmpty()),
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        } finally {
                                            remoteProbeLoading = false
                                        }
                                    }
                                },
                            ) { Text(stringResource(R.string.install_next)) }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !remoteProbeLoading,
                                onClick = {
                                    downloadDialogShown = false
                                    installMethod = null
                                },
                            ) { Text(stringResource(android.R.string.cancel)) }
                        },
                    )
                }
            }
        }
    }
}

sealed class InstallMethod {
    data class SelectFile(
        val uri: Uri? = null,
        override val label: Int = R.string.select_file,
        override val summary: String?
    ) : InstallMethod()

    data object DirectInstall : InstallMethod() {
        override val label: Int
            get() = R.string.direct_install
    }

    data object DirectInstallToInactiveSlot : InstallMethod() {
        override val label: Int
            get() = R.string.install_inactive_slot
    }

    data class AnyKernel(
        val uri: Uri? = null,
        override val label: Int = R.string.anykernel_install,
        override val summary: String? = null
    ) : InstallMethod()

    data class DownloadFile(
        val url: String? = null,
        val partition: String? = null,
        override val label: Int = R.string.download_file,
        override val summary: String? = null,
    ) : InstallMethod()

    abstract val label: Int
    open val summary: String? = null
}

@Composable
private fun SelectInstallMethod(onSelected: (InstallMethod) -> Unit = {}) {
    val rootAvailable = rootAvailable()
    val isAbDevice = produceState(initialValue = false) {
        value = isAbDevice()
    }.value
    val defaultPartitionName = produceState(initialValue = "boot") {
        value = getDefaultPartition()
    }.value
    val selectFileTip = stringResource(
        id = R.string.select_file_tip, defaultPartitionName
    )
    val radioOptions = mutableListOf<InstallMethod>()
    radioOptions.add(InstallMethod.DownloadFile(summary = stringResource(R.string.download_dialog_msg)))
    if (getKernelVersion().isGKI()) {
        radioOptions.add(InstallMethod.SelectFile(summary = selectFileTip))
    }
    if (rootAvailable) {
        if (getKernelVersion().isGKI()) {
            radioOptions.add(InstallMethod.DirectInstall)

            if (isAbDevice) {
                radioOptions.add(InstallMethod.DirectInstallToInactiveSlot)
            }
        }

        radioOptions.add(InstallMethod.AnyKernel())
    }

    var selectedOption by remember { mutableStateOf<InstallMethod?>(null) }
    val selectImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                val option = InstallMethod.SelectFile(uri, summary = selectFileTip)
                selectedOption = option
                onSelected(option)
            }
        }
    }

    val selectAnyKernelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                val option = InstallMethod.AnyKernel(uri)
                selectedOption = option
                onSelected(option)
            }
        }
    }

    val confirmDialog = rememberConfirmDialog(onConfirm = {
        selectedOption = InstallMethod.DirectInstallToInactiveSlot
        onSelected(InstallMethod.DirectInstallToInactiveSlot)
    }, onDismiss = null)
    val dialogTitle = stringResource(id = android.R.string.dialog_alert_title)
    val dialogContent = stringResource(id = R.string.install_inactive_slot_warning)

    val onClick = { option: InstallMethod ->

        when (option) {
            is InstallMethod.SelectFile -> {
                selectImageLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "application/octet-stream"
                })
            }

            is InstallMethod.DirectInstall -> {
                selectedOption = option
                onSelected(option)
            }

            is InstallMethod.DirectInstallToInactiveSlot -> {
                confirmDialog.showConfirm(dialogTitle, dialogContent)
            }

            is InstallMethod.AnyKernel -> {
                selectAnyKernelLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                    addCategory(Intent.CATEGORY_OPENABLE)
                })
            }

            is InstallMethod.DownloadFile -> {
                selectedOption = option
                onSelected(option)
            }
        }
    }

    key(isAbDevice) {
        ExpressiveList(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            content = radioOptions.map { option ->
                {
                    ExpressiveRadioItem(
                        title = stringResource(id = option.label),
                        summary = option.summary,
                        selected = option.javaClass == selectedOption?.javaClass,
                        onClick = {
                            onClick(option)
                        }
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSelectKmiDialog(onSelected: (String?) -> Unit): DialogHandle {
    return rememberCustomDialog { dismiss ->
        val supportedKmi by produceState(initialValue = emptyList<String>()) {
            value = getSupportedKmis()
        }
        val options = supportedKmi.map { value ->
            ListOption(
                titleText = value
            )
        }

        var selection by remember { mutableStateOf<String?>(null) }
        ListDialog(state = rememberUseCaseState(visible = true, onFinishedRequest = {
            onSelected(selection)
        }, onCloseRequest = {
            dismiss()
        }), header = Header.Default(
            title = stringResource(R.string.select_kmi),
        ), selection = ListSelection.Single(
            showRadioButtons = true,
            options = options,
        ) { _, option ->
            selection = option.titleText
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onBack: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        title = { Text(stringResource(R.string.install)) }, navigationIcon = {
            IconButton(
                onClick = onBack
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Composable
@Preview
fun SelectInstallPreview() {
    InstallScreen(EmptyDestinationsNavigator)
}

private fun isKoFile(context: Context, uri: Uri): Boolean {
    val seg = uri.lastPathSegment ?: ""
    if (seg.endsWith(".ko", ignoreCase = true)) return true

    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx != -1 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                name?.endsWith(".ko", ignoreCase = true) == true
            } else {
                false
            }
        } ?: false
    } catch (_: Throwable) {
        false
    }
}
