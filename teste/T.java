package ro.pistonel.app;
import static org.junit.Assert.*;
import android.app.*; import android.content.*; import android.net.Uri; import android.os.ParcelFileDescriptor; import android.webkit.*;
import com.sun.net.httpserver.*;
import java.io.*; import java.net.*; import java.nio.charset.StandardCharsets; import java.time.*; import java.util.*; import java.util.zip.*;
import org.json.*; import org.junit.*; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.Config; import org.robolectric.shadows.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class T {
  Context c() { return RuntimeEnvironment.getApplication(); }
  static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }
  static String all(InputStream i) throws IOException { return new String(i.readAllBytes(), StandardCharsets.UTF_8); }
  void put(File f, String s) throws IOException { try (FileOutputStream o = new FileOutputStream(f)) { o.write(b(s)); } }
  static final String A = "{\"version\":1,\"cars\":[{\"n\":\"Mașină\"}],\"reminders\":[]}";

  @Test public void storeKeepsAndSetsAside() throws Exception {
    assertEquals("", Store.load(c())); Store.save(c(), A); assertEquals(A, Store.load(c()));
    try { Store.save(c(), "nu"); fail(); } catch (JSONException e) {} assertEquals(A, Store.load(c()));
    put(new File(c().getFilesDir(), "date.json"), "{stricat"); assertEquals("", Store.load(c()));
    assertTrue(new File(c().getFilesDir(), "date-deteriorat.json").exists());
  }
  @Test public void backupRoundTrip() throws Exception {
    File p = Files.newPhoto(c(), "pdf"); put(p, "factura"); Store.save(c(), A);
    ByteArrayOutputStream o = new ByteArrayOutputStream(); Backup.write(c(), o);
    p.delete(); Store.save(c(), "{\"cars\":[]}");
    Backup.restore(c(), new ByteArrayInputStream(o.toByteArray()));
    assertEquals(A, Store.load(c())); assertEquals("factura", all(new FileInputStream(p)));
  }
  @Test public void badCopiesChangeNothing() throws Exception {
    Store.save(c(), A);
    for (int k = 0; k < 3; k++) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(); ZipOutputStream z = new ZipOutputStream(o);
      z.putNextEntry(new ZipEntry("poze/../date.json")); z.write(b("rau")); z.closeEntry();
      if (k == 1) { z.putNextEntry(new ZipEntry("date.json")); z.write(b("{\"x\":1}")); z.closeEntry(); } z.finish();
      try { Backup.restore(c(), new ByteArrayInputStream(k == 2 ? b("nu e zip") : o.toByteArray())); fail(); } catch (IOException | JSONException e) {}
      assertEquals(A, Store.load(c()));
    }
  }
  @Test public void filesAreGuarded() throws Exception {
    assertNull(Files.photo(c(), "../date.json")); assertNull(Files.photo(c(), "a/b.jpg")); assertNull(Files.photo(c(), null));
    File keep = Files.newPhoto(c(), "jpg"), drop = Files.newPhoto(c(), "jpg"); put(keep, "1"); put(drop, "2");
    ContentResolver r = c().getContentResolver(); Robolectric.setupContentProvider(Files.class, Files.AUTHORITY);
    assertEquals("1", all(r.openInputStream(Files.uri("poze", keep.getName()))));
    File shot = Files.newShot(c()); try (OutputStream o = r.openOutputStream(Files.uri("camera", shot.getName()))) { o.write(b("poza")); }
    assertEquals(4, shot.length()); assertEquals("image/jpeg", r.getType(Files.uri("camera", shot.getName())));
    try { r.openInputStream(Uri.parse("content://" + Files.AUTHORITY + "/poze/..%2Fdate.json")); fail(); } catch (FileNotFoundException e) {}
    Files.clean(c(), new HashSet<String>(Arrays.asList(keep.getName()))); assertTrue(keep.exists()); assertFalse(drop.exists());
  }
  @Test public void deletedCarLeavesNoTrace() throws Exception {
    NotificationManager m = c().getSystemService(NotificationManager.class); ShadowNotificationManager s = Shadows.shadowOf(m);
    String r = "{\"id\":\"%s\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2026-12-27\",\"service\":false}", x = String.format(r, "x-1"), y = String.format(r, "y-1");
    Store.save(c(), "{\"cars\":[],\"reminders\":[" + x + "," + y + "]}"); Reminders.check(c(), LocalDate.of(2026, 12, 26)); assertEquals(2, s.size());
    File shot = Files.newShot(c()); put(shot, "talon");
    Store.save(c(), "{\"cars\":[],\"reminders\":[" + y + "]}"); Reminders.forget(c()); Files.forgetShots(c());
    assertEquals(1, s.size()); assertNull(s.getNotification("x-1", 1)); assertNotNull(s.getNotification("y-1", 1)); assertFalse(shot.exists());
    for (String key : c().getSharedPreferences("notificari_trimise", 0).getAll().keySet()) assertTrue(key, key.startsWith("y-1|"));
  }
  @Test public void newerVersion() throws Exception {
    assertTrue(Update.isNewer("1.23", "1.22")); assertTrue(Update.isNewer("1.100", "1.22")); assertTrue(Update.isNewer("2.0", "1.22")); assertTrue(Update.isNewer("1.22.1", "1.22"));
    assertFalse(Update.isNewer("1.22", "1.22")); assertFalse(Update.isNewer("1.9", "1.22")); assertFalse(Update.isNewer("1.22.0", "1.22")); assertFalse(Update.isNewer("<b>", "1.22")); assertFalse(Update.isNewer("9", ""));
    final byte[] apk = b("un fisier"); final String[] tag = {"v99.1"}; final String[] sum = {"sha256:" + String.format("%064x", new java.math.BigInteger(1, java.security.MessageDigest.getInstance("SHA-256").digest(apk)))};
    final List<String> asked = new ArrayList<>(); HttpServer h = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); final String at = "http://127.0.0.1:" + h.getAddress().getPort() + "/";
    h.createContext("/", x -> { asked.add(x.getRequestURI() + " " + x.getRequestHeaders().getFirst("User-Agent"));
      byte[] r = x.getRequestURI().getPath().endsWith(".apk") ? apk : b("{\"tag_name\":\"" + tag[0] + "\",\"body\":\"**Nou**\\n- unu\",\"assets\":[{\"browser_download_url\":\"https://alt.loc/x.apk\",\"size\":1},{\"browser_download_url\":\"" + at + "d/P.apk\",\"size\":" + apk.length + ",\"digest\":\"" + sum[0] + "\"}]}");
      x.sendResponseHeaders(200, r.length); x.getResponseBody().write(r); x.close(); });
    h.start(); String l0 = Update.latest, f0 = Update.files; Update.latest = at + "latest"; Update.files = at + "d/";
    try {
      assertEquals("", Update.newer(c())); Update.search(c());
      JSONObject q = new JSONObject(Update.newer(c())); assertEquals("99.1", q.getString("version")); assertEquals(apk.length, q.getInt("size")); assertFalse(q.getBoolean("ready")); assertFalse(q.has("url"));
      try { Update.fetch(c(), null); fail(); } catch (IOException e) { assertTrue(e.getMessage().contains("nu e Pistonel")); } assertEquals(0, Update.folder(c()).list().length);
      android.content.pm.PackageInfo i = new android.content.pm.PackageInfo(); i.packageName = c().getPackageName();
      Shadows.shadowOf(c().getPackageManager()).setPackageArchiveInfo(new File(Update.folder(c()), "descarcare.part").getPath(), i);
      File f = Update.fetch(c(), null); assertEquals("Pistonel-99.1.apk", f.getName()); assertEquals("un fisier", all(new FileInputStream(f))); assertTrue(new JSONObject(Update.newer(c())).getBoolean("ready"));
      int n = asked.size(); Update.fetch(c(), null); assertEquals(n, asked.size());
      Files p = Robolectric.setupContentProvider(Files.class, Files.AUTHORITY); Uri u = Files.uri("versiune", f.getName()); assertEquals("application/vnd.android.package-archive", p.getType(u));
      try (ParcelFileDescriptor d = p.openFile(u, "r")) { assertEquals(apk.length, d.getStatSize()); }
      try { p.openFile(Files.uri("versiune", "../../files/date.json"), "r"); fail(); } catch (FileNotFoundException e) {}
      sum[0] = "sha256:00"; tag[0] = "v99.2"; Update.search(c()); try { Update.fetch(c(), null); fail(); } catch (IOException e) { assertTrue(e.getMessage().contains("nu e întreg")); } assertEquals(0, Update.folder(c()).list().length);
      tag[0] = "v0.1"; Update.search(c()); assertEquals("", Update.newer(c()));
      for (String a : asked) assertTrue(a, a.endsWith(" Pistonel"));
    } finally { Update.latest = l0; Update.files = f0; h.stop(0); }
  }
  @Test public void languages() throws Exception {
    NotificationManager m = c().getSystemService(NotificationManager.class); ShadowNotificationManager s = Shadows.shadowOf(m);
    Store.save(c(), "{\"cars\":[],\"reminders\":[{\"id\":\"a\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2027-01-25\",\"service\":false},{\"id\":\"b\",\"name\":\"Átvizsgálás\",\"text\":\"Golf\",\"date\":\"2026-12-26\",\"service\":true}]}");
    Lang.set(c(), "hu"); Reminders.check(c(), LocalDate.of(2026, 12, 26));
    assertEquals("RCA: 30 nap múlva lejár", Shadows.shadowOf(s.getNotification("a", 1)).getContentTitle());
    assertEquals("Átvizsgálás: ma esedékes", Shadows.shadowOf(s.getNotification("b", 1)).getContentTitle());
    assertEquals("Lejáratok és átvizsgálások", m.getNotificationChannel(Reminders.CHANNEL).getName().toString());
    Lang.set(c(), "ro"); assertEquals("a", Lang.pick(c(), "a", "b", "c")); Lang.set(c(), "de"); assertEquals("ro", Lang.now(c()));
    Lang.set(c(), "en"); assertEquals("c", Lang.pick(c(), "a", "b", "c")); Reminders.createChannel(c()); assertEquals("Expiry dates and services", m.getNotificationChannel(Reminders.CHANNEL).getName().toString());
    assertEquals("RCA: expires in 30 days", Reminders.title("en", "RCA", false, 30)); assertEquals("RCA: expires tomorrow", Reminders.title("en", "RCA", false, 1)); assertEquals("RCA: expired", Reminders.title("en", "RCA", false, -1));
    assertEquals("Service: due today", Reminders.title("en", "Service", true, 0)); assertEquals("Service: overdue", Reminders.title("en", "Service", true, -2));
  }
  @Test public void remindersOncePerStage() throws Exception { Lang.set(c(), "ro");
    NotificationManager m = c().getSystemService(NotificationManager.class); ShadowNotificationManager s = Shadows.shadowOf(m);
    Store.save(c(), "{\"cars\":[],\"reminders\":[{\"id\":\"a\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2027-01-25\",\"service\":false},{\"id\":\"b\",\"name\":\"Revizie\",\"text\":\"Golf\",\"date\":\"2026-12-20\",\"service\":true}]}");
    LocalDate d = LocalDate.of(2026, 12, 26); Reminders.check(c(), d); assertEquals(2, s.size());
    assertEquals("RCA: expiră în 30 de zile", Shadows.shadowOf(s.getNotification("a", 1)).getContentTitle());
    System.out.println(Shadows.shadowOf(s.getNotification("b", 1)).getContentTitle());
    m.cancelAll(); Reminders.check(c(), d.plusDays(1)); assertEquals(0, s.size());
    Reminders.check(c(), LocalDate.of(2027, 1, 18)); assertEquals("RCA: expiră în 7 zile", Shadows.shadowOf(s.getNotification("a", 1)).getContentTitle());
    Reminders.check(c(), LocalDate.of(2027, 1, 26)); assertEquals("RCA: a expirat", Shadows.shadowOf(s.getNotification("a", 1)).getContentTitle());
    new ReminderReceiver().onReceive(c(), new Intent(Intent.ACTION_BOOT_COMPLETED));
    assertNotNull(Shadows.shadowOf(c().getSystemService(AlarmManager.class)).getNextScheduledAlarm());
  }
  @Test public void remindersOnChosenDays() throws Exception { Lang.set(c(), "ro");
    NotificationManager m = c().getSystemService(NotificationManager.class); ShadowNotificationManager s = Shadows.shadowOf(m);
    String base = "{\"cars\":[],\"reminders\":[{\"id\":\"p\",\"name\":\"ITP\",\"text\":\"Golf\",\"date\":\"2027-03-01\",\"service\":false,\"days\":[14,3,0],\"from\":\"2026-12-27\"},{\"id\":\"q\",\"name\":\"RCA\",\"text\":\"Golf\",\"date\":\"2027-01-05\",\"service\":false,\"days\":[30,7,1],\"from\":\"2026-12-27\"},{\"id\":\"r\",\"name\":\"Revizie\",\"text\":\"Golf\",\"date\":\"2026-12-30\",\"service\":true,\"days\":[]}]}";
    Store.save(c(), base); StringBuilder got = new StringBuilder();
    for (LocalDate d = LocalDate.of(2026, 12, 27); d.isBefore(LocalDate.of(2027, 3, 10)); d = d.plusDays(1)) { m.cancelAll(); Reminders.check(c(), d); for (String i : new String[] {"p", "q", "r"}) if (s.getNotification(i, 1) != null) got.append(d + " " + Shadows.shadowOf(s.getNotification(i, 1)).getContentTitle() + "; "); }
    assertEquals("2026-12-29 RCA: expiră în 7 zile; 2027-01-04 RCA: expiră mâine; 2027-02-15 ITP: expiră în 14 zile; 2027-02-26 ITP: expiră în 3 zile; 2027-03-01 ITP: expiră azi; ", got.toString());
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); MainActivity.Bridge t = (MainActivity.Bridge) Shadows.shadowOf((WebView) ((android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0)).getJavascriptInterface("Telefon");
    assertTrue(t.canNotify()); s.setNotificationsEnabled(false); assertFalse(t.canNotify()); t.askNotify(); ShadowLooper.idleMainLooper(); while (Shadows.shadowOf(a).getNextStartedActivity() != null); t.allowNotify(); ShadowLooper.idleMainLooper(); assertEquals("android.settings.APP_NOTIFICATION_SETTINGS", Shadows.shadowOf(a).getNextStartedActivity().getAction());
  }
  @Test public void refusedSiteOpensOverTheApp() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); MainActivity.Bridge t = (MainActivity.Bridge) Shadows.shadowOf((WebView) ((android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0)).getJavascriptInterface("Telefon");
    while (Shadows.shadowOf(a).getNextStartedActivity() != null) {}
    t.openSite("https://google.com/", "B1AAA"); ShadowLooper.idleMainLooper(); assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    t.openSite("https://www.aida.info.ro/polite-rca", "B1AAA"); ShadowLooper.idleMainLooper(); Intent i = Shadows.shadowOf(a).getNextStartedActivity();
    assertEquals("https://www.aida.info.ro/polite-rca", i.getDataString()); assertEquals("B1AAA", a.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
    assertTrue("a tab over the app, not the browser itself", i.getExtras() != null && i.getExtras().containsKey("android.support.customtabs.extra.SESSION")); assertEquals(0, i.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK);
  }
  @Test public void sitesStayApart() throws Exception {
    for (String u : new String[] {"https://www.aida.info.ro/polite-rca", "https://prog.rarom.ro/rarpol/rarpol.asp", "https://portal.etoll.ro/x"}) assertTrue(u, SitePanel.isOfficial(Uri.parse(u)));
    for (String u : new String[] {"http://www.aida.info.ro/", "https://aida.info.ro.rau.com/", "https://rauaida.info.ro/", "https://google.com/", "javascript:1", "file:///a"}) assertFalse(u, SitePanel.isOfficial(Uri.parse(u)));
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); android.view.ViewGroup root = (android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
    WebView page = (WebView) root.getChildAt(0); MainActivity.Bridge t = (MainActivity.Bridge) Shadows.shadowOf(page).getJavascriptInterface("Telefon");
    t.siteOpen("https://google.com/", 0, 0, 10, 10); ShadowLooper.idleMainLooper(); assertEquals(1, root.getChildCount());
    t.siteOpen("https://www.aida.info.ro/polite-rca", 10, 90, 340, 400); ShadowLooper.idleMainLooper(); assertEquals(2, root.getChildCount());
    WebView site = (WebView) root.getChildAt(1); assertNull(Shadows.shadowOf(site).getJavascriptInterface("Telefon")); assertEquals("https://www.aida.info.ro/polite-rca", Shadows.shadowOf(site).getLastLoadedUrl());
    float d = a.getResources().getDisplayMetrics().density; assertEquals(Math.round(90 * d), ((android.widget.FrameLayout.LayoutParams) site.getLayoutParams()).topMargin); assertEquals(android.view.View.INVISIBLE, site.getVisibility());
    WebViewClient k = Shadows.shadowOf(site).getWebViewClient(); k.onPageCommitVisible(site, ""); assertEquals(android.view.View.VISIBLE, site.getVisibility()); ShadowLooper.idleMainLooper(); assertTrue(Shadows.shadowOf(page).getLastEvaluatedJavascript().contains("site('loaded')"));
    t.sitePlace(10, 90, 340, 200); ShadowLooper.idleMainLooper(); assertEquals(Math.round(200 * d), site.getLayoutParams().height);
    t.siteRun("1"); ShadowLooper.idleMainLooper(); assertEquals("1", Shadows.shadowOf(site).getLastEvaluatedJavascript());
    t.siteClose(); ShadowLooper.idleMainLooper(); assertEquals(1, root.getChildCount()); t.siteRun("2"); t.siteClose(); ShadowLooper.idleMainLooper();
  }
  @Test public void copyGoesWhereChosenAndBack() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); ShadowActivity sa = Shadows.shadowOf(a); ShadowContentResolver r = Shadows.shadowOf(a.getContentResolver());
    ShadowWebView s = Shadows.shadowOf((WebView) ((android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0)); MainActivity.Bridge t = (MainActivity.Bridge) s.getJavascriptInterface("Telefon");
    File p = Files.newPhoto(c(), "jpg"); put(p, "poza"); Store.save(c(), A); Uri u = Uri.parse("content://com.google.android.apps.docs.storage/document/1");
    final ByteArrayOutputStream o = new ByteArrayOutputStream(); r.registerOutputStream(u, o);
    t.exportCopy("Pistonel.zip"); ShadowLooper.idleMainLooper(); Intent e = sa.getNextStartedActivityForResult().intent; assertEquals("Pistonel.zip", e.getStringExtra(Intent.EXTRA_TITLE));
    sa.receiveResult(e, Activity.RESULT_OK, new Intent().setData(u)); assertEquals("{act:'export',ok:true}", said(s, "export")); assertTrue(o.size() > 100);
    p.delete(); Store.save(c(), "{\"cars\":[]}"); r.registerInputStream(u, new ByteArrayInputStream(o.toByteArray()));
    t.importCopy(); ShadowLooper.idleMainLooper(); Intent m = sa.getNextStartedActivityForResult().intent; sa.receiveResult(m, Activity.RESULT_OK, new Intent().setData(u));
    assertEquals("{act:'import',ok:true}", said(s, "import")); assertEquals(A, Store.load(c())); assertTrue(p.exists());
    r.registerInputStream(u, new ByteArrayInputStream(b("alt fisier"))); t.importCopy(); ShadowLooper.idleMainLooper(); m = sa.getNextStartedActivityForResult().intent; sa.receiveResult(m, Activity.RESULT_OK, new Intent().setData(u));
    assertEquals("{act:'import',ok:false}", said(s, "import',ok:false")); assertEquals(A, Store.load(c()));
    r.registerOutputStream(u, new OutputStream() { public void write(int x) throws IOException { throw new IOException("plin"); } }); t.exportCopy("x.zip"); ShadowLooper.idleMainLooper(); e = sa.getNextStartedActivityForResult().intent; sa.receiveResult(e, Activity.RESULT_OK, new Intent().setData(u)); assertEquals("{act:'export',ok:false}", said(s, "export',ok:false"));
  }
  static String said(ShadowWebView s, String what) throws Exception { for (int i = 0; i < 100; i++) { ShadowLooper.idleMainLooper(); String l = s.getLastEvaluatedJavascript(); if (l != null && l.contains(what)) return l.substring(l.indexOf("{act"), l.indexOf('}') + 1); Thread.sleep(20); } return "tăcere"; }
  @Test public void severalPhotosOrTheCamera() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); ShadowActivity sa = Shadows.shadowOf(a); final List<Uri[]> got = new ArrayList<>();
    WebChromeClient.FileChooserParams many = new WebChromeClient.FileChooserParams() {
      public int getMode() { return MODE_OPEN_MULTIPLE; } public String[] getAcceptTypes() { return new String[] {"image/*", "application/pdf"}; } public boolean isCaptureEnabled() { return false; }
      public CharSequence getTitle() { return null; } public String getFilenameHint() { return null; } public Intent createIntent() { return null; }
    };
    ValueCallback<Uri[]> cb = new ValueCallback<Uri[]>() { public void onReceiveValue(Uri[] u) { got.add(u); } };
    java.lang.reflect.Method pick = MainActivity.class.getDeclaredMethod("pick", ValueCallback.class, WebChromeClient.FileChooserParams.class); pick.setAccessible(true);
    assertEquals(true, pick.invoke(a, cb, many)); Intent e = sa.getNextStartedActivityForResult().intent, g = e.getParcelableExtra(Intent.EXTRA_INTENT);
    assertEquals(Intent.ACTION_CHOOSER, e.getAction()); assertTrue(g.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
    Intent camera = (Intent) e.getParcelableArrayExtra(Intent.EXTRA_INITIAL_INTENTS)[0]; assertEquals(android.provider.MediaStore.ACTION_IMAGE_CAPTURE, camera.getAction());
    ClipData two = ClipData.newRawUri("", Uri.parse("content://x/1")); two.addItem(new ClipData.Item(Uri.parse("content://x/2"))); Intent r = new Intent(); r.setClipData(two);
    sa.receiveResult(e, Activity.RESULT_OK, r); assertEquals(2, got.get(0).length);
    assertEquals(true, pick.invoke(a, cb, many)); e = sa.getNextStartedActivityForResult().intent;
    camera = (Intent) e.getParcelableArrayExtra(Intent.EXTRA_INITIAL_INTENTS)[0]; Uri place = camera.getParcelableExtra(android.provider.MediaStore.EXTRA_OUTPUT);
    put(new File(new File(c().getCacheDir(), "camera"), place.getLastPathSegment()), "poza"); sa.receiveResult(e, Activity.RESULT_OK, null); assertArrayEquals(new Uri[] {place}, got.get(1));
  }
  @Test public void fullScreenKeyboardAndCutout() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); android.view.ViewGroup root = (android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
    WebView w = (WebView) root.getChildAt(0); MainActivity.Bridge t = (MainActivity.Bridge) Shadows.shadowOf(w).getJavascriptInterface("Telefon"); float d = a.getResources().getDisplayMetrics().density;
    android.view.DisplayCutout hole = new android.view.DisplayCutout(android.graphics.Insets.of(0, Math.round(31 * d), 0, 0), null, new android.graphics.Rect(10, 0, 20, Math.round(31 * d)), null, null);
    int ime = android.view.WindowInsets.Type.ime(), bars = android.view.WindowInsets.Type.systemBars();
    assertFalse(t.corner());
    root.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setDisplayCutout(hole).setInsets(ime, android.graphics.Insets.of(0, 0, 0, 700)).setVisible(ime, true).setVisible(bars, false).build());
    assertEquals(31, t.top()); assertEquals(700, ((android.view.ViewGroup.MarginLayoutParams) w.getLayoutParams()).bottomMargin);
    root.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setDisplayCutout(hole).setInsets(bars, android.graphics.Insets.of(0, 92, 0, 60)).setVisible(bars, true).build());
    assertEquals(31, t.top()); assertEquals(0, ((android.view.ViewGroup.MarginLayoutParams) w.getLayoutParams()).bottomMargin);
    t.bars(true); t.bars(false); a.onWindowFocusChanged(true); Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(4));
  }

  @Test public void screenStartsAndServes() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
    WebView w = (WebView) ((android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0); ShadowWebView s = Shadows.shadowOf(w);
    assertEquals("https://appassets.androidplatform.net/index.html", s.getLastLoadedUrl());
    MainActivity.Bridge t = (MainActivity.Bridge) s.getJavascriptInterface("Telefon"); WebViewClient k = s.getWebViewClient();
    WebResourceResponse r = k.shouldInterceptRequest(w, q("/index.html")); assertEquals("text/html", r.getMimeType()); assertTrue(all(r.getData()).contains("Pistonel"));
    for (String n : new String[] {"core.js", "worker.js", "tesseract.js", "ron.bin"}) assertEquals(n, 0, k.shouldInterceptRequest(w, q("/ocr/" + n)).getStatusCode() / 400);
    String name = t.saveFile(android.util.Base64.encodeToString(b("%PDF"), 0), "pdf"); assertTrue(name.endsWith(".pdf"));
    assertEquals("application/pdf", k.shouldInterceptRequest(w, q("/poze/" + name)).getMimeType());
    assertEquals(404, k.shouldInterceptRequest(w, q("/poze/..%2Fdate.json")).getStatusCode());
    assertTrue(k.shouldOverrideUrlLoading(w, q2("https://example.com/"))); ShadowLooper.idleMainLooper(); assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    assertFalse(k.shouldOverrideUrlLoading(w, q("/index.html")));
    for (String u : new String[] {"http://ko-fi.com/barracudagdu", "https://ko-fi.com.example.com/", "https://x.ko-fi.com/"}) { assertTrue(k.shouldOverrideUrlLoading(w, q2(u))); ShadowLooper.idleMainLooper(); assertNull(u, Shadows.shadowOf(a).getNextStartedActivity()); }
    assertTrue(k.shouldOverrideUrlLoading(w, q2("https://ko-fi.com/barracudagdu"))); ShadowLooper.idleMainLooper(); Intent gift = Shadows.shadowOf(a).getNextStartedActivity(); assertEquals(Intent.ACTION_VIEW, gift.getAction()); assertEquals("https://ko-fi.com/barracudagdu", gift.getData().toString());
    t.openSite("https://example.com/", "x"); ShadowLooper.idleMainLooper(); assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    t.openSite("https://www.aida.info.ro/polite-rca", "B123XYZ"); ShadowLooper.idleMainLooper(); assertEquals("www.aida.info.ro", Shadows.shadowOf(a).getNextStartedActivity().getData().getHost());
    assertEquals("B123XYZ", a.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
    t.openFile(name, "Factura"); ShadowLooper.idleMainLooper(); Intent v = Shadows.shadowOf(a).getNextStartedActivity(); assertEquals("application/pdf", v.getType()); assertTrue((v.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    assertEquals("", t.load()); assertTrue(t.save(A)); assertEquals(A, t.load()); assertFalse(t.save("stricat")); t.bars(true); t.askNotify(); ShadowLooper.idleMainLooper();
    t.exportCopy("Pistonel.zip"); t.importCopy(); ShadowLooper.idleMainLooper();
    int[] codes = {0}; for (ShadowActivity.IntentForResult f; (f = Shadows.shadowOf(a).getNextStartedActivityForResult()) != null;) System.out.println(f.requestCode + " " + f.intent);
    w.getWebChromeClient();
  }
  WebResourceRequest q(String p) { return q2("https://appassets.androidplatform.net" + p); }
  WebResourceRequest q2(final String u) { return new WebResourceRequest() { public Uri getUrl() { return Uri.parse(u); } public boolean isForMainFrame() { return true; } public boolean isRedirect() { return false; } public boolean hasGesture() { return true; } public String getMethod() { return "GET"; } public Map<String,String> getRequestHeaders() { return new HashMap<>(); } }; }
}
