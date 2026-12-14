package com.contoh.kumpulanpantun.ui

import android.Manifest
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.contoh.kumpulanpantun.MainActivity
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.databinding.FragmentAboutBinding
import com.contoh.kumpulanpantun.notifications.DailyQuoteNotificationHelper
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.BackupManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AboutFragment : Fragment() {

    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    private lateinit var appPreferences: AppPreferences
    private var ignoreSwitchCallback = false
    private var activeDialog: Dialog? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (_binding == null) return@registerForActivityResult
        if (isGranted) {
            enableDailyReminder()
        } else {
            setReminderSwitchSilently(false)
            appPreferences.setDailyReminderEnabled(false)
            showAnchoredSnackbar(getString(R.string.msg_notification_permission_denied))
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null || _binding == null) return@registerForActivityResult
        try {
            val jsonContent = BackupManager.exportToJsonString(requireContext())
            requireContext().contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(jsonContent.toByteArray(Charsets.UTF_8))
                outputStream.flush()
            } ?: throw IllegalStateException("OutputStream unavailable")
            showAnchoredSnackbar(getString(R.string.msg_backup_exported))
        } catch (_: Exception) {
            showAnchoredSnackbar(getString(R.string.msg_backup_export_error))
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || _binding == null) return@registerForActivityResult
        try {
            val rawJson = requireContext().contentResolver.openInputStream(uri)?.use { inputStream ->
                val reader = inputStream.bufferedReader(Charsets.UTF_8)
                val buffer = CharArray(8192)
                val sb = StringBuilder()
                while (true) {
                    val read = reader.read(buffer)
                    if (read == -1) break
                    if (sb.length + read > MAX_BACKUP_IMPORT_CHARS) {
                        throw IllegalArgumentException("Backup file too large")
                    }
                    sb.append(buffer, 0, read)
                }
                sb.toString()
            } ?: throw IllegalStateException("InputStream unavailable")

            val result = BackupManager.importFromJsonString(requireContext(), rawJson)
            if (!result.isValid) {
                showAnchoredSnackbar(getString(R.string.msg_backup_import_invalid))
            } else {
                if (result.restoredSettings) {
                    syncReminderSwitchState()
                    updateReminderTimeLabels()
                    if (appPreferences.isDailyReminderEnabled() &&
                        DailyQuoteNotificationHelper.hasNotificationPermission(requireContext())
                    ) {
                        DailyQuoteNotificationHelper.scheduleDailyReminder(requireContext())
                    } else {
                        DailyQuoteNotificationHelper.cancelDailyReminder(requireContext())
                    }
                }
                if (result.restoredSettings || result.totalAdded > 0) {
                    (activity as? MainActivity)?.onBackupRestored()
                }
                when {
                    result.totalAdded == 0 && result.restoredSettings -> {
                        showAnchoredSnackbar(getString(R.string.msg_backup_settings_restored))
                    }
                    result.totalAdded == 0 -> {
                        showAnchoredSnackbar(getString(R.string.msg_backup_import_nothing))
                    }
                    else -> {
                        showAnchoredSnackbar(
                            getString(
                                R.string.msg_backup_imported,
                                result.addedFavorites,
                                result.addedCustomQuotes
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            showAnchoredSnackbar(getString(R.string.msg_backup_import_invalid))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        appPreferences = AppPreferences(requireContext())

        val totalItems = ContentRepository.getTotalCount()
        binding.tvAboutStats.text = getString(R.string.about_stats_format, totalItems)

        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requireContext().packageManager.getPackageInfo(
                requireContext().packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
        }
        val currentVersion = packageInfo.versionName.orEmpty()
        binding.tvAboutVersion.text = getString(R.string.about_version, currentVersion)

        setupDailyReminderSwitch()
        setupBackupButtons()
        setupActionButtons()
        refreshAdPrivacyButton()
    }

    override fun onResume() {
        super.onResume()
        refreshAdPrivacyButton()
        syncReminderSwitchState()
        updateReminderTimeLabels()
    }

    override fun onDestroyView() {
        activeDialog?.dismiss()
        activeDialog = null
        super.onDestroyView()
        _binding = null
    }

    fun refreshAdPrivacyButton() {
        if (_binding == null) return
        val isRequired = (activity as? MainActivity)?.isAdPrivacyOptionsRequired() == true
        binding.btnAdPrivacyOptions.visibility = if (isRequired) View.VISIBLE else View.GONE
    }

    private fun setupDailyReminderSwitch() {
        syncReminderSwitchState()
        updateReminderTimeLabels()

        binding.switchDailyReminder.setOnCheckedChangeListener { _, isChecked ->
            if (ignoreSwitchCallback) return@setOnCheckedChangeListener

            if (isChecked) {
                if (DailyQuoteNotificationHelper.hasNotificationPermission(requireContext())) {
                    enableDailyReminder()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enableDailyReminder()
                }
            } else {
                appPreferences.setDailyReminderEnabled(false)
                DailyQuoteNotificationHelper.cancelDailyReminder(requireContext())
                showAnchoredSnackbar(getString(R.string.msg_reminder_disabled))
            }
        }

        binding.btnPickReminderTime.setOnClickListener {
            val currentHour = appPreferences.getReminderHour()
            val currentMinute = appPreferences.getReminderMinute()
            activeDialog?.dismiss()
            val picker = TimePickerDialog(
                requireContext(),
                { _, selectedHour, selectedMinute ->
                    appPreferences.setReminderTime(selectedHour, selectedMinute)
                    updateReminderTimeLabels()
                    if (appPreferences.isDailyReminderEnabled() &&
                        DailyQuoteNotificationHelper.hasNotificationPermission(requireContext())
                    ) {
                        DailyQuoteNotificationHelper.scheduleDailyReminder(requireContext())
                    }
                    showAnchoredSnackbar(
                        getString(
                            R.string.msg_reminder_time_updated,
                            appPreferences.getFormattedReminderTime()
                        )
                    )
                },
                currentHour,
                currentMinute,
                DateFormat.is24HourFormat(requireContext())
            )
            picker.setOnDismissListener {
                if (activeDialog === picker) activeDialog = null
            }
            activeDialog = picker
            picker.show()
        }
    }

    private fun updateReminderTimeLabels() {
        if (_binding == null || !::appPreferences.isInitialized) return
        val formattedTime = appPreferences.getFormattedReminderTime()
        binding.switchDailyReminder.text = getString(R.string.switch_daily_reminder_format, formattedTime)
        binding.btnPickReminderTime.text = getString(R.string.btn_pick_reminder_time, formattedTime)
    }

    private fun syncReminderSwitchState() {
        if (_binding == null || !::appPreferences.isInitialized) return
        val hasPermission = DailyQuoteNotificationHelper.hasNotificationPermission(requireContext())
        if (appPreferences.isDailyReminderEnabled() && !hasPermission) {
            appPreferences.setDailyReminderEnabled(false)
            DailyQuoteNotificationHelper.cancelDailyReminder(requireContext())
        }
        val enabled = appPreferences.isDailyReminderEnabled() && hasPermission
        setReminderSwitchSilently(enabled)
    }

    private fun setReminderSwitchSilently(checked: Boolean) {
        ignoreSwitchCallback = true
        binding.switchDailyReminder.isChecked = checked
        ignoreSwitchCallback = false
    }

    private fun enableDailyReminder() {
        appPreferences.setDailyReminderEnabled(true)
        DailyQuoteNotificationHelper.scheduleDailyReminder(requireContext())
        setReminderSwitchSilently(true)
        updateReminderTimeLabels()
        showAnchoredSnackbar(
            getString(
                R.string.msg_reminder_enabled_time,
                appPreferences.getFormattedReminderTime()
            )
        )
    }

    private fun setupBackupButtons() {
        binding.btnExportBackup.setOnClickListener {
            val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            exportBackupLauncher.launch("rangkai_kata_backup_$dateStamp.json")
        }

        binding.btnImportBackup.setOnClickListener {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
    }

    private fun showAnchoredSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).apply {
            anchorView = activity?.findViewById(R.id.bottomNavigation)
        }.show()
    }

    private fun setupActionButtons() {
        binding.btnShareApp.setOnClickListener {
            val packageName = requireContext().packageName
            val shareBody = getString(
                R.string.share_app_text,
                getString(R.string.app_name),
                packageName
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareBody)
            }
            try {
                startActivity(Intent.createChooser(intent, getString(R.string.btn_share_app)))
            } catch (_: Exception) {
                showAnchoredSnackbar(getString(R.string.msg_open_store_failed))
            }
        }

        binding.btnRateApp.setOnClickListener {
            openPlayStorePage()
        }

        binding.btnPrivacyPolicy.setOnClickListener {
            activeDialog?.dismiss()
            val dialog = MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.privacy_policy_title)
                .setMessage(R.string.privacy_policy_content)
                .setPositiveButton(R.string.btn_close, null)
                .create()
            dialog.setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
            }
            activeDialog = dialog
            dialog.show()
        }

        binding.btnAdPrivacyOptions.setOnClickListener {
            (activity as? MainActivity)?.showAdPrivacyOptionsForm()
        }
    }

    private fun openPlayStorePage() {
        val packageName = requireContext().packageName
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=$packageName")
                )
            )
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                    )
                )
            } catch (_: Exception) {
                showAnchoredSnackbar(getString(R.string.msg_open_store_failed))
            }
        }
    }

    companion object {
        private const val MAX_BACKUP_IMPORT_CHARS = 5 * 1024 * 1024
    }
}
