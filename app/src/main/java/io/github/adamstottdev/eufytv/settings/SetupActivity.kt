package io.github.adamstottdev.eufytv.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import io.github.adamstottdev.eufytv.R
import io.github.adamstottdev.eufytv.eufy.AccountStore
import io.github.adamstottdev.eufytv.eufy.BridgeState
import io.github.adamstottdev.eufytv.eufy.EufyConnection
import io.github.adamstottdev.eufytv.service.DoorbellService
import io.github.adamstottdev.eufytv.service.SleepService
import io.github.adamstottdev.updater.AppUpdater

/**
 * First-run setup guide: one screen per step, each with a button that opens the
 * right Android screen. Where the TV has no screen for a permission (common on
 * Android TV), it says so and shows the adb command instead, and notices by
 * itself when the command has been run.
 */
class SetupActivity : AppCompatActivity() {
    private enum class Step { WELCOME, ACCOUNT, OVERLAY, SLEEP, BATTERY, UPDATES, FINISH }

    /** A permission step: what it is for, how to check it, how to open its screen, and the adb fallback. */
    private class Permission(
        val title: Int,
        val body: Int,
        val optional: Boolean,
        val granted: (Context) -> Boolean,
        val open: (Context) -> Boolean,
        /** The adb command for TVs with no screen for it, or null if there is no safe one-liner. */
        val adb: (Context) -> String?,
        /** Where the command is explained on the website. */
        val anchor: String,
    )

    private val steps = Step.values().filter { it != Step.SLEEP || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P }
    private var index = 0

    /** Steps whose button was pressed but the permission is still off: show the adb way too. */
    private val tried = mutableSetOf<Step>()
    /** Steps where the TV had no screen at all. */
    private val noScreen = mutableSetOf<Step>()

    private lateinit var stepCount: TextView
    private lateinit var title: TextView
    private lateinit var body: TextView
    private lateinit var status: TextView
    private lateinit var adbPanel: View
    private lateinit var adbIntro: TextView
    private lateinit var adbCommand: TextView
    private lateinit var guideQr: ImageView
    private lateinit var action: Button
    private lateinit var next: Button
    private lateinit var extra: Button

    private val main = Handler(Looper.getMainLooper())
    private val observer = EufyConnection.Observer { runOnUiThread { if (current in listOf(Step.ACCOUNT, Step.FINISH)) render(keepFocus = true) } }

    /** While the adb panel shows, check every few seconds so a command run from a computer is noticed. */
    private val poll = object : Runnable {
        override fun run() {
            val p = permission(current) ?: return
            if (p.granted(this@SetupActivity)) render() else main.postDelayed(this, 2_000)
        }
    }

    private val current get() = steps[index]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        stepCount = findViewById(R.id.step_count)
        title = findViewById(R.id.title)
        body = findViewById(R.id.body)
        status = findViewById(R.id.status)
        adbPanel = findViewById(R.id.adb_panel)
        adbIntro = findViewById(R.id.adb_intro)
        adbCommand = findViewById(R.id.adb_command)
        guideQr = findViewById(R.id.guide_qr)
        action = findViewById(R.id.action)
        next = findViewById(R.id.next)
        extra = findViewById(R.id.extra)

        index = savedInstanceState?.getInt(STATE_INDEX, 0)?.coerceIn(0, steps.lastIndex) ?: 0
        action.setOnClickListener { onAction() }
        next.setOnClickListener { onNext() }
        extra.setOnClickListener { onExtra() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (index > 0) go(index - 1) else finish()
            }
        })

        // The connection runs in the service; start it so signing in works.
        if (Settings(this).serviceEnabled) DoorbellService.start(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, index)
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        EufyConnection.addObserver(observer)
        render() // back from a settings screen: show whether it worked
    }

    override fun onPause() {
        isVisible = false
        main.removeCallbacks(poll)
        EufyConnection.removeObserver(observer)
        super.onPause()
    }

    private fun go(to: Int) {
        index = to.coerceIn(0, steps.lastIndex)
        render()
    }

    private fun onAction() {
        when (val step = current) {
            Step.WELCOME -> go(index + 1)
            Step.ACCOUNT -> startActivity(Intent(this, SignInActivity::class.java))
            Step.FINISH -> DoorbellService.start(this, DoorbellService.ACTION_TEST)
            else -> {
                val p = permission(step) ?: return
                tried += step
                if (!p.open(this)) noScreen += step
                render()
            }
        }
    }

    private fun onNext() {
        when (current) {
            Step.WELCOME -> finishSetup() // "Set up later"
            Step.FINISH -> finishSetup()
            else -> go(index + 1)
        }
    }

    /** Third button: only used on the account step, to keep the current sign-in. */
    private fun onExtra() {
        if (current == Step.ACCOUNT) startActivity(Intent(this, SignInActivity::class.java))
    }

    private fun finishSetup() {
        Settings(this).setupDone = true
        finish()
    }

    private fun render(keepFocus: Boolean = false) {
        main.removeCallbacks(poll)
        val step = current
        val numbered = steps.filter { it != Step.WELCOME && it != Step.FINISH }
        stepCount.text = numbered.indexOf(step).takeIf { it >= 0 }
            ?.let { getString(R.string.setup_step_of, it + 1, numbered.size) } ?: ""
        stepCount.visibility = if (stepCount.text.isEmpty()) View.GONE else View.VISIBLE
        adbPanel.visibility = View.GONE
        extra.visibility = View.GONE
        action.visibility = View.VISIBLE
        status.visibility = View.VISIBLE
        var focus: View = action

        when (step) {
            Step.WELCOME -> {
                title.setText(R.string.setup_welcome_title)
                body.setText(R.string.setup_welcome_body)
                status.visibility = View.GONE
                action.setText(R.string.setup_start)
                next.setText(R.string.setup_later)
            }
            Step.ACCOUNT -> {
                title.setText(R.string.setup_account_title)
                body.setText(R.string.setup_account_body)
                val (text, ok) = accountStatus()
                showStatus(text, ok)
                if (ok) {
                    action.visibility = View.GONE
                    next.setText(R.string.setup_next)
                    focus = next
                    // Let them change account without leaving the guide.
                    extra.visibility = View.VISIBLE
                    extra.setText(R.string.setup_account_change)
                } else {
                    action.setText(R.string.setup_account_button)
                    next.setText(R.string.setup_skip)
                }
            }
            Step.FINISH -> {
                renderFinish()
                focus = next
            }
            else -> {
                val p = permission(step)!!
                title.setText(p.title)
                body.setText(p.body)
                if (p.granted(this)) {
                    showStatus(getString(R.string.setup_allowed), true)
                    action.visibility = View.GONE
                    next.setText(R.string.setup_next)
                    focus = next
                } else {
                    showStatus(
                        getString(if (p.optional) R.string.setup_not_allowed_optional else R.string.setup_not_allowed),
                        false,
                    )
                    action.setText(if (step in tried) R.string.setup_open_again else R.string.setup_open_settings)
                    next.setText(R.string.setup_skip)
                    if (step in tried) {
                        showAdb(step, p)
                        if (step in noScreen) {
                            action.visibility = View.GONE
                            focus = next
                        }
                        main.postDelayed(poll, 2_000)
                    }
                }
            }
        }
        if (!keepFocus || currentFocus?.visibility != View.VISIBLE) focus.requestFocus()
    }

    private fun renderFinish() {
        title.setText(R.string.setup_finish_title)
        val lines = mutableListOf<String>()
        val (accountText, accountOk) = accountStatus()
        lines += mark(accountOk) + getString(R.string.setup_account_title) + ": " + accountText
        val missingAdb = mutableListOf<String>()
        for (step in steps) {
            val p = permission(step) ?: continue
            val ok = p.granted(this)
            val state = getString(
                when {
                    ok -> R.string.setup_summary_on
                    p.optional -> R.string.setup_summary_off_optional
                    else -> R.string.setup_summary_off
                },
            )
            lines += mark(ok) + getString(p.title) + ": " + state
            if (!ok) p.adb(this)?.let { missingAdb += it }
        }
        body.text = lines.joinToString("\n")
        status.setText(R.string.setup_finish_body)
        status.setTextColor(0xFFCCCCCC.toInt())
        action.setText(R.string.setup_test)
        next.setText(R.string.setup_finish)
        if (missingAdb.isNotEmpty()) {
            adbPanel.visibility = View.VISIBLE
            adbIntro.setText(R.string.setup_finish_adb)
            adbCommand.text = missingAdb.joinToString("\n")
            guideQr.setImageBitmap(qrBitmap(GUIDE_URL + "#commands-from-a-computer", 384))
        }
    }

    private fun mark(ok: Boolean) = if (ok) "✓  " else "✗  "

    private fun showStatus(text: String, ok: Boolean) {
        status.text = text
        status.setTextColor(if (ok) OK else WARN)
    }

    private fun showAdb(step: Step, p: Permission) {
        adbPanel.visibility = View.VISIBLE
        val command = p.adb(this)
        adbIntro.setText(
            when {
                step == Step.SLEEP -> R.string.setup_sleep_adb
                step in noScreen -> R.string.setup_no_screen
                else -> R.string.setup_cant_find
            },
        )
        adbCommand.visibility = if (command != null) View.VISIBLE else View.GONE
        adbCommand.text = command
        guideQr.setImageBitmap(qrBitmap(GUIDE_URL + "#" + p.anchor, 384))
    }

    private fun accountStatus(): Pair<String, Boolean> {
        val email = AccountStore(this).email
        return when (val state = EufyConnection.state) {
            is BridgeState.Connected -> {
                val n = EufyConnection.cameras.size
                (if (n > 0) resources.getQuantityString(R.plurals.sign_in_ok_cameras, n, email ?: "", n)
                else getString(R.string.sign_in_ok, email ?: "")) to true
            }
            BridgeState.SignedOut -> getString(R.string.setup_account_none) to false
            else -> if (email == null) getString(R.string.setup_account_none) to false else when (state) {
                BridgeState.Connecting -> getString(R.string.account_connecting, email) to true
                is BridgeState.Disconnected -> getString(R.string.account_offline, email) to true
                else -> getString(R.string.account_action, email) to false
            }
        }
    }

    private fun permission(step: Step): Permission? = when (step) {
        Step.OVERLAY -> Permission(
            title = R.string.setup_overlay_title,
            body = R.string.setup_overlay_body,
            optional = false,
            granted = { AndroidSettings.canDrawOverlays(it) },
            open = { ctx ->
                openFirst(
                    ctx,
                    Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")),
                    Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION),
                )
            },
            adb = { "adb shell appops set ${it.packageName} SYSTEM_ALERT_WINDOW allow" },
            anchor = "show-over-other-apps",
        )
        Step.SLEEP -> Permission(
            title = R.string.setup_sleep_title,
            body = R.string.setup_sleep_body,
            optional = true,
            granted = { SleepService.isEnabled(it) },
            open = { ctx -> openFirst(ctx, Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) },
            // Setting the list replaces any other accessibility services, so only offer it when there are none.
            adb = { ctx ->
                val others = AndroidSettings.Secure.getString(ctx.contentResolver, AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                if (others.isNullOrBlank()) {
                    "adb shell settings put secure enabled_accessibility_services ${ctx.packageName}/.service.SleepService\n" +
                        "adb shell settings put secure accessibility_enabled 1"
                } else null
            },
            anchor = "put-the-tv-back-to-sleep",
        )
        Step.BATTERY -> Permission(
            title = R.string.setup_battery_title,
            body = R.string.setup_battery_body,
            optional = true,
            granted = { ctx -> ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName) },
            open = { ctx -> requestBatteryExemption(ctx) },
            adb = { "adb shell dumpsys deviceidle whitelist +${it.packageName}" },
            anchor = "stay-fast-after-standby",
        )
        Step.UPDATES -> Permission(
            title = R.string.setup_updates_title,
            body = R.string.setup_updates_body,
            optional = true,
            granted = { AppUpdater.canInstall(it) },
            open = { AppUpdater.openInstallPermissionScreen(it) },
            adb = { AppUpdater.adbGrantCommand(it) },
            anchor = "install-updates",
        )
        else -> null
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption(ctx: Context) = openFirst(
        ctx,
        Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")),
        Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    /** Opens the first of [intents] that this TV has a screen for. False if it has none. */
    private fun openFirst(ctx: Context, vararg intents: Intent): Boolean {
        for (i in intents) {
            try {
                ctx.startActivity(i)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }

    companion object {
        private const val STATE_INDEX = "index"
        private const val OK = 0xFF81C784.toInt()
        private const val WARN = 0xFFFFB74D.toInt()
        private const val GUIDE_URL = "https://adam-stott-dev.github.io/eufy-tv-doorbell/docs/install.html"

        /** Lets the problem alerts stay quiet while the user is setting things up. */
        @Volatile var isVisible = false
            private set

        fun start(context: Context) {
            context.startActivity(Intent(context, SetupActivity::class.java))
        }
    }
}
