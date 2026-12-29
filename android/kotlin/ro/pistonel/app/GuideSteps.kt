package ro.pistonel.app

/** A stop of the guide: the part it belongs to, the way to it through the app, what is lit there, and what is said. */
class Stop(
    val part: String, val way: List<String>, val on: String, val title: String, val text: String = "", val keys: List<Pair<String, String>> = emptyList(),
    val next: String = "Mai departe", val skip: String = "", val last: Boolean = false, val shine: Boolean = false, val fits: (Car) -> Boolean = { true },
)

/** Each place is entered by pressing something with a mark on it. Pages are left with the back button, the others by themselves. */
class Door(val mark: String, val isPage: Boolean)

val DOORS: Map<String, Door> = mapOf(
    "setari" to Door("gear", true),
    "masina" to Door("car", true),
    "Service" to Door("go:Service", true),
    "Planificare" to Door("go:Planificare", true),
    "Expirări" to Door("go:Expirări", true),
    "Costuri" to Door("go:Costuri", true),
    "Documente" to Door("go:Documente", true),
    "an" to Door("year row", true),
    "revizie" to Door("add rev", false),
    "revizii" to Door("log rev", false),
    "reparatie" to Door("add fix", false),
    "reparatii" to Door("log fix", false),
    "ani" to Door("year button", false),
    "act" to Door("doc row", false),
    "innoire" to Door("renew", false),
    "peCe" to Door("what", false),
    "facturi" to Door("many", false),
    "foto" to Door("shoot", false),
)

private const val M = "masina"
private val S = listOf(M, "Service")
private val P = listOf(M, "Planificare")
private val A = listOf(M, "Expirări")
private val C = listOf(M, "Costuri")
private val D = listOf(M, "Documente")
private val anyRev = { c: Car -> c.work.any { it.isRev } }
private val anyFix = { c: Car -> c.work.any { !it.isRev } }
private val anyCost = { c: Car -> c.paid().sumOf { it.cost } > 0 }

val STOPS = listOf(
    Stop(
        "Început", emptyList(), "car", "Cardul mașinii", "Pătratul mare e actul care expiră primul. Lângă el vezi până când sunt bune celelalte.",
        listOf("Săgeata" to "deschide mașina"),
    ),
    Stop("Început", emptyList(), "gear", "Butonul de setări", "Aici alegi limba și tema și îți salvezi datele.", next = "Deschide setările"),
    Stop(
        "Început", listOf("setari"), "copy", "Copia de siguranță", "Un singur fișier cu mașinile, pozele și facturile tale.",
        listOf("Salvează o copie" to "o pui în Drive sau în telefon", "Adu o copie" to "o deschizi pe orice telefon"),
    ),
    Stop(
        "Început", emptyList(), "give", "Susține aplicația",
        "Pistonel e gratuit și fără reclame. Dacă ți-e de folos, din colțul acesta poți dona cât vrei, pe Ko-fi. Întrebarea apare și singură, la a doua deschidere, și se oprește din Setări.",
        next = "Deschide mașina", shine = true,
    ),
    Stop("Început", listOf(M), "dial", "Ce expiră primul", "Ziua din calendar și câte zile mai ai. Portocaliu înseamnă că e aproape.", listOf("Apeși pe calendar" to "ajungi la Expirări")),
    Stop("Service", listOf(M), "go:Service", "Cardul Service", "Aici sunt reviziile și reparațiile, fiecare cu partea ei.", next = "Deschide Service"),
    Stop(
        "Service", S, "slab rev", "Revizie periodică", "Câte zile mai sunt până la următoarea și la ce kilometraj vine.",
        listOf("Am făcut revizia" to "o notezi pe cea nouă", "Istoric" to "le vezi pe cele vechi"), "Intră",
    ),
    Stop("Service", S + "revizie", "ask", "Am făcut revizia", "Sunt trei întrebări scurte: când și la câți kilometri, ce s-a schimbat, cât a costat. La ultima poți pune și factura."),
    Stop(
        "Service", S + "revizii", "works", "Istoric revizii", "Fiecare revizie are rândul ei, cu ce s-a schimbat și cât a costat.",
        listOf("Apeși pe rând" to "adaugi factura, o modifici sau o ștergi"), fits = anyRev,
    ),
    Stop(
        "Service", S, "slab fix", "Serviceul mașinii", "Cât ai dat pe reparații anul acesta.",
        listOf("Adaugă o reparație" to "notezi una nouă", "Istoric" to "toate reparațiile, pe ani"), "Intră",
    ),
    Stop("Service", S + "reparatie", "kinds", "Adaugă o reparație", "Alegi ce s-a reparat. Mai jos scrii costul și kilometrii și pui factura, ca poză sau PDF."),
    Stop("Service", S + "reparatii", "chart", "Graficul anilor", "Toți anii cu reparații, cu cel mai scump și cel mai ieftin marcați.", fits = anyFix),
    Stop(
        "Service", S + "reparatii", "year bar", "Anul ales", "Lângă an vezi totalul lui, iar dedesubt lista reparațiilor.",
        listOf("Butonul cu anul" to "alegi alt an"), "Alege anul", fits = anyFix,
    ),
    Stop("Service", S + "reparatii" + "ani", "years", "Alege anul", "Apeși pe un an și lista se schimbă. Graficul rămâne la fel.", fits = anyFix),
    Stop("Planificare", listOf(M), "go:Planificare", "Cardul Planificare", "Următoarele trei lucrări la service, fiecare cu data ei.", next = "Intră"),
    Stop("Planificare", P, "year plan", "Anul care vine", "Ziua plină e o programare, cea încercuită e o expirare sau un termen.", listOf("Apeși pe o lună" to "vezi zilele ei")),
    Stop(
        "Planificare", P, "plan add", "Adaugă o programare", "Alegi ce ai de făcut, ziua, ora și când să te anunț.",
        listOf("După ce ai fost" to "apeși pe programare și o treci la Service, gata completată"),
    ),
    Stop("Expirări", listOf(M), "go:Expirări", "Cardul Expirări", "Actele, de la cel mai apropiat de expirare la cel mai îndepărtat.", next = "Intră"),
    Stop(
        "Expirări", A, "docs", "Lista actelor", "Data, zilele rămase și o linie care se scurtează pe măsură ce trece timpul.",
        listOf("Apeși pe un act" to "se deschide rândul lui", "Permis" to "data se citește din poza lui"), "Deschide un act",
    ),
    Stop(
        "Expirări", A + "act", "doc open", "Un act deschis", "Firma, prețul și când l-ai verificat pe site.",
        listOf(
            "Verifică online" to "completează site-ul oficial și ia data de acolo", "Reînnoiește" to "treci actul cel nou",
            "Clopoțelul" to "alegi când te anunț", "Modifică" to "corectezi datele",
        ), "Intră",
    ),
    Stop("Expirări", A + "act" + "innoire", "form", "Reînnoiește", "Alegi pe cât timp l-ai făcut. Data nouă se calculează singură, iar tu o poți schimba."),
    Stop(
        "Expirări", A, "docs buttons", "Butoanele de la Expirări",
        keys = listOf("Verifică toate online" to "deschide pe rând site-urile oficiale", "Istoric" to "tot ce ai plătit pe acte, pe ani"),
    ),
    Stop("Costuri", listOf(M), "go:Costuri", "Cardul Costuri", "Ultimele 12 luni, cu cea mai scumpă marcată, și totalul de până acum.", next = "Deschide Costuri"),
    Stop("Costuri", C, "grand", "Totalul", "Tot ce ai plătit pentru mașină, cu service și acte la un loc.", fits = anyCost),
    Stop(
        "Costuri", C, "year list", "Costul pe ani", "Linia compară fiecare an cu cel mai scump.",
        listOf("Apeși pe un an" to "vezi plățile lui, pe luni"), "Deschide un an", fits = anyCost,
    ),
    Stop("Costuri", C + "an", "month", "Un an, pe luni", "Fiecare plată, în luna ei.", listOf("Săgețile de sus" to "anul dinainte sau următorul"), fits = anyCost),
    Stop("Costuri", C, "what", "Pe ce s-au dus", "Butonul adună banii pe feluri de lucrări și acte.", next = "Intră", fits = anyCost),
    Stop("Costuri", C + "peCe", "where", "De la mare la mic", "Sus e lucrul pe care ai dat cel mai mult, cu numărul de plăți.", fits = anyCost),
    Stop("Documente", listOf(M), "go:Documente", "Cardul Documente", "Pozele actelor, facturile și datele din talon.", next = "Intră"),
    Stop(
        "Documente", D, "shelf", "Documentele tale", "Câte un card pentru fiecare fel de document. Cifra arată câte sunt înăuntru.",
        listOf("Apeși pe card" to "vezi documentele"), fits = { it.photos.isNotEmpty() },
    ),
    Stop(
        "Documente", D + "facturi", "papers", "Facturile", "Cele puse la o revizie sau reparație ajung singure aici.",
        listOf("Apeși pe poza ei" to "se deschide", "Mai fotografiază una" to "adaugi alta"), fits = { c -> CATS.any { t -> c.photos.count { it.cat == t } > 1 } },
    ),
    Stop(
        "Documente", D, "gaps", "Ce lipsește", "Documentele pe care nu le ai încă.", listOf("Apeși pe unul" to "se deschide camera"),
        fits = { c -> CATS.any { t -> c.photos.none { it.cat == t } } },
    ),
    Stop("Documente", D, "facts", "Date din talon", "Seria de șasiu, motorul și restul, la îndemână când ți le cere cineva.", fits = { it.facts.isNotEmpty() }),
    Stop("Documente", D, "shoot", "Fotografiază un document", "Butonul te întreabă întâi ce document e.", next = "Intră"),
    Stop("Documente", D + "foto", "kinds of papers", "Alegi felul", "Apeși pe document, faci poza și ajunge direct la locul ei."),
    Stop(
        "Mașina ta", emptyList(), "new", "Acum, mașina ta", "Fotografiezi talonul, iar aplicația citește datele de pe el.",
        next = "Adaugă mașina", skip = "Mai târziu", last = true,
    ),
)
