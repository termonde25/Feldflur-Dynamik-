# Feldflur-Dynamik – Projektgedächtnis für Claude Code

Hase-Fuchs-Simulation (Räuber-Beute auf Agrarland) für eine Uni-Veranstaltung zu
Multiagentensystemen. Gruppenprojekt, GitHub: `termonde25/Feldflur-Dynamik-`.
Leitfrage: **Warum gehen die Hasenbestände zurück?** (Lebensraumverlust,
Prädation, Landwirtschaft/Mahd, Witterung – Quelle: Deutscher Jagdverband)

---

## So arbeiten wir (wichtig!)

- **Sprache: Deutsch.** Code, Kommentare, Bezeichner, Konsolenausgaben – alles deutsch.
- **Fritz will lernen.** Bei jeder Änderung kurz erklären, *was* sich ändert und
  *warum* (Bezug zu Vorlesungsbegriffen wie Subsumption, BDI, Belief-Revision,
  Emergenz, Stigmergie, Körper/Gehirn-Trennung). Keine Romane, aber das Warum gehört dazu.
- **In kleinen Stufen arbeiten:** erst Design kurz besprechen (Fragen klären), dann
  umsetzen, kompilieren (`./gradlew build`), testen, dann Commit-Nachricht vorschlagen.
- Fritz testet visuell mit `./gradlew run` (Tempo x5 mit Taste 3). Sag ihm immer,
  **woran er im Fenster/in der Konsole erkennt**, dass die Änderung funktioniert.
- Zahlen (Geburtenrate, Hunger …) **mit einem Testlauf ohne Grafik prüfen**, bevor
  sie übernommen werden (siehe „Testen“ unten), und Ergebnisse als kleine Tabelle zeigen.
- Texte in der libGDX-Anzeige **ohne Umlaute** (Standardschrift kann sie nicht):
  „Fuechse“, „Fruehling“, „traechtig“.
- Code-Stil: Allman-Klammern (`{` auf eigener Zeile), Javadoc auf Deutsch,
  Konstanten mit Einheit/Bedeutung im Kommentar (z. B. „200 Ticks = 10 s“).

---

## Technik

- Java 21, Gradle (Wrapper `./gradlew`), Jadex **5.0-beta16**, libGDX **1.14.2**
- Start: `./gradlew run` → `feldflur.Start`
- macOS, VS Code

## Architektur (Kurzfassung)

```
feldflur/
  Start.java              startet UmweltAgent, 20 Hasen, 3 Füchse, dann das libGDX-Fenster
  welt/                   reines Java, KEIN Jadex/libGDX (bis auf @NoCopy)
    Welt.java             Raster (Vegetation, Hecken) + Körper aller Tiere, alle Regeln
    Tier.java             Körper eines Tieres (package-private, gehört der Welt)
    Wahrnehmung.java      was ein Tier sieht/spürt (Record, @NoCopy)
    Sichtung.java         ein gesehenes anderes Tier
    Schnappschuss.java    unveränderliche Kopie für die Grafik
    TickErgebnis.java     angekommen / unterbrochen / gestorben / geboren
    Kalender.java, Jahreszeit.java, Art.java, Punkt.java
  umwelt/
    UmweltAgent.java      Jadex-Agent, besitzt die Welt, tickt, bietet IUmweltDienst an
    IUmweltDienst.java    anmelden, wasIstInMeinerNaehe, bewegeZu, fressen, fangen,
                          lauern, springeAn, paaren
    SchnappschussKanal    volatile Übergabe Umwelt -> Grafik
  agenten/
    HasenAgent.java       Subsumption
    FuchsAgent.java       Microagent mit if/else (soll noch BDI werden, s. Roadmap)
  gui/
    FeldflurAnzeige.java  libGDX: Feld oben, Statusleiste (2 Zeilen) unten
```

**Grundprinzipien – bitte beibehalten:**

1. **Körper/Gehirn-Trennung.** Die Welt besitzt die Körper und setzt die *Physik*
   durch (Bewegung, Sehen, Fangen, Paaren, Busch voll, Liegephase …). Agenten
   kennen nur ihre ID und *entscheiden*. Regeln, die „die Natur“ erzwingt, gehören
   in die Welt; Entscheidungen in den Agenten.
2. **Umwelt als eigener Agent** (Blatt 6, Aufgabe 3, Option 2). Nur der Thread des
   UmweltAgent fasst die Welt an → keine Locks nötig. Der Tick ist ein kurzer,
   wiederholter Step (`scheduleStep` + `waitForDelay`), keine Endlosschleife.
3. **Futures als Takt:** `bewegeZu`/`fressen`/`lauern`/`springeAn` liefern ein Future,
   das erst **im Tick** erfüllt wird (`melde(id, true/false)`): true = angekommen,
   false = unterbrochen / neuer Auftrag / tot / gefressen / Busch voll.
   `fangen` und `paaren` antworten sofort (die Welt entscheidet eindeutig).
4. **Unterbrechung:** Taucht während einer Bewegung etwas Wichtiges auf (Fuchs sieht
   Hasen, Hase sieht Fuchs), stoppt die Welt die Bewegung → Agent entscheidet neu.
5. **Tod:** Welt entfernt den Körper → `melde(false)` → Agent nimmt wahr,
   `w.lebendig() == false` → `agent.terminate()`.
6. **Geburt:** Welt legt Körper an (Tick-Schritt 4c) → `TickErgebnis.geboren` →
   UmweltAgent startet `new HasenAgent(id)` / `new FuchsAgent(id)` (ohne `.get()`).
7. **Grafik:** Umwelt legt pro Tick einen `Schnappschuss` in den Kanal, libGDX zeichnet
   nur den. GUI-Befehle (Pause, Tempo) laufen über `umweltHandle.scheduleStep(...)`.
8. **Während man über `tiere` (Map) iteriert, nichts hinzufügen/löschen** – Iterator
   bzw. Sammelliste benutzen.

**Ablauf pro Tick** (aus dem Designdokument): 1. Umwelt aktualisieren (Gras) →
2. Landwirt (fehlt noch) → 3a Bewegung, 3b Unterbrechung, 3c Stoffwechsel →
4a Tote, 4b Verwaiste, 4c Geburten → 5. Schnappschuss/Statistik.

## Zeitmodell

- 1 Tick = 50 ms (Tempo x2 = 25 ms, x5 = 10 ms), **1 Jahr = 2400 Ticks = 2 min**
- Start am **1. März**. Jahreszeiten: Frühling Mär–Mai, Sommer Jun–Aug, Herbst Sep–Nov,
  Winter Dez–Feb. Kalender wird rein aus der Tick-Nummer berechnet.
- Feld: 50 × 30 Zellen à 2 × 2 m = 100 × 60 m.

---

## Verhalten der Agenten (aktueller Stand)

**Hase – Subsumption** (oben gewinnt, unterdrückt alles darunter):
- (Instinkt) Junghase in Liegephase: still liegen
- L0 Fliehen: Fuchs in Sicht → im Busch bleiben / zum nächsten *freien* Busch / weg vom Fuchs
- L1 Fressen: Hysterese, ab < 60 Energie fressen bis 95
- L2 Partner suchen: nur paarungsbereite Männchen → zum nächsten bereiten Weibchen, `paaren`
- L3 Streifen: zufällig 3 m

**Fuchs** (Microagent, soll BDI werden):
- RUHEN mit Hysterese: ab Energie ≥ 95 am Bau, jagt wieder ab < 85 (FUCHS_HUNGER 0.1 → 5 s Ruhe); SUCHEN im Revier (30 m um den Bau) in Etappen;
  JAGEN mit Fluchtweg-Abschneiden; LAUERN (35 %, 7 m vor dem Busch, in dem ein Hase
  verschwand; 7 s ohne / 15 s mit Hase in Sicht; danach 60 Runden Lauerpause);
  Ansprung aus der Lauer mit Sprint (8 Ticks ×1.8), `lohntAngriff` rechnet ehrlich
  (direkt oder Abschneiden, Sicherheitsfaktor 1.5, Buschkante 1 m, min. 5 m Deckungsabstand).
- Gedächtnis: lernt Büsche im Revier, vergisst verschwundene (Belief-Revision).

**Welt-Regeln:** Füchse sehen Hasen im Busch nicht; Hasen sehen lauernde Füchse erst
ab 2.5 m; Füchse sehen liegende Junghasen erst ab 2 m. **1 Hase pro Buschzelle**
(liegende Junghasen zählen nicht); volle Zelle → Hase bleibt davor stehen.
**Winter:** Hasen verbrauchen ×3 Energie (`WINTER_KAELTE`, Kälte), ein Bissen bringt nur
50 % (`WINTER_NAEHRWERT`, Gras unter Schnee). Ohne Füchse verhungert trotzdem keiner
(Gras reicht, und 600 Winterticks kosten ohne Kälte nur 24 Energie) – die Wirkung ist
indirekt: längeres Fressen im Offenen → mehr Prädation. Echte Winternot bräuchte knappes
Gras (z. B. Gras welkt im Winter). Optik: Schnee Dez–Feb, Herbstlaub rot/orange/gold.

---

## Stand der Stufen

| Stufe | Inhalt | Status |
|---|---|---|
| 1 | Kalender, Jahreszeiten, saisonales Gras, Pause/Tempo | ✅ |
| 2 | Tod durch Hunger und Alter, Fuchs-Hunger, satter Fuchs ruht am Bau | ✅ |
| 3 | Geburtsmechanik, Liegephase (10 s), Tarnung, Verwaist-Regel, Jungtiere | ✅ |
| – | Buschplätze begrenzt, Geburtenrate gesenkt | ✅ |
| 4 | Geschlechter, Paarungsbereitschaft, Partnersuche (L2), Trächtigkeit | ✅ |

**Stufe 4 – Inhalt:** Geschlecht (Start abwechselnd, Neugeborene 50:50), `paarungsbereit` in der Welt
(erwachsen, Frühling/Sommer, Energie ≥ 60; Weibchen nicht trächtig und WURF_PAUSE 400
nach dem Wurf; Männchen MAENNCHEN_PAUSE 100), `Sichtung` hat `weiblich`/`paarungsbereit`,
`Wahrnehmung` hat `weiblich`/`traechtig`/`paarungsbereit`, Dienst `paaren(id, partnerId)`
(Welt prüft wie bei `fangen`), Tragzeit 280 Ticks, Wurf 1–MAX_WURF (2), Statusleiste zeigt
trächtige Weibchen; im Feld tragen Weibchen einen weißen Punkt (groß = trächtig). Platzhalter-Regel `kannWerfen` ist entfernt.
Testergebnis ohne Füchse (3 Läufe, 11.12.2026): 20 → 42–44 → 92–101 → 194–195 Hasen
(Jahresanfang), 0 Fehlversuche bei `paaren`, keine Hungertode.

---

## Roadmap (abgestimmte Reihenfolge)

### Stufe 5 – Fuchs-Fortpflanzung (abgestimmtes Design)
- Füchse haben **kein Geschlecht und keine Partnersuche** (bewusste Vereinfachung).
- Im **Frühling** bekommt ein Fuchs einen Wurf, **wenn seine Energie hoch genug** ist.
  Wurfgröße abhängig vom Futter.
- **Welpen** bleiben in der Nähe des Baus, **jagen nicht und verlieren keine Energie**;
  stattdessen verliert die **Mutter zusätzlich Energie pro Welpe** (Füttern abstrahiert).
- Im **Herbst** wandert der Jungfuchs ab: Die Welt wählt einen neuen Bauplatz
  (`waehleBauPlatz`), der Jungfuchs **läuft sichtbar dorthin**. Gibt es keinen freien
  Platz, verlässt er die Karte („abgewandert“, eigener Zähler).
- `FuchsAgent(int id)`-Konstruktor existiert schon; `jungesTier` setzt für Füchse bereits
  `bauX/bauY` der Mutter. Der FuchsAgent liest seinen Bau aktuell aus der ersten
  Position → für Welpen/Abwanderer muss der Bau über die Wahrnehmung kommen.
- `starteNeugeborene` im UmweltAgent gibt schon „Fuchs X hat N Junge bekommen“ aus.

### Landschaft
- **Größeres Feld** (z. B. 300 × 200 m) mit **Zoom (Mausrad) und Verschieben (Ziehen)**
  über `OrthographicCamera` (`zoom`, `position`); Statusleiste hat eigene Kamera.
- **Wichtig für Leistung:** `wahrnehmung()` läuft aktuell über *alle* Zellen der Karte
  und `belegung()` über alle Tiere – auf nur die Zellen im Sichtradius umstellen,
  Belegung ggf. einmal pro Tick cachen.
- **Wald als Rand:** Grenze und Lebensraum; Fuchsbaue bevorzugt am Waldrand, Hasen meiden
  den Wald; abwandernde Jungfüchse verschwinden im Wald.
- **Busch-Dynamik** (passt zum Landwirt): Büsche sterben ab und wachsen woanders neu;
  zeigt die Belief-Revision des Fuchses (vergisst verschwundene Büsche).

### Stufe 6 – Diagramm, Startparameter, Tuning
- **Live-Diagramm** der Populationen (Hasen, Füchse über die Zeit) – Mindest-Feature!
- **Startparameter** (Anzahl Hasen/Füchse, Büsche …) – Mindest-Feature, fehlt noch.
- **Tuning.** Bekanntes Problem: Zeitstauchung (Bewegung in Sekunden, Demografie in Jahren).
  Der **Verbrauch** (`FUCHS_HUNGER`) bestimmt, wie viel Zeit ein Fuchs ruht – die
  Schwellen formen nur die Phasen. Stand 11.12.2026: FUCHS_HUNGER 0.1 (vorher 0.05),
  Fuchs-Zeit am Bau ~20–30 % statt ~65 %, ~7–10 Hasen pro Fuchs und Jahr (real 30–50).
  Mehr (0.15) → Füchse verhungern, solange sie sich nicht fortpflanzen (Stufe 5).
  Nach Stufe 5 neu abstimmen.

### Fuchs auf BDI umbauen
- Im Designdokument steht **Fuchs = BDI** (Ziel „SattWerden“, Unterziele Revier absuchen,
  Hase verfolgen, Jäger meiden; später auch „Nachwuchs“). Aktuell if/else-Microagent.
  Das Verhalten existiert schon und muss in Ziele/Pläne/Beliefs überführt werden
  (Blatt 5: Jadex BDI). **Größte Lücke gegenüber dem Designdokument.**

### Landwirt
- Reaktiver Agent mit Task-Modell nach Kalender: **Mahd** (tötet Junghasen in der
  Liegephase!), Ernte, Hecken roden/pflanzen, Blühstreifen als Stellschraube.
  `Welt.maeheHecke()` existiert schon. Tick-Schritt 2 „Landwirt handelt“.

### Optional
- CSV-Export für Szenario-Vergleich, Jäger (BDI, Schonzeiten, Abschussquote), Wetter, Krankheiten.

## Mindest-Features laut Projektplan (Checkliste)
- [x] Hase: bewegt sich, sucht Nahrung, stirbt (Alter, Hunger, gefressen)
- [x] Hase: pflanzt sich saisonal fort (mit Stufe 4)
- [x] Fuchs: bewegt sich, jagt, stirbt
- [ ] Fuchs: pflanzt sich fort (Stufe 5)
- [x] nachwachsende Vegetation
- [x] Start/Pause
- [ ] Startparameter
- [ ] Live-Diagramm der Populationen

---

## Testen

- `Welt` ist reines Java → man kann sie **ohne Jadex/Grafik** in einer kleinen
  `main`-Klasse (wie `WeltTest.java`) laufen lassen: Tiere mit `neuesTier` anlegen,
  ein einfaches „Gehirn“ nachbauen (z. B. fressen, Partner suchen, zufällig laufen),
  `tick()` in einer Schleife, Bestände pro Jahr ausgeben.
  So wurden bisher alle Raten geprüft (3 Jahre = 7200 Ticks, dauert Sekunden).
- Typische Kennzahlen bisher (ohne Füchse): Wachstum ca. ×2 pro Jahr ist das Ziel,
  Obergrenze `MAX_HASEN = 200`.

## Stolperfallen
- Dateien in VS Code speichern, bevor committet wird (ist schon passiert).
- `.gitignore` enthält `.gradle/ build/ bin/ .idea/ .DS_Store`.
- `Sichtung`/`Wahrnehmung` sind Records: neue Felder → alle Konstruktor-Aufrufe in
  `Welt` und `Wahrnehmung.tot()` anpassen.
- Der Hasen-Agent bekommt bei vollem Busch `false` aus `bewegeZu` und entscheidet neu –
  kein Fehler.
