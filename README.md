<p align="center"><img src="ui/logo.svg" width="96" alt=""></p>
<h1 align="center">Pistonel</h1>
<p align="center">Actele mașinii, cu expirare, și istoricul de service. Pentru Android, în română și maghiară, fără cont.</p>
<p align="center" lang="hu">Az autó iratai, lejárattal, és a szerviztörténet. Androidra, magyarul is, fiók nélkül.</p>

<p align="center">
  <a href="https://github.com/BarracudaGDU/Pistonel/releases/download/v1.22/Pistonel-1.22.apk"><b>Descarcă Pistonel 1.22</b></a>
</p>

<p align="center">
  <a href="https://ko-fi.com/barracudagdu"><img src="docs/doneaza.svg" width="232" height="48" alt="Donează pe Ko-fi"></a>
</p>

<p align="center">
  <img src="docs/masini-zi.png" width="200" alt="Lista mașinilor, tema de zi">
  <img src="docs/masina-zi.png" width="200" alt="Pagina unei mașini: ce act expiră primul">
  <img src="docs/acte-zi.png" width="200" alt="Actele: ITP, RCA, rovinietă">
  <img src="docs/service-noapte.png" width="200" alt="Service, tema de noapte">
</p>
<p align="center"><sub>Mașina și cifrele din capturi sunt inventate.</sub></p>

## Ce face

- **Acte:** câte zile mai sunt până expiră ITP-ul, RCA-ul și rovinieta, cu notificări înainte.
- **Verificare online:** deschide în aplicație site-urile oficiale (RAR, AIDA, CNAIR) și completează formularul cu datele mașinii. Codul de verificare îl scrii tu.
- **Service:** revizii și reparații, cu dată, kilometri, preț, poze și facturi PDF.
- **Costuri:** cât a costat mașina, pe luni și pe ani.
- **Talon:** citește datele mașinii dintr-o poză a talonului, direct pe telefon.
- **Mai multe mașini**, temă de zi și de noapte.
- **Română și maghiară:** pornește în limba telefonului și se poate schimba din setări.
- **Actualizări:** de la 1.22, aplicația te anunță când apare o versiune nouă și o descarcă de aici.

## Instalare

Merge pe Android 8 sau mai nou.

1. Pe telefon, descarcă [Pistonel-1.22.apk](https://github.com/BarracudaGDU/Pistonel/releases/download/v1.22/Pistonel-1.22.apk) (4 MB).
2. Deschide fișierul. Dacă telefonul întreabă, permite instalarea din browser.
3. O versiune nouă se instalează peste cea veche și datele rămân. Până la 1.21 o descarci tot de aici; de la 1.22 o poți lua din aplicație, iar Android îți cere o dată voie ca Pistonel să instaleze aplicații.

SHA-256 al fișierului `Pistonel-1.22.apk`:

```
2320c8dda67d36dfe36981806baabaf572e6e54ec0485ca7fc3a2680aab31f35
```

Semnătura certificatului cu care e semnată aplicația (SHA-256):

```
06:1E:5C:95:DC:0C:AA:58:06:01:05:D9:A6:0F:1B:7A:2C:BE:B6:4F:F4:10:21:12:77:92:0F:34:81:B2:93:13
```

## Datele tale

- Datele, pozele și facturile stau pe telefon. Aplicația nu are cont, server, reclame sau statistici.
- Internetul e folosit în două situații. La fiecare pornire, aplicația întreabă GitHub care e ultima versiune, fără nimic despre tine sau despre mașini. Când deschizi un site oficial pentru verificare, acel site primește ce e completat în formular: numărul mașinii, seria de șasiu sau numărul certificatului.
- „Salvează o copie” face un singur fișier zip, pe care îl pui unde vrei, inclusiv în Drive. Copia nu e criptată.
- Dacă ai pornită copia de siguranță a telefonului, Android poate include și datele aplicației în ea.

Pistonel nu are legătură cu RAR, AIDA sau CNAIR.

## Susține Pistonel

Aplicația e gratuită și fără reclame. Dacă îți e de folos, poți dona cât vrei pe [Ko-fi](https://ko-fi.com/barracudagdu). O donație nu deblochează nimic: totul e deja în aplicație. Mâna cu inimă din colțul aplicației deschide aceeași pagină, în browser.

## Cod

Pagina e în `ui/`, partea de Android în `android/`. Pașii de compilare sunt în [DEZVOLTARE.md](DEZVOLTARE.md), iar componentele altora în [licente/](licente/README.md).

## Licență

© 2026 BarracudaGDU. Toate drepturile rezervate. Aplicația se poate descărca și folosi gratuit. Codul e public ca să poată fi citit, dar nu poate fi copiat sau redistribuit fără acord. Componentele din [licente/](licente/README.md) își păstrează licențele lor.
