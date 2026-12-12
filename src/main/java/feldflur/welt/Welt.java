package feldflur.welt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Das Weltmodell: Vegetation und Hecken auf einem Raster, dazu die Körper aller Tiere.
 * Reines Java – kein Jadex, keine Grafik.
 */
public class Welt
{
    public static final int SPALTEN = 50;
    public static final int ZEILEN = 30;
    public static final float ZELLE = 2f; // eine Zelle ist 2 x 2 Meter

    // ---------- Büsche ----------
    /** Anzahl großer Büsche (4 x 3 Zellen). */
    public static final int ANZAHL_GROSS = 1;
    /** Anzahl mittlerer Büsche (3 x 2 oder 2 x 3 Zellen). */
    public static final int ANZAHL_MITTEL = 3;
    /** Anzahl kleiner Büsche (2 x 2 Zellen). */
    public static final int ANZAHL_KLEIN = 4;
    /** Mindestabstand zwischen zwei Büschen (in Zellen, 6 Zellen = 12 m). */
    public static final int BUSCH_ABSTAND = 6;
    /**
     * So viele Hasen passen in eine Buschzelle (2 x 2 m). Ein kleiner Busch (2 x 2 Zellen)
     * bietet also 4 Plätze, der große (4 x 3) 12. Liegende Junghasen zählen nicht mit.
     */
    public static final int HASEN_PRO_BUSCHZELLE = 1;
    /** So lange darf ein Hase am Stück im Busch sitzen (100 Ticks = 5 s), dann muss er raus. */
    public static final int MAX_IM_BUSCH_TICKS = 100;
    /** Danach darf er so lange keinen Busch betreten (60 Ticks = 3 s). */
    public static final int BUSCH_SPERRE_TICKS = 60;

    // ---------- Gras und Hunger ----------
    /**
     * So viel Gras wächst pro Tick in jeder Zelle nach – je nach Jahreszeit.
     * Im Frühling am meisten, im Winter fast nichts (Durchschnitt wie bisher ca. 0.0003).
     */
    public static final float WACHSTUM_FRUEHLING = 0.0006f;
    public static final float WACHSTUM_SOMMER = 0.0004f;
    public static final float WACHSTUM_HERBST = 0.0002f;
    public static final float WACHSTUM_WINTER = 0.00003f;
    /** So viel Energie verliert ein Hase pro Tick. */
    public static final float HASE_HUNGER = 0.04f;
    /**
     * Winter: Kälte kostet Kraft (Körperwärme halten). Hasen verbrauchen
     * dann so viel mal mehr Energie pro Tick.
     */
    public static final float WINTER_KAELTE = 3f;
    /** So viel Gras frisst ein Hase pro Fress-Tick. */
    public static final float BISS = 0.005f;
    /** So viel Energie bringt 1.0 Gras. */
    public static final float ENERGIE_PRO_GRAS = 100f;
    /**
     * Winter: Das Gras liegt unter Schnee, der Hase muss erst scharren.
     * Ein Bissen bringt nur diesen Anteil der Energie.
     */
    public static final float WINTER_NAEHRWERT = 0.5f;
    /** Unter diesem Grasstand lohnt sich Fressen nicht. */
    public static final float MIN_GRAS = 0.15f;

    // ---------- Fuchs-Hunger ----------
    /**
     * So viel Energie verliert ein Fuchs pro Tick (von 100 auf 0 in 1000 Ticks = 50 s).
     * 0.1 x 2400 = 240 Energie pro Jahr -> rund 6-10 Hasen pro Jahr und Fuchs.
     */
    public static final float FUCHS_HUNGER = 0.1f;
    /** So viel Energie bringt ein gefressener Hase. */
    public static final float FUCHS_ENERGIE_PRO_HASE = 40f;

    // ---------- Alter ----------
    /** Durchschnittliche Lebensdauer in Jahren (jedes Tier bekommt 60–120 % davon). */
    public static final float HASE_LEBENSDAUER_JAHRE = 4f;
    public static final float FUCHS_LEBENSDAUER_JAHRE = 5f;
    /** Ab diesem Alter (in Jahren) ist ein Tier erwachsen. */
    public static final float HASE_ERWACHSEN_JAHRE = 0.5f;    // ca. 6 Monate -> Frühjahrsjunge werfen erst im nächsten Jahr
    public static final float FUCHS_ERWACHSEN_JAHRE = 0.75f;  // ca. 9 Monate

    // ---------- Nachwuchs ----------
    /** Höchstzahl Hasen (Rechenleistung) – darüber werden keine Hasen mehr geboren. */
    public static final int MAX_HASEN = 200;
    /** So lange liegt ein Junghase still in der Sasse (200 Ticks = 10 s). */
    public static final int LIEGE_TICKS = 200;
    /** Aus dieser Nähe entdeckt ein Fuchs einen liegenden Junghasen (Tarnung, Meter). */
    public static final float JUNGHASE_SICHTWEITE = 2f;
    /** Energie eines neugeborenen Tieres. */
    public static final float JUNGE_START_ENERGIE = 60f;

    // ---------- Paarung und Trächtigkeit (Hasen) ----------
    // Paarungszeit ist Frühling und Sommer. Ein Männchen sucht ein paarungsbereites
    // Weibchen, die Welt prüft die Paarung (paaren), danach ist das Weibchen trächtig.
    /** So nah müssen Männchen und Weibchen beieinander sein (Meter). */
    public static final float PAARUNGS_RADIUS = 1.5f;
    /** Nur wer mindestens so viel Energie hat, ist paarungsbereit. */
    public static final float PAARUNG_MIN_ENERGIE = 60f;
    /** Tragzeit: ca. 6 Wochen = 280 Ticks (14 s). */
    public static final int TRAGZEIT_TICKS = 280;
    /** Nach einem Wurf säugt das Weibchen und ist so lange nicht paarungsbereit (ca. 2 Monate). */
    public static final int WURF_PAUSE = 400;
    /** Nach einer Paarung ist ein Männchen so lange nicht paarungsbereit (5 s). */
    public static final int MAENNCHEN_PAUSE = 100;
    /**
     * Höchstens so viele Junge pro Wurf (echte Häsinnen: 1–4).
     * War 2; seit der Fuchs immer jagt (Stufe 5), braucht es 3, sonst
     * fressen die Füchse die Hasen leer und verhungern danach selbst.
     */
    public static final int MAX_WURF = 3;
    /** So viel Energie kostet die Mutter jedes Junge. */
    public static final float WURF_KOSTEN_PRO_JUNGEM = 6f;

    // ---------- Fuchs-Fortpflanzung (Stufe 5) ----------
    /** Wurfzeit der Füchse: April und Mai (Monat 3.0 bis 5.0, siehe Kalender.monat). */
    public static final float FUCHS_WURF_VON = 3f, FUCHS_WURF_BIS = 5f;
    /** Nur ein Fuchs mit mindestens so viel Energie bekommt Welpen. */
    public static final float FUCHS_WURF_MIN_ENERGIE = 70f;
    /** Ab so viel Energie werden es 2 Welpen statt 1 (gut genährt = größerer Wurf). */
    public static final float FUCHS_WURF_GROSS_ENERGIE = 85f;
    /** Füttern: Pro Welpe verliert die Mutter so viel Energie pro Tick zusätzlich. */
    public static final float FUCHS_WELPEN_KOSTEN = 0.02f;
    /** Ab September (Monat 8.0) wandern die Welpen ab. */
    public static final float FUCHS_ABWANDERN_AB = 8f;
    /**
     * Ein neuer Bau braucht so viel Abstand zu allen anderen Bauen (Meter), sonst: abwandern.
     * 25 m -> auf 100 x 60 m passen bis zu ca. 6 Baue (gewünscht: mehr Füchse auf der Karte).
     * Achtung: Bei 40 m überlebten beide Arten öfter (nur 2-3 Baue); bei 25 m fressen die
     * Füchse die Hasen oft leer. Auf einem größeren Feld wieder hochsetzen.
     */
    public static final float BAU_MIN_ABSTAND = 25f;
    /**
     * So viele erwachsene Füchse dürfen sich einen Bau teilen (Familie): Findet ein
     * Jungfuchs keinen neuen Platz, bleibt er bei der Mutter, solange hier Platz ist.
     * Getestet: 2 (oder Bauabstand 30 m) -> zu viele Füchse, alle Füchse sterben bis
     * Jahr 3-4 aus. Erst auf einem größeren Feld sinnvoll.
     */
    public static final int FUECHSE_PRO_BAU = 1;

    /**
     * So viele Angriffe gelingen (0..1). Echte Füchse haben etwa bei jedem 3.-5. Versuch Erfolg.
     * Bei einem Fehlgriff schlägt der Hase einen Haken und spurtet davon.
     */
    public static final float FANG_QUOTE = 0.4f;
    /**
     * Nach einem Fehlgriff: Der Hase spurtet so viele Ticks (mit SPRINT_FAKTOR), der Fuchs
     * steht so lange still (20 Ticks = 1 s). Danach ist der Hase ca. 14 m weg – außer Sicht.
     */
    public static final int HAKEN_TICKS = 20;

    /** So nah muss ein Fuchs an einem Hasen sein, um ihn zu fangen (Meter). */
    public static final float FANG_RADIUS = 1.0f;

    /** Radius des Fuchsreviers um den Bau (Meter). */
    public static final float REVIER_RADIUS = 30f;

    /** Mindestabstand eines Fuchsbaus zum Kartenrand (Meter). */
    public static final float BAU_RAND = 10f;

    /** Aus dieser Nähe bemerkt ein Hase einen lauernden (geduckten) Fuchs (Meter). */
    public static final float LAUER_SICHTWEITE = 2.5f;

    /** Ansprung aus der Lauer: so viel schneller ... */
    public static final float SPRINT_FAKTOR = 1.8f;

    /** ... für so viele Ticks (8 x 50 ms = 0.4 s – ein kurzer Satz). */
    public static final int SPRINT_TICKS = 8;

    private final float[][] vegetation = new float[SPALTEN][ZEILEN];
    private final boolean[][] hecke = new boolean[SPALTEN][ZEILEN];
    private final Map<Integer, Tier> tiere = new LinkedHashMap<>();
    private final Random zufall = new Random(42);
    private int naechsteId = 1;
    private long tick = 0;
    private int gefressen = 0;
    private int verhungert = 0;
    private int altersschwach = 0;
    private int verwaist = 0;
    private int abgewandert = 0;
    private int fehlgriffe = 0;
    private int geboren = 0;
    private int startHasen = 0;   // zum abwechselnden Verteilen der Geschlechter

    public Welt()
    {
        // Am Anfang ist überall etwas Gras (zwischen 0.5 und 1.0)
        for (int sx = 0; sx < SPALTEN; sx++)
            for (int sy = 0; sy < ZEILEN; sy++)
                vegetation[sx][sy] = 0.5f + zufall.nextFloat() * 0.5f;

        legeHeckenAn();
    }

    // ------------------------------------------------------------------
    // Hecken und Büsche
    // ------------------------------------------------------------------

    /**
     * Verteilt Büsche über das Feld: erst die großen, dann die mittleren,
     * dann die kleinen (große finden schwerer Platz, kleine passen in Lücken).
     * Zwischen zwei Büschen bleiben mindestens BUSCH_ABSTAND Zellen frei.
     */
    private void legeHeckenAn()
    {
        for (int i = 0; i < ANZAHL_GROSS; i++)
            setzeBusch(4, 3);

        for (int i = 0; i < ANZAHL_MITTEL; i++)
        {
            if (zufall.nextBoolean())
                setzeBusch(3, 2);   // quer
            else
                setzeBusch(2, 3);   // hochkant
        }

        for (int i = 0; i < ANZAHL_KLEIN; i++)
            setzeBusch(2, 2);
    }

    /**
     * Sucht eine freie Stelle für einen Busch der Größe breite x hoehe (in Zellen)
     * und setzt ihn dort. Probiert bis zu 100 zufällige Stellen; findet sich keine,
     * wird der Busch weggelassen (das Feld ist dann einfach zu voll).
     */
    private void setzeBusch(int breite, int hoehe)
    {
        for (int versuch = 0; versuch < 100; versuch++)
        {
            // 1 Zelle Abstand zum Kartenrand
            int x = 1 + zufall.nextInt(SPALTEN - breite - 2);
            int y = 1 + zufall.nextInt(ZEILEN - hoehe - 2);

            if (platzFrei(x, y, breite, hoehe))
            {
                heckenBlock(x, y, breite, hoehe);
                return;
            }
        }
        System.out.println("Kein Platz mehr für einen Busch " + breite + "x" + hoehe);
    }

    /**
     * Ist der Bereich um den geplanten Busch frei?
     * Geprüft wird der Busch selbst plus BUSCH_ABSTAND Zellen rundherum.
     */
    private boolean platzFrei(int x, int y, int breite, int hoehe)
    {
        for (int sx = x - BUSCH_ABSTAND; sx < x + breite + BUSCH_ABSTAND; sx++)
        {
            for (int sy = y - BUSCH_ABSTAND; sy < y + hoehe + BUSCH_ABSTAND; sy++)
            {
                if (sx < 0 || sy < 0 || sx >= SPALTEN || sy >= ZEILEN)
                    continue;   // außerhalb der Karte zählt als frei
                if (hecke[sx][sy])
                    return false;
            }
        }
        return true;
    }

    /** Setzt einen rechteckigen Block (in Zellen) auf Hecke. */
    private void heckenBlock(int x, int y, int breite, int hoehe)
    {
        for (int sx = x; sx < x + breite && sx < SPALTEN; sx++)
            for (int sy = y; sy < y + hoehe && sy < ZEILEN; sy++)
                hecke[sx][sy] = true;
    }

    /** Steht an dieser Position (in Metern) eine Hecke? */
    public boolean istHecke(float x, float y)
    {
        return hecke[zelleX(x)][zelleY(y)];
    }

    /** Hecke an einer Zelle entfernen (später für den Landwirt). */
    public void maeheHecke(int sx, int sy)
    {
        hecke[sx][sy] = false;
    }

    /**
     * Wie viele Hasen sitzen gerade in jeder Heckenzelle?
     * Liegende Junghasen zählen nicht (sie brauchen kaum Platz und bewegen sich nicht).
     */
    private int[][] belegung()
    {
        int[][] belegt = new int[SPALTEN][ZEILEN];
        for (Tier t : tiere.values())
            if (t.art == Art.HASE && !liegt(t) && istHecke(t.x, t.y))
                belegt[zelleX(t.x)][zelleY(t.y)]++;
        return belegt;
    }

    /**
     * Ist in dieser Heckenzelle noch Platz für diesen Hasen?
     * Sitzt er selbst schon drin, zählt er nicht gegen sich selbst.
     */
    private boolean hatPlatz(int[][] belegt, int sx, int sy, Tier hase)
    {
        if (buschGesperrt(hase))
            return false;   // muss gerade draußen bleiben
        int andere = belegt[sx][sy];
        if (istHecke(hase.x, hase.y) && !liegt(hase) && zelleX(hase.x) == sx && zelleY(hase.y) == sy)
            andere--;
        return andere < HASEN_PRO_BUSCHZELLE;
    }

    // ------------------------------------------------------------------
    // Tiere
    // ------------------------------------------------------------------

    /**
     * Legt ein neues Tier an und gibt seine ID zurück.
     * Hasen starten zufällig, Füchse an einem gut verteilten Bauplatz.
     */
    public int neuesTier(Art art)
    {
        float x, y;
        if (art == Art.FUCHS)
        {
            float[] platz = waehleBauPlatz();
            x = platz[0];
            y = platz[1];
        }
        else
        {
            x = zufall.nextFloat() * breite();
            y = zufall.nextFloat() * hoehe();
        }

        Tier t = new Tier(naechsteId++, art, x, y);

        if (art == Art.FUCHS)
        {
            // Ein Fuchs startet an seinem Bau
            t.bauX = x;
            t.bauY = y;
        }
        else
        {
            // Startbestand: abwechselnd Weibchen und Männchen -> genau halbe-halbe
            t.weiblich = startHasen++ % 2 == 0;
        }

        // Unterschiedlich satt starten, damit nicht alle gleichzeitig hungrig werden
        t.energie = art == Art.HASE
            ? 50f + zufall.nextFloat() * 50f
            : 60f + zufall.nextFloat() * 40f;

        t.maxAlterTicks = zufaelligeLebensdauer(art);

        // Der Startbestand ist schon erwachsen und unterschiedlich alt,
        // sonst würden alle Starttiere im selben Jahr an Altersschwäche sterben
        long startAlter = erwachsenTicks(art) + (long) (zufall.nextFloat() * 0.3f * t.maxAlterTicks);
        t.geborenTick = tick - startAlter;
        t.erwachsenAbTick = t.geborenTick + erwachsenTicks(art);

        tiere.put(t.id, t);
        return t.id;
    }

    /**
     * Legt den Körper eines neugeborenen Tieres neben der Mutter an.
     * Noch NICHT in 'tiere' eintragen – das macht tick() nach der Schleife
     * (während man über eine Map läuft, darf man nichts hinzufügen).
     */
    private Tier jungesTier(Tier mutter)
    {
        // Etwas neben der Mutter, aber auf der Karte
        float x = Math.max(0, Math.min(breite(), mutter.x + (zufall.nextFloat() - 0.5f)));
        float y = Math.max(0, Math.min(hoehe(), mutter.y + (zufall.nextFloat() - 0.5f)));

        Tier j = new Tier(naechsteId++, mutter.art, x, y);
        j.mutterId = mutter.id;
        j.energie = JUNGE_START_ENERGIE;
        j.maxAlterTicks = zufaelligeLebensdauer(mutter.art);
        j.geborenTick = tick;
        j.erwachsenAbTick = tick + erwachsenTicks(mutter.art);

        if (mutter.art == Art.HASE)
        {
            j.liegtBisTick = tick + LIEGE_TICKS;   // erst mal still liegen
            j.weiblich = zufall.nextBoolean();     // Geschlecht: 50 : 50
        }
        else
        {
            j.bauX = mutter.bauX;                  // Fuchswelpen wohnen im Bau der Mutter (Stufe 5)
            j.bauY = mutter.bauY;
        }
        return j;
    }

    /** Lebensdauer in Ticks: 60–120 % des Durchschnitts der Art. */
    private long zufaelligeLebensdauer(Art art)
    {
        float jahre = art == Art.HASE ? HASE_LEBENSDAUER_JAHRE : FUCHS_LEBENSDAUER_JAHRE;
        return (long) (jahre * Kalender.TICKS_PRO_JAHR * (0.6f + 0.6f * zufall.nextFloat()));
    }

    /** Wie viele Ticks ein Tier dieser Art braucht, bis es erwachsen ist. */
    private static long erwachsenTicks(Art art)
    {
        float jahre = art == Art.HASE ? HASE_ERWACHSEN_JAHRE : FUCHS_ERWACHSEN_JAHRE;
        return (long) (jahre * Kalender.TICKS_PRO_JAHR);
    }

    /** Liegt das Tier gerade still in der Sasse (Junghase in der Liegephase)? */
    private boolean liegt(Tier t)
    {
        return tick < t.liegtBisTick;
    }

    /** Darf dieser Hase gerade keinen Busch betreten (muss raus oder Sperre läuft)? */
    private boolean buschGesperrt(Tier t)
    {
        return t.mussRaus || tick < t.buschSperreBis;
    }

    /** Ist das Tier schon erwachsen? */
    private boolean erwachsen(Tier t)
    {
        return tick >= t.erwachsenAbTick;
    }

    /** Ist gerade Paarungszeit (Frühling oder Sommer)? */
    private boolean paarungszeit()
    {
        Jahreszeit jz = jahreszeit();
        return jz == Jahreszeit.FRUEHLING || jz == Jahreszeit.SOMMER;
    }

    /** Trägt dieses Weibchen gerade Junge aus? */
    private boolean traechtig(Tier t)
    {
        return t.wurfTick >= 0;
    }

    /**
     * Ist dieser Hase gerade bereit zur Paarung?
     * Beide: erwachsen, Paarungszeit, satt genug.
     * Weibchen: nicht trächtig und nicht mehr am Säugen (WURF_PAUSE).
     * Männchen: letzte Paarung lange genug her (MAENNCHEN_PAUSE).
     */
    private boolean paarungsbereit(Tier t)
    {
        if (t.art != Art.HASE || !erwachsen(t) || !paarungszeit() || t.energie < PAARUNG_MIN_ENERGIE)
            return false;
        if (t.weiblich)
            return !traechtig(t) && tick - t.letzterWurfTick >= WURF_PAUSE;
        return tick - t.letztePaarungTick >= MAENNCHEN_PAUSE;
    }

    /**
     * Zwei Hasen versuchen sich zu paaren. Die Welt entscheidet eindeutig
     * (wie beim Fangen): Nur ein Männchen und ein Weibchen, beide bereit,
     * nah genug beieinander. Danach ist das Weibchen trächtig.
     *
     * @return true, wenn die Paarung geklappt hat
     */
    public boolean paaren(int id, int partnerId)
    {
        Tier a = tiere.get(id);
        Tier b = tiere.get(partnerId);
        if (a == null || b == null || a == b)
            return false;
        if (a.weiblich == b.weiblich)
            return false;   // nur Männchen + Weibchen
        if (!paarungsbereit(a) || !paarungsbereit(b))
            return false;   // prüft auch: beides Hasen, erwachsen, Paarungszeit
        if (abstand(a.x, a.y, b.x, b.y) > PAARUNGS_RADIUS)
            return false;

        Tier weibchen = a.weiblich ? a : b;
        Tier maennchen = a.weiblich ? b : a;
        weibchen.wurfTick = tick + TRAGZEIT_TICKS;
        maennchen.letztePaarungTick = tick;
        return true;
    }

    /**
     * Sucht einen Bauplatz, der möglichst weit von allen anderen Bauen entfernt ist
     * ("bester von 30 Kandidaten"). Dadurch verteilen sich die Baue über die Karte.
     * Baue liegen nicht im Busch und halten Abstand zum Rand.
     */
    private float[] waehleBauPlatz()
    {
        float[] bester = { breite() / 2, hoehe() / 2, 0 };   // Notlösung: Kartenmitte
        float besterAbstand = -1;

        for (int i = 0; i < 30; i++)
        {
            float x = BAU_RAND + zufall.nextFloat() * (breite() - 2 * BAU_RAND);
            float y = BAU_RAND + zufall.nextFloat() * (hoehe() - 2 * BAU_RAND);
            if (istHecke(x, y))
                continue;

            // Abstand zum nächsten schon vorhandenen Bau
            float naechsterBau = Float.MAX_VALUE;
            for (Tier t : tiere.values())
                if (t.art == Art.FUCHS && !t.abwandern)
                    naechsterBau = Math.min(naechsterBau, abstand(x, y, t.bauX, t.bauY));

            if (naechsterBau > besterAbstand)
            {
                besterAbstand = naechsterBau;
                bester = new float[] { x, y, naechsterBau };
            }
        }
        return bester;
    }

    /** Lebt das Tier mit dieser ID noch? */
    public boolean lebt(int id)
    {
        return tiere.containsKey(id);
    }

    /** Ein Tier möchte zu (x, y). Die Bewegung passiert erst in tick(). */
    public void setzeZiel(int id, float x, float y)
    {
        Tier t = tiere.get(id);
        if (t == null)
            return;
        if (liegt(t))
        {
            // Ein Junghase in der Liegephase kann noch nicht laufen -> "Ziel = hier"
            x = t.x;
            y = t.y;
        }
        t.zielX = Math.max(0, Math.min(breite(), x)); // nicht aus der Welt laufen
        t.zielY = Math.max(0, Math.min(hoehe(), y));
        t.unterwegs = true;
        t.lauert = false;   // wer sich bewegt, lauert nicht mehr

        // Merken, ob schon beim Loslaufen etwas Wichtiges in Sicht war
        t.sahWichtigesBeimStart = siehtWichtiges(t);
    }

    /**
     * Ein Fuchs duckt sich und wartet einen Tick (Lauern).
     * Solange er lauert, sehen Hasen ihn nur aus nächster Nähe.
     * Jede Bewegung (setzeZiel) beendet das Lauern wieder.
     *
     * @return false, wenn das Tier kein lebender Fuchs ist
     */
    public boolean lauern(int id)
    {
        Tier t = tiere.get(id);
        if (t == null || t.art != Art.FUCHS)
            return false;
        setzeZiel(id, t.x, t.y);   // "Ziel = hier" -> im nächsten Tick erledigt
        t.lauert = true;           // erst NACH setzeZiel, weil setzeZiel das Lauern beendet
        return true;
    }

    /**
     * Ansprung aus der Lauer: wie setzeZiel, aber für kurze Zeit mit Sprint.
     * Regel der Welt: Ein Ansprung ist NUR aus der Lauer heraus möglich.
     *
     * @return false, wenn das Tier kein lauernder Fuchs ist
     */
    public boolean springeAn(int id, float x, float y)
    {
        Tier t = tiere.get(id);
        if (t == null || t.art != Art.FUCHS || !t.lauert)
            return false;
        setzeZiel(id, x, y);         // beendet das Lauern
        t.sprintTicks = SPRINT_TICKS;
        return true;
    }

    /**
     * Ein Hase frisst einen Tick lang Gras an seiner Position.
     * Das Gras in der Zelle nimmt ab (sichtbare Fraßspur), die Energie steigt.
     *
     * @return false, wenn kein lebender Hase, im Busch, liegender Junghase oder kein Gras da
     */
    public boolean fressen(int id)
    {
        Tier t = tiere.get(id);
        if (t == null || t.art != Art.HASE || istHecke(t.x, t.y) || liegt(t))
            return false;   // liegende Junghasen werden gesäugt, fressen noch kein Gras

        int sx = zelleX(t.x), sy = zelleY(t.y);
        float menge = Math.min(BISS, vegetation[sx][sy]);
        if (menge <= 0)
            return false;

        vegetation[sx][sy] -= menge;
        float naehrwert = jahreszeit() == Jahreszeit.WINTER ? WINTER_NAEHRWERT : 1f;   // Schnee scharren kostet Kraft
        t.energie = Math.min(100f, t.energie + menge * ENERGIE_PRO_GRAS * naehrwert);
        setzeZiel(id, t.x, t.y);   // Fressen dauert einen Tick
        return true;
    }

    // ------------------------------------------------------------------
    // Sehen
    // ------------------------------------------------------------------

    /**
     * Die eine Sichtregel für alles: Kann 'betrachter' das Tier 'o' sehen?
     * - nur im eigenen Sichtradius
     * - Füchse sehen keine Hasen, die im Busch sitzen
     * - Hasen sehen einen lauernden Fuchs nur aus nächster Nähe
     * - Füchse sehen einen liegenden Junghasen nur aus nächster Nähe (Tarnung)
     */
    private boolean kannSehen(Tier betrachter, Tier o)
    {
        if (o == betrachter)
            return false;
        float d = abstand(betrachter.x, betrachter.y, o.x, o.y);
        if (d > betrachter.art.sicht)
            return false;
        if (betrachter.art == Art.FUCHS && o.art == Art.HASE && istHecke(o.x, o.y))
            return false;
        if (betrachter.art == Art.HASE && o.art == Art.FUCHS && o.lauert && d > LAUER_SICHTWEITE)
            return false;
        if (betrachter.art == Art.FUCHS && o.art == Art.HASE && liegt(o) && d > JUNGHASE_SICHTWEITE)
            return false;
        return true;
    }

    /**
     * Sieht das Tier gerade etwas, worauf es sofort reagieren sollte?
     * Fuchs: einen Hasen (Beute). Hase: einen Fuchs (Gefahr).
     */
    private boolean siehtWichtiges(Tier t)
    {
        Art gesucht = t.art == Art.FUCHS ? Art.HASE : Art.FUCHS;
        for (Tier o : tiere.values())
            if (o.art == gesucht && kannSehen(t, o))
                return true;
        return false;
    }

    /**
     * Was kann dieses Tier gerade sehen bzw. spüren?
     * Andere Tiere, Büsche in Sichtweite, der nächste Busch (für Hasen:
     * der nächste Busch, in dem noch Platz ist),
     * dazu die eigene Energie und (für Hasen) die beste Grasstelle.
     */
    public Wahrnehmung wahrnehmung(int id)
    {
        Tier t = tiere.get(id);
        if (t == null)
            return Wahrnehmung.tot();

        // Andere Tiere in Sichtweite (gleiche Regel wie bei der Unterbrechung)
        List<Sichtung> gesehen = new ArrayList<>();
        for (Tier o : tiere.values())
        {
            if (!kannSehen(t, o))
                continue;
            gesehen.add(new Sichtung(o.id, o.art, o.x, o.y, abstand(t.x, t.y, o.x, o.y),
                o.weiblich, paarungsbereit(o)));
        }

        // Alle Zellen in Sichtweite durchgehen: Büsche sammeln, nächsten Busch
        // und (für Hasen) die beste Grasstelle finden
        List<Punkt> buesche = new ArrayList<>();
        int[][] belegt = t.art == Art.HASE ? belegung() : null;   // nur Hasen brauchen Platz
        float heckeX = Float.NaN, heckeY = Float.NaN;
        float futterX = Float.NaN, futterY = Float.NaN;
        float naechsterBusch = Float.MAX_VALUE;
        float bestesFutter = -Float.MAX_VALUE;

        for (int sx = 0; sx < SPALTEN; sx++)
        {
            for (int sy = 0; sy < ZEILEN; sy++)
            {
                float mx = (sx + 0.5f) * ZELLE;   // Mitte der Zelle
                float my = (sy + 0.5f) * ZELLE;
                float d = abstand(t.x, t.y, mx, my);
                if (d > t.art.sicht)
                    continue;

                if (hecke[sx][sy])
                {
                    buesche.add(new Punkt(mx, my));
                    // Als Versteck taugt für einen Hasen nur eine Zelle mit freiem Platz
                    boolean frei = belegt == null || hatPlatz(belegt, sx, sy, t);
                    if (frei && d < naechsterBusch)
                    {
                        naechsterBusch = d;
                        heckeX = mx;
                        heckeY = my;
                    }
                }
                else if (t.art == Art.HASE && vegetation[sx][sy] >= MIN_GRAS)
                {
                    // Viel Gras ist gut, weit weg ist schlecht
                    float punkte = vegetation[sx][sy] - 0.03f * d;
                    if (punkte > bestesFutter)
                    {
                        bestesFutter = punkte;
                        futterX = mx;
                        futterY = my;
                    }
                }
            }
        }

        boolean imBusch = istHecke(t.x, t.y);
        float grasHier = imBusch ? 0f : vegetation[zelleX(t.x)][zelleY(t.y)];

        return new Wahrnehmung(true, t.x, t.y, t.energie, jahreszeit(), liegt(t), erwachsen(t),
            t.weiblich, traechtig(t), paarungsbereit(t),
            imBusch, grasHier,
            heckeX, heckeY, futterX, futterY,
            List.copyOf(gesehen), List.copyOf(buesche),
            t.bauX, t.bauY, t.welpe, t.abwandern,
            t.art == Art.HASE && buschGesperrt(t));
    }

    // ------------------------------------------------------------------
    // Fangen
    // ------------------------------------------------------------------

    /**
     * Ein Fuchs versucht, einen Hasen zu fangen.
     * Die Welt entscheidet eindeutig: Ein Hase kann nur einmal gefressen werden.
     */
    public boolean fangen(int fuchsId, int haseId)
    {
        Tier fuchs = tiere.get(fuchsId);
        Tier hase = tiere.get(haseId);
        if (fuchs == null || hase == null || fuchs.art != Art.FUCHS || hase.art != Art.HASE)
            return false;
        if (fuchs.welpe)
            return false; // Welpen jagen noch nicht
        if (abstand(fuchs.x, fuchs.y, hase.x, hase.y) > FANG_RADIUS)
            return false;
        if (istHecke(hase.x, hase.y))
            return false; // im Busch sicher
        if (zufall.nextFloat() >= FANG_QUOTE)
        {
            // Fehlgriff: Der Hase schlägt einen Haken und spurtet kurz davon
            hase.sprintTicks = HAKEN_TICKS;
            fuchs.pauseTicks = HAKEN_TICKS;
            fuchs.sprintTicks = 0;
            fehlgriffe++;
            return false;
        }

        tiere.remove(haseId);
        gefressen++;
        fuchs.energie = Math.min(100f, fuchs.energie + FUCHS_ENERGIE_PRO_HASE);
        return true;
    }

    // ------------------------------------------------------------------
    // Tick
    // ------------------------------------------------------------------

    /** Ein Simulationsschritt. */
    public TickErgebnis tick()
    {
        tick++;

        // 1. Umwelt aktualisieren: Gras wächst nach – wie stark, hängt von der Jahreszeit ab
        float wachstum = wachstum();
        for (int sx = 0; sx < SPALTEN; sx++)
            for (int sy = 0; sy < ZEILEN; sy++)
                vegetation[sx][sy] = Math.min(1f, vegetation[sx][sy] + wachstum);

        // 3a. Tiere ein Stück Richtung Ziel bewegen.
        //     Ein Hase kommt nicht in eine Buschzelle, die schon voll ist:
        //     Er bleibt davor stehen und muss neu entscheiden.
        List<Integer> angekommen = new ArrayList<>();
        List<Integer> blockiert = new ArrayList<>();
        int[][] belegt = belegung();
        for (Tier t : tiere.values())
        {
            // Sprint läuft mit der Zeit ab – egal, ob das Tier gerade läuft
            boolean sprintet = t.sprintTicks > 0;
            if (sprintet)
                t.sprintTicks--;

            if (!t.unterwegs)
                continue;
            if (t.pauseTicks > 0)
            {
                t.pauseTicks--;   // nach einem Fehlgriff: still stehen
                continue;
            }

            float tempo = t.art.tempo * (sprintet ? SPRINT_FAKTOR : 1f);
            float dx = t.zielX - t.x;
            float dy = t.zielY - t.y;
            float abstand = (float) Math.sqrt(dx * dx + dy * dy);

            // Wohin käme das Tier in diesem Tick?
            boolean letzterSchritt = abstand <= tempo;
            float neuX = letzterSchritt ? t.zielX : t.x + dx / abstand * tempo;
            float neuY = letzterSchritt ? t.zielY : t.y + dy / abstand * tempo;

            if (t.art == Art.HASE && !liegt(t))
            {
                int alteZelleX = zelleX(t.x), alteZelleY = zelleY(t.y);
                int neueZelleX = zelleX(neuX), neueZelleY = zelleY(neuY);
                boolean zellwechsel = alteZelleX != neueZelleX || alteZelleY != neueZelleY;

                // Busch voll, oder der Hase darf gerade nicht hinein (Sperre nach zu langem
                // Sitzen; von Buschzelle zu Buschzelle darf er weiter, sonst käme er nie raus)
                boolean gesperrt = buschGesperrt(t) && !hecke[alteZelleX][alteZelleY];
                if (zellwechsel && hecke[neueZelleX][neueZelleY]
                    && (gesperrt || belegt[neueZelleX][neueZelleY] >= HASEN_PRO_BUSCHZELLE))
                {
                    // Busch ist voll/gesperrt -> stehen bleiben (bleibt sichtbar für den Fuchs!)
                    t.unterwegs = false;
                    blockiert.add(t.id);
                    continue;
                }

                // Belegung sofort nachführen, damit nicht zwei Hasen im selben
                // Tick den letzten freien Platz bekommen
                if (zellwechsel)
                {
                    if (hecke[alteZelleX][alteZelleY])
                        belegt[alteZelleX][alteZelleY]--;
                    if (hecke[neueZelleX][neueZelleY])
                        belegt[neueZelleX][neueZelleY]++;
                }
            }

            t.x = neuX;
            t.y = neuY;
            if (letzterSchritt)
            {
                t.unterwegs = false;
                angekommen.add(t.id);
            }
        }

        // 3b. Unterbrechen: Wer beim Loslaufen nichts Wichtiges sah,
        //     es jetzt aber sieht, bleibt stehen und soll neu entscheiden.
        List<Integer> unterbrochen = new ArrayList<>(blockiert);   // vor dem vollen Busch gestoppt
        for (Tier t : tiere.values())
        {
            if (t.unterwegs && !t.sahWichtigesBeimStart && siehtWichtiges(t))
            {
                t.unterwegs = false;
                unterbrochen.add(t.id);
            }
        }

        // 3b'. Busch-Uhr der Hasen: Wer zu lange im Busch sitzt, muss raus;
        //      sobald er draußen ist, läuft die Sperre (eine Weile kein Busch).
        for (Tier t : tiere.values())
        {
            if (t.art != Art.HASE || liegt(t))
                continue;
            if (istHecke(t.x, t.y))
            {
                t.buschTicks++;
                if (t.buschTicks >= MAX_IM_BUSCH_TICKS)
                    t.mussRaus = true;
            }
            else
            {
                t.buschTicks = 0;
                if (t.mussRaus)
                {
                    t.mussRaus = false;
                    t.buschSperreBis = tick + BUSCH_SPERRE_TICKS;
                }
            }
        }

        // 3c. Stoffwechsel: alle Tiere werden hungrig
        //     (außer liegende Junghasen – die werden von der Mutter gesäugt)
        //     Fuchswelpen hungern auch nicht – dafür zahlt die Mutter pro Welpe drauf.
        boolean winter = jahreszeit() == Jahreszeit.WINTER;
        Map<Integer, Integer> welpenProMutter = new HashMap<>();
        for (Tier t : tiere.values())
            if (t.welpe)
                welpenProMutter.merge(t.mutterId, 1, Integer::sum);
        for (Tier t : tiere.values())
        {
            if (liegt(t) || t.welpe)
                continue;
            float hunger = t.art == Art.HASE ? HASE_HUNGER : FUCHS_HUNGER;
            if (t.art == Art.HASE && winter)
                hunger *= WINTER_KAELTE;   // Kälte: mehr Energie für Körperwärme
            hunger += welpenProMutter.getOrDefault(t.id, 0) * FUCHS_WELPEN_KOSTEN;   // Welpen füttern
            t.energie = Math.max(0f, t.energie - hunger);
        }

        // 4a. Tote entfernen: verhungert (Energie 0) oder altersschwach
        List<TickErgebnis.Todesfall> gestorben = new ArrayList<>();
        Iterator<Tier> it = tiere.values().iterator();
        while (it.hasNext())
        {
            Tier t = it.next();
            String ursache = null;

            if (t.abwandern && abstand(t.x, t.y, t.bauX, t.bauY) < 0.5f)
            {
                ursache = "abgewandert";   // hat den Kartenrand erreicht
                abgewandert++;
            }
            else if (t.energie <= 0f)
            {
                ursache = "verhungert";
                verhungert++;
            }
            else if (tick - t.geborenTick > t.maxAlterTicks)
            {
                ursache = "altersschwach";
                altersschwach++;
            }

            if (ursache != null)
            {
                it.remove();   // sicher löschen, während wir über die Map laufen
                gestorben.add(new TickErgebnis.Todesfall(t.id, t.art, ursache));
            }
        }

        // 4b. Verwaist: Ist die Mutter tot (gefressen, verhungert, alt), sterben ihre
        //     Junghasen, solange sie noch in der Liegephase sind – niemand säugt sie mehr.
        //     Genauso Fuchswelpen: Ohne Mutter füttert sie niemand.
        //     (Extra Durchlauf, damit die Mutter sicher schon entfernt ist.)
        it = tiere.values().iterator();
        while (it.hasNext())
        {
            Tier t = it.next();
            if ((liegt(t) || t.welpe) && !tiere.containsKey(t.mutterId))
            {
                it.remove();
                verwaist++;
                gestorben.add(new TickErgebnis.Todesfall(t.id, t.art, "verwaist"));
            }
        }

        // 4c. Neugeborene einfügen: Bei wem ist die Tragzeit um?
        //     (Stirbt ein trächtiges Weibchen, sterben die Ungeborenen einfach mit.)
        List<TickErgebnis.Geburt> neu = new ArrayList<>();
        List<Tier> junge = new ArrayList<>();
        int hasen = anzahl(Art.HASE);
        for (Tier t : tiere.values())
        {
            if (!traechtig(t) || tick < t.wurfTick)
                continue;

            t.wurfTick = -1;                               // nicht mehr trächtig
            t.letzterWurfTick = tick;                      // ab jetzt Säugepause
            int wurf = 1 + zufall.nextInt(MAX_WURF);       // 1 bis MAX_WURF Junge
            wurf = Math.max(0, Math.min(wurf, MAX_HASEN - hasen));   // Obergrenze beachten
            for (int i = 0; i < wurf; i++)
            {
                Tier j = jungesTier(t);
                junge.add(j);
                neu.add(new TickErgebnis.Geburt(j.id, j.art, t.id));
            }
            hasen += wurf;
            t.energie = Math.max(1f, t.energie - wurf * WURF_KOSTEN_PRO_JUNGEM);
        }
        // Füchse: einmal im Jahr, im April/Mai, sobald die Mutter gut genährt ist
        float monat = Kalender.monat(tick);
        boolean fuchsWurfzeit = monat >= FUCHS_WURF_VON && monat < FUCHS_WURF_BIS;
        for (Tier t : tiere.values())
        {
            if (!fuchsWurfzeit || t.art != Art.FUCHS || t.welpe || t.abwandern || !erwachsen(t))
                continue;
            if (tick - t.letzterWurfTick < Kalender.TICKS_PRO_JAHR / 2)
                continue;   // dieses Jahr schon geworfen
            if (t.energie < FUCHS_WURF_MIN_ENERGIE)
                continue;   // zu mager – vielleicht später im Mai

            t.letzterWurfTick = tick;
            int wurf = t.energie >= FUCHS_WURF_GROSS_ENERGIE ? 2 : 1;
            for (int i = 0; i < wurf; i++)
            {
                Tier j = jungesTier(t);
                j.welpe = true;
                junge.add(j);
                neu.add(new TickErgebnis.Geburt(j.id, j.art, t.id));
            }
        }

        for (Tier j : junge)
            tiere.put(j.id, j);   // erst jetzt, nach der Schleife
        geboren += junge.size();

        // 4d. Abwandern: Ab September verlassen die Welpen den Bau der Mutter.
        //     Die Welt sucht einen freien Bauplatz; gibt es keinen, wird der
        //     nächste Kartenrand das Ziel und der Jungfuchs verlässt die Karte.
        if (monat >= FUCHS_ABWANDERN_AB)
        {
            for (Tier t : tiere.values())
            {
                if (!t.welpe)
                    continue;
                t.welpe = false;
                float[] platz = waehleBauPlatz();
                if (platz[2] >= BAU_MIN_ABSTAND)
                {
                    t.bauX = platz[0];
                    t.bauY = platz[1];
                }
                else if (erwachseneImBau(t.bauX, t.bauY) < FUECHSE_PRO_BAU)
                {
                    // Kein neuer Platz, aber im Bau der Mutter ist noch Platz: er bleibt
                }
                else
                {
                    t.abwandern = true;
                    float[] rand = naechsterRandpunkt(t.x, t.y);
                    t.bauX = rand[0];
                    t.bauY = rand[1];
                }
            }
        }

        return new TickErgebnis(angekommen, unterbrochen, gestorben, neu);
    }

    /** Wie viele Füchse (keine Welpen, keine Abwanderer) wohnen in diesem Bau? */
    private int erwachseneImBau(float bx, float by)
    {
        int n = 0;
        for (Tier t : tiere.values())
            if (t.art == Art.FUCHS && !t.welpe && !t.abwandern && t.bauX == bx && t.bauY == by)
                n++;
        return n;
    }

    /** Der nächste Punkt auf dem Kartenrand – dorthin verschwindet ein Abwanderer. */
    private float[] naechsterRandpunkt(float x, float y)
    {
        float links = x, rechts = breite() - x, unten = y, oben = hoehe() - y;
        float min = Math.min(Math.min(links, rechts), Math.min(unten, oben));
        if (min == links)
            return new float[] { 0, y };
        if (min == rechts)
            return new float[] { breite(), y };
        if (min == unten)
            return new float[] { x, 0 };
        return new float[] { x, hoehe() };
    }

    /** Wie viele Tiere dieser Art gerade leben. */
    private int anzahl(Art art)
    {
        int n = 0;
        for (Tier t : tiere.values())
            if (t.art == art)
                n++;
        return n;
    }

    // ------------------------------------------------------------------
    // Zeit
    // ------------------------------------------------------------------

    /** Aktuelle Jahreszeit (aus der Tick-Nummer berechnet). */
    public Jahreszeit jahreszeit()
    {
        return Kalender.jahreszeit(tick);
    }

    /** Graswachstum pro Tick in der aktuellen Jahreszeit. */
    private float wachstum()
    {
        return switch (jahreszeit())
        {
            case FRUEHLING -> WACHSTUM_FRUEHLING;
            case SOMMER -> WACHSTUM_SOMMER;
            case HERBST -> WACHSTUM_HERBST;
            case WINTER -> WACHSTUM_WINTER;
        };
    }

    // ------------------------------------------------------------------
    // Anzeige und Abfragen
    // ------------------------------------------------------------------

    /**
     * Erstellt eine Kopie des aktuellen Zustands für die Anzeige.
     *
     * @param pausiert ob die Simulation gerade angehalten ist (weiß nur der UmweltAgent)
     * @param tempo    Zeitraffer-Faktor (1, 2 oder 5 – weiß nur der UmweltAgent)
     */
    public Schnappschuss schnappschuss(boolean pausiert, int tempo)
    {
        float[][] veg = new float[SPALTEN][];
        boolean[][] hk = new boolean[SPALTEN][];
        for (int sx = 0; sx < SPALTEN; sx++)
        {
            veg[sx] = vegetation[sx].clone();
            hk[sx] = hecke[sx].clone();
        }

        // Positionen nach Art getrennt sammeln
        List<Float> hasen = new ArrayList<>();
        List<Boolean> versteckt = new ArrayList<>();
        List<Boolean> jung = new ArrayList<>();
        List<Boolean> liegend = new ArrayList<>();
        List<Float> fuechse = new ArrayList<>();
        List<Boolean> lauernd = new ArrayList<>();
        List<Boolean> welpen = new ArrayList<>();
        List<Float> baue = new ArrayList<>();
        int traechtige = 0;
        for (Tier t : tiere.values())
        {
            if (t.art == Art.HASE)
            {
                if (traechtig(t))
                    traechtige++;
                hasen.add(t.x);
                hasen.add(t.y);
                versteckt.add(istHecke(t.x, t.y));
                jung.add(!erwachsen(t));
                liegend.add(liegt(t));
            }
            else
            {
                fuechse.add(t.x);
                fuechse.add(t.y);
                lauernd.add(t.lauert);
                welpen.add(t.welpe);
                // Ein Abwanderer hat keinen Bau mehr (sein "Bau" ist nur ein Punkt am Rand)
                baue.add(t.abwandern ? Float.NaN : t.bauX);
                baue.add(t.abwandern ? Float.NaN : t.bauY);
            }
        }

        return new Schnappschuss(tick, veg, hk,
            zuArray(hasen), zuBoolArray(versteckt), zuBoolArray(jung), zuBoolArray(liegend),
            traechtige,
            zuArray(fuechse), zuBoolArray(lauernd), zuBoolArray(welpen), zuArray(baue),
            geboren, gefressen, verhungert, altersschwach, verwaist, abgewandert, pausiert, tempo);
    }

    private static float[] zuArray(List<Float> liste)
    {
        float[] a = new float[liste.size()];
        for (int i = 0; i < a.length; i++)
            a[i] = liste.get(i);
        return a;
    }

    private static boolean[] zuBoolArray(List<Boolean> liste)
    {
        boolean[] a = new boolean[liste.size()];
        for (int i = 0; i < a.length; i++)
            a[i] = liste.get(i);
        return a;
    }

    /** Spalte der Zelle, in der x (Meter) liegt. */
    private static int zelleX(float x)
    {
        return Math.min(SPALTEN - 1, Math.max(0, (int) (x / ZELLE)));
    }

    /** Zeile der Zelle, in der y (Meter) liegt. */
    private static int zelleY(float y)
    {
        return Math.min(ZEILEN - 1, Math.max(0, (int) (y / ZELLE)));
    }

    private static float abstand(float x1, float y1, float x2, float y2)
    {
        float dx = x2 - x1, dy = y2 - y1;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Wie viele Angriffe seit Start gescheitert sind (Hase entwischt). */
    public int getFehlgriffe() { return fehlgriffe; }

    public float breite() { return SPALTEN * ZELLE; }
    public float hoehe()  { return ZEILEN * ZELLE; }
    public long getTick() { return tick; }
    public float getX(int id) { return tiere.get(id).x; }
    public float getY(int id) { return tiere.get(id).y; }
}