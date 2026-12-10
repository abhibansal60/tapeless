package dev.abhibansal.tapeless

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.text.method.LinkMovementMethod
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import android.os.Bundle
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.ar.core.ArCoreApk
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableApkTooOldException
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableSdkTooOldException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(), MeasureListener {

    private lateinit var glView: GLSurfaceView
    private lateinit var overlay: OverlayView
    private lateinit var levelView: LevelView
    private lateinit var measureContainer: View
    private lateinit var nav: BottomNavigationView
    private lateinit var statusPanel: View
    private lateinit var statusText: TextView
    private lateinit var statusButton: Button
    private var statusAction: () -> Unit = {}
    private lateinit var coaching: TextView
    private lateinit var chip: View
    private lateinit var undoButton: View
    private lateinit var clearButton: View
    private lateinit var placeButton: View
    private lateinit var finishButton: View
    private lateinit var renderer: MeasureRenderer

    private var glActive = false
    private var cameraAsked = false
    private var userRequestedInstall = true
    private var pendingShot: Bitmap? = null
    private var settingUnits = false
    private var shownCoaching: Coaching? = null
    private val prefs by lazy { getSharedPreferences("tapeless", MODE_PRIVATE) }

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* onResume re-checks */ }

    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val shot = pendingShot
        pendingShot = null
        if (granted && shot != null) {
            save(shot)
        } else {
            // Once the user picks "don't ask again", Android denies at once with no dialog; Settings is the only way back.
            Snackbar.make(measureContainer, R.string.storage_denied, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.controls)
                .setAction(R.string.open_settings) { openAppSettings() }
                .show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            // Bottom inset is left for the navigation bar to handle.
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right)
            insets
        }

        glView = findViewById(R.id.glView)
        overlay = findViewById(R.id.overlay)
        levelView = findViewById(R.id.levelView)
        measureContainer = findViewById(R.id.measureContainer)
        nav = findViewById(R.id.bottomNav)
        statusPanel = findViewById(R.id.statusPanel)
        statusText = findViewById(R.id.statusText)
        statusButton = findViewById(R.id.openSettings)
        coaching = findViewById(R.id.coaching)
        chip = findViewById(R.id.lowAccuracyChip)
        undoButton = findViewById(R.id.undoButton)
        clearButton = findViewById(R.id.clearButton)
        placeButton = findViewById(R.id.placeButton)
        finishButton = findViewById(R.id.finishButton)

        renderer = MeasureRenderer(
            resources.displayMetrics.density,
            { newArSession(applicationContext) },
            { glView.display?.rotation ?: Surface.ROTATION_0 },
            this,
        )
        glView.setEGLContextClientVersion(2)
        glView.preserveEGLContextOnPause = true
        glView.setRenderer(renderer)
        glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

        // The UI thread never touches the session or anchors: every action is queued to the GL thread.
        undoButton.setOnClickListener { glView.queueEvent { renderer.undo() } }
        clearButton.setOnClickListener { glView.queueEvent { renderer.clear() } }
        finishButton.setOnClickListener { glView.queueEvent { renderer.finish() } }
        placeButton.setOnClickListener { glView.queueEvent { renderer.place() } }
        findViewById<View>(R.id.shutterButton).setOnClickListener { glView.queueEvent { renderer.shot() } }
        overlay.onPlaceTap = { glView.queueEvent { renderer.place() } }
        overlay.onCopyLabel = ::copy

        setupUnits()
        setupColors()
        findViewById<View>(R.id.aboutButton).setOnClickListener { showAbout() }
        statusButton.setOnClickListener { statusAction() }
        // The listener runs before selectedItemId changes, so pass the tapped item.
        nav.setOnItemSelectedListener {
            applyMode(it.itemId)
            true
        }
    }

    override fun onResume() {
        super.onResume()
        applyMode()
    }

    override fun onPause() {
        stopMeasure()
        levelView.stop()
        super.onPause()
    }

    override fun onDestroy() {
        // The GL thread is already paused here, so nothing else can touch the session.
        colorPopup?.dismiss()
        renderer.close()
        super.onDestroy()
    }

    // ---- modes ----

    private fun applyMode(selected: Int = nav.selectedItemId) {
        if (selected == R.id.nav_level) {
            stopMeasure()
            measureContainer.visibility = View.GONE
            levelView.visibility = View.VISIBLE
            levelView.start()
        } else {
            levelView.stop()
            levelView.visibility = View.GONE
            measureContainer.visibility = View.VISIBLE
            startMeasure()
        }
    }

    private fun startMeasure() {
        if (glActive) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            if (!cameraAsked) {
                cameraAsked = true
                cameraPermission.launch(Manifest.permission.CAMERA)
            } else {
                showStatus(R.string.camera_denied, R.string.open_settings) { openAppSettings() }
            }
            return
        }
        try {
            if (ArCoreApk.getInstance().requestInstall(this, userRequestedInstall) == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                userRequestedInstall = false
                return
            }
        } catch (e: Exception) {
            showError(e)
            return
        }
        statusPanel.visibility = View.GONE
        glView.onResume()
        glActive = true
        glView.queueEvent { renderer.start() }
    }

    private fun stopMeasure() {
        if (!glActive) return
        glView.queueEvent { renderer.pause() } // runs before the GL thread parks
        glView.onPause()
        glActive = false
    }

    private fun showStatus(text: Int, button: Int? = null, action: () -> Unit = {}) {
        statusText.setText(text)
        statusButton.visibility = if (button == null) View.GONE else View.VISIBLE
        if (button != null) statusButton.setText(button)
        statusAction = action
        statusPanel.visibility = View.VISIBLE
    }

    private fun showError(e: Throwable) {
        val text = when (e) {
            is UnavailableDeviceNotCompatibleException -> R.string.ar_unsupported
            is UnavailableUserDeclinedInstallationException, is UnavailableArcoreNotInstalledException -> R.string.ar_install
            is UnavailableApkTooOldException, is UnavailableSdkTooOldException -> R.string.ar_update
            is CameraNotAvailableException -> R.string.camera_busy
            else -> R.string.ar_error
        }
        stopMeasure()
        // A declined or outdated ARCore install throws on every resume until the user asks for the install again.
        if (text == R.string.ar_install || text == R.string.ar_update) {
            showStatus(text, R.string.try_again) {
                userRequestedInstall = true
                startMeasure()
            }
        } else {
            showStatus(text)
        }
    }

    private fun openAppSettings() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } catch (_: ActivityNotFoundException) {
            // Some ROMs have no such screen; staying on the panel is better than crashing.
        }
    }

    // ---- units ----

    private fun setupUnits() {
        val saved = prefs.getString("units", null)?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() }
        val units = saved ?: UnitSystem.forCountry(Locale.getDefault().country)
        renderer.units = units
        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.unitToggle)
        toggle.check(if (units == UnitSystem.METRIC) R.id.unitCm else R.id.unitIn)
        toggle.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val chosen = if (id == R.id.unitCm) UnitSystem.METRIC else UnitSystem.IMPERIAL
            renderer.units = chosen
            prefs.edit { putString("units", chosen.name) }
        }
    }

    // ---- line colour ----

    private fun setupColors() {
        val button = findViewById<ImageButton>(R.id.colorButton)
        fun show(c: LineColor) {
            overlay.lineColor = c
            button.setImageDrawable(swatch(c, 22))
            ViewCompat.setStateDescription(button, getString(c.label))
        }
        show(LineColor.fromPref(prefs.getString("line_color", null)))
        button.setOnClickListener {
            pickColor(button) { c ->
                show(c)
                prefs.edit { putString("line_color", c.name) }
            }
        }
    }

    private var colorPopup: PopupWindow? = null

    /** A popup row keeps the measurements in view, so a new colour shows on them at once. */
    private fun pickColor(anchor: View, onPick: (LineColor) -> Unit) {
        val row = LinearLayout(this).apply {
            background = ContextCompat.getDrawable(context, R.drawable.bg_pill)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val popup = PopupWindow(row, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        colorPopup = popup
        for (c in LineColor.entries) {
            val current = c == overlay.lineColor
            val item = ImageButton(this).apply {
                setImageDrawable(swatch(c, 28))
                scaleType = ImageView.ScaleType.CENTER
                // A ring with a gap marks the current colour, so it shows around white too.
                background = if (current) InsetDrawable(GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(2), Color.WHITE)
                }, dp(4)) else null
                contentDescription = getString(c.label)
                isSelected = current
                setOnClickListener {
                    onPick(c)
                    popup.dismiss()
                }
            }
            row.addView(item, dp(48), dp(48))
        }
        row.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        popup.width = row.measuredWidth
        // Centred under the button. Right-to-left layouts align the popup's right edge to the button's, so the offset flips.
        val shift = (anchor.width - popup.width) / 2
        popup.showAsDropDown(anchor, if (anchor.layoutDirection == View.LAYOUT_DIRECTION_RTL) -shift else shift, 0)
    }

    private fun swatch(c: LineColor, sizeDp: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(c.argb)
        setSize(dp(sizeDp), dp(sizeDp))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    // ---- frames from the GL thread ----

    override fun onFrame(frame: OverlayFrame) {
        val f = if (BuildConfig.DEBUG && intent.getBooleanExtra("demo", false)) {
            demoFrame(overlay.width, overlay.height, renderer.units)
        } else {
            frame
        }
        overlay.submit(f)
        runOnUiThread { bind(f) }
    }

    private fun bind(f: OverlayFrame) {
        chip.visibility = if (f.lowAccuracy) View.VISIBLE else View.GONE
        val c = f.coaching
        coaching.visibility = if (c == null) View.GONE else View.VISIBLE
        if (c != null && c != shownCoaching) {
            coaching.setText(
                when (c) {
                    Coaching.FIND_SURFACE -> R.string.coach_find
                    Coaching.LOW_LIGHT -> R.string.coach_light
                    Coaching.TOO_FAST -> R.string.coach_fast
                    Coaching.NO_DETAIL -> R.string.coach_detail
                    Coaching.FIND_LAST_POINT -> R.string.coach_last_point
                },
            )
        }
        shownCoaching = c // setText on this wrap_content view re-lays out the screen, so skip repeats
        enable(placeButton, f.canPlace)
        enable(undoButton, f.canUndo)
        enable(clearButton, f.canClear)
        enable(finishButton, f.canFinish)
    }

    private fun enable(v: View, on: Boolean) {
        v.isEnabled = on
        v.alpha = if (on) 1f else 0.4f
    }

    override fun onHaptic() {
        runOnUiThread { glView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }

    override fun onError(error: Throwable) {
        runOnUiThread { showError(error) }
    }

    // ---- clipboard, about ----

    private fun copy(text: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("length", text))
        // Android 13+ shows its own confirmation.
        if (Build.VERSION.SDK_INT < 33) toast(R.string.copied)
    }

    private fun showAbout() {
        // ARCore's terms require this notice in the app's menu: developers.google.com/ar/develop/privacy-requirements
        val message = TextUtils.concat(
            getString(R.string.about_body, BuildConfig.VERSION_NAME), "\n\n",
            getText(R.string.arcore_notice), "\n\n",
            getText(R.string.privacy_policy),
        )
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.about_title)
            .setMessage(message)
            .setPositiveButton(R.string.about_source) { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/abhibansal60/tapeless")))
                } catch (_: ActivityNotFoundException) {
                    // No browser installed.
                }
            }
            .setNegativeButton(R.string.close, null)
            .show()
        dialog.findViewById<TextView>(android.R.id.message)?.movementMethod = LinkMovementMethod.getInstance()
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    // ---- shutter ----

    override fun onShot(bitmap: Bitmap, frame: OverlayFrame) {
        runOnUiThread {
            val out = bitmap.copy(Bitmap.Config.ARGB_8888, true)
            overlay.drawScene(Canvas(out), frame)
            if (Build.VERSION.SDK_INT < 29 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingShot = out
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                save(out)
            }
        }
    }

    private fun save(bitmap: Bitmap) {
        Thread {
            val uri = try {
                insertPhoto(bitmap)
            } catch (_: Exception) {
                null
            }
            runOnUiThread { if (uri == null) toast(R.string.save_failed) else share(uri) }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun insertPhoto(bitmap: Bitmap): Uri {
        val name = "Tapeless_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.ROOT).format(Date()) + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Tapeless")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Tapeless")
                dir.mkdirs()
                put(MediaStore.Images.Media.DATA, File(dir, name).absolutePath)
            }
        }
        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert failed")
        try {
            resolver.openOutputStream(uri)!!.use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
            if (Build.VERSION.SDK_INT >= 29) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    private fun share(uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_photo)))
        } catch (_: ActivityNotFoundException) {
            // Nothing can receive images; the photo is still saved.
        }
    }
}
