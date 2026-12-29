package ro.pistonel.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** The app's only window. It gives the screens what only the phone can do: files, camera, notifications, copies. */
class MainActivity : Activity() {
    val work: ExecutorService = Executors.newSingleThreadExecutor()
    private val net = Executors.newSingleThreadExecutor() // Apart, so that a slow network never holds back a copy.
    val store: SharedPreferences get() = getSharedPreferences("aplicatie", Context.MODE_PRIVATE)
    val reader by lazy { TalonReader(this) }
    lateinit var shell: Shell
        private set
    private lateinit var garage: Garage
    private var density = 0
    private var picking: ((List<Uri>) -> Unit)? = null
    private var shot: File? = null
    private var awayFrom = 0L
    private val hide = Runnable { hideBars() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(null) // Everything is saved as it is written, so the app simply starts again.
        Kit.at(this)
        density = resources.configuration.densityDpi
        Day.today = Day.clock().toLocalDate()
        garage = Garage(this)
        try {
            garage.readBack()
        } catch (e: Exception) {
            Log.e(TAG, "Datele nu s-au putut citi", e)
            garage.broken = true
            garage.cars = mutableListOf()
            garage.driver = mutableListOf()
            garage.licence = Doc()
            garage.met = true
        }
        if (!garage.broken && (garage.cars.isNotEmpty() || garage.driver.isNotEmpty())) garage.sweep()
        // The choices made in version 1 are read before the first picture, so that nothing changes under the person's eyes.
        if (OldPage.isLeft(this)) OldPage(this).read(::begin) else begin()
    }

    private fun begin() {
        if (isDestroyed) return
        Say.lang = Lang.now(this)
        Look.night = nightFor(theme)
        shell = Shell(this, garage)
        setContentView(shell)
        fillScreen()
        createChannels()
        Reminders.schedule(this)
        shell.news.opened()
        if (garage.hasDates) askNotify()
        if (garage.broken) shell.panel.show(tr("Nu am putut citi datele")) {
            add(hint(tr("Fișierul cu datele tale e pe telefon, dar nu s-a deschis. Nu scriu nimic peste el. Închide aplicația și deschide-o din nou.")), left = 2, right = 2)
        }
        openNews()
        if (again) again = false else shell.gift.opened()
        shell.postDelayed(shell.forms::readLicence, 1500) // Once the first page is still.
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (ready) openNews()
    }

    /** The notification about a newer version was touched. Coming back later from the list of recent apps does not count. */
    private fun openNews() {
        if (intent?.action != UpdateNotice.OPEN || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent = Intent(this, javaClass)
        shell.postDelayed(shell.news::openFromNotice, 400) // After the first picture.
    }

    private fun createChannels() {
        Reminders.createChannel(this)
        UpdateNotice.createChannel(this)
    }

    private val ready get() = this::shell.isInitialized

    override fun onResume() {
        super.onResume()
        if (!ready) return
        // Back after a while is another opening, but not back from the camera or from choosing a file.
        if (awayFrom > 0 && SystemClock.elapsedRealtime() - awayFrom > AWAY && picking == null) shell.gift.opened() else shell.gift.wake()
        awayFrom = 0
        if (garage.example) return
        shell.newDay()
        shell.shine(500)
        shell.news.opened()
        shell.forms.bellAllowed()
        (shell.top() as? SettingsPage)?.showBell()
    }

    override fun onWindowFocusChanged(focused: Boolean) {
        super.onWindowFocusChanged(focused)
        if (focused) hideBars() // The notification shade, a file picker or a dialog may have brought them back.
    }

    /** The widget is seen again only now, so it is redrawn once, with whatever changed. */
    override fun onStop() {
        super.onStop()
        if (!ready) return
        awayFrom = SystemClock.elapsedRealtime()
        shell.gift.sleep()
        Widget.refresh(this)
    }

    override fun onDestroy() {
        work.shutdown()
        net.shutdownNow()
        reader.close()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!ready || !shell.back()) finish()
    }

    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        if (config.densityDpi != density) return Unit.also {
            again = true
            recreate()
        }
        if (ready && theme == "tel") shell.skin(nightFor("tel"))
    }

    /** Runs on the main thread, unless the window is gone meanwhile. */
    fun ui(act: () -> Unit) = runOnUiThread { if (!isDestroyed) act() }

    /** Work with the network. */
    fun aside(act: () -> Unit) {
        try {
            net.execute(act)
        } catch (e: RejectedExecutionException) {
            Log.w(TAG, "Fereastra e deja închisă")
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    // ---------------------------------------------------------------- the language and the theme

    fun pickLanguage(language: String) {
        Lang.set(this, language)
        Say.lang = language
        createChannels() // Their names in the phone's settings follow it.
    }

    /** "zi", "noapte", or "tel" for as long as nothing else is picked. */
    val theme: String get() = store.getString("tema", null) ?: "tel"

    fun pickTheme(theme: String, from: View) {
        store.edit().putString("tema", theme).apply()
        shell.skin(nightFor(theme), from)
    }

    private fun nightFor(theme: String) =
        if (theme == "tel") resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES else theme == "noapte"

    // ---------------------------------------------------------------- the whole screen

    /** The app takes the whole screen, also around the camera. */
    private fun fillScreen() {
        val window = window
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        shell.setOnApplyWindowInsetsListener { _, insets -> place(insets) }
        hideBars()
    }

    /** Tells the screens how tall the camera cutout is and how much the keyboard covers. */
    @Suppress("DEPRECATION")
    private fun place(insets: WindowInsets): WindowInsets {
        val cutout = if (Build.VERSION.SDK_INT >= 28) insets.displayCutout else null
        shell.cutout(cutout?.safeInsetTop ?: 0, cutout?.boundingRects.orEmpty().any { it.top == 0 && it.right > shell.width - 120.dp && shell.width > 0 })
        shell.removeCallbacks(hide)
        var keyboard: Int
        if (Build.VERSION.SDK_INT >= 30) {
            keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom
            val shown = insets.isVisible(WindowInsets.Type.statusBars()) || insets.isVisible(WindowInsets.Type.navigationBars())
            if (shown && keyboard == 0) shell.postDelayed(hide, 2500) // Pulled in from the edge: they leave again by themselves.
        } else {
            keyboard = insets.systemWindowInsetBottom
            if (keyboard < 100.dp) keyboard = 0 // Only the navigation bar.
        }
        shell.keyboard(keyboard)
        return if (Build.VERSION.SDK_INT >= 30) WindowInsets.CONSUMED else insets.consumeSystemWindowInsets()
    }

    /** In the colours of the theme. */
    fun bars() {
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Look.ground))
        hideBars()
    }

    /** Hides the status bar and the navigation bar; a swipe from the edge shows them for a moment. */
    @Suppress("DEPRECATION")
    private fun hideBars() {
        val dark = Look.night
        if (Build.VERSION.SDK_INT >= 30) {
            val bars = window.insetsController ?: return
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            bars.setSystemBarsAppearance(if (dark) 0 else light, light)
            // From Android 12 the default lets the back gesture work at the first swipe while the bars are hidden.
            bars.systemBarsBehavior = if (Build.VERSION.SDK_INT >= 31) WindowInsetsController.BEHAVIOR_DEFAULT else WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsets.Type.systemBars())
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    fun dropKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(shell.windowToken, 0)
    }

    // ---------------------------------------------------------------- photos, PDFs, camera

    /** [camera]: straight to the camera, for a photo. Otherwise the person chooses between it and the photos and PDFs on the phone. */
    fun pick(camera: Boolean, many: Boolean, got: (List<Uri>) -> Unit) {
        val name = Files.newShot(this).also { shot = it }.name
        val place = Files.uri("camera", name)
        val take = Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, place)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        take.clipData = ClipData.newRawUri("", place)
        val files = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(if (camera) "image/*" else "*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many)
        if (camera) return ask(listOf(take, files), got)
        files.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "application/pdf"))
        val title = Lang.pick(this, "Fă o poză sau alege un fișier", "Készíts fotót, vagy válassz egy fájlt", "Take a photo or choose a file")
        ask(listOf(Intent.createChooser(files, title).putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(take)), files), got)
    }

    /** One of the photos that are already on the phone. */
    fun choose(got: (List<Uri>) -> Unit) {
        shot = null
        ask(listOf(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")), got)
    }

    /** The first of the [ways] that this phone has an app for. */
    private fun ask(ways: List<Intent>, got: (List<Uri>) -> Unit) {
        picking = got
        for (intent in ways) {
            try {
                return startActivityForResult(intent, PICK)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "Fără aplicație pentru ${intent.action}")
            }
        }
        picking = null
        toast(Lang.pick(this, "Telefonul nu are o aplicație pentru poze", "A telefonon nincs alkalmazás a fotókhoz", "This phone has no app for photos"))
    }

    private fun picked(result: Int, data: Intent?) {
        val got = picking ?: return
        picking = null
        if (result != RESULT_OK) return
        val clip = data?.clipData
        val one = data?.data
        val photo = shot
        val uris = when {
            clip != null && clip.itemCount > 0 && !isShot(clip.getItemAt(0).uri) -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
            one != null && !isShot(one) -> listOf(one)
            photo != null && photo.length() > 0 -> listOf(Files.uri("camera", photo.name))
            else -> emptyList()
        }
        if (uris.isNotEmpty()) got(uris)
    }

    private fun isShot(uri: Uri?) = uri?.authority == Files.AUTHORITY

    // ---------------------------------------------------------------- copies

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        if (request == PICK) return picked(result, data)
        val uri = data?.data
        if (result != RESULT_OK || uri == null || !ready) return
        work.execute {
            val ok = try {
                if (request == EXPORT) export(uri) else contentResolver.openInputStream(uri).use { Backup.restore(this, it ?: throw IOException("Fișierul nu se deschide")) }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Copia nu a mers", e)
                false
            }
            ui { if (request == EXPORT) shell.forms.copySaved(ok) else shell.forms.copyBrought(ok) }
        }
    }

    /** Writes the copy where the person chose; a file that could not be finished is not left behind. */
    private fun export(uri: Uri) {
        try {
            (contentResolver.openOutputStream(uri) ?: throw IOException("Locul ales nu se deschide")).use { Backup.write(this, it) }
        } catch (e: Exception) {
            try {
                DocumentsContract.deleteDocument(contentResolver, uri)
            } catch (ignored: Exception) {
                // Some places do not let a file be removed.
            }
            throw e
        }
    }

    fun exportCopy() {
        shell.save()
        start(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE, "Pistonel ${Day.clock().toLocalDate()}.zip"), EXPORT)
    }

    fun importCopy() = start(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), IMPORT)

    // ---------------------------------------------------------------- other apps

    fun start(intent: Intent, request: Int = 0) {
        try {
            if (request == 0) startActivity(intent) else startActivityForResult(intent, request)
        } catch (e: ActivityNotFoundException) {
            toast(Lang.pick(this, "Telefonul nu are o aplicație pentru asta", "A telefonon nincs ehhez alkalmazás", "This phone has no app for this"))
        }
    }

    fun openGift() = start(Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/barracudagdu")))

    fun openFile(name: String?, title: String) {
        val file = Files.photo(this, name)
        if (file == null || !file.exists()) return toast(Lang.pick(this, "Fișierul nu mai e pe telefon", "A fájl már nincs a telefonon", "The file is no longer on the phone"))
        val uri = Files.uri("poze", file.name)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, Files.mime(file.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        view.clipData = ClipData.newRawUri(title, uri)
        start(view)
    }

    /** Opens Android's own window for installing the newer version. */
    fun install(file: File) = start(Intent(Intent.ACTION_VIEW).setDataAndType(Files.uri("versiune", file.name), Files.mime(file.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))

    /** Opens an official site in a tab of the phone's browser over the app, with what has to be typed there already copied. */
    fun openSite(url: String, copy: String) {
        val uri = Uri.parse(url)
        if (!SiteLayer.isOfficial(uri)) return
        if (copy.isNotEmpty()) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Pistonel", copy))
            toast(Lang.pick(this, "Am copiat ", "Kimásolva: ", "Copied ") + copy)
        }
        val tab = Bundle()
        tab.putBinder("android.support.customtabs.extra.SESSION", null) // Asks for a tab; a browser without them opens as usual.
        start(Intent(Intent.ACTION_VIEW, uri).putExtras(tab))
    }

    // ---------------------------------------------------------------- notifications

    /** After a car was deleted: its notifications, the photos left from the camera and the data kept from version 1 go too. */
    fun forget() {
        Files.forgetShots(this)
        Store.forgetOld(this)
        try {
            Reminders.forget(this)
        } catch (e: Exception) {
            Log.w(TAG, "Notificările nu au fost curățate", e)
        }
    }

    /** An appointment was moved or is over: what was shown about it goes. */
    fun dropNotice(car: Car, v: Visit) = Reminders.cancel(this, "${car.id}-v${v.id}")

    /** Asked once, when there is a first date and it is clear what the notifications are for. */
    fun askNotify() {
        val asked = getPreferences(MODE_PRIVATE)
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED || asked.getBoolean("asked", false)) return
        asked.edit().putBoolean("asked", true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    fun canNotify() = Reminders.allowed(this)

    /** The phone's own question the first time, then its settings page for this app. */
    fun allowNotify() {
        if (Build.VERSION.SDK_INT >= 33 && !getPreferences(MODE_PRIVATE).getBoolean("asked", false)) askNotify()
        else openNotify()
    }

    fun openNotify() = start(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

    companion object {
        private const val TAG = "Pistonel"
        private const val EXPORT = 1
        private const val IMPORT = 2
        private const val PICK = 3
        private const val AWAY = 300_000L
        private var again = false // The window is only made again, for another size of the screen.
    }
}
