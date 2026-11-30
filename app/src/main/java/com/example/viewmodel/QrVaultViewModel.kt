package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.DecodedBarcode
import com.example.core.ExportAndShareManager
import com.example.core.OfflineImageScanner
import com.example.core.ParsedCodeInfo
import com.example.core.PayloadBuildResult
import com.example.core.PayloadCodec
import com.example.core.QrCodeEngine
import com.example.core.ReadabilityAssessment
import com.example.core.ScanFeedbackHelper
import com.example.data.local.QrRecordEntity
import com.example.data.local.QrVaultDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.model.CodeFormat
import com.example.data.model.CodeOrigin
import com.example.data.model.ExportImageFormat
import com.example.data.model.HistoryFilter
import com.example.data.model.QrContentType
import com.example.data.model.QrEyeStyle
import com.example.data.model.QrModulePattern
import com.example.data.model.QrStyleConfig
import com.example.data.model.QrStylePreset
import com.example.data.model.ThemePreference
import com.example.data.model.VaultSettings
import com.example.data.model.VaultStats
import com.example.data.model.WifiSecurity
import com.example.data.repository.QrVaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CreateMode {
    QR_CODE,
    BARCODE
}

data class GeneratorFormState(
    val mode: CreateMode = CreateMode.QR_CODE,
    val selectedQrType: QrContentType = QrContentType.URL,
    val selectedBarcodeFormat: CodeFormat = CodeFormat.EAN_13,
    // URL & Text
    val urlInput: String = "",
    val textInput: String = "",
    // Wi-Fi
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    val wifiSecurity: WifiSecurity = WifiSecurity.WPA,
    val wifiHidden: Boolean = false,
    // Contact
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val contactCompany: String = "",
    val contactWebsite: String = "",
    // Phone / SMS / WhatsApp
    val phoneInput: String = "",
    val smsMessage: String = "",
    val whatsappPhone: String = "",
    val whatsappMessage: String = "",
    // Email
    val emailAddress: String = "",
    val emailSubject: String = "",
    val emailBody: String = "",
    // Location
    val latitude: String = "",
    val longitude: String = "",
    val locationLabel: String = "",
    // Calendar
    val eventTitle: String = "",
    val eventStartDate: String = "2026-12-01",
    val eventStartTime: String = "10:00",
    val eventEndDate: String = "2026-12-01",
    val eventEndTime: String = "11:00",
    val eventLocation: String = "",
    val eventDescription: String = "",
    // Barcode
    val barcodeInput: String = "",
    // Output & Studio state
    val style: QrStyleConfig = QrStyleConfig(),
    val readability: ReadabilityAssessment = QrCodeEngine.assessReadability(QrStyleConfig()),
    val generatedPayload: PayloadBuildResult.Success? = null,
    val previewBitmap: Bitmap? = null,
    val validationError: String? = null,
    val isGenerating: Boolean = false,
    val isStudioOpen: Boolean = false,
    val editingRecordId: Long? = null
)

data class ScanResultState(
    val parsed: ParsedCodeInfo,
    val savedRecordId: Long? = null,
    val isFavorite: Boolean = false
)

data class ScannerUiState(
    val flashEnabled: Boolean = false,
    val useFrontCamera: Boolean = false,
    val isPaused: Boolean = false,
    val activeResult: ScanResultState? = null,
    val errorMessage: String? = null,
    val isScanningPhoto: Boolean = false
)

data class ExportRequest(
    val suggestedFileName: String,
    val mimeType: String,
    val bitmap: Bitmap,
    val format: ExportImageFormat
)

class QrVaultViewModel(
    application: Application,
    private val repository: QrVaultRepository
) : AndroidViewModel(application) {

    val settings: StateFlow<VaultSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultSettings()
    )

    val allRecords: StateFlow<List<QrRecordEntity>> = repository.allRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentScans: StateFlow<List<QrRecordEntity>> = repository.recentScans.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentGenerated: StateFlow<List<QrRecordEntity>> = repository.recentGenerated.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favorites: StateFlow<List<QrRecordEntity>> = repository.favorites.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val stats: StateFlow<VaultStats> = repository.stats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultStats()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    val filteredHistory: StateFlow<List<QrRecordEntity>> = combine(
        allRecords,
        _searchQuery,
        _historyFilter
    ) { records, query, filter ->
        val byCategory = when (filter) {
            HistoryFilter.ALL -> records
            HistoryFilter.SCANNED -> records.filter { it.codeOrigin == CodeOrigin.SCANNED }
            HistoryFilter.GENERATED -> records.filter { it.codeOrigin == CodeOrigin.GENERATED }
            HistoryFilter.BARCODES -> records.filter { it.codeFormat != CodeFormat.QR_CODE }
            HistoryFilter.FAVORITES -> records.filter { it.isFavorite }
        }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            byCategory
        } else {
            byCategory.filter { record ->
                record.displayTitle.lowercase().contains(trimmed) ||
                    record.subtitle.lowercase().contains(trimmed) ||
                    record.rawContent.lowercase().contains(trimmed) ||
                    record.codeFormat.displayName.lowercase().contains(trimmed) ||
                    record.qrContentType.displayName.lowercase().contains(trimmed)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _generatorState = MutableStateFlow(GeneratorFormState())
    val generatorState: StateFlow<GeneratorFormState> = _generatorState.asStateFlow()

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _selectedRecord = MutableStateFlow<QrRecordEntity?>(null)
    val selectedRecord: StateFlow<QrRecordEntity?> = _selectedRecord.asStateFlow()

    private val _cacheSizeFormatted = MutableStateFlow("0 B")
    val cacheSizeFormatted: StateFlow<String> = _cacheSizeFormatted.asStateFlow()

    private val _pendingExport = MutableStateFlow<ExportRequest?>(null)
    val pendingExport: StateFlow<ExportRequest?> = _pendingExport.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var renderJob: Job? = null
    private var lastScanTimestamp: Long = 0L
    private var lastScanValue: String = ""

    init {
        refreshCacheSize()
        // Keep selectedRecord synchronized with live DB updates (e.g., favorite toggle)
        viewModelScope.launch {
            allRecords.collect { records ->
                val current = _selectedRecord.value ?: return@collect
                val updated = records.firstOrNull { it.id == current.id }
                if (updated != null && updated != current) {
                    _selectedRecord.value = updated
                }
            }
        }
    }

    // region Navigation helpers & Detail inspection
    fun openRecordDetail(record: QrRecordEntity) {
        _selectedRecord.value = record
    }

    fun closeRecordDetail() {
        _selectedRecord.value = null
    }

    fun prepareQuickCreate(type: QrContentType) {
        _generatorState.update {
            it.copy(
                mode = if (type == QrContentType.BARCODE) CreateMode.BARCODE else CreateMode.QR_CODE,
                selectedQrType = if (type == QrContentType.BARCODE) it.selectedQrType else type,
                validationError = null,
                editingRecordId = null
            )
        }
        tryGenerateCurrent(silentValidation = true)
    }

    fun editRecordInStudio(record: QrRecordEntity) {
        _selectedRecord.value = null
        val style = record.toStyleConfig()
        val success = PayloadBuildResult.Success(
            rawPayload = record.rawContent,
            displayTitle = record.displayTitle,
            subtitle = record.subtitle,
            format = record.codeFormat,
            contentType = record.qrContentType
        )
        _generatorState.update {
            it.copy(
                mode = if (record.codeFormat == CodeFormat.QR_CODE) CreateMode.QR_CODE else CreateMode.BARCODE,
                selectedQrType = record.qrContentType,
                selectedBarcodeFormat = if (record.codeFormat != CodeFormat.QR_CODE) record.codeFormat else it.selectedBarcodeFormat,
                style = style,
                readability = QrCodeEngine.assessReadability(style),
                generatedPayload = success,
                validationError = null,
                isStudioOpen = record.codeFormat == CodeFormat.QR_CODE,
                editingRecordId = record.id
            )
        }
        renderPreview(success, style)
    }
    // endregion

    // region Scanner
    fun onBarcodeDetected(decoded: DecodedBarcode) {
        val currentScanner = _scannerState.value
        if (currentScanner.isPaused || currentScanner.activeResult != null) return

        val now = System.currentTimeMillis()
        if (decoded.rawValue == lastScanValue && now - lastScanTimestamp < 1500L) return
        lastScanTimestamp = now
        lastScanValue = decoded.rawValue

        val currentSettings = settings.value
        ScanFeedbackHelper.triggerScanSuccess(
            context = getApplication(),
            vibrate = currentSettings.vibrationEnabled,
            playSound = currentSettings.scanSoundEnabled
        )

        val parsed = PayloadCodec.parseScannedContent(decoded.rawValue, decoded.format)
        _scannerState.update {
            it.copy(
                isPaused = true,
                activeResult = ScanResultState(parsed = parsed),
                errorMessage = null
            )
        }

        if (currentSettings.autoSaveHistory) {
            saveScannedResultToHistory(silent = true)
        }
    }

    fun scanPhotoUri(uri: Uri) {
        viewModelScope.launch {
            _scannerState.update { it.copy(isScanningPhoto = true, errorMessage = null) }
            val result = OfflineImageScanner.scanFromUri(getApplication(), uri)
            _scannerState.update { it.copy(isScanningPhoto = false) }
            result.onSuccess { decoded ->
                // Clear pause temporarily so onBarcodeDetected accepts photo result
                _scannerState.update { it.copy(isPaused = false, activeResult = null) }
                lastScanValue = ""
                onBarcodeDetected(decoded)
            }.onFailure { err ->
                val msg = err.message ?: "No QR code or barcode detected in the selected photo."
                _scannerState.update { it.copy(errorMessage = msg) }
                emitMessage(msg)
            }
        }
    }

    fun saveScannedResultToHistory(silent: Boolean = false) {
        val resultState = _scannerState.value.activeResult ?: return
        if (resultState.savedRecordId != null) {
            if (!silent) emitMessage("Already saved in your local vault.")
            return
        }
        val parsed = resultState.parsed
        viewModelScope.launch {
            val entity = QrRecordEntity(
                rawContent = parsed.rawContent,
                displayTitle = parsed.displayTitle,
                subtitle = parsed.subtitle,
                origin = CodeOrigin.SCANNED.name,
                format = parsed.format.name,
                contentType = parsed.contentType.name,
                isFavorite = resultState.isFavorite
            )
            val id = repository.insertRecord(entity)
            _scannerState.update { state ->
                state.copy(
                    activeResult = state.activeResult?.copy(savedRecordId = id)
                )
            }
            if (!silent) emitMessage("Saved to vault history.")
        }
    }

    fun toggleScannedResultFavorite() {
        val resultState = _scannerState.value.activeResult ?: return
        val nextFav = !resultState.isFavorite
        viewModelScope.launch {
            val existingId = resultState.savedRecordId
            if (existingId != null) {
                repository.toggleFavorite(existingId, nextFav)
                _scannerState.update {
                    it.copy(activeResult = it.activeResult?.copy(isFavorite = nextFav))
                }
            } else {
                val parsed = resultState.parsed
                val id = repository.insertRecord(
                    QrRecordEntity(
                        rawContent = parsed.rawContent,
                        displayTitle = parsed.displayTitle,
                        subtitle = parsed.subtitle,
                        origin = CodeOrigin.SCANNED.name,
                        format = parsed.format.name,
                        contentType = parsed.contentType.name,
                        isFavorite = nextFav
                    )
                )
                _scannerState.update {
                    it.copy(
                        activeResult = it.activeResult?.copy(
                            savedRecordId = id,
                            isFavorite = nextFav
                        )
                    )
                }
            }
            emitMessage(if (nextFav) "Added to favorites." else "Removed from favorites.")
        }
    }

    fun dismissScanResult() {
        _scannerState.update {
            it.copy(
                activeResult = null,
                isPaused = false,
                errorMessage = null
            )
        }
    }

    fun toggleFlashlight() {
        _scannerState.update { it.copy(flashEnabled = !it.flashEnabled) }
    }

    fun setFlashlightOff() {
        _scannerState.update { it.copy(flashEnabled = false) }
    }

    fun toggleCameraLens() {
        _scannerState.update {
            it.copy(
                useFrontCamera = !it.useFrontCamera,
                flashEnabled = false
            )
        }
    }

    fun setScannerError(message: String?) {
        _scannerState.update { it.copy(errorMessage = message) }
    }
    // endregion

    // region Generator & Customization Studio
    fun setCreateMode(mode: CreateMode) {
        _generatorState.update {
            it.copy(
                mode = mode,
                validationError = null,
                editingRecordId = null
            )
        }
        tryGenerateCurrent(silentValidation = true)
    }

    fun selectQrType(type: QrContentType) {
        _generatorState.update {
            it.copy(
                mode = CreateMode.QR_CODE,
                selectedQrType = type,
                validationError = null,
                editingRecordId = null
            )
        }
        tryGenerateCurrent(silentValidation = true)
    }

    fun selectBarcodeFormat(format: CodeFormat) {
        _generatorState.update {
            it.copy(
                mode = CreateMode.BARCODE,
                selectedBarcodeFormat = format,
                validationError = null,
                editingRecordId = null
            )
        }
        tryGenerateCurrent(silentValidation = true)
    }

    fun updateForm(transform: (GeneratorFormState) -> GeneratorFormState) {
        _generatorState.update { transform(it).copy(validationError = null) }
        tryGenerateCurrent(silentValidation = true)
    }

    fun generateExplicit() {
        tryGenerateCurrent(silentValidation = false)
    }

    private fun tryGenerateCurrent(silentValidation: Boolean) {
        val state = _generatorState.value
        val buildResult = when (state.mode) {
            CreateMode.BARCODE -> PayloadCodec.buildBarcodePayload(
                state.selectedBarcodeFormat,
                state.barcodeInput
            )
            CreateMode.QR_CODE -> when (state.selectedQrType) {
                QrContentType.URL -> PayloadCodec.buildUrlPayload(state.urlInput)
                QrContentType.TEXT -> PayloadCodec.buildTextPayload(state.textInput)
                QrContentType.WIFI -> PayloadCodec.buildWifiPayload(
                    state.wifiSsid,
                    state.wifiPassword,
                    state.wifiSecurity,
                    state.wifiHidden
                )
                QrContentType.CONTACT -> PayloadCodec.buildContactPayload(
                    state.contactName,
                    state.contactPhone,
                    state.contactEmail,
                    state.contactCompany,
                    state.contactWebsite
                )
                QrContentType.PHONE -> PayloadCodec.buildPhonePayload(state.phoneInput)
                QrContentType.SMS -> PayloadCodec.buildSmsPayload(state.phoneInput, state.smsMessage)
                QrContentType.EMAIL -> PayloadCodec.buildEmailPayload(
                    state.emailAddress,
                    state.emailSubject,
                    state.emailBody
                )
                QrContentType.WHATSAPP -> PayloadCodec.buildWhatsAppPayload(
                    state.whatsappPhone,
                    state.whatsappMessage
                )
                QrContentType.LOCATION -> PayloadCodec.buildLocationPayload(
                    state.latitude,
                    state.longitude,
                    state.locationLabel
                )
                QrContentType.CALENDAR -> PayloadCodec.buildCalendarPayload(
                    state.eventTitle,
                    state.eventStartDate,
                    state.eventStartTime,
                    state.eventEndDate,
                    state.eventEndTime,
                    state.eventLocation,
                    state.eventDescription
                )
                QrContentType.BARCODE -> PayloadCodec.buildBarcodePayload(
                    state.selectedBarcodeFormat,
                    state.barcodeInput
                )
            }
        }

        when (buildResult) {
            is PayloadBuildResult.Success -> {
                _generatorState.update {
                    it.copy(
                        generatedPayload = buildResult,
                        validationError = null
                    )
                }
                renderPreview(buildResult, _generatorState.value.style)
            }
            is PayloadBuildResult.Error -> {
                _generatorState.update {
                    it.copy(
                        generatedPayload = null,
                        previewBitmap = null,
                        validationError = if (silentValidation) null else buildResult.message
                    )
                }
            }
        }
    }

    private fun renderPreview(payload: PayloadBuildResult.Success, style: QrStyleConfig) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _generatorState.update { it.copy(isGenerating = true) }
            val result = withContext(Dispatchers.Default) {
                QrCodeEngine.generateBitmap(
                    content = payload.rawPayload,
                    format = payload.format,
                    style = style,
                    sizePx = 900
                )
            }
            result.onSuccess { bmp ->
                _generatorState.update {
                    it.copy(
                        previewBitmap = bmp,
                        isGenerating = false,
                        validationError = null
                    )
                }
            }.onFailure { err ->
                _generatorState.update {
                    it.copy(
                        previewBitmap = null,
                        isGenerating = false,
                        validationError = err.message ?: "Failed to generate code image."
                    )
                }
            }
        }
    }

    fun openStudio() {
        val state = _generatorState.value
        if (state.generatedPayload == null) {
            tryGenerateCurrent(silentValidation = false)
            if (_generatorState.value.generatedPayload == null) return
        }
        _generatorState.update { it.copy(isStudioOpen = true) }
    }

    fun closeStudio() {
        _generatorState.update { it.copy(isStudioOpen = false) }
    }

    fun applyPreset(preset: QrStylePreset) {
        updateStyle {
            it.copy(
                foregroundColorArgb = preset.foregroundArgb,
                backgroundColorArgb = preset.backgroundArgb,
                modulePattern = preset.modulePattern,
                eyeStyle = preset.eyeStyle,
                cornerRounded = preset.cornerRounded,
                presetName = preset.name
            )
        }
    }

    fun setForegroundColor(argb: Int) {
        updateStyle { it.copy(foregroundColorArgb = argb, presetName = "Custom") }
    }

    fun setBackgroundColor(argb: Int) {
        updateStyle { it.copy(backgroundColorArgb = argb, presetName = "Custom") }
    }

    fun setModulePattern(pattern: QrModulePattern) {
        updateStyle { it.copy(modulePattern = pattern, presetName = "Custom") }
    }

    fun setEyeStyle(eyeStyle: QrEyeStyle) {
        updateStyle { it.copy(eyeStyle = eyeStyle, presetName = "Custom") }
    }

    fun setCornerRounded(rounded: Boolean) {
        updateStyle { it.copy(cornerRounded = rounded, presetName = "Custom") }
    }

    fun setLogoSizeRatio(ratio: Float) {
        updateStyle { it.copy(logoSizeRatio = ratio.coerceIn(0.12f, 0.26f)) }
    }

    fun pickCenterLogo(uri: Uri) {
        viewModelScope.launch {
            val saved = ExportAndShareManager.copyLogoToInternalStorage(getApplication(), uri)
            saved.onSuccess { localPath ->
                updateStyle { it.copy(logoPath = localPath) }
                emitMessage("Center logo added with High Error Correction.")
            }.onFailure { err ->
                emitMessage(err.message ?: "Could not load selected logo image.")
            }
        }
    }

    fun removeCenterLogo() {
        updateStyle { it.copy(logoPath = null) }
    }

    private fun updateStyle(transform: (QrStyleConfig) -> QrStyleConfig) {
        val nextStyle = transform(_generatorState.value.style)
        val assessment = QrCodeEngine.assessReadability(nextStyle)
        _generatorState.update {
            it.copy(
                style = nextStyle,
                readability = assessment
            )
        }
        _generatorState.value.generatedPayload?.let { payload ->
            renderPreview(payload, nextStyle)
        }
    }

    fun saveGeneratedCodeToVault() {
        val state = _generatorState.value
        val payload = state.generatedPayload ?: run {
            tryGenerateCurrent(silentValidation = false)
            return
        }
        viewModelScope.launch {
            val style = state.style
            val existingId = state.editingRecordId
            if (existingId != null) {
                val existing = repository.getRecordById(existingId)
                if (existing != null) {
                    repository.updateRecord(
                        existing.copy(
                            rawContent = payload.rawPayload,
                            displayTitle = payload.displayTitle,
                            subtitle = payload.subtitle,
                            format = payload.format.name,
                            contentType = payload.contentType.name,
                            foregroundColorArgb = style.foregroundColorArgb,
                            backgroundColorArgb = style.backgroundColorArgb,
                            modulePattern = style.modulePattern.name,
                            eyeStyle = style.eyeStyle.name,
                            cornerRounded = style.cornerRounded,
                            logoSizeRatio = style.logoSizeRatio,
                            logoPath = style.logoPath
                        )
                    )
                    emitMessage("Vault code updated offline.")
                    return@launch
                }
            }
            val id = repository.insertRecord(
                QrRecordEntity(
                    rawContent = payload.rawPayload,
                    displayTitle = payload.displayTitle,
                    subtitle = payload.subtitle,
                    origin = CodeOrigin.GENERATED.name,
                    format = payload.format.name,
                    contentType = payload.contentType.name,
                    foregroundColorArgb = style.foregroundColorArgb,
                    backgroundColorArgb = style.backgroundColorArgb,
                    modulePattern = style.modulePattern.name,
                    eyeStyle = style.eyeStyle.name,
                    cornerRounded = style.cornerRounded,
                    logoSizeRatio = style.logoSizeRatio,
                    logoPath = style.logoPath
                )
            )
            _generatorState.update { it.copy(editingRecordId = id) }
            emitMessage("Saved to your offline vault.")
        }
    }
    // endregion

    // region Export & Share (SAF + FileProvider)
    fun requestExportGenerated() {
        val state = _generatorState.value
        val payload = state.generatedPayload
        val bitmap = state.previewBitmap
        if (payload == null || bitmap == null) {
            tryGenerateCurrent(silentValidation = false)
            emitMessage("Generate a valid code before exporting.")
            return
        }
        val exportFormat = settings.value.defaultExportFormat
        val cleanName = payload.displayTitle
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(28)
            .ifBlank { "qrvault_code" }
        _pendingExport.value = ExportRequest(
            suggestedFileName = "${cleanName}.${exportFormat.extension}",
            mimeType = exportFormat.mimeType,
            bitmap = bitmap,
            format = exportFormat
        )
    }

    fun requestExportRecord(record: QrRecordEntity) {
        viewModelScope.launch {
            val bitmapResult = withContext(Dispatchers.Default) {
                QrCodeEngine.generateBitmap(
                    content = record.rawContent,
                    format = record.codeFormat,
                    style = record.toStyleConfig(),
                    sizePx = 1024
                )
            }
            bitmapResult.onSuccess { bmp ->
                val exportFormat = settings.value.defaultExportFormat
                val cleanName = record.displayTitle
                    .replace(Regex("[^A-Za-z0-9_-]"), "_")
                    .take(28)
                    .ifBlank { "qrvault_code" }
                _pendingExport.value = ExportRequest(
                    suggestedFileName = "${cleanName}.${exportFormat.extension}",
                    mimeType = exportFormat.mimeType,
                    bitmap = bmp,
                    format = exportFormat
                )
            }.onFailure { err ->
                emitMessage(err.message ?: "Failed to prepare export image.")
            }
        }
    }

    fun completeExportToUri(uri: Uri?) {
        val request = _pendingExport.value
        _pendingExport.value = null
        if (request == null || uri == null) return

        viewModelScope.launch {
            val res = ExportAndShareManager.exportBitmapToSafUri(
                context = getApplication(),
                uri = uri,
                bitmap = request.bitmap,
                format = request.format
            )
            res.onSuccess {
                emitMessage("Exported ${request.suggestedFileName} locally.")
            }.onFailure { err ->
                emitMessage(err.message ?: "Export failed. Check storage permissions or space.")
            }
        }
    }

    fun shareGeneratedImage() {
        val state = _generatorState.value
        val payload = state.generatedPayload
        val bitmap = state.previewBitmap
        if (payload == null || bitmap == null) {
            tryGenerateCurrent(silentValidation = false)
            return
        }
        viewModelScope.launch {
            val res = ExportAndShareManager.shareBitmapImage(
                context = getApplication(),
                bitmap = bitmap,
                fileBaseName = payload.displayTitle,
                format = settings.value.defaultExportFormat
            )
            res.onSuccess { refreshCacheSize() }
                .onFailure { emitMessage(it.message ?: "Unable to share image.") }
        }
    }

    fun shareRecordImage(record: QrRecordEntity) {
        viewModelScope.launch {
            val bmpResult = withContext(Dispatchers.Default) {
                QrCodeEngine.generateBitmap(
                    content = record.rawContent,
                    format = record.codeFormat,
                    style = record.toStyleConfig(),
                    sizePx = 1024
                )
            }
            bmpResult.onSuccess { bmp ->
                ExportAndShareManager.shareBitmapImage(
                    context = getApplication(),
                    bitmap = bmp,
                    fileBaseName = record.displayTitle,
                    format = settings.value.defaultExportFormat
                ).onSuccess { refreshCacheSize() }
                    .onFailure { emitMessage(it.message ?: "Unable to share image.") }
            }.onFailure {
                emitMessage(it.message ?: "Unable to render code for sharing.")
            }
        }
    }
    // endregion

    // region History & Settings
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun toggleRecordFavorite(record: QrRecordEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(record.id, !record.isFavorite)
            emitMessage(if (!record.isFavorite) "Added to favorites." else "Removed from favorites.")
        }
    }

    fun deleteRecord(record: QrRecordEntity) {
        viewModelScope.launch {
            repository.deleteRecord(record.id)
            if (_selectedRecord.value?.id == record.id) {
                _selectedRecord.value = null
            }
            emitMessage("Record deleted from vault.")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _selectedRecord.value = null
            emitMessage("All local history cleared.")
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setVibrationEnabled(enabled) }
    }

    fun setScanSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setScanSoundEnabled(enabled) }
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSaveHistory(enabled) }
    }

    fun setDefaultExportFormat(format: ExportImageFormat) {
        viewModelScope.launch { repository.setDefaultExportFormat(format) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = ExportAndShareManager.calculateCacheSizeBytes(getApplication())
            _cacheSizeFormatted.value = ExportAndShareManager.formatBytes(bytes)
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val freed = ExportAndShareManager.clearAppCache(getApplication())
            refreshCacheSize()
            emitMessage("Cleared ${ExportAndShareManager.formatBytes(freed)} of local cache.")
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }
    // endregion

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = QrVaultDatabase.getInstance(application)
                    val dataStore = SettingsDataStore(application)
                    val repo = QrVaultRepository(db.qrRecordDao(), dataStore)
                    return QrVaultViewModel(application, repo) as T
                }
            }
    }
}
