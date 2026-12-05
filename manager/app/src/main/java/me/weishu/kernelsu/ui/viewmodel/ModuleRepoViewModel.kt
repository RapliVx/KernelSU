package me.weishu.kernelsu.ui.viewmodel

import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.model.RepoModule as RegistryModule
import me.weishu.kernelsu.data.repository.ModuleRepoRepositoryImpl
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.HanziToPinyin

class ModuleRepoViewModel : ViewModel() {

    companion object {
        private const val TAG = "ModuleRepoViewModel"
        private val repository = ModuleRepoRepositoryImpl()
    }

    @Immutable
    data class Author(
        val name: String,
        val link: String,
    )

    @Immutable
    data class ReleaseAsset(
        val name: String,
        val downloadUrl: String,
        val size: Long
    )

    @Immutable
    data class RepoModule(
        val moduleId: String,
        val moduleName: String,
        val authors: String,
        val authorList: List<Author>,
        val summary: String,
        val repoUrl: String?,
        val license: String?,
        val bannerUrl: String?,
        val repoType: String,
        val metamodule: Boolean = false,
        val stargazerCount: Int = 0,
        val updatedAt: String = "",
        val createdAt: String = "",
        val latestRelease: String = "",
        val latestReleaseTime: String = "",
        val latestVersionCode: Int = 0,
        val latestAsset: ReleaseAsset? = null,
        val isScript: Boolean = false,
        val latestAssetSha256: String = "",
    )

    private val _modules = mutableStateOf<List<RepoModule>>(emptyList())
    val modules: State<List<RepoModule>> = _modules

    var search by mutableStateOf(TextFieldValue(""))

    val filteredModules by derivedStateOf {
        val searchText = search.text
        modules.value.filter { module ->
            module.moduleId.contains(searchText, true) || module.moduleName.contains(searchText, true) ||
                    HanziToPinyin.getInstance().toPinyinString(module.moduleName).contains(searchText, true) ||
                    module.summary.contains(searchText, true) || module.authors.contains(searchText, true)
        }
    }

    var isRefreshing by mutableStateOf(false)
        private set

    private fun RegistryModule.toLegacyModule(): RepoModule = RepoModule(
        moduleId = moduleId,
        moduleName = moduleName,
        authors = authors,
        authorList = authorList.map { Author(it.name, it.link) },
        summary = summary,
        repoUrl = starsRepository?.let { "https://github.com/$it" }.orEmpty(),
        license = null,
        bannerUrl = iconUrl,
        repoType = when {
            isScript -> "SCRIPT"
            metamodule -> "META"
            else -> tags.firstOrNull()?.uppercase() ?: "MODULE"
        },
        metamodule = metamodule,
        stargazerCount = stars ?: 0,
        updatedAt = latestReleaseTime,
        createdAt = "",
        latestRelease = latestVersion,
        latestReleaseTime = latestReleaseTime,
        latestVersionCode = latestVersionCode,
        latestAsset = null,
        isScript = isScript,
    )

    fun refresh() {
        viewModelScope.launch {
            withContext(Dispatchers.Main) { isRefreshing = true }

            val parsed = withContext(Dispatchers.IO) {
                repository.fetchModules().getOrNull()?.modules?.map { it.toLegacyModule() }
            }

            withContext(Dispatchers.Main) {
                if (parsed != null) {
                    _modules.value = parsed
                } else {
                    if (_modules.value.isEmpty()) {
                        Toast.makeText(ksuApp, R.string.network_offline, Toast.LENGTH_SHORT).show()
                    }
                }
                isRefreshing = false
            }
        }
    }

}
