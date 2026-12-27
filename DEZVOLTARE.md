# Cum se face aplicația

- `ui/` e pagina aplicației. `cd ui && python3 -B build.py` face `index.html`, care se copiază în `android/assets/`.
- `ui/cod/` e codul, în ordinea din `build.py`; `ui/stil/` sunt stilurile, formatate cu prettier la lățimea 140.
- `ui/cod/maghiara.js` și `ui/cod/engleza.js` au textele în maghiară și engleză. Cheia e textul românesc din cod; un text nou primește un rând în amândouă.
- `ui/stil/verde.css` e tema de zi, `ui/stil/pastel.css` tema de noapte. Culorile sunt în variabilele de la început.
- `ui/picto.py` desenează imaginile pentru permis și buletin din `ui/picto/`.
- `android/` e partea de telefon: Java și WebView, fără biblioteci Google.
- `android/build.sh` compilează, semnează și verifică. Rezultatul e în `/tmp/pistonel-out/Pistonel.apk`. Are nevoie de aapt, zipalign, apksigner, dalvik-exchange, android-framework-res, un JDK și `android-all.jar` (org.robolectric 14).
- Cheia de semnare nu e în depozit. Pentru o compilare proprie, faci una și îi dai folderul în `KEY_DIR` (`pistonel.p12`, cu aliasul `pistonel`, și `parola.txt`). O aplicație semnată cu altă cheie nu se instalează peste cea publicată.
- La fiecare versiune cresc `versionCode` și `versionName` în `android/AndroidManifest.xml`. APK-ul nou îl înlocuiește pe cel din `descarca/`, iar linkul și suma SHA-256 se schimbă în README.
- Aplicația caută versiuni noi în ultimul release (`Update.java`). Release-ul are eticheta `vX.Y`, un singur fișier `.apk` și, în text, un titlu care începe cu „Nou”, cu o listă sub el. Pentru maghiară, titlul începe cu „Új”, iar pentru engleză cu „New”.

## Teste

Toate datele din teste sunt inventate. Unele scripturi au căi fixe, de schimbat după caz.

- `teste/a1.py`, `teste/g1b.py`: pagina, în browser. `teste/T.java`: partea de telefon, cu Robolectric.
- `teste/cert.js`, `teste/cert.py`: numărul certificatului și data de sfârșit. `teste/site.py`: formularele site-urilor, pe pagini imitate.
- `teste/cap.py`, `teste/cmp.py`: capturi ale tuturor ecranelor și compararea lor. `teste/contrast.py`: contrastul textelor, prag 4,5.
- `teste/sosire.py`, `teste/miscari.py`, `teste/pagini.py`, `teste/filme.py`, `teste/intoarcere.py`, `teste/miscare_tot.py`: mișcările.
- `teste/versiune.py`: anunțul despre o versiune nouă, panoul lui și locul din setări.
- `teste/permis.py`: permisul și buletinul, cu mai multe poze deodată. `teste/titluri.py`: titlul cardurilor de la Date, cu orice amestec de poze și PDF-uri. `teste/derulare.py`: cardurile care trec pe sub antet la derulare.
- `teste/sterge.py`: ștergerea unei mașini, cu actele, pozele și notificările ei.
