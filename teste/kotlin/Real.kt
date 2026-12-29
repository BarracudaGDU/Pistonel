package ro.pistonel.app

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import com.sun.net.httpserver.HttpServer
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.*
import java.net.InetSocketAddress
import java.time.Duration
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 27, 28, 29, 30, 31, 32, 33, 34, 35])
class Real {
    private val c: Context get() = RuntimeEnvironment.getApplication()
    private val a1 = "{\"version\":1,\"cars\":[{\"n\":\"Mașină\"}],\"reminders\":[]}"
    private fun fails(act: () -> Unit) { val threw = try { act(); false } catch (e: Exception) { true }; assertTrue("ar fi trebuit să dea eroare", threw) }
    private fun idle() = ShadowLooper.idleMainLooper()
    private fun until(what: String, ok: () -> Boolean) { for (i in 0..200) { idle(); if (ok()) return; Thread.sleep(20) }; fail("nu s-a întâmplat: $what") }
    private fun app(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().get().also { idle() }
    private val sent get() = shadowOf(c.getSystemService(NotificationManager::class.java))
    private fun title(id: String) = sent.getNotification(id, 1)?.let { shadowOf(it).contentTitle }
    private val full get() = File("date/full.json").readText()

    @Before fun start() {
        Kit.still = true
        Update.latest = "http://127.0.0.1:9/"
        c.getSharedPreferences("aplicatie", 0).edit().putString("ghid", "gata").putBoolean("donare", false).apply()
        Lang.set(c, "ro")
    }

    @Test fun storeKeepsAndSetsAside() {
        assertEquals("", Store.load(c)); Store.save(c, a1); assertEquals(a1, Store.load(c))
        fails { Store.save(c, "nu") }; assertEquals(a1, Store.load(c))
        File(c.filesDir, "date.json").writeText("{stricat"); assertEquals("", Store.load(c)); assertTrue(File(c.filesDir, "date-deteriorat.json").exists())
    }

    @Test fun backupRoundTripAndBadCopies() {
        val p = Files.newPhoto(c, "pdf"); p.writeText("factura"); Store.save(c, a1)
        val o = ByteArrayOutputStream(); Backup.write(c, o); p.delete(); Store.save(c, "{\"cars\":[]}")
        Backup.restore(c, ByteArrayInputStream(o.toByteArray())); assertEquals(a1, Store.load(c)); assertEquals("factura", p.readText())
        for (k in 0..2) {
            val b = ByteArrayOutputStream(); val z = ZipOutputStream(b)
            z.putNextEntry(ZipEntry("poze/../date.json")); z.write("rau".toByteArray()); z.closeEntry()
            if (k == 1) { z.putNextEntry(ZipEntry("date.json")); z.write("{\"x\":1}".toByteArray()); z.closeEntry() }
            z.finish(); fails { Backup.restore(c, ByteArrayInputStream(if (k == 2) "nu e zip".toByteArray() else b.toByteArray())) }; assertEquals(a1, Store.load(c))
        }
    }

    @Test fun filesAreGuarded() {
        assertNull(Files.photo(c, "../date.json")); assertNull(Files.photo(c, "a/b.jpg")); assertNull(Files.photo(c, null))
        val keep = Files.newPhoto(c, "jpg"); val drop = Files.newPhoto(c, "jpg"); keep.writeText("1"); drop.writeText("2")
        val r = c.contentResolver; Robolectric.setupContentProvider(Files::class.java, Files.AUTHORITY)
        assertEquals("1", r.openInputStream(Files.uri("poze", keep.name))!!.reader().readText())
        val shot = Files.newShot(c); r.openOutputStream(Files.uri("camera", shot.name))!!.use { it.write("poza".toByteArray()) }
        assertEquals(4, shot.length()); assertEquals("image/jpeg", r.getType(Files.uri("camera", shot.name)))
        fails { r.openInputStream(Uri.parse("content://${Files.AUTHORITY}/poze/..%2Fdate.json")) }
        Files.clean(c, setOf(keep.name)); assertTrue(keep.exists()); assertFalse(drop.exists())
    }

    @Test fun newerVersion() {
        for ((n, o) in listOf("1.100" to "1.22", "2.0" to "1.26", "1.22.5" to "1.22")) assertTrue(Update.isNewer(n, o))
        for ((n, o) in listOf("1.22" to "1.22", "1.9" to "1.22", "1.22.0" to "1.22", "<b>" to "1.22", "9" to "", "1.26" to "2.0")) assertFalse(Update.isNewer(n, o))
        val apk = "un fisier".toByteArray(); var tag = "v99.1"
        var sum = "sha256:" + java.security.MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        val asked = ArrayList<String>(); val h = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0); val at = "http://127.0.0.1:${h.address.port}/"
        h.createContext("/") { x ->
            asked += "${x.requestURI} ${x.requestHeaders.getFirst("User-Agent")}"
            val b = if (x.requestURI.path.endsWith(".apk")) apk else "{\"tag_name\":\"$tag\",\"body\":\"**Nou**\\n- unu\",\"assets\":[{\"browser_download_url\":\"https://alt.loc/x.apk\",\"size\":1},{\"browser_download_url\":\"${at}d/P.apk\",\"size\":${apk.size},\"digest\":\"$sum\"}]}".toByteArray()
            x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.write(b); x.close()
        }
        h.start(); val f0 = Update.files; Update.latest = at + "latest"; Update.files = at + "d/"
        try {
            assertNull(Update.newer(c)); Update.search(c)
            Update.newer(c)!!.let { assertEquals("99.1", it.version); assertEquals(apk.size.toLong(), it.size); assertFalse(it.ready) }
            fails { Update.fetch(c) {} }; assertEquals(0, Update.folder(c).list()!!.size)
            shadowOf(c.packageManager).setPackageArchiveInfo(File(Update.folder(c), "descarcare.part").path, android.content.pm.PackageInfo().apply { packageName = c.packageName })
            val f = Update.fetch(c) {}; assertEquals("Pistonel-99.1.apk", f.name); assertEquals("un fisier", f.readText()); assertTrue(Update.newer(c)!!.ready)
            val n = asked.size; Update.fetch(c) {}; assertEquals(n, asked.size)
            sum = "sha256:00"; tag = "v99.2"; Update.search(c); fails { Update.fetch(c) {} }; assertEquals(0, Update.folder(c).list()!!.size)
            tag = "v0.1"; Update.search(c); assertNull(Update.newer(c)); asked.forEach { assertTrue(it, it.endsWith(" Pistonel")) }
        } finally { Update.files = f0; h.stop(0) }
    }

    /** In the evening, with the app closed: one notification for each version, and none for one seen in the app. */
    @Test fun newerVersionIsTold() {
        var tag = "v99.1"; var code = 200; val h = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0); val at = "http://127.0.0.1:${h.address.port}/"
        h.createContext("/") { x ->
            val b = "{\"tag_name\":\"$tag\",\"body\":\"**Nou în 99**\\n- unu\\n- doi\\n\\n**New in 99**\\n- one\",\"assets\":[{\"browser_download_url\":\"${at}d/P.apk\",\"size\":9}]}".toByteArray()
            x.sendResponseHeaders(code, b.size.toLong()); x.responseBody.write(b); x.close()
        }
        h.start(); val f0 = Update.files; Update.latest = at + "latest"; Update.files = at + "d/"
        val m = c.getSystemService(NotificationManager::class.java); val jobs = c.getSystemService(android.app.job.JobScheduler::class.java)
        fun told() = sent.getNotification(UpdateNotice.TAG, UpdateNotice.ID)?.let { shadowOf(it) }
        fun night(): org.robolectric.shadows.ShadowJobService {
            jobs.cancelAll(); ReminderReceiver().onReceive(c, Intent(ReminderReceiver.SEARCH)); assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY, jobs.allPendingJobs.single().networkType)
            val job = Robolectric.buildService(UpdateJob::class.java).create().get(); val s = org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowJobService>(job)
            assertTrue(job.onStartJob(org.robolectric.shadow.api.Shadow.newInstanceOf(android.app.job.JobParameters::class.java))); until("căutarea s-a încheiat") { s.isJobFinished }; return s
        }
        try {
            val now = java.time.ZonedDateTime.parse("2026-12-27T21:59+02:00[Europe/Bucharest]"); assertEquals("2026-12-27T22:00", Reminders.nextRun(now, UpdateJob.HOUR).toLocalDateTime().toString()); assertEquals("2026-12-28T22:00", Reminders.nextRun(now.plusMinutes(1), UpdateJob.HOUR).toLocalDateTime().toString())
            ReminderReceiver().onReceive(c, Intent(ReminderReceiver.CHECK)); assertEquals(0, jobs.allPendingJobs.size) // Not in the morning.
            assertFalse(night().isRescheduleNeeded); told()!!.let { assertEquals("Pistonel 99.1 e gata", it.contentTitle); assertEquals("• unu\n• doi\nAtinge ca să vezi ce e nou și să actualizezi.", it.bigText.toString()) }
            assertEquals(UpdateNotice.OPEN, shadowOf(sent.getNotification(UpdateNotice.TAG, UpdateNotice.ID).contentIntent).savedIntent.action)
            Reminders.forget(c); assertNotNull(told()); m.cancelAll(); night(); assertNull(told()) // Told once.
            Lang.set(c, "en"); tag = "v99.2"; night(); assertEquals("Pistonel 99.2 is out", told()!!.contentTitle); assertTrue(told()!!.bigText.startsWith("• one\n")); Lang.set(c, "ro")
            tag = "v99.3"; code = 403; assertTrue(night().isRescheduleNeeded); code = 200
            m.cancelAll(); sent.setNotificationsEnabled(false); night(); assertNull(told()); sent.setNotificationsEnabled(true); night(); assertNotNull(told()) // Once allowed, it is told after all.
            Store.save(c, full); val s = app().shell; assertNull(told()); assertEquals("99.3", s.news.fresh!!.version); assertTrue(s.news.shown); night(); assertNull(told()) // Seen on the first page.
            tag = "v0.1"; night(); assertNull(told()); assertNull(Update.newer(c))
            m.deleteNotificationChannel(UpdateNotice.CHANNEL); m.createNotificationChannel(android.app.NotificationChannel(UpdateNotice.CHANNEL, "x", NotificationManager.IMPORTANCE_NONE)); tag = "v99.4"; night(); assertNull(told())
        } finally { Update.files = f0; h.stop(0) }
    }

    @Test fun touchedNotificationOpensThePanel() {
        Store.save(c, full); c.getSharedPreferences("versiune", 0).edit().putString("found", "{\"version\":\"99.1\",\"size\":9000000,\"url\":\"x\",\"notes\":\"**Nou**\\n- unu\"}").apply()
        fun wait() = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        val open = Intent(c, MainActivity::class.java).setAction(UpdateNotice.OPEN)
        val a = Robolectric.buildActivity(MainActivity::class.java, open).setup(); wait(); val s = a.get().shell; assertTrue(s.panel.isOpen); assertTrue(s.panel.body.words(), "Pistonel 99.1" in s.panel.body.words() && "unu" in s.panel.body.words())
        s.panel.shut(); wait(); assertFalse(s.panel.isOpen); a.pause().resume(); wait(); assertFalse(s.panel.isOpen)
        s.openCar(0, null); wait(); a.newIntent(open); wait(); assertTrue(s.panel.isOpen); s.panel.shut(); wait()
        s.panel.show("Formular") {}; a.newIntent(open); wait(); assertTrue("Formular" in s.panel.body.words()); s.panel.shut(); wait() // What was being written stays.
        a.newIntent(Intent(open).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)); wait(); assertFalse(s.panel.isOpen)
        a.newIntent(Intent(c, MainActivity::class.java)); wait(); assertFalse(s.panel.isOpen)
    }

    @Test fun reminders() {
        val m = c.getSystemService(NotificationManager::class.java); val d = LocalDate.of(2026, 12, 26)
        Store.save(c, "{\"cars\":[],\"reminders\":[{\"id\":\"a\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2027-01-25\",\"service\":false},{\"id\":\"b\",\"name\":\"Revizie\",\"text\":\"Golf\",\"date\":\"2026-12-20\",\"service\":true}]}")
        Reminders.check(c, d); assertEquals("RCA: expiră în 30 de zile", title("a")); assertEquals("Revizie: termen depășit", title("b"))
        m.cancelAll(); Reminders.check(c, d.plusDays(1)); assertEquals(0, sent.size())
        Reminders.check(c, LocalDate.of(2027, 1, 18)); assertEquals("RCA: expiră în 7 zile", title("a")); Reminders.check(c, LocalDate.of(2027, 1, 26)); assertEquals("RCA: a expirat", title("a"))
        assertEquals(android.app.Notification.VISIBILITY_PUBLIC, sent.getNotification("a", 1).visibility) // Whole on the lock screen.
        ReminderReceiver().onReceive(c, Intent(Intent.ACTION_BOOT_COMPLETED)); assertNotNull(shadowOf(c.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
        Store.save(c, "{\"cars\":[],\"reminders\":[{\"id\":\"p\",\"name\":\"ITP\",\"text\":\"Golf\",\"date\":\"2027-03-01\",\"service\":false,\"days\":[14,3,0],\"from\":\"2026-12-27\"},{\"id\":\"q\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2027-01-05\",\"service\":false,\"days\":[30,7,1],\"from\":\"2026-12-27\"},{\"id\":\"r\",\"name\":\"Revizie\",\"text\":\"Golf\",\"date\":\"2026-12-30\",\"service\":true,\"days\":[]}]}")
        val got = StringBuilder(); var x = LocalDate.of(2026, 12, 27)
        while (x < LocalDate.of(2027, 3, 10)) { m.cancelAll(); Reminders.check(c, x); for (i in listOf("p", "q", "r")) title(i)?.let { got.append("$x $it; ") }; x = x.plusDays(1) }
        assertEquals("2026-12-29 RCA: expiră în 7 zile; 2027-01-04 RCA: expiră mâine; 2027-02-15 ITP: expiră în 14 zile; 2027-02-26 ITP: expiră în 3 zile; 2027-03-01 ITP: expiră azi; ", got.toString())
        Lang.set(c, "hu"); Reminders.createChannel(c); assertEquals("Lejáratok, átvizsgálások és időpontok", m.getNotificationChannel(Reminders.CHANNEL).name.toString())
        assertEquals("RCA: 30 nap múlva lejár", Reminders.title("hu", "RCA", false, 30)); assertEquals("Átvizsgálás: ma esedékes", Reminders.title("hu", "Átvizsgálás", true, 0))
        assertEquals("RCA: expires tomorrow", Reminders.title("en", "RCA", false, 1)); assertEquals("Service: overdue", Reminders.title("en", "Service", true, -2))
        Lang.set(c, "de"); assertEquals("ro", Lang.now(c))
    }

    /** What 1.26 leaves on a phone: the data, a sent notification, photos, the choices made in the page. */
    @Test fun overOldVersion() {
        val old = JSONObject(full); val car = old.getJSONArray("cars").getJSONObject(0)
        val names = (0 until car.getJSONArray("photos").length()).mapNotNull { car.getJSONArray("photos").getJSONObject(it) }.filter { !it.isNull("src") }.map { it.getString("src").substringAfterLast('/') }
        val mine = Files.newPhoto(c, "jpg").apply { writeText("poza mea") }; val orphan = Files.newPhoto(c, "jpg").apply { writeText("fără loc") }
        car.getJSONArray("photos").put(JSONObject().put("cat", "Talon").put("src", "/poze/${mine.name}").put("w", -1))
        File(c.filesDir, "date.json").writeText(old.toString())
        c.getSharedPreferences("notificari_trimise", 0).edit().putInt("x|2027-01-01", 7).apply()
        c.getSharedPreferences("aplicatie", 0).edit().clear().apply()
        c.getSharedPreferences("limba", 0).edit().clear().apply()
        File(c.dataDir, "app_webview").mkdirs()
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        OldPage.keep(act, JSONObject().put("tema", "noapte").put("ghid", "gata").put("aida", "tab").put("limba", "hu"))
        assertEquals("noapte", act.theme); assertEquals("hu", Lang.now(c)); assertEquals("tab", act.store.getString("aida", "")); assertEquals("gata", act.store.getString("ghid", "")); assertFalse(OldPage.isLeft(act))
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(5)) // Without a real page behind it, the wait ends by itself and the app opens.
        assertEquals(1, act.shell.garage.cars.size); assertEquals(car.getJSONArray("work").length(), act.shell.garage.cars[0].work.size)
        assertTrue(mine.exists()); assertFalse(orphan.exists()); assertEquals("poza mea", mine.readText()); assertTrue(File(c.filesDir, "date-1x.json").readText() == old.toString()); println("poze în date: ${names.size}")
        val now = JSONObject(Store.load(c)); for (k in listOf("step", "plate", "name", "id")) assertEquals(car.get(k).toString(), now.getJSONArray("cars").getJSONObject(0).get(k).toString())
    }

    @Test fun copyGoesWhereChosenAndBack() {
        Store.save(c, full); val act = app(); val sa = shadowOf(act); val r = shadowOf(act.contentResolver)
        val was = JSONObject(Store.load(c)).getJSONArray("cars").toString(); val u = Uri.parse("content://com.google.android.apps.docs.storage/document/1"); val o = ByteArrayOutputStream(); r.registerOutputStream(u, o)
        act.exportCopy(); val e = sa.nextStartedActivityForResult.intent; assertTrue(e.getStringExtra(Intent.EXTRA_TITLE)!!.matches(Regex("Pistonel \\d{4}-\\d\\d-\\d\\d\\.zip")))
        sa.receiveResult(e, Activity.RESULT_OK, Intent().setData(u)); until("copia salvată") { act.shell.garage.lastCopy != null }; assertTrue(o.size() > 100); assertFalse(act.shell.garage.dirty)
        act.shell.garage.cars.clear(); act.shell.save(); assertEquals(0, JSONObject(Store.load(c)).getJSONArray("cars").length())
        r.registerInputStream(u, ByteArrayInputStream(o.toByteArray())); act.importCopy(); sa.receiveResult(sa.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(u))
        until("copia adusă") { act.shell.garage.cars.size == 1 }; assertEquals(was, JSONObject(Store.load(c)).getJSONArray("cars").toString())
        r.registerInputStream(u, ByteArrayInputStream("alt fisier".toByteArray())); act.importCopy(); sa.receiveResult(sa.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(u))
        until("spune că nu a mers") { "1 mașină" !in act.shell.panel.body.words() }; val first = act.shell.panel.body.words(); println("copie rea: " + act.shell.panel.body.words().take(120)); assertEquals(was, JSONObject(Store.load(c)).getJSONArray("cars").toString())
        r.registerOutputStream(u, object : OutputStream() { override fun write(x: Int) = throw IOException("plin") }); act.exportCopy(); sa.receiveResult(sa.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(u))
        until("spune că nu s-a salvat") { "salv" in act.shell.panel.body.words().lowercase() || act.shell.panel.body.words() != first }; println("disc plin: " + act.shell.panel.body.words().take(120))
    }

    @Test fun severalPhotosOrTheCamera() {
        val act = app(); val sa = shadowOf(act); val got = ArrayList<List<Uri>>()
        act.pick(false, true) { got += it }; var e = sa.nextStartedActivityForResult.intent; val g = e.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_CHOOSER, e.action); assertTrue(g.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
        val two = ClipData.newRawUri("", Uri.parse("content://x/1")); two.addItem(ClipData.Item(Uri.parse("content://x/2")))
        sa.receiveResult(e, Activity.RESULT_OK, Intent().apply { clipData = two }); assertEquals(2, got[0].size)
        act.pick(false, true) { got += it }; e = sa.nextStartedActivityForResult.intent
        val camera = e.getParcelableArrayExtra(Intent.EXTRA_INITIAL_INTENTS)!![0] as Intent; assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, camera.action); val place = camera.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT)!!
        File(File(c.cacheDir, "camera"), place.lastPathSegment!!).writeText("poza"); sa.receiveResult(e, Activity.RESULT_OK, null); assertEquals(listOf(place), got[1])
        act.pick(true, false) { got += it }; assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, sa.nextStartedActivityForResult.intent.action)
        act.choose { got += it }; e = sa.nextStartedActivityForResult.intent; assertEquals(Intent.ACTION_GET_CONTENT, e.action); sa.receiveResult(e, Activity.RESULT_OK, Intent().setData(Uri.parse("content://x/3"))); assertEquals("content://x/3", got[2][0].toString())
    }

    @Test fun testNotification() {
        val alarms = shadowOf(c.getSystemService(AlarmManager::class.java)); val before = System.currentTimeMillis()
        Reminders.schedule(c); Reminders.probe(c); assertEquals(3, alarms.scheduledAlarms.size)
        val next = alarms.scheduledAlarms.minByOrNull { it.triggerAtTime }!!; assertTrue(next.triggerAtTime - before in 10_000L..12_000L)
        val i = shadowOf(next.operation).savedIntent; assertEquals(ReminderReceiver.PROBE, i.action)
        ReminderReceiver().onReceive(c, i); assertEquals(1, sent.size()); assertEquals("Notificare de probă", title("proba")); assertEquals(android.app.Notification.VISIBILITY_PUBLIC, sent.getNotification("proba", 1).visibility)
        val m = c.getSystemService(NotificationManager::class.java); assertTrue(Reminders.allowed(c))
        m.deleteNotificationChannel(Reminders.CHANNEL); m.createNotificationChannel(android.app.NotificationChannel(Reminders.CHANNEL, "x", NotificationManager.IMPORTANCE_NONE)); assertFalse(Reminders.allowed(c))
    }

    /** The phone was off at nine: what was due that morning comes when it starts. */
    @Test fun phoneOffAtNine() {
        val end = LocalDate.now().plusDays(7); val late = java.time.LocalTime.now().hour >= Reminders.HOUR
        Store.save(c, "{\"cars\":[],\"reminders\":[{\"id\":\"a\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"$end\",\"service\":false}]}")
        repeat(2) { ReminderReceiver().onReceive(c, Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(if (late && it == 0) 1 else 0, sent.size()); c.getSystemService(NotificationManager::class.java).cancelAll() }
    }

    @Test fun otherAppsAndNotifications() {
        val act = app(); val sa = shadowOf(act); while (sa.nextStartedActivity != null) Unit
        act.openSite("https://google.com/", "B1AAA"); assertNull(sa.nextStartedActivity)
        act.openSite("https://www.aida.info.ro/polite-rca", "B1AAA"); val i = sa.nextStartedActivity; assertEquals("https://www.aida.info.ro/polite-rca", i.dataString); assertTrue(i.extras!!.containsKey("android.support.customtabs.extra.SESSION"))
        assertEquals("B1AAA", act.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString())
        act.openGift(); assertEquals("https://ko-fi.com/barracudagdu", sa.nextStartedActivity.dataString)
        val f = Files.newPhoto(c, "pdf").apply { writeText("%PDF") }; act.openFile(f.name, "Factura"); sa.nextStartedActivity.let { assertEquals("application/pdf", it.type); assertTrue(it.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0) }
        assertTrue(act.canNotify()); sent.setNotificationsEnabled(false); assertFalse(act.canNotify()); act.askNotify(); while (sa.nextStartedActivity != null) Unit; act.allowNotify(); assertEquals("android.settings.APP_NOTIFICATION_SETTINGS", sa.nextStartedActivity.action)
        for (u in listOf("https://www.aida.info.ro/polite-rca", "https://prog.rarom.ro/rarpol/rarpol.asp", "https://portal.etoll.ro/x")) assertTrue(u, SiteLayer.isOfficial(Uri.parse(u)))
        for (u in listOf("http://www.aida.info.ro/", "https://aida.info.ro.rau.com/", "https://rauaida.info.ro/", "https://google.com/", "javascript:1", "file:///a")) assertFalse(u, SiteLayer.isOfficial(Uri.parse(u)))
    }

    /** The dots come by themselves, and a digit changed in the middle leaves the cursor beside it. */
    @Test fun numberChangedInTheMiddle() {
        app(); val h = Huge("km", 207700, "km", 9, true); val box = h.getChildAt(0) as android.widget.EditText; assertEquals("207.700", box.text.toString())
        box.setSelection(2); box.text.delete(1, 2); assertEquals("27.700", box.text.toString()); assertEquals(1, box.selectionEnd)
        box.text.insert(1, "1"); assertEquals("217.700", box.text.toString()); assertEquals(2, box.selectionEnd)
        box.setSelection(7); box.text.append("5"); assertEquals("2.177.005", box.text.toString()); assertEquals(9, box.selectionEnd); assertEquals(2177005L, h.number)
    }

    private fun views(v: View): List<View> = if (v.visibility != View.VISIBLE) emptyList() else listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun pass(ms: Long) = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun press(v: View, text: String) = (views(v).lastOrNull { it.isClickable && (it.contentDescription?.toString() == text || views(it).size < 6 && views(it).any { q -> q is android.widget.TextView && q.text.toString() == text }) } ?: throw AssertionError("$text lipsește: ${v.words()}")).performClick()
    private fun prefs() = c.getSharedPreferences("aplicatie", 0)

    /** At the first opening and at every second one after it; never when it is turned off, and never over something else. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE) @Test fun giftQuestion() {
        prefs().edit().remove("donare").apply(); Store.save(c, full)
        fun start() = Robolectric.buildActivity(MainActivity::class.java).setup().windowFocusChanged(true)
        fun shown() = start().let { a -> pass(4000); val r = a.get().shell.gift.isOpen; a.pause().stop().destroy(); r }
        assertEquals(listOf(true, false, true, false, true), List(5) { shown() })
        // Even openings: not after a short pause, but after a long one it counts as a new one.
        var a = start(); pass(4000); val s = a.get().shell; assertFalse(s.gift.isOpen)
        a.pause().stop(); pass(60_000); a.restart().start().resume().windowFocusChanged(true); pass(4000); assertFalse(s.gift.isOpen); assertEquals(6, prefs().getInt("porniri", 0))
        a.pause().stop(); pass(400_000); assertFalse(s.gift.isOpen); a.restart().start().resume().windowFocusChanged(true); pass(4000); assertTrue(s.gift.isOpen); assertEquals(7, prefs().getInt("porniri", 0))
        // Its buttons, and the back button.
        val sa = shadowOf(a.get()); while (sa.nextStartedActivity != null) Unit
        press(s.gift, "Donează pe Ko-fi"); pass(500); assertEquals("https://ko-fi.com/barracudagdu", sa.nextStartedActivity.dataString); assertFalse(s.gift.isOpen)
        s.give(); pass(500); assertTrue(s.gift.isOpen); a.get().onBackPressed(); pass(500); assertFalse(s.gift.isOpen); assertFalse(a.get().isFinishing)
        s.give(); pass(500); press(s.gift, "Poate altă dată"); pass(500); assertFalse(s.gift.isOpen); a.pause().stop().destroy()
        // It waits while a car is open, and comes once the first page is back.
        prefs().edit().putInt("porniri", 0).apply(); a = start(); a.get().shell.openCar(0, null); pass(5000); assertFalse(a.get().shell.gift.isOpen)
        a.get().onBackPressed(); pass(4000); assertTrue(a.get().shell.gift.isOpen); a.pause().stop().destroy()
        // The system asks something over the app.
        prefs().edit().putInt("porniri", 0).apply(); a = start(); a.windowFocusChanged(false); pass(4000); assertFalse(a.get().shell.gift.isOpen); a.windowFocusChanged(true); pass(4000); assertTrue(a.get().shell.gift.isOpen); a.pause().stop().destroy()
        // After the guide, on a phone where the app is new.
        File(c.filesDir, "date.json").delete(); prefs().edit().clear().apply(); a = start(); pass(6000); assertFalse(a.get().shell.gift.isOpen); a.pause().stop().destroy()
        // Turned off in the settings.
        Store.save(c, full); prefs().edit().clear().putString("ghid", "gata").putInt("porniri", 1).apply(); a = start(); pass(3000); val t = a.get().shell
        press(t.home, "Setări"); pass(500); press(t.top()!!, "Popup de donare"); pass(500); assertFalse(t.gift.wanted); a.pause().stop().destroy()
        assertEquals(listOf(false, false, false), List(3) { shown() }); a = start(); pass(1000); a.get().shell.give(); pass(500); assertTrue(a.get().shell.gift.isOpen)
    }

    /** An appointment: written, kept, moved, announced, turned into a work and gone from the calendar. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE) @Test fun appointments() {
        Store.save(c, full); val s = app().shell; s.openCar(0, null); idle(); assertTrue("Nicio programare" in s.top()!!.words()); s.go(Shell.PLAN, null); idle()
        val car = s.garage.cars[0]; val works = car.work.size
        s.top()!!.findViewWithTag<View>("plan").performClick(); idle(); press(s.panel, "Frâne"); press(s.panel, "cu 3 zile înainte"); idle(); press(s.panel, "Pune în calendar"); until("programarea e salvată") { car.visits.size == 1 }; until("panoul s-a închis") { !s.panel.isOpen }
        val v = car.visits[0]; assertEquals("Frâne", v.kind); assertEquals("09:00", v.time); assertEquals(listOf(3, 1), v.days); assertTrue(v.date.dayOfWeek.value < 6); assertTrue(v.left in 7..9)
        fun line() = JSONObject(Store.load(c)).getJSONArray("reminders").let { a -> (0 until a.length()).map(a::getJSONObject).filter { it.optBoolean("visit") } }
        assertEquals("${car.id}-v${v.id}", line().single().getString("id")); assertTrue(line()[0].getString("text").startsWith("ora 09:00, "))
        val again = Garage(c); again.readBack(); again.cars[0].visits.single().let { assertEquals(v.date, it.date); assertEquals(v.days, it.days); assertEquals(v.shop, it.shop) }
        val m = c.getSystemService(NotificationManager::class.java); val told = StringBuilder(); var d = v.date.minusDays(5); val id = "${car.id}-v${v.id}"
        while (d < v.date.plusDays(4)) { m.cancelAll(); Reminders.check(c, d); title(id)?.let { told.append("${Day.left(d) - v.left} $it; ") }; d = d.plusDays(1) }
        assertEquals("-3 Frâne: programare în 3 zile; -1 Frâne: programare mâine; ", told.toString())
        for ((l, t) in listOf("ro" to "Frâne: programare azi", "hu" to "Frâne: időpont ma", "en" to "Frâne: booked today")) assertEquals(t, Reminders.visitTitle(l, "Frâne", 0))
        assertTrue(s.top()!!.words(), "Frâne" in s.top()!!.words())
        // The month, and the day chosen in it.
        s.forms.month(car, v.date.withDayOfMonth(1)); idle(); assertTrue(s.panel.words(), "Frâne" in s.panel.words()); s.panel.shut(); idle()
        // Moved.
        v.date = Day.today.plusDays(2); s.forms.plan(car, v); idle(); press(s.panel, "Salvează"); until("mutată") { !s.panel.isOpen }; assertEquals(1, car.visits.size)
        m.cancelAll(); c.getSharedPreferences("notificari_trimise", 0).edit().clear().apply(); Reminders.check(c, Day.today.plusDays(1)); assertEquals("Frâne: programare mâine", title(id))
        // Gone to it: the repair is filled in, and the appointment leaves with its notification.
        v.date = Day.today.minusDays(2); s.refresh(); idle(); assertTrue(s.top()!!.words(), "Ai fost?" in s.top()!!.words())
        s.forms.visit(car, v); idle(); press(s.panel, "Am fost, notez lucrarea"); idle(); views(s.panel).filterIsInstance<android.widget.EditText>()[0].setText("250"); press(s.panel, "Salvează"); until("lucrarea e notată") { car.work.size == works + 1 }
        assertTrue(car.work.any { it.date == Day.today.minusDays(2) && !it.isRev }); assertTrue(car.visits.isEmpty()); assertTrue(line().isEmpty()); assertNull(title(id))
        // Given up.
        until("gata") { !s.panel.isOpen }; val w = Visit("9", Day.today.plusDays(4), "08:00", "ITP"); car.visits += w; s.save(); s.forms.visit(car, w); idle(); press(s.panel, "Renunț la ea"); idle(); press(s.panel, "Apasă încă o dată ca să ștergi"); idle(); assertTrue(car.visits.isEmpty()); assertTrue(line().isEmpty())
    }

    /** The picture itself opens the photo or the PDF. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE) @Test fun picturesOpen() {
        Store.save(c, full); val act = app(); val s = act.shell; val car = s.garage.cars[0]; car.photos.clear()
        val img = Files.newPhoto(c, "jpg"); File("date/permis.jpg").copyTo(img, true); val pdf = Files.newPhoto(c, "pdf").apply { writeText("%PDF") }
        car.photos += Paper("Talon", "/poze/${img.name}"); car.photos += Paper("CIV", "/poze/${pdf.name}"); s.save(); val sa = shadowOf(act)
        for ((cat, type) in listOf("Talon" to "image/jpeg", "CIV" to "application/pdf")) {
            s.forms.photo(car, car.photos.first { it.cat == cat }, null); idle(); while (sa.nextStartedActivity != null) Unit
            views(s.panel).single { it.getTag(R.id.mark) == "open file" }.performClick(); assertEquals(type, sa.nextStartedActivity.type); s.panel.shut(); idle()
        }
    }

    @Test fun expiresToday() {
        Store.save(c, full); val s = app().shell; val car = s.garage.cars[0]; car.docs[car.nearest].end = Day.today; s.openCar(0, null); idle()
        val said = s.top()!!.words(); println(said.take(160)); assertTrue(said, "expiră Azi" in said.replace("\n", " "))
    }

    private fun webs(v: View): List<WebView> = if (v is WebView) listOf(v) else if (v is ViewGroup) (0 until v.childCount).flatMap { webs(v.getChildAt(it)) } else emptyList()

    /** An engine too old for a site shows an empty page and gives no text: after a while the browser is offered. A site that answers stays. */
    @Test fun emptySiteIsOfferedInTheBrowser() {
        Store.save(c, full); val s = Robolectric.buildActivity(MainActivity::class.java).setup().windowFocusChanged(true).get().shell; idle(); val car = s.garage.cars[0]; assertTrue(s.hasWindowFocus())
        fun wait(seconds: Long) = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
        for (alive in listOf(true, false)) {
            s.sites.start(car, listOf(0)); wait(2); val web = webs(s).single();
            shadowOf(web).webViewClient.onPageCommitVisible(web, "https://prog.rarom.ro/rarpol/rarpol.asp")
            for (i in 1..20) { wait(1); if (alive) shadowOf(web).lastEvaluatedJavascriptCallback?.onReceiveValue(JSONObject.quote("{\"form\":true,\"filled\":1,\"fields\":3,\"cert\":\"\",\"text\":\"Verificare ITP\"}")) }
            assertEquals(if (alive) 1 else 0, webs(s).size)
            assertEquals(!alive, "Deschide în browser" in s.sites.words())
            s.sites.end(); idle()
        }
    }

    /** RAR and CNAIR stand under certSIGN's root from 2017, which Android 10 and older do not have; the app brings it, for them only. */
    @Test fun olderPhonesTrustTheSites() {
        val config = android.security.net.config.ApplicationConfig(android.security.net.config.ManifestConfigSource(c))
        val root = c.resources.openRawResource(R.raw.certsign_g2).use { java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(it) } as java.security.cert.X509Certificate
        fun brought(host: String): Boolean {
            val f = android.security.net.config.NetworkSecurityConfig::class.java.getDeclaredField("mCertificatesEntryRefs").apply { isAccessible = true }
            return (f.get(config.getConfigForHostname(host)) as List<*>).any { ref ->
                val source = ref!!.javaClass.getDeclaredField("mSource").apply { isAccessible = true }.get(ref) as android.security.net.config.CertificateSource
                source is android.security.net.config.ResourceCertificateSource && source.findBySubjectAndPublicKey(root) != null
            }
        }
        for (host in listOf("prog.rarom.ro", "portal.etoll.ro")) assertTrue(host, brought(host))
        for (host in listOf("www.aida.info.ro", "example.com", "github.com")) assertFalse(host, brought(host))
        for (host in listOf("prog.rarom.ro", "example.com")) assertFalse("http la $host", config.getConfigForHostname(host).isCleartextTrafficPermitted)
        c.resources.openRawResource(R.raw.github).use { assertEquals(3, java.security.cert.CertificateFactory.getInstance("X.509").generateCertificates(it).size) }
    }

    @Test fun sitePanel() {
        Store.save(c, full); val act = app(); val s = act.shell; val car = s.garage.cars[0]
        assertEquals(0, webs(s).size); s.sites.start(car, SiteLayer.ROUND); shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(2)); val w = webs(s); assertEquals(1, w.size); println("primul site: " + shadowOf(w[0]).lastLoadedUrl)
        assertTrue(SiteLayer.isOfficial(Uri.parse(shadowOf(w[0]).lastLoadedUrl)))
        act.onBackPressed(); idle(); assertFalse(s.sites.isOpen); assertEquals(0, webs(s).size)
    }

    @Test fun deletedCarLeavesNoTrace() {
        Store.save(c, full); val act = app(); val s = act.shell; val car = s.garage.cars[0]; val id = car.id
        Reminders.check(c, LocalDate.of(2027, 1, 1)); assertTrue(sent.size() > 0); val p = Files.newPhoto(c, "jpg").apply { writeText("x") }; car.photos += Paper("Talon", "/poze/${p.name}"); s.save(); assertTrue(File(c.filesDir, "date-1x.json").exists())
        s.openCar(0, null); idle(); s.forms.wipe(car); idle(); fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
        all(s.panel).last { it.isClickable && it.contentDescription == "Șterge" }.performClick(); until("ștearsă") { s.garage.cars.isEmpty() }
        assertEquals(0, s.garage.cars.size); assertFalse("poza", p.exists()); assertEquals(0, sent.size()); assertFalse("copia 1.x", File(c.filesDir, "date-1x.json").exists()); assertFalse("în date: " + Store.load(c), "\"id\":\"$id" in Store.load(c))
        assertTrue(c.getSharedPreferences("notificari_trimise", 0).all.isEmpty())
    }

    @Test fun damagedFileIsNotWrittenOver() {
        File(c.filesDir, "date.json").writeText("{\"version\":1,\"cars\":[{\"id\":\"a\",\"docs\":\"x\",\"work\":[{\"date\":\"rău\"}]}]}"); val was = File(c.filesDir, "date.json").readText(); val p = Files.newPhoto(c, "jpg").apply { writeText("x") }
        val act = app(); assertTrue(act.shell.garage.broken); assertTrue(act.shell.panel.isOpen); act.shell.save(); assertEquals(was, File(c.filesDir, "date.json").readText()); assertTrue(p.exists())
    }

    @Test fun factsFollowTheLanguage() {
        fun shown(lang: String, facts: String): List<Pair<String, String>> { Say.lang = lang; return JSONObject(facts).getJSONArray("cars").getJSONObject(0).getJSONArray("facts").let { a -> (0 until a.length()).map { a.getJSONArray(it).let { f -> f.getString(0) to f.getString(1) } } } }
        // Added in Hungarian or in English until version 2.3, then looked at in another language.
        for ((motor, colour) in listOf("1\u00a0461 cm³, dízel" to "Szürke", "1,461 cm³, diesel" to "Grey", "1.461 cm³, motorină" to "Gri")) {
            val o = JSONObject(full); o.getJSONArray("cars").getJSONObject(0).put("facts", org.json.JSONArray("[[\"Motor\",\"$motor\"],[\"Culoare\",\"$colour\"],[\"Serie CIV\",\"K123456\"]]"))
            Store.save(c, o.toString()); val g = Garage(c); g.readBack()
            assertEquals(listOf("Motor" to "1.461 cm³, motorină", "Culoare" to "Gri"), shown("ro", Store.load(c)).filter { it.first != CIV })
            for ((lang, a, b) in listOf(Triple("ro", "1.461 cm³, motorină", "Gri"), Triple("hu", "1\u00a0461 cm³, dízel", "Szürke"), Triple("en", "1,461 cm³, diesel", "Grey"))) { Say.lang = lang; assertEquals(a, Say.fact(g.cars[0].fact("Motor"))); assertEquals(b, Say.fact(g.cars[0].fact("Culoare"))); assertEquals("1.461 cm³, motorină", Say.kept(a, lang)) }
        }
        Say.lang = "en"; assertEquals("1,598 cm³, LPG", Say.fact("1.598 cm³, GPL")); assertEquals("1.598 cm³, GPL", Say.kept("1,598 cm³, LPG", "en")); assertEquals("Roșu metalizat", Say.fact("Roșu metalizat")); assertEquals("Diesel", Say.kept("Diesel", "ro")); Say.lang = "ro"
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE) @Test fun talonAddedInHungarian() {
        Lang.set(c, "hu"); val a = app(); val s = a.shell
        fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
        fun press(text: String) = all(s).last { it.isClickable && all(it).size < 6 && all(it).any { q -> q is android.widget.TextView && q.text.toString() == tr(text) } }.performClick()
        s.forms.scan(); idle(); press("Alege o poză din telefon"); idle()
        val sa = shadowOf(a); sa.receiveResult(sa.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(File("date/talon.jpg").absoluteFile)))
        fun words() = all(s).filterIsInstance<android.widget.EditText>().map { it.text.toString() }
        for (i in 0..1500) { idle(); if (words().size > 10) break; Thread.sleep(20) }
        assertEquals(listOf("VN 23 XMY", "Ford", "Focus", "VF1BZ149HHF740353", "K322355", "2018", "1\u00a0560 cm³", "Dízel", "85 kW", "Zöld", "B00678462X"), words())
        press("Adaugă mașina"); until("mașina e salvată") { s.garage.cars.size == 1 }
        val car = s.garage.cars[0]; assertEquals("1.560 cm³, motorină", car.fact("Motor")); assertEquals("Verde", car.fact("Culoare")); a.shell.speak("ro"); assertEquals("1.560 cm³, motorină", Say.fact(car.fact("Motor")))
        // A car with wrong data, mended from the photo that is kept with it.
        car.plate = "X"; car.facts = listOf(CIV to "K822355"); s.forms.facts(car); idle(); press("Citește din poza talonului")
        for (i in 0..1500) { idle(); if ("K322355" in words()) break; Thread.sleep(20) }
        assertEquals(listOf("Ford Focus", "VN 23 XMY", "VF1BZ149HHF740353", "K322355", "B00678462X", "2018", "1.560 cm³, motorină", "85 kW", "Verde"), words()); assertEquals("K822355", car.fact(CIV))
        press("Salvează"); until("datele sunt salvate") { car.fact(CIV) == "K322355" }
    }

    /** The licence among the deadlines: its day comes from a photo already in the app, or from one taken there, which goes to the documents too. */
    @GraphicsMode(GraphicsMode.Mode.NATIVE) @Test fun licence() {
        val day = LocalDate.of(2029, 9, 4); val card = File("date/permis.jpg")
        fun all(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
        fun reminder() = JSONObject(Store.load(c)).getJSONArray("reminders").let { a -> (0 until a.length()).map(a::getJSONObject).firstOrNull { it.getString("id") == "driver-licence" } }
        fun press(s: Shell, text: String) = all(s).last { it.isClickable && all(it).size < 6 && all(it).any { q -> q is android.widget.TextView && q.text.toString() == tr(text) } }.performClick()
        fun wait(ms: Long) = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        fun read(s: Shell) { for (i in 0..1500) { wait(20); if (s.garage.licence.end == day) return; Thread.sleep(20) }; fail("permisul nu s-a citit") }
        // Already in the app, from an older version.
        val old = JSONObject(full); old.remove("licence"); val p = Files.newPhoto(c, "jpg"); card.copyTo(p, true)
        old.put("driver", org.json.JSONArray().put(JSONObject().put("cat", "Permis").put("src", "/poze/${p.name}"))); Store.save(c, old.toString())
        var s = app().shell; assertNull(s.garage.licence.end); read(s); assertEquals("2029-09-04", reminder()!!.getString("date")); assertEquals("Permisul de conducere", reminder()!!.getString("text")); assertEquals(FROM_PHOTO, s.garage.licence.seen)
        s.openCar(0, null); idle(); assertTrue(s.top()!!.words(), "Permis 2029" in s.top()!!.words()); s.go(Shell.ACTS, null); idle(); (s.top() as ActsPage).pick(3); idle(); assertTrue(s.top()!!.words(), "citită din poză" in s.top()!!.words())
        // A day written by hand stays; a deleted one does not come back by itself.
        press(s, "Modifică"); idle(); press(s, "Salvează"); until("data e salvată") { s.garage.licence.seen == "" }; assertEquals(day, s.garage.licence.end)
        press(s, "Modifică"); idle(); press(s, "Șterge data"); press(s, "Apasă încă o dată ca să ștergi"); idle(); assertNull(reminder())
        s = app().shell; wait(3000); Thread.sleep(3000); wait(100); assertNull(s.garage.licence.end)
        s.openCar(0, null); idle(); s.go(Shell.ACTS, null); idle(); (s.top() as ActsPage).pick(3); idle(); press(s, "Citește din poză"); read(s); assertTrue(s.garage.driver.size == 1)
        // Nothing in the app yet.
        old.put("driver", org.json.JSONArray()); Store.save(c, old.toString()); val a = app(); s = a.shell; s.openCar(0, null); idle(); s.go(Shell.ACTS, null); idle(); (s.top() as ActsPage).pick(3); idle()
        val sa = shadowOf(a); while (sa.nextStartedActivityForResult != null) Unit
        press(s, "Fotografiază"); sa.receiveResult(sa.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(card.absoluteFile))); read(s)
        assertEquals(listOf("Permis"), s.garage.driver.map { it.cat }); assertTrue(Files.photo(c, s.garage.driver[0].file)!!.exists()); s.back(); idle(); s.go(Shell.PAPERS, null); idle(); assertNotNull(s.top()!!.findViewWithTag<View>("cat:Permis"))
        assertEquals("2029-09-04", JSONObject(Store.load(c)).getJSONObject("licence").getString("end"))
        s.forgetCar(); idle(); assertNull(s.garage.licence.end); assertTrue(s.garage.driver.isEmpty()); assertNull(reminder())
    }
}
