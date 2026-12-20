package io.github.adamstottdev.eufytv.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import io.github.adamstottdev.eufytv.BuildConfig
import io.github.adamstottdev.eufytv.R
import io.github.adamstottdev.eufytv.eufy.AccountStore
import io.github.adamstottdev.eufytv.eufy.BridgeState
import io.github.adamstottdev.eufytv.eufy.EufyConnection
import io.github.adamstottdev.eufytv.service.DoorbellService
import io.github.adamstottdev.eufytv.service.ProblemAlerts
import io.github.adamstottdev.eufytv.service.SleepService
import io.github.adamstottdev.updater.AppUpdater

class SettingsFragment : PreferenceFragmentCompat() {
    companion object {
        /** The settings sub-menu whose key is [key]. */
        fun forScreen(key: String) = SettingsFragment().apply {
            arguments = Bundle().apply { putString(ARG_PREFERENCE_ROOT, key) }
        }
    }

    private val observer = EufyConnection.Observer { refreshStatus() }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        Settings(requireContext()).seedAsleepStyle()
        setPreferencesFromResource(R.xml.preferences, rootKey)
        if (rootKey != null) {
            // There is no title bar, so say which sub-menu this is.
            preferenceScreen.addPreference(PreferenceCategory(requireContext()).apply {
                title = preferenceScreen.title
                order = -1
                isIconSpaceReserved = false
            })
        }
        for (prefix in listOf("", Settings.ASLEEP)) {
            findPreference<ListPreference>(prefix + "popup_mode")?.setOnPreferenceChangeListener { _, v ->
                showPipOptions(prefix, v == "pip")
                true
            }
            findPreference<ListPreference>(prefix + "popup_mode")?.let { showPipOptions(prefix, it.value == "pip") }
        }

        findPreference<SwitchPreferenceCompat>(Settings.KEY_SERVICE_ENABLED)?.setOnPreferenceChangeListener { _, on ->
            if (on == true) DoorbellService.start(requireContext()) else DoorbellService.stop(requireContext())
            view?.post { refreshStatus() }
            true
        }
        findPreference<Preference>("test_popup")?.setOnPreferenceClickListener {
            DoorbellService.start(requireContext(), DoorbellService.ACTION_TEST)
            true
        }
        findPreference<Preference>("test_popup_delayed")?.setOnPreferenceClickListener {
            DoorbellService.start(requireContext(), DoorbellService.ACTION_TEST, delayMs = 15_000)
            Toast.makeText(requireContext(), R.string.test_in_15, Toast.LENGTH_LONG).show()
            true
        }
        findPreference<Preference>("setup_guide")?.setOnPreferenceClickListener {
            SetupActivity.start(requireContext())
            true
        }
        findPreference<Preference>("battery")?.setOnPreferenceClickListener {
            requestBatteryExemption()
            true
        }
        findPreference<Preference>("account")?.setOnPreferenceClickListener {
            startActivity(Intent(requireContext(), SignInActivity::class.java))
            true
        }
        findPreference<Preference>("problem")?.setOnPreferenceClickListener {
            val p = ProblemAlerts.currentProblem(requireContext())
            if (p?.needsSignIn == true || p == null) startActivity(Intent(requireContext(), SignInActivity::class.java))
            else EufyConnection.reconnect()
            true
        }
        findPreference<SwitchPreferenceCompat>("local_only")?.setOnPreferenceChangeListener { _, _ ->
            // Reconnect with the new setting once it is saved.
            view?.post { if (EufyConnection.isRunning) EufyConnection.start(requireContext()) }
            true
        }
        findPreference<ListPreference>(Settings.KEY_CAMERA)?.setOnPreferenceChangeListener { _, _ ->
            view?.post { refreshStatus() }
            true
        }
        findPreference<androidx.preference.SeekBarPreference>(Settings.KEY_POPUP_SIZE)?.apply {
            // Carry over the older Small/Medium/Large choice.
            value = Settings(requireContext()).popupSizePercent
            updatesContinuously = false
        }
        findPreference<Preference>("sleep_permission")?.setOnPreferenceClickListener {
            if (!SleepService.isEnabled(requireContext())) {
                try {
                    startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), R.string.sleep_permission_adb, Toast.LENGTH_LONG).show()
                }
            }
            true
        }
        findPreference<ListPreference>("updates_check_every")?.apply {
            val ctx = requireContext()
            value = if (!AppUpdater.isAutoCheckEnabled(ctx)) "0" else AppUpdater.checkIntervalHours(ctx).toString()
            setOnPreferenceChangeListener { _, v ->
                val hours = (v as String).toLong()
                if (hours > 0) AppUpdater.setCheckIntervalHours(ctx, hours)
                AppUpdater.setAutoCheckEnabled(ctx, hours > 0)
                true
            }
        }
        findPreference<ListPreference>("updates_remind")?.apply {
            val ctx = requireContext()
            value = AppUpdater.reminderIntervalHours(ctx).toString()
            setOnPreferenceChangeListener { _, v ->
                AppUpdater.setReminderIntervalHours(ctx, (v as String).toLong())
                true
            }
        }
        findPreference<Preference>("updates_check")?.setOnPreferenceClickListener {
            AppUpdater.checkNow(requireContext())
            true
        }
        findPreference<Preference>("updates_permission")?.setOnPreferenceClickListener {
            if (!AppUpdater.canInstall(requireContext()) && !AppUpdater.openInstallPermissionScreen(requireContext())) {
                Toast.makeText(requireContext(), R.string.updates_permission_adb, Toast.LENGTH_LONG).show()
            }
            true
        }
    }

    /** Size and position only matter for picture-in-picture. */
    private fun showPipOptions(prefix: String, pip: Boolean) {
        findPreference<Preference>(prefix + Settings.KEY_POPUP_SIZE)?.isVisible = pip
        findPreference<Preference>(prefix + "pip_corner")?.isVisible = pip
    }

    override fun onResume() {
        super.onResume()
        EufyConnection.addObserver(observer)
        refreshStatus()
    }

    override fun onPause() {
        EufyConnection.removeObserver(observer)
        super.onPause()
    }

    private fun refreshStatus() {
        val ctx = requireContext()
        val pkg = ctx.packageName

        findPreference<Preference>("status_service")?.summary = getString(
            if (DoorbellService.status == "running") R.string.status_running else R.string.status_stopped
        )

        findPreference<Preference>("status_overlay")?.summary =
            if (AndroidSettings.canDrawOverlays(ctx)) getString(R.string.overlay_granted)
            else getString(R.string.overlay_missing, pkg)

        val pm = ctx.getSystemService(PowerManager::class.java)
        findPreference<Preference>("battery")?.summary =
            if (pm.isIgnoringBatteryOptimizations(pkg)) getString(R.string.battery_ok)
            else getString(R.string.battery_missing, pkg)

        findPreference<Preference>("sleep_permission")?.apply {
            val active = SleepService.isEnabled(ctx)
            summary = getString(if (active) R.string.sleep_permission_ok else R.string.sleep_permission_missing)
            isVisible = !active || findPreference<SwitchPreferenceCompat>("sleep_after")?.isChecked == true
        }

        refreshAccount()
        refreshUpdates()
    }

    private fun refreshUpdates() {
        val ctx = context ?: return
        val available = AppUpdater.availableUpdate(ctx)
        findPreference<Preference>("version")?.summary =
            if (available != null) getString(R.string.version_update_available, BuildConfig.VERSION_NAME, available.version)
            else BuildConfig.VERSION_NAME
        val last = AppUpdater.lastCheckTime(ctx)
        val error = AppUpdater.lastError(ctx)
        findPreference<Preference>("updates_check")?.summary = when {
            available != null -> getString(R.string.updates_available, available.version)
            error != null -> getString(R.string.updates_failed, error)
            last > 0 -> getString(
                R.string.updates_last_checked,
                DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
            )
            else -> getString(R.string.updates_never_checked)
        }
        findPreference<Preference>("updates_permission")?.summary =
            if (AppUpdater.canInstall(ctx)) getString(R.string.updates_permission_ok)
            else getString(R.string.updates_permission_missing, AppUpdater.adbGrantCommand(ctx))
    }

    private fun refreshAccount() {
        val ctx = context ?: return
        val email = AccountStore(ctx).email
        val state = EufyConnection.state
        findPreference<Preference>("account")?.summary = when {
            email == null || state == BridgeState.SignedOut -> getString(R.string.account_signed_out)
            state is BridgeState.Connected -> getString(R.string.account_connected, email)
            state is BridgeState.Connecting -> getString(R.string.account_connecting, email)
            state is BridgeState.Disconnected -> getString(R.string.account_offline, email)
            else -> getString(R.string.account_action, email)
        }

        val problem = ProblemAlerts.currentProblem(ctx)
        findPreference<PreferenceCategory>("problem_category")?.isVisible = problem != null
        findPreference<Preference>("problem")?.apply {
            title = problem?.message
            summary = getString(R.string.problem_fix_it)
        }

        val cams = EufyConnection.cameras
        val chosen = cams.firstOrNull { it.serial == Settings(ctx).popupCamera }
        findPreference<ListPreference>(Settings.KEY_CAMERA)?.apply {
            isEnabled = cams.isNotEmpty()
            entries = cams.map { if (it.model.isNotBlank()) "${it.name} (${it.model})" else it.name }.toTypedArray()
            entryValues = cams.map { it.serial }.toTypedArray()
            if (chosen != null && value != chosen.serial) value = chosen.serial
            summary = chosen?.name ?: getString(R.string.cameras_none)
        }
        val live = chosen != null && email != null
        findPreference<Preference>("test_popup")?.summary =
            if (live) getString(R.string.test_live, chosen!!.name) else getString(R.string.test_signed_out)
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        val ctx = requireContext()
        try {
            startActivity(
                Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
            )
        } catch (_: Exception) {
            // Android TV often has no screen for this; the summary shows the adb command instead.
        }
    }
}
