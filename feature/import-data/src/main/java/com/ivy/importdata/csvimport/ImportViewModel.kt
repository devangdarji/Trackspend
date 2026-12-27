package com.ivy.importdata.csvimport

import android.content.Context
import android.net.Uri
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.base.Toaster
import com.ivy.frp.test.TestIdlingResource
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.legacy.utils.asLiveData
import com.ivy.base.legacy.getFileName
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.Navigation
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import com.ivy.wallet.domain.deprecated.logic.csv.CSVNormalizer
import com.ivy.data.file.FileSystem
import com.ivy.data.backup.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val ivyContext: com.ivy.legacy.IvyWalletCtx,
    private val nav: Navigation,
    private val fileReader: FileSystem,
    private val csvNormalizer: CSVNormalizer,
    private val csvMapper: CSVMapper,
    private val csvImporter: CSVImporter,
    private val backupDataUseCase: BackupDataUseCase,
    private val toaster: Toaster,
) : ViewModel() {
    private val _importStep = MutableLiveData<ImportStep>()
    val importStep = _importStep.asLiveData()

    private val _importType = MutableLiveData<ImportType>()
    val importType = _importType.asLiveData()

    private val _importProgressPercent = MutableLiveData<Int>()
    val importProgressPercent = _importProgressPercent.asLiveData()

    private val _importResult = MutableLiveData<ImportResult>()
    val importResult = _importResult.asLiveData()

    private val _passwordPromptVisible = MutableLiveData(false)
    val passwordPromptVisible = _passwordPromptVisible.asLiveData()

    private val _passwordError = MutableLiveData<String?>(null)
    val passwordError = _passwordError.asLiveData()

    private var pendingEncryptedUri: Uri? = null

    fun start(screen: ImportScreen) {
        nav.onBackPressed[screen] = {
            when (importStep.value) {
                ImportStep.IMPORT_FROM -> false
                ImportStep.INSTRUCTIONS -> {
                    _importStep.value = ImportStep.IMPORT_FROM
                    true
                }

                ImportStep.LOADING -> {
                    // do nothing, disable back
                    true
                }

                ImportStep.RESULT -> {
                    _importStep.value = ImportStep.IMPORT_FROM
                    true
                }

                null -> false
            }
        }
    }

    @ExperimentalStdlibApi
    fun uploadFile(context: Context) {
        val importType = importType.value ?: return

        ivyContext.openFile { fileUri ->
            viewModelScope.launch {
                val allowed = isAcceptableImportFile(context, fileUri)
                if (!allowed) {
                    toaster.show("Unsupported file. Allowed: .zip, .json, .tsbak, .csv (max 50 MB)")
                    return@launch
                }
                TestIdlingResource.increment()

                _importStep.value = ImportStep.LOADING

                _importResult.value = if (hasCSVExtension(context, fileUri)) {
                    restoreCSVFile(fileUri = fileUri, importType = importType)
                } else {
                    val result = backupDataUseCase.importBackupFile(
                        backupFileUri = fileUri
                    ) { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                    if (result.passwordRequired) {
                        pendingEncryptedUri = fileUri
                        _passwordError.value = null
                        _passwordPromptVisible.value = true
                        _importStep.value = ImportStep.INSTRUCTIONS
                        TestIdlingResource.decrement()
                        return@launch
                    }
                    result
                }

                _importStep.value = ImportStep.RESULT

                TestIdlingResource.decrement()
            }
        }
    }

    fun submitBackupPassword(password: String) {
        val uri = pendingEncryptedUri ?: return
        viewModelScope.launch {
            TestIdlingResource.increment()
            _passwordError.value = null
            _importStep.value = ImportStep.LOADING
            val result = backupDataUseCase.importBackupFile(
                backupFileUri = uri,
                password = password
            ) { progressPercent ->
                com.ivy.legacy.utils.uiThread {
                    _importProgressPercent.value = (progressPercent * 100).roundToInt()
                }
            }
            if (result.invalidPassword) {
                _passwordError.value = "Incorrect password. Please try again."
                _passwordPromptVisible.value = true
                _importStep.value = ImportStep.INSTRUCTIONS
            } else {
                _passwordPromptVisible.value = false
                pendingEncryptedUri = null
                _importResult.value = result
                _importStep.value = ImportStep.RESULT
            }
            TestIdlingResource.decrement()
        }
    }

    fun dismissPasswordPrompt() {
        _passwordPromptVisible.value = false
        _passwordError.value = null
        pendingEncryptedUri = null
    }

    @ExperimentalStdlibApi
    private suspend fun restoreCSVFile(fileUri: Uri, importType: ImportType): ImportResult {
        return com.ivy.legacy.utils.ioThread {
            val rawCSV = fileReader.read(
                uri = fileUri,
                charset = when (importType) {
                    ImportType.IVY -> Charsets.UTF_16
                    else -> Charsets.UTF_8
                }
            ).getOrNull()
            if (rawCSV.isNullOrBlank()) {
                return@ioThread ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }

            val normalizedCSV = csvNormalizer.normalize(
                rawCSV = rawCSV,
                importType = importType
            )

            val mapping = csvMapper.mapping(
                type = importType,
                headerRow = normalizedCSV.split("\n").getOrNull(0)
            )

            return@ioThread try {
                val result = csvImporter.import(
                    csv = normalizedCSV,
                    rowMapping = mapping,
                    onProgress = { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                )

                if (result.failedRows.isNotEmpty()) {
                    Timber.e("Import failed rows: ${result.failedRows}")
                }

                result
            } catch (e: Exception) {
                e.printStackTrace()
                ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }
        }
    }

    fun setImportType(importType: ImportType) {
        _importType.value = importType
        _importStep.value = ImportStep.INSTRUCTIONS
    }

    fun skip(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            onboardingViewModel.importSkip()
        }

        nav.back()
        resetState()
    }

    fun finish(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            val importSuccess = importResult.value?.transactionsImported?.let { it > 0 } ?: false
            onboardingViewModel.importFinished(
                success = importSuccess
            )
        }

        nav.back()
        resetState()
    }

    private fun resetState() {
        _importStep.value = ImportStep.IMPORT_FROM
    }

    private suspend fun hasCSVExtension(
        context: Context,
        fileUri: Uri
    ): Boolean = com.ivy.legacy.utils.ioThread {
        val fileName = context.getFileName(fileUri)
        fileName?.endsWith(suffix = ".csv", ignoreCase = true) ?: false
    }

    private suspend fun isAcceptableImportFile(
        context: Context,
        fileUri: Uri
    ): Boolean = com.ivy.legacy.utils.ioThread {
        val fileName = context.getFileName(fileUri)?.lowercase().orEmpty()
        val allowedExts = listOf(".zip", ".json", ".tsbak", ".csv")
        if (allowedExts.none { fileName.endsWith(it) }) {
            return@ioThread false
        }
        val sizeBytes = context.contentResolver.openAssetFileDescriptor(fileUri, "r")?.use {
            it.length
        } ?: -1L
        if (sizeBytes > MAX_IMPORT_FILE_BYTES) {
            return@ioThread false
        }
        true
    }

    private companion object {
        @Suppress("MagicNumber")
        const val MAX_IMPORT_FILE_BYTES = 50L * 1024L * 1024L
    }
}
