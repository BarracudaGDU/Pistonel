# Cum se face aplicația

- `android/kotlin/` e codul: Kotlin, cu View și Canvas, fără Jetpack Compose și fără biblioteci Google.
- `Kit.kt` are cutiile, textele și atingerile, `Look.kt` culorile (ziua și noaptea), `Face.kt` suprafețele cu lumini și umbre, `Morph.kt` deschiderea paginilor.
- `Shell.kt` ține paginile una peste alta. `Home.kt` și `Bench.kt` sunt prima pagină, `CarPage.kt` pagina mașinii, `Pages.kt` Expirări, Service, Costuri și Documente, `Forms.kt` formularele, `Guide.kt` ghidul.
- `Plan.kt` are cardul și pagina Planificare; programările stau la mașină, în `date.json`, cu cheia `visits`. `Gift.kt` e popup-ul de donare: numără deschiderile și așteaptă până când prima pagină e liniștită.
- `Garage.kt` are datele și calculele, `Store.kt` fișierul `date.json`, `Backup.kt` copia zip, `Reminders.kt` notificările.
- `Widget.kt` desenează widgetul cu aceleași cutii ca prima pagină și îl trimite ca imagine, fiindcă fereastra altei aplicații nu poate arăta cutiile noastre. Se redesenează când ieși din aplicație, la miezul nopții și la schimbarea mărimii.
- `Sites.kt` și `assets/site/completare.js` deschid site-urile oficiale și completează formularele.
- `Eye.kt` găsește și citește textul dintr-o poză, cu cele două rețele din `assets/ocr/`, `Talon.kt` alege din el datele mașinii, `Licence.kt` ziua până la care e valabil permisul, iar `Trouble.kt` spune de ce nu s-a putut citi o poză. `android/modele.py` face rețelele din cele publicate de PaddleOCR.
- Permisul e unul singur pentru toate mașinile: în `date.json` are cheia `licence`, iar pozele lui stau în `driver`.
- Motorul și culoarea se păstrează în română în `date.json` și se arată în limba aleasă, cu `Say.fact`.
- `Maghiara.kt` și `Engleza.kt` au textele în maghiară și engleză. Cheia e textul românesc din cod; un text nou primește un rând în amândouă.
- `OldPage.kt` ia o singură dată tema, limba și ghidul din versiunile 1.x, care erau o pagină HTML.
- `android/construire.sh` compilează, micșorează, semnează și verifică. Rezultatul e în `/tmp/pistonel-out/Pistonel.apk`. Are nevoie de aapt, zipalign, apksigner, dalvik-exchange, android-framework-res, un JDK cu `jmods`, compilatorul Kotlin 2.2 și ProGuard din Maven Central (`LIBS`), biblioteca standard Kotlin 2.0.21 și `onnxruntime-android-1.20.0.aar` în `LIBS/run` și `android-all` 14 (`ANDROID_JAR`).
- Android nu are `LambdaMetafactory`, iar dalvik-exchange nu o înlocuiește. De aceea lambdele se compilează ca clase, iar scriptul se oprește dacă mai rămâne vreuna.
- O cutie care apare treptat folosește `seen`, `fade` sau `slideIn`, nu `alpha`: `alpha` taie umbrele la marginea ei.
- Cheia de semnare nu e în depozit. Pentru o compilare proprie, faci una și îi dai folderul în `KEY_DIR` (`pistonel.p12`, cu aliasul `pistonel`, și `parola.txt`). O aplicație semnată cu altă cheie nu se instalează peste cea publicată.
- La fiecare versiune cresc `versionCode` și `versionName` în `android/AndroidManifest.xml`. APK-ul nou îl înlocuiește pe cel din `descarca/`, iar linkul și suma SHA-256 se schimbă în README.
- Aplicația caută versiuni noi în ultimul release (`Update.kt`), la pornire și seara, la 22 (`UpdateJob.kt`, care trimite și notificarea). Release-ul are eticheta `vX.Y`, un singur fișier `.apk` și, în text, un titlu care începe cu „Nou”, cu o listă sub el. Pentru maghiară, titlul începe cu „Új”, iar pentru engleză cu „New”.

## Teste

Toate datele din teste sunt inventate. Se rulează după `android/construire.sh`, cu Robolectric.

- În `ROBO/ort` stau bibliotecile Linux din `onnxruntime-1.20.0.jar`, pentru citirea talonului.
- `teste/ruleaza.sh date`: datele, copia zip, notificările, trecerea de la 1.x, ștergerea unei mașini, citirea unui talon și a unui permis inventate, notificarea pentru o versiune nouă, programările, popup-ul de donare.
- `teste/ruleaza.sh capturi zi 390 844`: capturi ale tuturor ecranelor, ziua sau noaptea, la lățimea și înălțimea cerute.
- `teste/ruleaza.sh miscari`: cadre din mijlocul mișcărilor.
- `teste/ruleaza.sh widget`: widgetul în toate mărimile și actualizarea lui.
- `teste/ruleaza.sh apk`: o plimbare prin aplicație cu clasele care chiar ajung în APK, după ProGuard.
- `SDK=26 teste/ruleaza.sh date` (sau `miscari`, `apk`, `widget`): același test pe altă versiune de Android, de la 26 (Android 8) la 35 (Android 15).
- `node teste/site.js chrome...`: scriptul care completează site-urile oficiale, pe pagini imitate, în motoarele web date. Unele vechi se găsesc în npm, în `chrome-aws-lambda`.
- `python3 teste/api.py classes.dex android-all.jar java8.jar`: ce metode cere APK-ul și nu există într-o anumită versiune de Android.
