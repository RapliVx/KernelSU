package me.weishu.kernelsu.ui.screen

import androidx.compose.material.icons.filled.Refresh

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.RemoveModerator
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import com.maxkeppeker.sheets.core.models.base.Header
import com.maxkeppeker.sheets.core.models.base.IconSource
import com.maxkeppeker.sheets.core.models.base.rememberUseCaseState
import com.maxkeppeler.sheets.list.ListDialog
import com.maxkeppeler.sheets.list.models.ListOption
import com.maxkeppeler.sheets.list.models.ListSelection
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.AppProfileTemplateScreenDestination
import com.ramcosta.composedestinations.generated.destinations.ThemeSettingsScreenDestination
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.generated.destinations.QuickShellScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.util.SelinuxHideManager
import androidx.compose.runtime.collectAsState
import me.weishu.kernelsu.ui.component.AboutDialog
import me.weishu.kernelsu.ui.component.ConfirmResult
import me.weishu.kernelsu.ui.component.DialogHandle
import me.weishu.kernelsu.ui.component.ExpressiveDropdownItem
import me.weishu.kernelsu.ui.component.ExpressiveList
import me.weishu.kernelsu.ui.component.ExpressiveSwitchItem
import me.weishu.kernelsu.ui.component.ExpressiveListItem
import me.weishu.kernelsu.ui.component.ExpressiveRadioItem
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.component.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.rememberCustomDialog
import me.weishu.kernelsu.ui.component.rememberLoadingDialog
import me.weishu.kernelsu.ui.util.execKsud
import me.weishu.kernelsu.ui.util.getFeatureStatus
import me.weishu.kernelsu.ui.LocalBottomBarScrollDown
import me.weishu.kernelsu.ui.util.LocalSnackbarHost
import me.weishu.kernelsu.ui.util.getBugreportFile
import me.weishu.kernelsu.ui.util.getFeaturePersistValue
import me.weishu.kernelsu.ui.util.getFeatureValue
import me.weishu.kernelsu.ui.util.SELinuxMode
import me.weishu.kernelsu.ui.util.getSELinuxModeRaw
import me.weishu.kernelsu.ui.util.setSELinuxMode
import me.weishu.kernelsu.ui.util.isWebuiModuleInstalled
import me.weishu.kernelsu.ui.webui.WebUIActivity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.core.net.toUri

/**
 * @author weishu
 * @date 2023/1/1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun SettingScreen(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    LaunchedEffect(Unit) {
        SelinuxHideManager.fetchState()
    }
    
    val selinuxHideStatusEvent by SelinuxHideManager.statusEvent.collectAsState()
    LaunchedEffect(selinuxHideStatusEvent) {
        selinuxHideStatusEvent?.let { status ->
            if (status == -android.system.OsConstants.EAGAIN) {
                android.widget.Toast.makeText(context, R.string.settings_selinux_hide_reboot_required, android.widget.Toast.LENGTH_LONG).show()
            } else if (status != 0) {
                android.widget.Toast.makeText(context, context.getString(R.string.settings_selinux_hide_failed, status), android.widget.Toast.LENGTH_LONG).show()
            }
            SelinuxHideManager.clearStatusEvent()
        }
    }
    
    val dpiScale = 1.0f

    val systemDensity = LocalDensity.current
    val customDensity = remember(systemDensity, dpiScale) {
        Density(
            density = systemDensity.density * dpiScale,
            fontScale = systemDensity.fontScale * dpiScale
        )
    }

    CompositionLocalProvider(LocalDensity provides customDensity) {
        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
        val snackBarHost = LocalSnackbarHost.current
        val bottomBarScrollDown = LocalBottomBarScrollDown.current
        val scrollState = rememberScrollState()

        LaunchedEffect(scrollState.value, scrollState.maxValue) {
            if (scrollState.value == 0 || scrollState.maxValue == 0) {
                bottomBarScrollDown.value = false
            }
        }

        Scaffold(
            topBar = {
                TopBar(
                    scrollBehavior = scrollBehavior
                )
            },
            snackbarHost = { SnackbarHost(snackBarHost) },
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        ) { paddingValues ->
            val aboutDialog = rememberCustomDialog {
                AboutDialog(it)
            }
            val loadingDialog = rememberLoadingDialog()
            val uninstallConfirmDialog = rememberConfirmDialog()

            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(scrollState)
            ) {

                val exportBugreportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/gzip")
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch(Dispatchers.IO) {
                        loadingDialog.show()
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            getBugreportFile(context).inputStream().use {
                                it.copyTo(output)
                            }
                        }
                        loadingDialog.hide()
                        snackBarHost.showSnackbar(context.getString(R.string.log_saved))
                    }
                }

                val uninstallDialog = rememberUninstallDialog { uninstallType ->
                    scope.launch {
                        val result = uninstallConfirmDialog.awaitConfirm(
                            title = context.getString(uninstallType.title),
                            content = context.getString(uninstallType.message)
                        )
                        if (result == ConfirmResult.Confirmed) {
                            loadingDialog.withLoading {
                                when (uninstallType) {
                                    UninstallType.PERMANENT -> navigator.navigate(
                                        FlashScreenDestination(FlashIt.FlashUninstall)
                                    )
                                    UninstallType.RESTORE_STOCK_IMAGE -> navigator.navigate(
                                        FlashScreenDestination(FlashIt.FlashRestore)
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                KsuIsValid {
                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf(
//                        {
//                            var checkUpdate by rememberSaveable {
//                                mutableStateOf(
//                                    prefs.getBoolean("check_update", true)
//                                )
//                            }
//                            ExpressiveSwitchItem(
//                                icon = Icons.Filled.Update,
//                                title = stringResource(id = R.string.settings_check_update),
//                                summary = stringResource(id = R.string.settings_check_update_summary),
//                                checked = checkUpdate,
//                                onCheckedChange = { bool ->
//                                    prefs.edit { putBoolean("check_update", bool)z }
//                                    checkUpdate = bool
//                                }
//                            )
//                        },
                            {
                                var checkModuleUpdate by rememberSaveable {
                                    mutableStateOf(prefs.getBoolean("module_check_update", true))
                                }
                                ExpressiveSwitchItem(
                                    icon = Icons.Rounded.UploadFile,
                                    title = stringResource(id = R.string.settings_module_check_update),
                                    summary = stringResource(id = R.string.settings_check_update_summary),
                                    checked = checkModuleUpdate,
                                    onCheckedChange = { bool ->
                                        prefs.edit { putBoolean("module_check_update", bool) }
                                        checkModuleUpdate = bool
                                    }
                                )
                            }
                        )
                    )
                }

                val theme = stringResource(id = R.string.settings_theme)
                val themeSummary = stringResource(id = R.string.settings_theme_summary)
                ExpressiveList(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    content = listOf {
                        ExpressiveListItem(
                            onClick = { navigator.navigate(ThemeSettingsScreenDestination) },
                            headlineContent = { Text(theme) },
                            supportingContent = { Text(themeSummary) },
                            leadingContent = { Icon(Icons.Filled.Palette, theme) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                )

                KsuIsValid {
                    val quickShell = stringResource(R.string.quick_shell)
                    val quickShellSummary = stringResource(R.string.quick_shell_summary)
                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf {
                            ExpressiveListItem(
                                onClick = { navigator.navigate(QuickShellScreenDestination) },
                                headlineContent = { Text(quickShell) },
                                supportingContent = { Text(quickShellSummary) },
                                leadingContent = { Icon(Icons.Outlined.Terminal, quickShell) },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        null
                                    )
                                }
                            )
                        }
                    )
                }

                val profileTemplate = stringResource(id = R.string.settings_profile_template)
                val profileTemplateSummary = stringResource(id = R.string.settings_profile_template_summary)
                KsuIsValid {
                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf {
                            ExpressiveListItem(
                                onClick = { navigator.navigate(AppProfileTemplateScreenDestination) },
                                headlineContent = { Text(profileTemplate) },
                                supportingContent = { Text(profileTemplateSummary) },
                                leadingContent = { Icon(Icons.Filled.Fence, profileTemplate) },
                                trailingContent = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        null
                                    )
                                }
                            )
                        }
                    )
                }

                val isToolKitInstalled by produceState(initialValue = false) {
                    value = isWebuiModuleInstalled("ksu_toolkit")
                }
                val isKpatchNextInstalled by produceState(initialValue = false) {
                    value = isWebuiModuleInstalled("KPatch-Next")
                }
                val webUILauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { }
                
                if (isToolKitInstalled || isKpatchNextInstalled) {
                    val ksuToolkitTitle = stringResource(R.string.settings_kernelsu_toolkit)
                    val ksuToolkitSummary = stringResource(R.string.settings_kernelsu_toolkit_summary)
                    val kpatchNextTitle = stringResource(R.string.settings_kpatch_next)
                    val kpatchNextSummary = stringResource(R.string.settings_kpatch_nextt_summary)
                    
                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf (
                            {
                                if (isToolKitInstalled) {
                                    ExpressiveListItem(
                                        onClick = {
                                            webUILauncher.launch(
                                                Intent(context, WebUIActivity::class.java)
                                                    .setData("kernelsu://webui/ksu_toolkit".toUri())
                                                    .putExtra("id", "ksu_toolkit")
                                                    .putExtra("name", "KernelSU Toolkit")
                                            )
                                        },
                                        headlineContent = { Text(ksuToolkitTitle) },
                                        supportingContent = { Text(ksuToolkitSummary) },
                                        leadingContent = {
                                            Icon(Icons.Filled.Build, ksuToolkitTitle)
                                        },
                                        trailingContent = {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                                        }
                                    )
                                }
                            },
                            {
                                if (isKpatchNextInstalled) {
                                    ExpressiveListItem(
                                        onClick = {
                                            webUILauncher.launch(
                                                Intent(context, WebUIActivity::class.java)
                                                    .setData("kernelsu://webui/KPatch-Next".toUri())
                                                    .putExtra("id", "KPatch-Next")
                                                    .putExtra("name", "KPatch-Next")
                                            )
                                        },
                                        headlineContent = { Text(kpatchNextTitle) },
                                        supportingContent = { Text(kpatchNextSummary) },
                                        leadingContent = {
                                            Icon(Icons.Filled.Build, kpatchNextTitle)
                                        },
                                        trailingContent = {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                                        }
                                    )
                                }
                            }
                        )
                    )
                }

                KsuIsValid {
                    val modeItems = remember {
                        listOf(
                            context.getString(R.string.settings_mode_default),
                            context.getString(R.string.settings_mode_temp_enable),
                            context.getString(R.string.settings_mode_always_enable),
                        )
                    }

                    val selinuxHideState by SelinuxHideManager.selinuxHideState.collectAsState()
                    val avcSpoofStatus by produceState(initialValue = "") {
                        value = getFeatureStatus("avc_spoof")
                    }
                    
                    val adbRootStatus by me.weishu.kernelsu.ui.util.AdbRootManager.adbRootStatus.collectAsState()
                    val adbRootState by me.weishu.kernelsu.ui.util.AdbRootManager.adbRootState.collectAsState()
                    
                    LaunchedEffect(Unit) {
                        me.weishu.kernelsu.ui.util.AdbRootManager.fetchState()
                    }

                    val listContent = buildList<@Composable () -> Unit> {
                        add {
                            var useSoftReboot by rememberSaveable { mutableStateOf(prefs.getBoolean("use_soft_reboot", false)) }
                            ExpressiveSwitchItem(
                                icon = Icons.Filled.Refresh,
                                title = stringResource(id = R.string.settings_soft_reboot),
                                summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                checked = useSoftReboot,
                                onCheckedChange = {
                                    useSoftReboot = it
                                    prefs.edit().putBoolean("use_soft_reboot", it).apply()
                                }
                            )
                        }

                        if (adbRootState != null) {
                            add {
                                val adbRootSummary = when (adbRootStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_adb_root_summary)
                                }
                                val isProcessing by me.weishu.kernelsu.ui.util.AdbRootManager.isProcessing.collectAsState()
                                ExpressiveSwitchItem(
                                    icon = Icons.Filled.Adb,
                                    title = stringResource(id = R.string.settings_adb_root),
                                    summary = adbRootSummary,
                                    enabled = adbRootStatus == "supported" && !isProcessing,
                                    checked = adbRootState == true,
                                    onCheckedChange = { isChecked ->
                                        me.weishu.kernelsu.ui.util.AdbRootManager.setAdbRoot(isChecked)
                                    }
                                )
                            }
                        }

                        add {
                            val currentSuEnabled = remember { Natives.isSuEnabled() }
                            var suCompatMode by rememberSaveable { mutableIntStateOf(if (!currentSuEnabled) 1 else 0) }
                            val suPersistValue by produceState(initialValue = null as Long?) {
                                value = getFeaturePersistValue("su_compat")
                            }
                            LaunchedEffect(suPersistValue) {
                                suPersistValue?.let { v ->
                                    suCompatMode = if (v == 0L) 2 else if (!currentSuEnabled) 1 else 0
                                }
                            }
                            val suStatus by produceState(initialValue = "") {
                                value = getFeatureStatus("su_compat")
                            }
                            val suSummary = when (suStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_disable_su_summary)
                            }
                            ExpressiveDropdownItem(
                                icon = Icons.Filled.RemoveModerator,
                                title = stringResource(id = R.string.settings_disable_su),
                                summary = suSummary,
                                items = modeItems,
                                enabled = suStatus == "supported",
                                selectedIndex = suCompatMode,
                                onItemSelected = { index ->
                                    when (index) {
                                        0 -> if (Natives.setSuEnabled(true)) {
                                            execKsud("feature save", true)
                                            prefs.edit { putInt("su_compat_mode", 0) }
                                            suCompatMode = 0
                                        }
                                        1 -> if (Natives.setSuEnabled(true)) {
                                            execKsud("feature save", true)
                                            if (Natives.setSuEnabled(false)) {
                                                prefs.edit { putInt("su_compat_mode", 0) }
                                                suCompatMode = 1
                                            }
                                        }
                                        2 -> if (Natives.setSuEnabled(false)) {
                                            execKsud("feature save", true)
                                            prefs.edit { putInt("su_compat_mode", 2) }
                                            suCompatMode = 2
                                        }
                                    }
                                }
                            )
                        }

                        add {
                            val shellSuStatus by produceState(initialValue = "") {
                                value = getFeatureStatus("shell_su_adb_only")
                            }
                            val shellSuValue by produceState(initialValue = null as Long?) {
                                value = getFeatureValue("shell_su_adb_only")
                            }
                            val shellSuPersistValue by produceState(initialValue = null as Long?) {
                                value = getFeaturePersistValue("shell_su_adb_only")
                            }
                            var shellSuEnabled by rememberSaveable { mutableStateOf(false) }
                            LaunchedEffect(shellSuStatus, shellSuValue, shellSuPersistValue) {
                                val value = if (shellSuStatus == "forced") {
                                    shellSuValue
                                } else {
                                    shellSuPersistValue ?: shellSuValue
                                }
                                value?.let { shellSuEnabled = it != 0L }
                            }
                            val summary = when (shellSuStatus) {
                                "unsupported" -> stringResource(R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(R.string.feature_status_managed_summary)
                                "forced" -> stringResource(R.string.feature_status_forced_summary)
                                else -> stringResource(R.string.settings_shell_su_adb_only_summary)
                            }
                            ExpressiveSwitchItem(
                                icon = Icons.Filled.Adb,
                                title = stringResource(R.string.settings_shell_su_adb_only),
                                summary = summary,
                                checked = shellSuEnabled,
                                enabled = shellSuStatus == "supported",
                                onCheckedChange = { enabled ->
                                    if (execKsud("feature set shell_su_adb_only ${if (enabled) 1 else 0}", true)) {
                                        execKsud("feature save", true)
                                        shellSuEnabled = enabled
                                    }
                                }
                            )
                        }

                        add {
                            val currentUmountEnabled = remember { Natives.isKernelUmountEnabled() }
                            var kernelUmountMode by rememberSaveable { mutableIntStateOf(if (!currentUmountEnabled) 1 else 0) }
                            val umountPersistValue by produceState(initialValue = null as Long?) {
                                value = getFeaturePersistValue("kernel_umount")
                            }
                            LaunchedEffect(umountPersistValue) {
                                umountPersistValue?.let { v ->
                                    kernelUmountMode = if (v == 0L) 2 else if (!currentUmountEnabled) 1 else 0
                                }
                            }
                            val umountStatus by produceState(initialValue = "") {
                                value = getFeatureStatus("kernel_umount")
                            }
                            val umountSummary = when (umountStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_disable_kernel_umount_summary)
                            }
                            ExpressiveDropdownItem(
                                icon = Icons.Filled.RemoveCircle,
                                title = stringResource(id = R.string.settings_disable_kernel_umount),
                                summary = umountSummary,
                                items = modeItems,
                                enabled = umountStatus == "supported",
                                selectedIndex = kernelUmountMode,
                                onItemSelected = { index ->
                                    when (index) {
                                        0 -> if (Natives.setKernelUmountEnabled(true)) {
                                            execKsud("feature save", true)
                                            prefs.edit { putInt("kernel_umount_mode", 0) }
                                            kernelUmountMode = 0
                                        }
                                        1 -> if (Natives.setKernelUmountEnabled(true)) {
                                            execKsud("feature save", true)
                                            if (Natives.setKernelUmountEnabled(false)) {
                                                prefs.edit { putInt("kernel_umount_mode", 0) }
                                                kernelUmountMode = 1
                                            }
                                        }
                                        2 -> if (Natives.setKernelUmountEnabled(false)) {
                                            execKsud("feature save", true)
                                            prefs.edit { putInt("kernel_umount_mode", 2) }
                                            kernelUmountMode = 2
                                        }
                                    }
                                }
                            )
                        }

                        if (avcSpoofStatus == "supported" || avcSpoofStatus == "forced") {
                            add {
                                val currentAvcSpoofEnabled = remember { Natives.isAvcSpoofEnabled() }
                                var avcSpoofMode by rememberSaveable { mutableIntStateOf(if (!currentAvcSpoofEnabled) 1 else 0) }
                                val avcSpoofPersistValue by produceState(initialValue = null as Long?) {
                                    value = getFeaturePersistValue("avc_spoof")
                                }
                                LaunchedEffect(avcSpoofStatus, avcSpoofPersistValue) {
                                    if (avcSpoofStatus == "forced") {
                                        avcSpoofMode = if (currentAvcSpoofEnabled) 0 else 2
                                    } else {
                                        avcSpoofPersistValue?.let { v ->
                                            avcSpoofMode = if (v == 0L) 2 else if (!currentAvcSpoofEnabled) 1 else 0
                                        }
                                    }
                                }
                                val avcSpoofSummary = if (avcSpoofStatus == "forced") {
                                    stringResource(R.string.feature_status_forced_summary)
                                } else {
                                    stringResource(id = R.string.settings_disable_avc_spoof_summary)
                                }
                                ExpressiveDropdownItem(
                                    icon = Icons.AutoMirrored.Filled.Article,
                                    title = stringResource(id = R.string.settings_disable_avc_spoof),
                                    summary = avcSpoofSummary,
                                    items = modeItems,
                                    enabled = avcSpoofStatus == "supported",
                                    selectedIndex = avcSpoofMode,
                                    onItemSelected = { index ->
                                        when (index) {
                                            0 -> if (Natives.setAvcSpoofEnabled(true)) {
                                                execKsud("feature save", true)
                                                prefs.edit { putInt("avc_spoof_mode", 0) }
                                                avcSpoofMode = 0
                                            }
                                            1 -> if (Natives.setAvcSpoofEnabled(true)) {
                                                execKsud("feature save", true)
                                                if (Natives.setAvcSpoofEnabled(false)) {
                                                    prefs.edit { putInt("avc_spoof_mode", 1) }
                                                    avcSpoofMode = 1
                                                }
                                            }
                                            2 -> if (Natives.setAvcSpoofEnabled(false)) {
                                                execKsud("feature save", true)
                                                prefs.edit { putInt("avc_spoof_mode", 2) }
                                                avcSpoofMode = 2
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        if (selinuxHideState != null) {
                            add {
                                val isProcessing by SelinuxHideManager.isProcessing.collectAsState()
                                ExpressiveSwitchItem(
                                    icon = Icons.Filled.Policy,
                                    title = stringResource(id = R.string.settings_selinux_hide),
                                    summary = stringResource(id = R.string.settings_selinux_hide_summary),
                                    checked = selinuxHideState == true,
                                    enabled = !isProcessing,
                                    onCheckedChange = { isChecked ->
                                        SelinuxHideManager.setSelinuxHide(isChecked) { cmd, root ->
                                            execKsud(cmd, root)
                                        }
                                    }
                                )
                            }
                        }


                    }

                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listContent
                    )
                }

                KsuIsValid {
                    var selinuxMode by rememberSaveable { mutableStateOf(SELinuxMode.Unknown) }
                    var showSelinuxDialog by rememberSaveable { mutableStateOf(false) }

                    LaunchedEffect(Unit) {
                        selinuxMode = withContext(Dispatchers.IO) { getSELinuxModeRaw() }
                    }

                    val selinuxTitle = stringResource(R.string.settings_selinux)
                    val selinuxSummary = stringResource(R.string.settings_selinux_summary)
                    val selinuxDialogTitle = stringResource(R.string.settings_selinux_dialog_title)
                    val enforcingText = stringResource(R.string.selinux_status_enforcing)
                    val permissiveText = stringResource(R.string.selinux_status_permissive)
                    val disabledText = stringResource(R.string.selinux_status_disabled)
                    val unknownText = stringResource(R.string.selinux_status_unknown)
                    val cancelText = stringResource(android.R.string.cancel)
                    val setFailedText = stringResource(R.string.settings_selinux_set_failed)

                    val selinuxStatusText = when (selinuxMode) {
                        SELinuxMode.Enforcing -> enforcingText
                        SELinuxMode.Permissive -> permissiveText
                        SELinuxMode.Disabled -> disabledText
                        SELinuxMode.Unknown -> unknownText
                    }

                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf {
                            ExpressiveListItem(
                                onClick = {
                                    if (selinuxMode != SELinuxMode.Disabled && selinuxMode != SELinuxMode.Unknown) {
                                        showSelinuxDialog = true
                                    }
                                },
                                headlineContent = { Text(selinuxTitle) },
                                supportingContent = { Text(selinuxSummary) },
                                leadingContent = {
                                    Icon(
                                        Icons.Filled.Security,
                                        contentDescription = selinuxTitle
                                    )
                                },
                                trailingContent = {
                                    Text(
                                        text = selinuxStatusText,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            )
                        }
                    )

                    if (showSelinuxDialog) {
                        AlertDialog(
                            onDismissRequest = { showSelinuxDialog = false },
                            icon = {
                                Icon(
                                    Icons.Filled.Security,
                                    contentDescription = null
                                )
                            },
                            title = { Text(selinuxDialogTitle) },
                            text = {
                                Column {
                                    ExpressiveRadioItem(
                                        title = enforcingText,
                                        selected = selinuxMode == SELinuxMode.Enforcing,
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                if (setSELinuxMode(SELinuxMode.Enforcing)) {
                                                    selinuxMode = SELinuxMode.Enforcing
                                                } else {
                                                    snackBarHost.showSnackbar(setFailedText)
                                                }
                                            }
                                            showSelinuxDialog = false
                                        }
                                    )
                                    ExpressiveRadioItem(
                                        title = permissiveText,
                                        selected = selinuxMode == SELinuxMode.Permissive,
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                if (setSELinuxMode(SELinuxMode.Permissive)) {
                                                    selinuxMode = SELinuxMode.Permissive
                                                } else {
                                                    snackBarHost.showSnackbar(setFailedText)
                                                }
                                            }
                                            showSelinuxDialog = false
                                        }
                                    )
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showSelinuxDialog = false }) {
                                    Text(cancelText)
                                }
                            }
                        )
                    }
                }

                KsuIsValid {
                    val umountTitle = stringResource(id = R.string.settings_umount_modules_default)
                    val umountSummary = stringResource(id = R.string.settings_umount_modules_default_summary)
                    val webDebugTitle = stringResource(id = R.string.enable_web_debugging)
                    val webDebugSummary = stringResource(id = R.string.enable_web_debugging_summary)

                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf(
                            {
                                var umountChecked by rememberSaveable {
                                    mutableStateOf(Natives.isDefaultUmountModules())
                                }
                                ExpressiveSwitchItem(
                                    icon = Icons.Filled.FolderDelete,
                                    title = umountTitle,
                                    summary = umountSummary,
                                    checked = umountChecked,
                                    onCheckedChange = {
                                        if (Natives.setDefaultUmountModules(it)) {
                                            umountChecked = it
                                        }
                                    }
                                )
                            },
                            {
                                var enableWebDebugging by rememberSaveable {
                                    mutableStateOf(
                                        prefs.getBoolean("enable_web_debugging", false)
                                    )
                                }
                                ExpressiveSwitchItem(
                                    icon = Icons.Filled.DeveloperMode,
                                    title = webDebugTitle,
                                    summary = webDebugSummary,
                                    checked = enableWebDebugging,
                                    onCheckedChange = {
                                        prefs.edit { putBoolean("enable_web_debugging", it) }
                                        enableWebDebugging = it
                                    }
                                )
                            },
                            {
                                var autoJailbreak by rememberSaveable { mutableStateOf(prefs.getBoolean("auto_jailbreak", false)) }
                                ExpressiveSwitchItem(
                                    icon = Icons.Filled.Security,
                                    title = stringResource(id = R.string.settings_auto_jailbreak),
                                    summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                    checked = autoJailbreak,
                                    onCheckedChange = {
                                        autoJailbreak = it
                                        prefs.edit().putBoolean("auto_jailbreak", it).apply()
                                        try {
                                            val component = android.content.ComponentName(context, me.weishu.kernelsu.magica.BootCompletedReceiver::class.java)
                                            val state = if (it) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                            context.packageManager.setComponentEnabledSetting(component, state, android.content.pm.PackageManager.DONT_KILL_APP)
                                        } catch (e: Exception) {
                                            android.util.Log.e("Settings", "Failed to toggle Auto Jailbreak", e)
                                        }
                                    }
                                )
                            }
                        )
                    )
                }

                if (Natives.isLkmMode) {
                    val uninstall = stringResource(id = R.string.settings_uninstall)
                    ExpressiveList(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        content = listOf(
                            {
                                ExpressiveListItem(
                                    onClick = { uninstallDialog.show() },
                                    headlineContent = { Text(uninstall) },
                                    leadingContent = { Icon(Icons.Filled.Delete, uninstall) }
                                )
                            }
                        )
                    )
                }



                var showBottomsheet by remember { mutableStateOf(false) }
                val sendLogTitle = stringResource(id = R.string.send_log)
                val aboutTitle = stringResource(id = R.string.about)
                
                ExpressiveList(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    content = listOf(
                        {
                            ExpressiveListItem(
                                onClick = { showBottomsheet = true },
                                headlineContent = { Text(sendLogTitle) },
                                leadingContent = {
                                    Icon(
                                        Icons.Filled.BugReport,
                                        sendLogTitle
                                    )
                                },
                            )
                        },
                        {
                            ExpressiveListItem(
                                onClick = { aboutDialog.show() },
                                headlineContent = { Text(aboutTitle) },
                                leadingContent = {
                                    Icon(
                                        Icons.Filled.ContactPage,
                                        aboutTitle
                                    )
                                },
                            )
                        }
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (showBottomsheet) {
                    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd_HH_mm") }
                    val saveLogTitle = stringResource(id = R.string.save_log)

                    ModalBottomSheet(
                        onDismissRequest = { showBottomsheet = false },
                        content = {
                            Row(
                                modifier = Modifier
                                    .padding(10.dp)
                                    .align(Alignment.CenterHorizontally)

                            ) {
                                Box {
                                    Column(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .clickable {
                                                val current = LocalDateTime.now().format(dateFormatter)
                                                exportBugreportLauncher.launch("KernelSU_bugreport_${current}.tar.gz")
                                                showBottomsheet = false
                                            }
                                    ) {
                                        Icon(
                                            Icons.Filled.Save,
                                            contentDescription = null,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                        Text(
                                            text = saveLogTitle,
                                            modifier = Modifier.padding(top = 16.dp),
                                            textAlign = TextAlign.Center.also {
                                                LineHeightStyle(
                                                    alignment = LineHeightStyle.Alignment.Center,
                                                    trim = LineHeightStyle.Trim.None
                                                )
                                            }

                                        )
                                    }
                                }
                                Box {
                                    Column(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .clickable {
                                                scope.launch {
                                                    val bugreport = loadingDialog.withLoading {
                                                        withContext(Dispatchers.IO) {
                                                            getBugreportFile(context)
                                                        }
                                                    }

                                                    val uri: Uri =
                                                        FileProvider.getUriForFile(
                                                            context,
                                                            "${BuildConfig.APPLICATION_ID}.fileprovider",
                                                            bugreport
                                                        )

                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        setDataAndType(uri, "application/gzip")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }

                                                    context.startActivity(
                                                        Intent.createChooser(
                                                            shareIntent,
                                                            sendLogTitle
                                                        )
                                                    )
                                                }
                                            }
                                    ) {
                                        Icon(
                                            Icons.Filled.Share,
                                            contentDescription = null,
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        )
                                        Text(
                                            text = sendLogTitle,
                                            modifier = Modifier.padding(top = 16.dp),
                                            textAlign = TextAlign.Center.also {
                                                LineHeightStyle(
                                                    alignment = LineHeightStyle.Alignment.Center,
                                                    trim = LineHeightStyle.Trim.None
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

enum class UninstallType(val title: Int, val message: Int, val icon: ImageVector) {
    PERMANENT(
        R.string.settings_uninstall_permanent,
        R.string.settings_uninstall_permanent_message,
        Icons.Filled.DeleteForever
    ),
    RESTORE_STOCK_IMAGE(
        R.string.settings_restore_stock_image,
        R.string.settings_restore_stock_image_message,
        Icons.AutoMirrored.Filled.Undo
    ),
    NONE(0, 0, Icons.Filled.Delete)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberUninstallDialog(onSelected: (UninstallType) -> Unit): DialogHandle {
    return rememberCustomDialog { dismiss ->
        val options = listOf(
            UninstallType.PERMANENT,
            UninstallType.RESTORE_STOCK_IMAGE
        )
        val listOptions = options.map {
            ListOption(
                titleText = stringResource(it.title),
                subtitleText = if (it.message != 0) stringResource(it.message) else null,
                icon = IconSource(it.icon)
            )
        }

        var selection = UninstallType.NONE
        ListDialog(state = rememberUseCaseState(visible = true, onFinishedRequest = {
            if (selection != UninstallType.NONE) {
                onSelected(selection)
            }
        }, onCloseRequest = {
            dismiss()
        }), header = Header.Default(
            title = stringResource(R.string.settings_uninstall),
        ), selection = ListSelection.Single(
            showRadioButtons = false,
            options = listOptions,
        ) { index, _ ->
            selection = options[index]
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.settings),
                fontWeight = FontWeight.Bold
            )
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Preview
@Composable
private fun SettingsPreview() {
    SettingScreen(EmptyDestinationsNavigator)
}

@Preview(showBackground = true)
@Composable
private fun SELinuxDialogPreview() {
    val title = "Set SELinux Mode"
    val enforcingText = "Enforcing"
    val permissiveText = "Permissive"
    val cancelText = "Cancel"

    MaterialTheme {
        AlertDialog(
            onDismissRequest = { },
            icon = {
                Icon(
                    Icons.Filled.Security,
                    contentDescription = null
                )
            },
            title = { Text(title) },
            text = {
                Column {
                    ExpressiveRadioItem(
                        title = enforcingText,
                        selected = true,
                        onClick = { }
                    )
                    ExpressiveRadioItem(
                        title = permissiveText,
                        selected = false,
                        onClick = { }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { }) {
                    Text(cancelText)
                }
            }
        )
    }
}
