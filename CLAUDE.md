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
- Fritz testet visuell mit `./gradlew run` (Tempo x5 mit Taste 3 oder im Menü). Sag ihm immer,
  **woran er im Fenster/in der Konsole erkennt**, dass die Änderung funktioniert.
- Zahlen (Geburtenrate, Hunger …) **mit einem Testlauf ohne Grafik prüfen**, bevor
  sie übernommen werden (siehe „Testen“ unten), und Ergebnisse als kleine Tabelle zeigen.
- Texte im Menü dürfen **Umlaute** haben (Schrift Inter über gdx-freetype, siehe
  `gui/Schriften.java`). `Kalender`/`Jahreszeit` liefern noch ASCII („Maerz“, „Fruehling“) –
  `Menue` ersetzt das für die Anzeige. Konsolenausgaben und Commit-Nachrichten weiter ohne Umlaute.
- Code-Stil: Allman-Klammern (`{` auf eigener Zeile), Javadoc auf Deutsch,
  Konstanten mit Einheit/Bedeutung im Kommentar (z. B. „200 Ticks = 10 s“).

---

## Technik

- Java 21, Gradle (Wrapper `./gradlew`), Jadex **5.0-beta16**, libGDX **1.14.2** + gdx-freetype
- Schrift: `src/main/resources/schrift/Inter-*.ttf` (SIL Open Font License, Lizenz liegt daneben)
- Start: `./gradlew run` → `feldflur.Start`
- macOS, VS Code

## Architektur (Kurzfassung)

```
feldflur/
  Start.java              startet UmweltAgent, 40 Hasen, 2 Füchse, dann das libGDX-Fenster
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
    FuchsAgent.java       BDI-Agent (Jadex BDI: Beliefs, Goals, Plans, Deliberation)
  gui/
    FeldflurAnzeige.java  libGDX: Feld füllt das Fenster (1000 x 600), Tasten
    Menue.java            aufklappbares Menü oben links (drei Striche / Taste M):
                          Datum, Pause- und Tempo-Knöpfe, Bestand, Zähler.
                          Immediate Mode: Knöpfe prüfen Klicks beim Zeichnen; Texte
                          werden gesammelt und nach den Flächen geschrieben
    Schriften.java        erzeugt scharfe Schriften (FreeType, Größe x Pixeldichte)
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

**Fuchs – BDI** (Jadex `@BDIAgent`, seit 12.12.2026):
- **Beliefs** (`@Belief Val<...>`): `phase` (WELPE/ERWACHSEN/ABWANDERER), `haseInSicht`, `versteck`
  (Busch, vor dem er lauert). Weiteres Wissen als normale Felder (Bau, Büsche, letzte Sichtung).
- **Goals** (innere Klassen) → **Plans** (Methoden mit `@Plan(trigger=...)`):
  `SattWerden` (Top-Level, nie erreicht) → `revierAbsuchen`;
  `HaseJagen` (entsteht bei `haseInSicht`, erreicht wenn keiner mehr in Sicht, WhenFailed) →
  `ausDerLauer` (Plan A, scheitert wenn nicht auf der Lauer oder nach zu langem Warten) / `hetzjagd` (Plan B);
  `HaseAuflauern` (entsteht bei `versteck != null`) → `lauern`;
  `AmBauBleiben` (Welpe) → `tollen`; `Abwandern` → `zumRand`.
- **Deliberation** über `inhibits`: Welpe/Abwandern > HaseJagen > HaseAuflauern > SattWerden.
- Jeder Plan läuft in Runden: `nimmWahr(plan)` (Beliefs setzen zwischen `startAtomic`/`endAtomic`,
  dort bricht Jadex ggf. ab) → eine Handlung → `.get()` auf das Tick-Future.
- **Jadex-Beta-Fallen:** (1) Ziele, die per `@GoalDropCondition` enden, geben unterdrückte Ziele
  nicht wieder frei → immer `@GoalTargetCondition` nehmen. (2) Parameter von
  `@GoalCreationCondition` werden **per Typ** zugeordnet → auslösende Beliefs brauchen verschiedene
  Typen. (3) `ExcludeMode.Never` wählt einen gescheiterten Plan immer wieder → für Ziele mit
  Ersatzplan `WhenFailed`.

- Test nach dem Umbau (40/2, 25 m, 5 J., 3 Läufe): Füchse 5–6 im 1. Sommer, Hasen im 2. Jahr
  4–13, Füchse in allen 3 Läufen bis März J3 ausgestorben, Hasen erholen sich auf 45–71.
  Entspricht dem Bild vor dem Umbau (dort 2 von 3 Läufen ausgestorben).

Verhalten (unverändert aus der Microagent-Version übernommen):
- **Ruht nie** (Fritz' Vorgabe: der Fuchs jagt immer, auch satt); SUCHEN im Revier (30 m um den Bau) in Etappen;
  JAGEN mit Fluchtweg-Abschneiden; LAUERN (35 %, 7 m vor dem Busch, in dem ein Hase
  verschwand; 7 s ohne / 15 s mit Hase in Sicht; danach 60 Runden Lauerpause);
  Ansprung aus der Lauer mit Sprint (8 Ticks ×1.8), `lohntAngriff` rechnet ehrlich
  (direkt oder Abschneiden, Sicherheitsfaktor 1.5, Buschkante 1 m, min. 5 m Deckungsabstand).
- Gedächtnis: lernt Büsche im Revier, vergisst verschwundene (Belief-Revision).

**Welt-Regeln:** Füchse sehen Hasen im Busch nicht; Hasen sehen lauernde Füchse erst
ab 2.5 m; Füchse sehen liegende Junghasen erst ab 2 m. **1 Hase pro Buschzelle**
(liegende Junghasen zählen nicht); volle Zelle → Hase bleibt davor stehen.
**Busch-Zeitlimit:** Ein Hase darf max. 5 s am Stück im Busch sitzen (`MAX_IM_BUSCH_TICKS` 100),
dann `mussRaus`; draußen 3 s Sperre (`BUSCH_SPERRE_TICKS` 60). Gesperrt → Welt bietet keinen
Busch an (`hatPlatz` false) und blockiert das Betreten von außen. Wahrnehmung `buschGesperrt`;
HasenAgent: Zwang über allen Schichten → `buschVerlassen` (Seite weg vom Fuchs).
Grund: Hasen saßen sonst für immer im Busch neben einem Fuchswelpen.
Test (40/2, 5 J.): 2 von 3 Läufen Koexistenz über 5 Jahre.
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
| 5 | Fuchs-Fortpflanzung: Welpen, Abwandern, neuer Bau / Karte verlassen | ✅ |

**Stufe 4 – Inhalt:** Geschlecht (Start abwechselnd, Neugeborene 50:50), `paarungsbereit` in der Welt
(erwachsen, Frühling/Sommer, Energie ≥ 60; Weibchen nicht trächtig und WURF_PAUSE 400
nach dem Wurf; Männchen MAENNCHEN_PAUSE 100), `Sichtung` hat `weiblich`/`paarungsbereit`,
`Wahrnehmung` hat `weiblich`/`traechtig`/`paarungsbereit`, Dienst `paaren(id, partnerId)`
(Welt prüft wie bei `fangen`), Tragzeit 280 Ticks, Wurf 1–MAX_WURF (2), Statusleiste zeigt
trächtige Weibchen (Punkt-Markierung im Feld wurde wieder entfernt). Platzhalter-Regel `kannWerfen` ist entfernt.
Testergebnis ohne Füchse (3 Läufe, 11.12.2026): 20 → 42–44 → 92–101 → 194–195 Hasen
(Jahresanfang), 0 Fehlversuche bei `paaren`, keine Hungertode.

---

## Roadmap (abgestimmte Reihenfolge)

### Stufe 5 – Fuchs-Fortpflanzung (umgesetzt)
- Füchse ohne Geschlecht/Partnersuche (bewusste Vereinfachung).
- **Wurf** (Welt, Schritt 4c): April/Mai, einmal pro Jahr, sobald Energie ≥ 70;
  1 Welpe, ab Energie 85 → 2.
- **Welpen** (`Tier.welpe`): kein Hunger, können nicht fangen; Mutter zahlt
  `FUCHS_WELPEN_KOSTEN` 0.02 pro Welpe und Tick. Mutter tot → Welpen „verwaist“.
  Agent: sitzt meist still, tollt selten (3 %/Runde) bis 3 m um den Bau.
- **Abwandern** (Welt, Schritt 4d): ab September; `waehleBauPlatz` (liefert jetzt auch den
  Abstand) → Abstand ≥ `BAU_MIN_ABSTAND` (jetzt 25 m): neuer Bau, sonst `abwandern = true`,
  Ziel = nächster Kartenrand, dort entfernt („abgewandert“, eigener Zähler).
- Agent liest den Bau aus der **Wahrnehmung** (`bauX/bauY/welpe/abwandern`); neuer Bau →
  altes Revier vergessen (Belief-Revision), außerhalb des Reviers erst zum Bau laufen.
- Anzeige: Welpen klein orange, „Fuechse N (davon W Welpen)“, „Abgewandert N“.
- Test (echte Agenten, 5 Jahre, 40 Hasen/2 Füchse): 2 von 3 Läufen Koexistenz,
  Füchse pendeln 2 (Frühjahr) ↔ 5–8 (Spätsommer), Hasen 60–200. Bei 25 m Bauabstand
  und 20/3 starben die Füchse immer im 2. Jahr aus (Hasen leergefressen).
- **Danach: Fuchs jagt immer** (RUHEN entfernt). Damit er die Hasen nicht ausrottet:
  `FANG_QUOTE` 0.4 in `Welt.fangen` (Fehlgriff → Hase spurtet `HAKEN_TICKS` 20, Fuchs steht
  20 Ticks still, Konsole „greift daneben“) und `MAX_WURF` 2 → 3.
  Erkenntnis: Die Fangquote allein senkt die Fänge kaum – ein Fuchs, der nie ruht, hat
  genug Begegnungen. Was zählt, ist die Hasen-Vermehrung. Mütter mit Welpen verhungern
  am ehesten (→ Welpen verwaist).
  Test (40/2, 5 Jahre, 3 Läufe): Koexistenz 3–5 Jahre (1 Lauf volle 5 Jahre), Hasen 25–80,
  2–6 Füchse, 15–45 Fänge pro Halbjahr. Mit MAX_WURF 2 starben Füchse meist im 2.–3. Jahr.
  Achtung Testaufbau: Kopflos-Test muss 40/2 starten (Startbestand aus Start.java).
- **Mehr Jungfüchse behalten?** Getestet (40/2, 5 J., je 3 Läufe): Bauabstand 30 m oder
  `FUECHSE_PRO_BAU` 2 → 6–8 Füchse im 2. Sommer, Hasen fallen auf 6–20, Füchse in allen
  6 Läufen bis Jahr 3–4 ausgestorben. Funktion „Bau teilen“ ist eingebaut, steht auf 1.
- **Fritz' Entscheidung (12.12.2026): `BAU_MIN_ABSTAND` 25 m** – er will jetzt schon mehr
  Füchse auf der Karte, Abstand später (größeres Feld) wieder hochsetzen.
  Test 25 m: 5–7 Füchse im 1.–2. Sommer, Hasen fallen im 2. Jahr auf 3–18; Füchse in
  2 von 3 Läufen bis Jahr 3 ausgestorben, 1 Lauf bis Jahr 5; einmal Hasen ausgestorben.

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

### Fuchs auf BDI umbauen (umgesetzt, 12.12.2026)
- Siehe „Fuchs – BDI“ oben. Offen aus dem Designdokument: Unterziel „Jäger meiden“ (braucht
  den Jäger) und „Nachwuchs“ als eigenes Ziel (Wurf entscheidet bisher die Welt).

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
- [x] Fuchs: pflanzt sich fort (Stufe 5)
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
