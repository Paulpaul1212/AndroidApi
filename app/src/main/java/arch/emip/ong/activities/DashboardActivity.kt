package arch.emip.ong.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import arch.emip.ong.R
import arch.emip.ong.eMIPApplication
import arch.emip.ong.adapters.ArhivaAdapter
import arch.emip.ong.adapters.FolderContentsAdapter
import arch.emip.ong.api.RetrofitClient
import arch.emip.ong.models.Folder
import arch.emip.ong.models.Proiect
import arch.emip.ong.models.ScannedFile
import arch.emip.ong.models.UserArchFisierDto
import arch.emip.ong.models.UserArchFolderDto
import arch.emip.ong.repository.AuthRepository
import arch.emip.ong.repository.ProiectRepository
import arch.emip.ong.repository.UserArchLibrarieRepository
import arch.emip.ong.session.IdleWarningDialog
import arch.emip.ong.session.SessionMonitor
import arch.emip.ong.storage.FolderManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.RESULT_FORMAT_PDF
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions.SCANNER_MODE_FULL
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class DashboardActivity : BaseActivity(), SessionMonitor.SessionMonitorListener {

    companion object {
        private const val TAG = "DashboardActivity"
        private const val ACTION_CREATE_FOLDER = 1
        private const val ACTION_SCAN = 2
    }

    private lateinit var repository: AuthRepository
    private lateinit var proiectRepository: ProiectRepository
    private lateinit var folderManager: FolderManager
    private lateinit var userArchRepository: UserArchLibrarieRepository
    private lateinit var userArchCache: arch.emip.ong.storage.UserArchCache

    private lateinit var sessionMonitor: SessionMonitor
    private var idleWarningDialog: IdleWarningDialog? = null

    private lateinit var topBarUserInitials: TextView
    private lateinit var topBarUserAvatar: FrameLayout
    private lateinit var topBarMenuButton: android.widget.ImageView

    private lateinit var tabDashboard: TextView
    private lateinit var tabFolders: TextView
    private var allTabs: List<TextView> = emptyList()

    private lateinit var dashboardContent: android.widget.ScrollView
    private lateinit var foldersContent: FrameLayout
    private lateinit var placeholderContent: LinearLayout

    private lateinit var projectsContent: FrameLayout
    private lateinit var projectsRecyclerView: RecyclerView
    private lateinit var projectsLoading: android.widget.ProgressBar
    private lateinit var projectsEmptyState: LinearLayout
    private lateinit var projectsErrorState: LinearLayout
    private lateinit var projectsErrorText: TextView
    private lateinit var projectsRetryButton: android.widget.Button
    private lateinit var projectsRefreshButton: android.widget.Button

    private lateinit var dashboardUserName: TextView
    private lateinit var dashboardUserEmail: TextView

    private lateinit var twoFactorSwitch: Switch
    private lateinit var twoFactorStatus: TextView
    private lateinit var twoFactorProgress: android.widget.ProgressBar
    private var isTogglingTwoFactor: Boolean = false

    private lateinit var breadcrumbContainer: LinearLayout
    private lateinit var breadcrumbScroll: HorizontalScrollView
    private lateinit var foldersInfo: TextView
    private lateinit var foldersStorageUsed: TextView
    private lateinit var foldersRecyclerView: RecyclerView
    private lateinit var foldersEmptyState: LinearLayout
    private lateinit var emptyStateTitle: TextView
    private lateinit var emptyStateDesc: TextView
    private lateinit var fabNewFolder: LinearLayout
    private lateinit var fabScanButton: LinearLayout

    private lateinit var placeholderEmoji: TextView
    private lateinit var placeholderTitle: TextView
    private lateinit var placeholderDesc: TextView

    // ════ ARHIVA ═════════════════════════════════════════════════
    private lateinit var arhivaContent: FrameLayout
    private lateinit var arhivaRecyclerView: RecyclerView
    private lateinit var arhivaLoading: android.widget.ProgressBar
    private lateinit var arhivaEmptyState: LinearLayout
    private lateinit var arhivaErrorState: LinearLayout
    private lateinit var arhivaErrorText: TextView
    private lateinit var arhivaBreadcrumbScroll: HorizontalScrollView
    private lateinit var arhivaBreadcrumbContainer: LinearLayout
    private lateinit var arhivaFabFolder: LinearLayout
    private lateinit var arhivaFabScan: LinearLayout
    private lateinit var arhivaFabDivider: View
    private lateinit var arhivaInfo: TextView
    private lateinit var arhivaAdapter: ArhivaAdapter

    private var arhivaCurrentFolderID: Int? = null
    private var arhivaBreadcrumb: List<UserArchFolderDto> = emptyList()
    private val foldersWithContent = HashSet<Int>()
    private var currentFolderId: String? = null

    private lateinit var scanner: GmsDocumentScanner
    private lateinit var scannerLauncher: ActivityResultLauncher<IntentSenderRequest>
    private var pendingScanName = ""

    private lateinit var cameraPermissionLauncher: ActivityResultLauncher<String>
    private lateinit var storagePermissionLauncher: ActivityResultLauncher<String>
    private var pendingStorageAction = 0
    private var pendingScanResult: GmsDocumentScanningResult? = null
    private var pendingFolderName: String? = null

    private var isLoggingOut = false
    private var projectsList: List<Proiect> = emptyList()
    private var isLoadingProjects = false

    // ════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        repository = AuthRepository(this)
        proiectRepository = ProiectRepository(this)
        folderManager = FolderManager(this)
        userArchRepository = UserArchLibrarieRepository(this)
        userArchCache = arch.emip.ong.storage.UserArchCache(this)

        initPermissionLaunchers()
        initScanner()
        initViews()
        setupTopBar()
        setupTabs()
        setupFoldersTab()
        setupProjectsTab()
        setupArhivaTab()
        setupBackNavigation()
        setupTwoFactorToggle()
        loadUserData()
        ensurePublicRootFolder()

        sessionMonitor = SessionMonitor(this)
        idleWarningDialog = IdleWarningDialog(this) { sessionMonitor.onStayActiveClicked() }
        sessionMonitor.startMonitoring()

        RetrofitClient.onSessionExpired = { type, message ->
            runOnUiThread { handleSessionExpiry(type, message) }
        }

        loadProjectsFromCache()
        preloadArhiva()

        // Restaurează ultima locație (după lock screen)
        restoreNavigationState()
    }

    // ════════════════════════════════════════════════════════════
    // STATE PERSISTENCE — salvează/restaurează ultima locație
    // ════════════════════════════════════════════════════════════

    private fun saveNavigationState() {
        getSharedPreferences("nav_state", MODE_PRIVATE).edit().apply {
            // Tab activ: 0 = Dashboard, 1 = Librarie
            val activeTab = when {
                arhivaContent.visibility == View.VISIBLE -> 1
                else -> 0
            }
            putInt("active_tab", activeTab)
            // Folderul curent din Librarie (null = root)
            if (arhivaCurrentFolderID != null) {
                putInt("arhiva_folder_id", arhivaCurrentFolderID!!)
            } else {
                remove("arhiva_folder_id")
            }
            apply()
        }
    }

    private fun restoreNavigationState() {
        val prefs = getSharedPreferences("nav_state", MODE_PRIVATE)
        val activeTab = prefs.getInt("active_tab", 0)

        if (activeTab == 1) {
            // Era pe tab-ul Librarie
            if (prefs.contains("arhiva_folder_id")) {
                arhivaCurrentFolderID = prefs.getInt("arhiva_folder_id", -1)
                    .takeIf { it != -1 }
            }
            selectTab(tabFolders)
        }
        // altfel rămâne pe Dashboard (default)
    }

    override fun onResume() {
        super.onResume()
        if (::sessionMonitor.isInitialized && !isLoggingOut) {
            val idleSeconds = sessionMonitor.getIdleSeconds()
            if (idleSeconds >= SessionMonitor.MAX_IDLE_TIME) {
                onAutoLogout("Sesiune expirata din cauza inactivitatii."); return
            }
            if (idleSeconds >= SessionMonitor.WARNING_THRESHOLD) {
                val remaining = sessionMonitor.getRemainingSeconds()
                val level = if (idleSeconds >= SessionMonitor.CRITICAL_THRESHOLD)
                    SessionMonitor.WarningLevel.CRITICAL else SessionMonitor.WarningLevel.WARNING
                onShowWarning(level, remaining)
            }
        }
        if (foldersContent.visibility == View.VISIBLE) refreshFolderContents()
    }

    override fun onPause() {
        super.onPause()
        // Salvează locatia curenta pentru restaurare dupa lock screen
        if (::arhivaContent.isInitialized) saveNavigationState()
    }

    override fun onDestroy() {
        super.onDestroy()
        sessionMonitor.stopMonitoring()
        RetrofitClient.onSessionExpired = null
        idleWarningDialog?.dismiss()
        // Sterge starea salvata — la repornire completa merge in Dashboard
        getSharedPreferences("nav_state", MODE_PRIVATE).edit().clear().apply()
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        if (ev?.action == MotionEvent.ACTION_DOWN) sessionMonitor.onUserActivity()
        return super.dispatchTouchEvent(ev)
    }

    // ════════════════════════════════════════════════════════════
    // SESSION
    // ════════════════════════════════════════════════════════════

    override fun onShowWarning(level: SessionMonitor.WarningLevel, remainingSeconds: Int) {
        runOnUiThread {
            when (level) {
                SessionMonitor.WarningLevel.WARNING  -> idleWarningDialog?.showWarning(remainingSeconds)
                SessionMonitor.WarningLevel.CRITICAL -> idleWarningDialog?.showCritical(remainingSeconds)
            }
        }
    }

    override fun onUpdateRemainingSeconds(remainingSeconds: Int) {
        runOnUiThread { idleWarningDialog?.updateCountdown(remainingSeconds) }
    }

    override fun onDismissWarning() {
        runOnUiThread { if (idleWarningDialog?.isShowing == true) idleWarningDialog?.dismiss() }
    }

    override fun onAutoLogout(message: String) {
        if (isLoggingOut) return
        isLoggingOut = true
        lifecycleScope.launch { repository.logoutByIdle(); navigateToLoginWithMessage("idle", message) }
    }

    override fun onBackendActivityUpdate(reason: String) {
        lifecycleScope.launch { repository.updateSessionActivity() }
    }

    override fun onRefreshToken() {
        lifecycleScope.launch {
            try { repository.fetchAndSaveUser() }
            catch (e: Exception) { Log.w(TAG, "Token refresh failed: ${e.message}") }
        }
    }

    private fun handleSessionExpiry(type: String, message: String) {
        if (isLoggingOut) return
        isLoggingOut = true
        sessionMonitor.stopMonitoring()
        idleWarningDialog?.dismiss()
        lifecycleScope.launch {
            RetrofitClient.clearCookies()
            repository.tokenManager.clearAll()
            proiectRepository.clearCache()
            userArchCache.clearAll()
            navigateToLoginWithMessage(type, message)
        }
    }

    private fun navigateToLoginWithMessage(type: String, message: String) {
        val title = when (type) {
            "idle" -> "Sesiune expirata din cauza inactivitatii"
            "expired" -> "Sesiunea a expirat"
            "terminated" -> "Sesiune inchisa"
            else -> "Notificare"
        }
        startActivity(Intent(this@DashboardActivity, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("timeout_title", title); putExtra("timeout_message", message); putExtra("timeout_type", type)
        })
        finish()
    }

    // ════════════════════════════════════════════════════════════
    // PROJECTS
    // ════════════════════════════════════════════════════════════

    private fun setupProjectsTab() {
        projectsRecyclerView.layoutManager = LinearLayoutManager(this)
        projectsRetryButton.setOnClickListener { fetchProjects(showLoading = true) }
        projectsRefreshButton.setOnClickListener { fetchProjects(showLoading = false) }
    }

    private fun loadProjectsFromCache() {
        val cached = proiectRepository.cache.getProjects()
        if (cached != null) projectsList = cached else fetchProjects(showLoading = true)
    }

    private fun preloadArhiva() {
        lifecycleScope.launch {
            try {
                val cached = userArchCache.getRoot()
                if (cached != null && !userArchCache.isRootStale()) return@launch
                val response = withContext(Dispatchers.IO) { userArchRepository.getRoot() }
                userArchCache.setRoot(response)
            } catch (e: Exception) { Log.w(TAG, "Arhiva preload failed: ${e.message}") }
        }
    }

    private fun fetchProjects(showLoading: Boolean) {
        if (isLoadingProjects) return
        isLoadingProjects = true
        if (showLoading) { projectsLoading.visibility = View.VISIBLE; projectsRecyclerView.visibility = View.GONE; projectsEmptyState.visibility = View.GONE; projectsErrorState.visibility = View.GONE }
        lifecycleScope.launch {
            try {
                projectsList = withContext(Dispatchers.IO) { proiectRepository.fetchProjectsFromApi() }
                showProjectsList()
            } catch (e: Exception) {
                if (projectsList.isEmpty()) showProjectsError(e.message ?: "Eroare") else { showProjectsList(); Toast.makeText(this@DashboardActivity, "Nu am putut actualiza proiectele", Toast.LENGTH_SHORT).show() }
            } finally { isLoadingProjects = false; projectsLoading.visibility = View.GONE }
        }
    }

    private fun showProjectsList() {
        projectsErrorState.visibility = View.GONE
        if (projectsList.isEmpty()) { projectsRecyclerView.visibility = View.GONE; projectsEmptyState.visibility = View.VISIBLE }
        else {
            projectsRecyclerView.visibility = View.VISIBLE; projectsEmptyState.visibility = View.GONE
            projectsRecyclerView.adapter = ProjectsSimpleAdapter(projectsList) { p -> Toast.makeText(this, "Proiect: ${p.nume}\nSKU: ${p.sku}", Toast.LENGTH_LONG).show() }
        }
    }

    private fun showProjectsError(message: String) {
        projectsRecyclerView.visibility = View.GONE; projectsEmptyState.visibility = View.GONE
        projectsErrorState.visibility = View.VISIBLE; projectsErrorText.text = message
    }

    // ════════════════════════════════════════════════════════════
    // ARHIVA
    // ════════════════════════════════════════════════════════════

    private fun setupArhivaTab() {
        arhivaAdapter = ArhivaAdapter(
            onFolderClick     = { folder -> navigateIntoFolder(folder) },
            onFolderLongClick = { folder -> showFolderOptionsArh(folder) },
            onFileClick       = { file   -> openFileArh(file) },
            onFileLongClick   = { file   -> showFileOptionsArh(file) }
        )
        arhivaRecyclerView.layoutManager = LinearLayoutManager(this)
        arhivaRecyclerView.adapter = arhivaAdapter
        arhivaFabFolder.setOnClickListener { showCreateFolderDialogArh() }
        arhivaFabScan.setOnClickListener   { startScanFlow() }
    }

    private fun loadArhiva(forceRefresh: Boolean = false) {
        val folderId = arhivaCurrentFolderID
        if (!forceRefresh) {
            if (folderId == null) {
                val cached = userArchCache.getRoot()
                if (cached != null) {
                    arhivaLoading.visibility = View.GONE; arhivaBreadcrumb = emptyList()
                    renderArhiva(cached.foldere, emptyList()); updateArhivaBreadcrumbs()
                    if (!userArchCache.isRootStale()) return
                    fetchArhivaBackground(folderId); return
                }
            } else {
                val cached = userArchCache.getFolder(folderId)
                if (cached != null) {
                    arhivaLoading.visibility = View.GONE; arhivaBreadcrumb = cached.breadcrumb
                    renderArhiva(cached.subfoldere, cached.fisiere); updateArhivaBreadcrumbs()
                    if (!userArchCache.isFolderStale(folderId)) return
                    fetchArhivaBackground(folderId); return
                }
            }
        }
        arhivaLoading.visibility = View.VISIBLE; arhivaEmptyState.visibility = View.GONE
        arhivaErrorState.visibility = View.GONE; arhivaRecyclerView.visibility = View.GONE
        lifecycleScope.launch {
            try {
                if (folderId == null) {
                    val r = withContext(Dispatchers.IO) { userArchRepository.getRoot() }
                    userArchCache.setRoot(r); arhivaBreadcrumb = emptyList(); renderArhiva(r.foldere, emptyList())
                } else {
                    val r = withContext(Dispatchers.IO) { userArchRepository.getFolderDetail(folderId) }
                    userArchCache.setFolder(folderId, r); arhivaBreadcrumb = r.breadcrumb; renderArhiva(r.subfoldere, r.fisiere)
                }
                updateArhivaBreadcrumbs()
            } catch (e: Exception) { showArhivaError(e.message ?: "Eroare la incarcarea arhivei") }
            finally { arhivaLoading.visibility = View.GONE }
        }
    }

    private fun fetchArhivaBackground(folderId: Int?) {
        lifecycleScope.launch {
            try {
                if (folderId == null) {
                    val r = withContext(Dispatchers.IO) { userArchRepository.getRoot() }
                    userArchCache.setRoot(r); arhivaBreadcrumb = emptyList(); renderArhiva(r.foldere, emptyList())
                } else {
                    val r = withContext(Dispatchers.IO) { userArchRepository.getFolderDetail(folderId) }
                    userArchCache.setFolder(folderId, r); arhivaBreadcrumb = r.breadcrumb; renderArhiva(r.subfoldere, r.fisiere)
                }
                updateArhivaBreadcrumbs()
            } catch (e: Exception) { Log.w(TAG, "Background refresh failed: ${e.message}") }
        }
    }

    private fun renderArhiva(folders: List<UserArchFolderDto>, files: List<UserArchFisierDto>) {
        // Mark current folder as having content (we can see its children right now)
        if (arhivaCurrentFolderID != null && (folders.isNotEmpty() || files.isNotEmpty())) {
            foldersWithContent.add(arhivaCurrentFolderID!!)
        }

        // Use cache for instant hits, then prefetch the rest in background
        for (f in folders) {
            val cached = userArchCache.getFolder(f.folderID)
            if (cached != null && (cached.subfoldere.isNotEmpty() || cached.fisiere.isNotEmpty())) {
                foldersWithContent.add(f.folderID)
            }
        }

        arhivaAdapter.setKnownContentIds(foldersWithContent)
        arhivaAdapter.update(folders, files)
        if (folders.isEmpty() && files.isEmpty()) { arhivaRecyclerView.visibility = View.GONE; arhivaEmptyState.visibility = View.VISIBLE }
        else { arhivaRecyclerView.visibility = View.VISIBLE; arhivaEmptyState.visibility = View.GONE }
        val parts = mutableListOf<String>()
        if (folders.isNotEmpty()) parts.add("${folders.size} foldere")
        if (files.isNotEmpty())   parts.add("${files.size} fisiere")
        arhivaInfo.text = if (parts.isEmpty()) "Gol" else parts.joinToString(" - ")

        // Prefetch details for folders not yet in cache — parallel, in background
        val unchecked = folders.filter { f -> f.folderID !in foldersWithContent && userArchCache.getFolder(f.folderID) == null }
        if (unchecked.isNotEmpty()) {
            lifecycleScope.launch {
                var changed = false
                for (f in unchecked) {
                    try {
                        val detail = withContext(Dispatchers.IO) { userArchRepository.getFolderDetail(f.folderID) }
                        userArchCache.setFolder(f.folderID, detail)
                        if (detail.subfoldere.isNotEmpty() || detail.fisiere.isNotEmpty()) {
                            foldersWithContent.add(f.folderID)
                            changed = true
                        }
                    } catch (_: Exception) { /* skip — icon stays 📂 */ }
                }
                if (changed) {
                    arhivaAdapter.setKnownContentIds(foldersWithContent)
                    arhivaAdapter.notifyDataSetChanged()
                }
            }
        }
    }

    private fun navigateIntoFolder(folder: UserArchFolderDto) {
        arhivaCurrentFolderID = folder.folderID
        arhivaBreadcrumb = arhivaBreadcrumb + folder
        updateArhivaBreadcrumbs()
        arhivaAdapter.update(emptyList(), emptyList())
        arhivaRecyclerView.visibility = View.VISIBLE; arhivaEmptyState.visibility = View.GONE
        arhivaLoading.visibility = View.VISIBLE; arhivaInfo.text = "Se incarca..."
        loadArhiva()
    }

    private fun updateArhivaBreadcrumbs() {
        // Hide "Scaneaza" button + divider at root level (no folder selected).
        // When inside a folder, show both so the user can scan into that folder.
        val atRoot = arhivaCurrentFolderID == null
        arhivaFabScan.visibility    = if (atRoot) View.GONE else View.VISIBLE
        arhivaFabDivider.visibility = if (atRoot) View.GONE else View.VISIBLE

        arhivaBreadcrumbContainer.removeAllViews()
        arhivaBreadcrumbContainer.addView(TextView(this).apply {
            text = "Librarie"; textSize = 14f
            setTextColor(if (arhivaCurrentFolderID == null) Color.parseColor("#1F2937") else Color.parseColor("#667EEA"))
            setTypeface(null, if (arhivaCurrentFolderID == null) Typeface.BOLD else Typeface.NORMAL)
            setPadding(8, 8, 8, 8)
            setOnClickListener { arhivaCurrentFolderID = null; loadArhiva() }
        })
        for ((index, crumb) in arhivaBreadcrumb.withIndex()) {
            arhivaBreadcrumbContainer.addView(TextView(this).apply { text = " > "; textSize = 14f; setTextColor(Color.parseColor("#9CA3AF")) })
            val isLast = index == arhivaBreadcrumb.size - 1
            arhivaBreadcrumbContainer.addView(TextView(this).apply {
                text = crumb.folderNume; textSize = 14f
                setTextColor(if (isLast) Color.parseColor("#1F2937") else Color.parseColor("#667EEA"))
                setTypeface(null, if (isLast) Typeface.BOLD else Typeface.NORMAL)
                setPadding(8, 8, 8, 8); maxLines = 1
                if (!isLast) setOnClickListener { navigateIntoFolder(crumb) }
            })
        }
        arhivaBreadcrumbScroll.post { arhivaBreadcrumbScroll.fullScroll(HorizontalScrollView.FOCUS_RIGHT) }
    }

    private fun showCreateFolderDialogArh() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_folder_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogFolderName)
        val dialog = AlertDialog.Builder(this).setTitle("Folder nou").setView(v).create()
        v.findViewById<MaterialButton>(R.id.dialogBtnCancel).setOnClickListener { dialog.dismiss() }
        v.findViewById<MaterialButton>(R.id.dialogBtnCreate).setOnClickListener {
            val name = n.text.toString().trim()
            if (name.isEmpty()) { Toast.makeText(this, "Introduceti un nume", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            if (name.any { it in "<>:;,?\"*|/" }) { Toast.makeText(this, "Caractere invalide", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            dialog.dismiss(); createFolderArh(name)
        }
        dialog.show()
    }

    private fun createFolderArh(name: String) {
        lifecycleScope.launch {
            try {
                val exists = withContext(Dispatchers.IO) { userArchRepository.checkFolderNume(arhivaCurrentFolderID, name) }
                if (exists) { Toast.makeText(this@DashboardActivity, "Numele exista deja", Toast.LENGTH_SHORT).show(); return@launch }
                val newFolder = withContext(Dispatchers.IO) { userArchRepository.addFolder(name, arhivaCurrentFolderID) }
                val fl = arhivaAdapter.getCurrentFolders().toMutableList().also { it.add(0, newFolder) }
                arhivaAdapter.update(fl, arhivaAdapter.getCurrentFiles()); arhivaInfo.text = "${fl.size} foldere"
                userArchCache.invalidateAfterChange(arhivaCurrentFolderID); fetchArhivaBackground(arhivaCurrentFolderID)
                Toast.makeText(this@DashboardActivity, "$name creat", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(this@DashboardActivity, "Eroare: ${e.message}", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun showFolderOptionsArh(folder: UserArchFolderDto) {
        AlertDialog.Builder(this).setTitle(folder.folderNume)
            .setItems(arrayOf("Deschide", "Redenumeste", "Sterge")) { _, which ->
                when (which) { 0 -> navigateIntoFolder(folder); 1 -> renameFolderDialogArh(folder); 2 -> confirmDeleteFolderArh(folder) }
            }.show()
    }

    private fun renameFolderDialogArh(folder: UserArchFolderDto) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_folder_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogFolderName); n.setText(folder.folderNume); n.selectAll()
        val dialog = AlertDialog.Builder(this).setTitle("Redenumeste folder").setView(v).create()
        v.findViewById<MaterialButton>(R.id.dialogBtnCancel).setOnClickListener { dialog.dismiss() }
        val saveBtn = v.findViewById<MaterialButton>(R.id.dialogBtnCreate); saveBtn.text = "SALVEAZĂ"
        saveBtn.setOnClickListener {
            val name = n.text.toString().trim(); if (name.isEmpty()) { Toast.makeText(this, "Introduceti un nume", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            dialog.dismiss()
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) { userArchRepository.renameFolder(folder.folderID, name) }
                    arhivaAdapter.update(arhivaAdapter.getCurrentFolders().map { if (it.folderID == folder.folderID) it.copy(folderNume = name) else it }, arhivaAdapter.getCurrentFiles())
                    userArchCache.invalidateFolder(folder.folderID); userArchCache.invalidateAfterChange(arhivaCurrentFolderID)
                    fetchArhivaBackground(arhivaCurrentFolderID)
                } catch (e: Exception) { Toast.makeText(this@DashboardActivity, "Eroare: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }
        dialog.show()
    }

    private fun confirmDeleteFolderArh(folder: UserArchFolderDto) {
        AlertDialog.Builder(this).setTitle("Sterge folder")
            .setMessage("Sigur vrei sa stergi \"${folder.folderNume}\" si tot continutul lui?")
            .setPositiveButton("Sterge") { _, _ ->
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) { userArchRepository.deleteFolder(folder.folderID) }
                        val rem = arhivaAdapter.getCurrentFolders().filter { it.folderID != folder.folderID }
                        val fi  = arhivaAdapter.getCurrentFiles()
                        arhivaAdapter.update(rem, fi)
                        arhivaInfo.text = buildString { if (rem.isNotEmpty()) append("${rem.size} foldere"); if (fi.isNotEmpty()) { if (rem.isNotEmpty()) append(" - "); append("${fi.size} fisiere") }; if (isEmpty()) append("Gol") }
                        userArchCache.invalidateFolder(folder.folderID); userArchCache.invalidateAfterChange(arhivaCurrentFolderID)
                        fetchArhivaBackground(arhivaCurrentFolderID)
                        Toast.makeText(this@DashboardActivity, "${folder.folderNume} sters", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) { Toast.makeText(this@DashboardActivity, "Eroare: ${e.message}", Toast.LENGTH_SHORT).show() }
                }
            }.setNegativeButton("Anuleaza", null).show()
    }

    private fun openFileArh(file: UserArchFisierDto) {
        if (file.fisierPath.isBlank()) { Toast.makeText(this, "Cale fisier indisponibila", Toast.LENGTH_SHORT).show(); return }
        val baseUrl = RetrofitClient.getInstance(this).baseUrl().toString().trimEnd('/')
        val fullUrl = if (file.fisierPath.startsWith("http")) file.fisierPath else "$baseUrl/${file.fisierPath.trimStart('/')}"
        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(fullUrl)))
    }

    private fun showFileOptionsArh(file: UserArchFisierDto) {
        AlertDialog.Builder(this).setTitle(file.fisierNume)
            .setItems(arrayOf("Deschide", "Sterge")) { _, which -> when (which) { 0 -> openFileArh(file); 1 -> confirmDeleteFisierArh(file) } }.show()
    }

    private fun confirmDeleteFisierArh(file: UserArchFisierDto) {
        AlertDialog.Builder(this).setTitle("Sterge fisier").setMessage("Sigur vrei sa stergi \"${file.fisierNume}\"?")
            .setPositiveButton("Sterge") { _, _ ->
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) { userArchRepository.deleteFisier(file.fisierID) }
                        arhivaAdapter.update(arhivaAdapter.getCurrentFolders(), arhivaAdapter.getCurrentFiles().filter { it.fisierID != file.fisierID })
                        arhivaCurrentFolderID?.let { userArchCache.invalidateFolder(it); fetchArhivaBackground(it) }
                        Toast.makeText(this@DashboardActivity, "Sters", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) { Toast.makeText(this@DashboardActivity, "Eroare: ${e.message}", Toast.LENGTH_SHORT).show() }
                }
            }.setNegativeButton("Anuleaza", null).show()
    }

    private fun showArhivaError(message: String) {
        arhivaErrorText.text = message; arhivaErrorState.visibility = View.VISIBLE
        arhivaRecyclerView.visibility = View.GONE; arhivaEmptyState.visibility = View.GONE
    }

    // ════════════════════════════════════════════════════════════
    // PERMISSIONS
    // ════════════════════════════════════════════════════════════

    private fun ensurePublicRootFolder() {
        if (hasStoragePermission()) {
            try { val r = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Arch"); if (!r.exists()) r.mkdirs() }
            catch (e: Exception) { Log.e(TAG, "Could not create root folder", e) }
        }
    }

    private fun initPermissionLaunchers() {
        cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) showScanNameDialog() else Toast.makeText(this, "Permisiunea pentru camera este necesara", Toast.LENGTH_LONG).show()
        }
        storagePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                ensurePublicRootFolder()
                when (pendingStorageAction) {
                    ACTION_CREATE_FOLDER -> { pendingFolderName?.let { doCreateFolder(it) }; pendingFolderName = null }
                    ACTION_SCAN -> { pendingScanResult?.let { saveScanResult(it) }; pendingScanResult = null }
                }
            } else { Toast.makeText(this, "Permisiunea pentru stocare este necesara", Toast.LENGTH_LONG).show(); pendingScanResult = null; pendingFolderName = null }
            pendingStorageAction = 0
        }
    }

    private fun hasCameraPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun hasStoragePermission() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) true else ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun requestStorageWithDialog(afterAction: Int) {
        pendingStorageAction = afterAction
        AlertDialog.Builder(this).setTitle("Permisiune stocare").setMessage("Aplicatia are nevoie de acces la stocare.")
            .setPositiveButton("Permite") { _, _ -> storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
            .setNegativeButton("Anuleaza") { _, _ -> pendingStorageAction = 0; pendingScanResult = null; pendingFolderName = null }.show()
    }

    // ════════════════════════════════════════════════════════════
    // BACK NAVIGATION
    // ════════════════════════════════════════════════════════════

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    arhivaContent.visibility == View.VISIBLE && arhivaCurrentFolderID != null -> {
                        arhivaCurrentFolderID = arhivaBreadcrumb.dropLast(1).lastOrNull()?.folderID; loadArhiva()
                    }
                    foldersContent.visibility == View.VISIBLE && currentFolderId != null -> {
                        currentFolderId = folderManager.getFolder(currentFolderId!!)?.parentId; refreshFolderContents()
                    }
                    else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
                }
            }
        })
    }

    // ════════════════════════════════════════════════════════════
    // SCANNER
    // ════════════════════════════════════════════════════════════

    private fun initScanner() {
        val options = GmsDocumentScannerOptions.Builder()
            .setScannerMode(SCANNER_MODE_FULL)
            .setResultFormats(RESULT_FORMAT_PDF, RESULT_FORMAT_JPEG)
            .setGalleryImportAllowed(true)
            .setPageLimit(50)
            .build()
        scanner = GmsDocumentScanning.getClient(options)
        scannerLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == RESULT_OK) handleScanResult(GmsDocumentScanningResult.fromActivityResultIntent(result.data))
        }
    }

    private fun handleScanResult(result: GmsDocumentScanningResult?) {
        if (result == null) return
        if (hasStoragePermission()) saveScanResult(result) else { pendingScanResult = result; requestStorageWithDialog(ACTION_SCAN) }
    }

    private fun saveScanResult(result: GmsDocumentScanningResult) {
        val pdf = result.pdf ?: return
        val pageCount = result.pages?.size ?: 1
        val isInArhiva = arhivaContent.visibility == View.VISIBLE
        val targetFolderID = if (isInArhiva) arhivaCurrentFolderID else null

        lifecycleScope.launch {
            try {
                val fileName = folderManager.generateFileName(pendingScanName)
                val destFile = File(folderManager.getScanDirectory(), fileName)
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(pdf.uri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                }

                // ── OCR pe paginile JPEG scanate ──────────────────────
                runOcrOnPages(result)

                if (isInArhiva && targetFolderID != null) {
                    try {
                        withContext(Dispatchers.IO) { userArchRepository.uploadFisier(targetFolderID, destFile) }
                        userArchCache.invalidateFolder(targetFolderID)
                        Toast.makeText(this@DashboardActivity, "$pendingScanName ($pageCount pag)\nIncarcat in Arhiva", Toast.LENGTH_LONG).show()
                        fetchArhivaBackground(targetFolderID)
                    } catch (e: Exception) {
                        Log.e(TAG, "Upload failed", e)
                        Toast.makeText(this@DashboardActivity, "$pendingScanName salvat local, upload esuat: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                } else {
                    val publicUri = withContext(Dispatchers.IO) { folderManager.saveToPublicFolder(pdf.uri, pendingScanName, currentFolderId) }
                    val scannedFile = ScannedFile(
                        id = System.currentTimeMillis().toString(), name = pendingScanName,
                        fileName = fileName, folderId = currentFolderId, pageCount = pageCount,
                        fileSizeBytes = destFile.length(), createdAt = System.currentTimeMillis(), filePath = destFile.absolutePath
                    )
                    folderManager.saveFileEntry(scannedFile)
                    val msg = if (publicUri != null) "Salvat in ${folderManager.getPublicFolderPath(currentFolderId)}/" else "Salvat"
                    Toast.makeText(this@DashboardActivity, "${scannedFile.name} ($pageCount pag)\n$msg", Toast.LENGTH_LONG).show()
                    refreshFolderContents()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save scan", e)
                Toast.makeText(this@DashboardActivity, "Eroare la salvare", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ════════════════════════════════════════════════════════════
    // OCR
    // ════════════════════════════════════════════════════════════

    /**
     * Extrage text din paginile JPEG returnate de ML Kit Scanner.
     * Rulează asincron — nu blochează salvarea sau uploadul.
     */
    private fun runOcrOnPages(result: GmsDocumentScanningResult) {
        val pages = result.pages ?: return
        if (pages.isEmpty()) return

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val allText = StringBuilder()
        var processedCount = 0

        pages.forEachIndexed { index, page ->
            try {
                val image = InputImage.fromFilePath(this, page.imageUri)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val pageText = visionText.text.trim()
                        if (pageText.isNotBlank()) {
                            if (pages.size > 1) allText.append("--- Pagina ${index + 1} ---\n")
                            allText.append(pageText).append("\n\n")
                        }
                        Log.d(TAG, "OCR p${index + 1}: ${pageText.take(80)}")
                        processedCount++
                        if (processedCount == pages.size) onOcrComplete(allText.toString().trim())
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "OCR esuat pagina ${index + 1}: ${e.message}")
                        processedCount++
                        if (processedCount == pages.size && allText.isNotBlank()) onOcrComplete(allText.toString().trim())
                    }
            } catch (e: Exception) {
                Log.w(TAG, "OCR error pagina ${index + 1}: ${e.message}")
                processedCount++
            }
        }
    }

    /**
     * Dupa OCR complet — afiseaza dialog cu textul extras si optiunea de copiere.
     */
    private fun onOcrComplete(text: String) {
        if (text.isBlank()) return
        Log.d(TAG, "OCR complet: ${text.length} caractere")
    }

    private fun startScanFlow() {
        if (hasCameraPermission()) showScanNameDialog()
        else AlertDialog.Builder(this).setTitle("Permisiune camera").setMessage("Aplicatia are nevoie de acces la camera.")
            .setPositiveButton("Permite") { _, _ -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
            .setNegativeButton("Anuleaza", null).show()
    }

    private fun showScanNameDialog() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_scan_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogScanName)
        n.setText("Scanare ${java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale("ro")).format(java.util.Date())}"); n.selectAll()
        val dialog = AlertDialog.Builder(this).setView(v).create()
        v.findViewById<MaterialButton>(R.id.dialogScanBtnCancel).setOnClickListener { dialog.dismiss() }
        v.findViewById<MaterialButton>(R.id.dialogScanBtnConfirm).setOnClickListener {
            val name = n.text.toString().trim()
            if (name.isEmpty()) { Toast.makeText(this, "Introdu un nume", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            dialog.dismiss(); pendingScanName = name; launchScanner()
        }
        dialog.show()
    }

    private fun launchScanner() {
        scanner.getStartScanIntent(this)
            .addOnSuccessListener { eMIPApplication.suppressLockFor(); scannerLauncher.launch(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener { e -> Log.e(TAG, "Scanner failed", e); Toast.makeText(this, "Eroare: verifica Google Play Services", Toast.LENGTH_LONG).show() }
    }

    // ════════════════════════════════════════════════════════════
    // CREATE FOLDER (local)
    // ════════════════════════════════════════════════════════════

    private fun showCreateFolderDialog() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_folder_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogFolderName)
        val dialog = AlertDialog.Builder(this).setTitle("Folder nou").setView(v).create()
        v.findViewById<MaterialButton>(R.id.dialogBtnCancel).setOnClickListener { dialog.dismiss() }
        v.findViewById<MaterialButton>(R.id.dialogBtnCreate).setOnClickListener {
            val name = n.text.toString().trim()
            if (name.isEmpty()) { Toast.makeText(this, "Introdu un nume", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            dialog.dismiss()
            if (hasStoragePermission()) doCreateFolder(name) else { pendingFolderName = name; requestStorageWithDialog(ACTION_CREATE_FOLDER) }
        }
        dialog.show()
    }

    private fun doCreateFolder(name: String) {
        val folder = folderManager.createFolder(name, currentFolderId)
        val created = folderManager.createPublicFolder(folder.id)
        Toast.makeText(this, if (created) "$name creat\n${folderManager.getPublicFolderPath(folder.id)}/" else "$name creat (doar in app)", Toast.LENGTH_SHORT).show()
        refreshFolderContents()
    }

    // ════════════════════════════════════════════════════════════
    // INIT VIEWS
    // ════════════════════════════════════════════════════════════

    private fun initViews() {
        topBarUserInitials = findViewById(R.id.topBarUserInitials)
        topBarUserAvatar   = findViewById(R.id.topBarUserAvatar)
        topBarMenuButton   = findViewById(R.id.topBarMenuButton)
        tabDashboard = findViewById(R.id.tabDashboard)
        tabFolders   = findViewById(R.id.tabFolders)
        allTabs = listOf(tabDashboard, tabFolders)
        dashboardContent   = findViewById(R.id.dashboardContent)
        foldersContent     = findViewById(R.id.foldersContent)
        placeholderContent = findViewById(R.id.placeholderContent)
        projectsContent       = findViewById(R.id.projectsContent)
        projectsRecyclerView  = findViewById(R.id.projectsRecyclerView)
        projectsLoading       = findViewById(R.id.projectsLoading)
        projectsEmptyState    = findViewById(R.id.projectsEmptyState)
        projectsErrorState    = findViewById(R.id.projectsErrorState)
        projectsErrorText     = findViewById(R.id.projectsErrorText)
        projectsRetryButton   = findViewById(R.id.projectsRetryButton)
        projectsRefreshButton = findViewById(R.id.projectsRefreshButton)
        dashboardUserName  = findViewById(R.id.dashboardUserName)
        dashboardUserEmail = findViewById(R.id.dashboardUserEmail)
        twoFactorSwitch    = findViewById(R.id.twoFactorSwitch)
        twoFactorStatus    = findViewById(R.id.twoFactorStatus)
        twoFactorProgress  = findViewById(R.id.twoFactorProgress)
        breadcrumbContainer = findViewById(R.id.breadcrumbContainer)
        breadcrumbScroll    = findViewById(R.id.breadcrumbScroll)
        foldersInfo         = findViewById(R.id.foldersInfo)
        foldersStorageUsed  = findViewById(R.id.foldersStorageUsed)
        foldersRecyclerView = findViewById(R.id.foldersRecyclerView)
        foldersEmptyState   = findViewById(R.id.foldersEmptyState)
        emptyStateTitle     = findViewById(R.id.emptyStateTitle)
        emptyStateDesc      = findViewById(R.id.emptyStateDesc)
        fabNewFolder        = findViewById(R.id.fabNewFolder)
        fabScanButton       = findViewById(R.id.fabScanButton)
        placeholderEmoji = findViewById(R.id.placeholderEmoji)
        placeholderTitle = findViewById(R.id.placeholderTitle)
        placeholderDesc  = findViewById(R.id.placeholderDesc)
        arhivaContent             = findViewById(R.id.arhivaContent)
        arhivaRecyclerView        = findViewById(R.id.arhivaRecyclerView)
        arhivaLoading             = findViewById(R.id.arhivaLoading)
        arhivaEmptyState          = findViewById(R.id.arhivaEmptyState)
        arhivaErrorState          = findViewById(R.id.arhivaErrorState)
        arhivaErrorText           = findViewById(R.id.arhivaErrorText)
        arhivaBreadcrumbScroll    = findViewById(R.id.arhivaBreadcrumbScroll)
        arhivaBreadcrumbContainer = findViewById(R.id.arhivaBreadcrumbContainer)
        arhivaFabFolder           = findViewById(R.id.arhivaFabFolder)
        arhivaFabScan             = findViewById(R.id.arhivaFabScan)
        arhivaFabDivider          = findViewById(R.id.arhivaFabDivider)
        arhivaInfo                = findViewById(R.id.arhivaInfo)
    }

    // ════════════════════════════════════════════════════════════
    // TOP BAR
    // ════════════════════════════════════════════════════════════

    private fun setupTopBar() {
        topBarUserAvatar.setOnClickListener { showPopupMenu(it) }
        topBarMenuButton.setOnClickListener { showPopupMenu(it) }
    }

    private fun showPopupMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_top_bar, popup.menu)
        try {
            val field = popup.javaClass.getDeclaredField("mPopup"); field.isAccessible = true
            val helper = field.get(popup); helper.javaClass.getMethod("setForceShowIcon", Boolean::class.javaPrimitiveType).invoke(helper, true)
        } catch (_: Exception) { }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_logout     -> { confirmLogout(false); true }
                R.id.menu_logout_all -> { confirmLogout(true); true }
                else -> false
            }
        }
        popup.show()
    }

    // ════════════════════════════════════════════════════════════
    // TAB NAVIGATION
    // ════════════════════════════════════════════════════════════

    private fun setupTabs() {
        tabDashboard.setOnClickListener { selectTab(tabDashboard) }
        tabFolders.setOnClickListener   { selectTab(tabFolders) }
        selectTab(tabDashboard)
    }

    private fun selectTab(tab: TextView) {
        for (t in allTabs) { t.setTextColor(Color.parseColor("#6B7280")); t.setBackgroundResource(R.drawable.bg_tab_inactive); t.setTypeface(null, Typeface.NORMAL) }
        tab.setTextColor(Color.parseColor("#667EEA")); tab.setBackgroundResource(R.drawable.bg_tab_active); tab.setTypeface(null, Typeface.BOLD)
        dashboardContent.visibility = View.GONE; foldersContent.visibility = View.GONE; arhivaContent.visibility = View.GONE
        when (tab.id) {
            R.id.tabDashboard -> dashboardContent.visibility = View.VISIBLE
            R.id.tabFolders   -> { arhivaContent.visibility = View.VISIBLE; loadArhiva() }
        }
    }

    private fun showPlaceholder(emoji: String, title: String, desc: String) {
        placeholderContent.visibility = View.VISIBLE; placeholderEmoji.text = emoji; placeholderTitle.text = title; placeholderDesc.text = desc
    }

    // ════════════════════════════════════════════════════════════
    // FOLDERS TAB (local)
    // ════════════════════════════════════════════════════════════

    private fun setupFoldersTab() {
        foldersRecyclerView.layoutManager = LinearLayoutManager(this)
        fabNewFolder.setOnClickListener  { showCreateFolderDialog() }
        fabScanButton.setOnClickListener { startScanFlow() }
    }

    private fun navigateToFolder(folder: Folder) { currentFolderId = folder.id; refreshFolderContents() }

    private fun refreshFolderContents() {
        val folders = folderManager.getFolders(currentFolderId); val files = folderManager.getFiles(currentFolderId)
        val subCounts = mutableMapOf<String, Int>(); val fileCounts = mutableMapOf<String, Int>()
        for (f in folders) { subCounts[f.id] = folderManager.getSubfolderCount(f.id); fileCounts[f.id] = folderManager.getFileCountInFolder(f.id) }
        foldersRecyclerView.adapter = FolderContentsAdapter(folders, files, subCounts, fileCounts,
            { navigateToFolder(it) }, { showFolderOptions(it) }, { openFile(it) }, { showFileOptions(it) })
        if (folders.isEmpty() && files.isEmpty()) {
            foldersRecyclerView.visibility = View.GONE; foldersEmptyState.visibility = View.VISIBLE
            emptyStateTitle.text = if (currentFolderId == null) "Niciun folder" else "Folder gol"
            emptyStateDesc.text  = if (currentFolderId == null) "Creeaza primul folder sau scaneaza un document." else "Adauga un subfolder sau scaneaza un document aici."
        } else { foldersRecyclerView.visibility = View.VISIBLE; foldersEmptyState.visibility = View.GONE }
        val infoParts = mutableListOf<String>()
        if (folders.isNotEmpty()) infoParts.add("${folders.size} ${if (folders.size == 1) "folder" else "foldere"}")
        if (files.isNotEmpty())   infoParts.add("${files.size} ${if (files.size == 1) "fisier" else "fisiere"}")
        foldersInfo.text = if (infoParts.isEmpty()) "Gol" else infoParts.joinToString(" - ")
        foldersStorageUsed.text = if (currentFolderId == null) {
            val total = folderManager.getTotalStorageUsed()
            when { total == 0L -> ""; total < 1048576 -> "${total / 1024} KB"; else -> String.format(java.util.Locale.getDefault(), "%.1f MB", total / 1048576.0) }
        } else ""
        updateBreadcrumbs()
    }

    private fun updateBreadcrumbs() {
        breadcrumbContainer.removeAllViews()
        breadcrumbContainer.addView(TextView(this).apply {
            text = "Acasa"; textSize = 14f
            setTextColor(if (currentFolderId == null) Color.parseColor("#1F2937") else Color.parseColor("#667EEA"))
            setTypeface(null, if (currentFolderId == null) Typeface.BOLD else Typeface.NORMAL)
            setPadding(8, 8, 8, 8); setOnClickListener { currentFolderId = null; refreshFolderContents() }
        })
        for ((index, folder) in folderManager.getBreadcrumbs(currentFolderId).withIndex()) {
            breadcrumbContainer.addView(TextView(this).apply { text = " > "; textSize = 14f; setTextColor(Color.parseColor("#9CA3AF")) })
            val isLast = index == folderManager.getBreadcrumbs(currentFolderId).size - 1
            breadcrumbContainer.addView(TextView(this).apply {
                text = folder.name; textSize = 14f
                setTextColor(if (isLast) Color.parseColor("#1F2937") else Color.parseColor("#667EEA"))
                setTypeface(null, if (isLast) Typeface.BOLD else Typeface.NORMAL)
                setPadding(8, 8, 8, 8); maxLines = 1
                if (!isLast) setOnClickListener { currentFolderId = folder.id; refreshFolderContents() }
            })
        }
        breadcrumbScroll.post { breadcrumbScroll.fullScroll(HorizontalScrollView.FOCUS_RIGHT) }
    }

    private fun showFolderOptions(folder: Folder) {
        val sub = folderManager.getSubfolderCount(folder.id); val fil = folderManager.getFileCountInFolder(folder.id)
        AlertDialog.Builder(this).setTitle(folder.name)
            .setItems(arrayOf("Deschide", "Redenumeste", "Sterge ($sub subfoldere, $fil fisiere)")) { _, which ->
                when (which) { 0 -> navigateToFolder(folder); 1 -> renameFolderDialog(folder); 2 -> confirmDeleteFolder(folder) }
            }.show()
    }

    private fun renameFolderDialog(folder: Folder) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_folder_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogFolderName); n.setText(folder.name); n.selectAll()
        val dialog = AlertDialog.Builder(this).setTitle("Redenumeste folder").setView(v).create()
        v.findViewById<MaterialButton>(R.id.dialogBtnCancel).setOnClickListener { dialog.dismiss() }
        val saveBtn = v.findViewById<MaterialButton>(R.id.dialogBtnCreate); saveBtn.text = "SALVEAZĂ"
        saveBtn.setOnClickListener {
            val s = n.text.toString().trim(); if (s.isEmpty()) { Toast.makeText(this, "Introduceti un nume", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            dialog.dismiss(); folderManager.renameFolder(folder.id, s); refreshFolderContents()
        }
        dialog.show()
    }

    private fun confirmDeleteFolder(folder: Folder) {
        AlertDialog.Builder(this).setTitle("Sterge folder")
            .setMessage("Sigur doresti sa stergi '${folder.name}' si TOT continutul sau?\n\nSe sterge si de pe telefon din Downloads/Arch/.")
            .setPositiveButton("Sterge tot") { _, _ -> folderManager.deleteFolder(folder.id); Toast.makeText(this, "${folder.name} sters", Toast.LENGTH_SHORT).show(); refreshFolderContents() }
            .setNegativeButton("Anuleaza", null).show()
    }

    private fun openFile(file: ScannedFile) {
        try {
            val pdfFile = File(file.filePath)
            if (!pdfFile.exists()) { Toast.makeText(this, "Fisierul nu mai exista", Toast.LENGTH_SHORT).show(); folderManager.deleteFile(file.id); refreshFolderContents(); return }
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", pdfFile)
            val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "application/pdf"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            if (intent.resolveActivity(packageManager) != null) { eMIPApplication.suppressLockFor(); startActivity(intent) }
            else Toast.makeText(this, "Nicio aplicatie PDF instalata", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(this, "Eroare la deschidere", Toast.LENGTH_SHORT).show() }
    }

    private fun showFileOptions(file: ScannedFile) {
        AlertDialog.Builder(this).setTitle(file.name)
            .setItems(arrayOf("Partajeaza", "Redenumeste", "Sterge")) { _, which ->
                when (which) { 0 -> shareFile(file); 1 -> renameFileDialog(file); 2 -> confirmDeleteFile(file) }
            }.show()
    }

    private fun shareFile(file: ScannedFile) {
        try {
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", File(file.filePath))
            eMIPApplication.suppressLockFor()
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Partajeaza"))
        } catch (e: Exception) { Toast.makeText(this, "Eroare la partajare", Toast.LENGTH_SHORT).show() }
    }

    private fun renameFileDialog(file: ScannedFile) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_scan_name, null)
        val n = v.findViewById<android.widget.EditText>(R.id.dialogScanName); n.setText(file.name); n.selectAll()
        AlertDialog.Builder(this).setTitle("Redenumeste").setView(v)
            .setPositiveButton("Salveaza") { _, _ -> val s = n.text.toString().trim(); if (s.isNotEmpty()) { folderManager.renameFile(file.id, s); refreshFolderContents() } }
            .setNegativeButton("Anuleaza", null).show()
    }

    private fun confirmDeleteFile(file: ScannedFile) {
        AlertDialog.Builder(this).setTitle("Sterge document").setMessage("Sigur doresti sa stergi '${file.name}'?")
            .setPositiveButton("Sterge") { _, _ -> folderManager.deleteFile(file.id); Toast.makeText(this, "Sters", Toast.LENGTH_SHORT).show(); refreshFolderContents() }
            .setNegativeButton("Anuleaza", null).show()
    }

    // ════════════════════════════════════════════════════════════
    // USER DATA
    // ════════════════════════════════════════════════════════════

    private fun loadUserData() {
        lifecycleScope.launch {
            try {
                val user = repository.getSavedUser() ?: repository.fetchAndSaveUser()
                dashboardUserName.text  = user.fullName ?: "Utilizator"
                dashboardUserEmail.text = user.email ?: "-"
                topBarUserInitials.text = getInitials(user.fullName ?: user.email ?: "U")
                renderTwoFactorState(user.twoFactorEnabled == true)

                // Refresh from /me in the background so the toggle reflects the current
                // server-side value (the cached user may be stale).
                try {
                    val fresh = repository.fetchAndSaveUser()
                    renderTwoFactorState(fresh.twoFactorEnabled == true)
                } catch (e: Exception) {
                    Log.w(TAG, "Background user refresh failed: ${e.message}")
                }
            } catch (e: Exception) { Log.e(TAG, "Failed to load user", e); dashboardUserName.text = "Utilizator" }
        }
    }

    // ════════════════════════════════════════════════════════════
    // 2FA TOGGLE
    // ════════════════════════════════════════════════════════════

    private fun setupTwoFactorToggle() {
        twoFactorSwitch.setOnCheckedChangeListener { _, isChecked ->
            // Ignore programmatic changes coming from renderTwoFactorState()
            if (isTogglingTwoFactor) return@setOnCheckedChangeListener
            handleTwoFactorToggle(isChecked)
        }
    }

    /**
     * Updates the switch + status label without re-triggering the listener.
     */
    private fun renderTwoFactorState(enabled: Boolean) {
        isTogglingTwoFactor = true
        twoFactorSwitch.isChecked = enabled
        twoFactorSwitch.isEnabled = true
        isTogglingTwoFactor = false

        if (enabled) {
            twoFactorStatus.text = "STATUS: ACTIVATĂ"
            twoFactorStatus.setTextColor(Color.parseColor("#065F46"))
            twoFactorStatus.setBackgroundColor(Color.parseColor("#D1FAE5"))
        } else {
            twoFactorStatus.text = "STATUS: DEZACTIVATĂ"
            twoFactorStatus.setTextColor(Color.parseColor("#991B1B"))
            twoFactorStatus.setBackgroundColor(Color.parseColor("#FEE2E2"))
        }
    }

    private fun handleTwoFactorToggle(newValue: Boolean) {
        twoFactorSwitch.isEnabled = false
        twoFactorProgress.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) { repository.toggleTwoFactor(newValue) }
                renderTwoFactorState(response.twoFactorEnabled)

                val message = response.message ?: if (response.twoFactorEnabled) {
                    "Autentificarea în doi pași a fost activată"
                } else {
                    "Autentificarea în doi pași a fost dezactivată"
                }
                Toast.makeText(this@DashboardActivity, message, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle 2FA", e)
                // Revert to previous value on failure
                renderTwoFactorState(!newValue)
                Toast.makeText(
                    this@DashboardActivity,
                    e.message ?: "Nu am putut actualiza autentificarea în doi pași.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                twoFactorProgress.visibility = View.GONE
                twoFactorSwitch.isEnabled = true
            }
        }
    }

    private fun getInitials(name: String): String {
        val parts = name.trim().split(" ")
        return when {
            parts.size >= 2    -> "${parts.first().first()}${parts.last().first()}".uppercase()
            parts.isNotEmpty() -> parts.first().take(2).uppercase()
            else               -> "U"
        }
    }

    // ════════════════════════════════════════════════════════════
    // LOGOUT
    // ════════════════════════════════════════════════════════════

    private fun confirmLogout(allDevices: Boolean) {
        AlertDialog.Builder(this)
            .setTitle(if (allDevices) "Deconectare de peste tot" else "Deconectare")
            .setMessage(if (allDevices) "Te deconectezi de pe toate dispozitivele?" else "Te deconectezi din acest dispozitiv?")
            .setPositiveButton("Deconectare") { _, _ -> performLogout(allDevices) }
            .setNegativeButton("Anuleaza", null).show()
    }

    private fun performLogout(allDevices: Boolean) {
        if (isLoggingOut) return
        isLoggingOut = true
        sessionMonitor.stopMonitoring()
        lifecycleScope.launch {
            try { if (allDevices) repository.logoutAllDevices() else repository.logout() }
            catch (e: Exception) { Log.e(TAG, "Logout error", e) }
            startActivity(Intent(this@DashboardActivity, LoginActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK })
            finish()
        }
    }

    // ════════════════════════════════════════════════════════════
    // PROJECTS ADAPTER (inline)
    // ════════════════════════════════════════════════════════════

    private inner class ProjectsSimpleAdapter(
        private val projects: List<Proiect>,
        private val onProjectClick: (Proiect) -> Unit
    ) : RecyclerView.Adapter<ProjectsSimpleAdapter.ViewHolder>() {
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(android.R.id.text1)
            val details: TextView = view.findViewById(android.R.id.text2)
        }
        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(android.R.layout.simple_list_item_2, parent, false))
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val p = projects[position]
            holder.name.text = p.nume; holder.name.setTextColor(Color.parseColor("#1F2937")); holder.name.setTypeface(null, Typeface.BOLD)
            holder.details.text = buildString { append(p.numeScurt); if (!p.contractFinantare.isNullOrBlank()) append(" - ${p.contractFinantare}"); if (!p.sku.isNullOrBlank()) append(" - SKU: ${p.sku}") }
            holder.details.setTextColor(Color.parseColor("#6B7280"))
            holder.itemView.setOnClickListener { onProjectClick(p) }; holder.itemView.setPadding(32, 24, 32, 24)
        }
        override fun getItemCount() = projects.size
    }
}