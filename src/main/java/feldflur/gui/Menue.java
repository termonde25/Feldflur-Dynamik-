package feldflur.gui;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

import feldflur.welt.Kalender;
import feldflur.welt.Schnappschuss;

/**
 * Aufklappbares Menü oben links (Knopf mit drei Strichen).
 *
 * Geschlossen: nur der Knopf und eine kleine Info (Datum, Jahreszeit, Tempo).
 * Offen: Panel von links mit Datum, Steuerung (Pause, Tempo), Bestand
 * und Zählern seit Start.
 *
 * Bauweise "Immediate Mode": Das Menü wird jedes Bild komplett neu gezeichnet,
 * und ein Knopf prüft beim Zeichnen selbst, ob er gerade angeklickt wurde.
 * Weil ShapeRenderer (Flächen) und SpriteBatch (Text) nicht gleichzeitig
 * laufen dürfen, merkt sich das Menü beim Flächenzeichnen alle Texte und
 * schreibt sie danach in einem zweiten Durchgang.
 *
 * Das Menü schickt keine Befehle selbst, sondern meldet sie an die
 * {@link Steuerung} – die Anzeige reicht sie an den UmweltAgenten weiter.
 */
class Menue
{
    /** Was das Menü auslösen kann. */
    interface Steuerung
    {
        void schaltePause();

        /** @param stufe 0 = x1, 1 = x2, 2 = x5 */
        void setzeTempo(int stufe);
    }

    // ---------- Maße (logische Pixel) ----------
    private static final float PANEL_BREITE = 290;
    private static final float RAND = 22;           // Innenabstand im Panel
    private static final float KNOPF = 40;          // Größe des Menüknopfs
    private static final float KNOPF_ABSTAND = 12;  // Abstand des Menüknopfs zum Fensterrand

    /** So schnell gleitet das Panel auf/zu (Anteil pro Sekunde). */
    private static final float GLEIT_TEMPO = 7f;

    // ---------- Farben (passend zu Hecken und Sandbeige der Karte) ----------
    private static final Color PANEL = new Color(0.09f, 0.11f, 0.08f, 0.94f);
    private static final Color KNOPF_FARBE = new Color(0.17f, 0.21f, 0.14f, 1);
    private static final Color KNOPF_UEBER = new Color(0.26f, 0.32f, 0.21f, 1);
    private static final Color AKZENT = new Color(0.86f, 0.66f, 0.26f, 1);   // Gold: aktiver Knopf
    private static final Color TEXT = new Color(0.95f, 0.92f, 0.82f, 1);
    private static final Color TEXT_DUNKEL = new Color(0.12f, 0.11f, 0.07f, 1);
    private static final Color GEDAEMPFT = new Color(0.68f, 0.68f, 0.58f, 1);
    private static final Color UEBERSCHRIFT = new Color(0.62f, 0.74f, 0.48f, 1);
    private static final Color LINIE = new Color(0.24f, 0.29f, 0.20f, 1);
    private static final Color HASE = new Color(0.55f, 0.35f, 0.15f, 1);    // wie auf der Karte
    private static final Color FUCHS = new Color(0.85f, 0.1f, 0.1f, 1);

    private final Steuerung steuerung;
    private final Schriften schriften;
    private final GlyphLayout textMass = new GlyphLayout();

    private boolean offen = false;
    private float anteil = 0f;   // 0 = ganz zu, 1 = ganz offen (für das Gleiten)

    // Maus in diesem Bild (logische Pixel, Ursprung unten links)
    private float mausX, mausY;
    private boolean klick;

    /** Ein Text, der im zweiten Durchgang geschrieben wird (y = Oberkante der Großbuchstaben). */
    private record Text(String inhalt, float x, float y, Color farbe, BitmapFont schrift)
    {
    }

    private final List<Text> texte = new ArrayList<>();

    Menue(Steuerung steuerung, Schriften schriften)
    {
        this.steuerung = steuerung;
        this.schriften = schriften;
    }

    void umschalten()
    {
        offen = !offen;
    }

    void schliessen()
    {
        offen = false;
    }

    /**
     * Zeichnet Menüknopf, Info bzw. Panel und wertet Klicks aus.
     * Erwartet eine Kamera in logischen Pixeln (Ursprung unten links) für beide Stifte.
     */
    void zeichne(Schnappschuss s, ShapeRenderer stift, SpriteBatch textStift, float breite, float hoehe)
    {
        // Maus und Klick dieses Bildes (libGDX zählt y von oben -> umrechnen)
        mausX = Gdx.input.getX();
        mausY = hoehe - Gdx.input.getY();
        klick = Gdx.input.justTouched();

        // Panel gleitet weich auf/zu
        float ziel = offen ? 1f : 0f;
        float schritt = GLEIT_TEMPO * Gdx.graphics.getDeltaTime();
        anteil = anteil < ziel ? Math.min(ziel, anteil + schritt) : Math.max(ziel, anteil - schritt);

        texte.clear();
        stift.begin(ShapeRenderer.ShapeType.Filled);

        if (anteil > 0f)
            zeichnePanel(s, stift, hoehe);
        if (anteil < 0.5f)
            zeichneInfo(s, stift, hoehe);
        zeichneMenueKnopf(stift, hoehe);

        stift.end();

        // Zweiter Durchgang: alle Texte
        textStift.begin();
        for (Text t : texte)
        {
            t.schrift().setColor(t.farbe());
            t.schrift().draw(textStift, t.inhalt(), t.x(), t.y());
        }
        textStift.end();
    }

    // ------------------------------------------------------------------
    // Teile
    // ------------------------------------------------------------------

    /** Der Knopf oben links: drei Striche (zu) bzw. ein X (offen). */
    private void zeichneMenueKnopf(ShapeRenderer stift, float hoehe)
    {
        float x = KNOPF_ABSTAND, y = hoehe - KNOPF_ABSTAND - KNOPF;
        boolean ueber = drin(x, y, KNOPF, KNOPF);
        stift.setColor(ueber ? KNOPF_UEBER : KNOPF_FARBE);
        rundesRechteck(stift, x, y, KNOPF, KNOPF, 8);

        stift.setColor(TEXT);
        float mx = x + KNOPF / 2, my = y + KNOPF / 2;
        if (anteil > 0.5f)
        {
            stift.rectLine(mx - 7, my - 7, mx + 7, my + 7, 2.5f);   // X
            stift.rectLine(mx - 7, my + 7, mx + 7, my - 7, 2.5f);
        }
        else
        {
            for (int i = -1; i <= 1; i++)                              // drei Striche
                stift.rectLine(mx - 9, my + i * 6, mx + 9, my + i * 6, 2.5f);
        }

        if (ueber && klick)
            umschalten();
    }

    /**
     * Geschlossenes Menü: Info-Kärtchen neben dem Knopf.
     *   "Oktober · Jahr 1   Herbst  |  x5"   (bzw. "Pause" in Gold)
     */
    private void zeichneInfo(Schnappschuss s, ShapeRenderer stift, float hoehe)
    {
        String datum = monat(s) + " · Jahr " + Kalender.jahr(s.tick());
        String jahreszeit = jahreszeit(s);
        String tempo = s.pausiert() ? "Pause" : "x" + s.tempo();

        float innen = 14, luecke = 10;
        float bDatum = breite(schriften.fett, datum);
        float bZeit = breite(schriften.normal, jahreszeit);
        float bTempo = breite(schriften.fett, tempo);
        float b = innen + bDatum + luecke + bZeit + luecke + 1 + luecke + bTempo + innen;

        float x = KNOPF_ABSTAND + KNOPF + 8, y = hoehe - KNOPF_ABSTAND - KNOPF;
        float my = y + KNOPF / 2;
        stift.setColor(KNOPF_FARBE);
        rundesRechteck(stift, x, y, b, KNOPF, 8);

        float tx = x + innen;
        textMittig(schriften.fett, datum, tx, my, TEXT);
        tx += bDatum + luecke;
        textMittig(schriften.normal, jahreszeit, tx, my, GEDAEMPFT);
        tx += bZeit + luecke;
        stift.setColor(LINIE);
        stift.rect(tx, y + 11, 1, KNOPF - 22);           // feiner Trennstrich
        tx += 1 + luecke;
        textMittig(schriften.fett, tempo, tx, my, s.pausiert() ? AKZENT : TEXT);
    }

    /** Das aufgeklappte Panel mit allen Abschnitten. */
    private void zeichnePanel(Schnappschuss s, ShapeRenderer stift, float hoehe)
    {
        // weich einblenden: am Anfang schnell, zum Ende langsam
        float weich = 1f - (1f - anteil) * (1f - anteil);
        float dx = -PANEL_BREITE * (1f - weich);
        float links = dx + RAND;
        float rechts = dx + PANEL_BREITE - RAND;
        float innen = rechts - links;

        stift.setColor(PANEL);
        stift.rect(dx, 0, PANEL_BREITE, hoehe);

        // Titel neben dem Menüknopf
        textMittig(schriften.titel, "Feldflur-Dynamik", dx + KNOPF_ABSTAND + KNOPF + 14,
                   hoehe - KNOPF_ABSTAND - KNOPF / 2, TEXT);

        float y = hoehe - KNOPF_ABSTAND - KNOPF - 34;

        // --- Datum ---
        text(schriften.gross, monat(s) + ", Jahr " + Kalender.jahr(s.tick()), links, y, TEXT);
        y -= 28;
        text(schriften.normal, jahreszeit(s), links, y, GEDAEMPFT);
        y -= 36;

        // --- Steuerung ---
        y = ueberschrift(stift, "STEUERUNG", links, innen, y);
        float h = 34, tempoB = 46, luecke = 6;
        float pauseB = innen - 3 * tempoB - 2 * luecke - 10;
        if (knopf(stift, links, y - h, pauseB, h, s.pausiert() ? "Weiter" : "Pause", false,
                  s.pausiert() ? Symbol.PLAY : Symbol.PAUSE))
            steuerung.schaltePause();
        int[] faktoren = { 1, 2, 5 };
        for (int i = 0; i < 3; i++)
        {
            float tx = links + pauseB + 10 + i * (tempoB + luecke);
            if (knopf(stift, tx, y - h, tempoB, h, "x" + faktoren[i], s.tempo() == faktoren[i], Symbol.KEINS))
                steuerung.setzeTempo(i);
        }
        y -= h + 34;

        // --- Bestand ---
        int junge = zaehle(s.hasenJung());
        int welpen = zaehle(s.fuchsWelpe());
        y = ueberschrift(stift, "BESTAND", links, innen, y);
        y = zeileMitPunkt(stift, HASE, "Hasen", s.hasenXY().length / 2, links, rechts, y);
        text(schriften.normal, junge + " jung · " + s.traechtig() + " trächtig", links + 20, y, GEDAEMPFT);
        y -= 30;
        y = zeileMitPunkt(stift, FUCHS, "Füchse", s.fuchsXY().length / 2, links, rechts, y);
        text(schriften.normal, welpen + (welpen == 1 ? " Welpe" : " Welpen"), links + 20, y, GEDAEMPFT);
        y -= 38;

        // --- Seit Start (zwei Spalten) ---
        y = ueberschrift(stift, "SEIT START", links, innen, y);
        float mitte = links + innen / 2 + 10;
        String[][] zaehler = {
            { "Geboren", "" + s.geboren(), "Abgewandert", "" + s.abgewandert() },
            { "Gefressen", "" + s.gefressen(), "Verhungert", "" + s.verhungert() },
            { "Alt", "" + s.altersschwach(), "Verwaist", "" + s.verwaist() },
        };
        for (String[] z : zaehler)
        {
            text(schriften.normal, z[0], links, y, GEDAEMPFT);
            textRechts(schriften.fett, z[1], mitte - 20, y, TEXT);
            text(schriften.normal, z[2], mitte, y, GEDAEMPFT);
            textRechts(schriften.fett, z[3], rechts, y, TEXT);
            y -= 24;
        }
    }

    // ------------------------------------------------------------------
    // Bausteine
    // ------------------------------------------------------------------

    private enum Symbol { KEINS, PLAY, PAUSE }

    /**
     * Ein Knopf: zeichnet sich (mit Hover-Farbe) und meldet, ob er in diesem
     * Bild angeklickt wurde.
     */
    private boolean knopf(ShapeRenderer stift, float x, float y, float b, float h,
                          String text, boolean aktiv, Symbol symbol)
    {
        boolean ueber = drin(x, y, b, h);
        stift.setColor(aktiv ? AKZENT : ueber ? KNOPF_UEBER : KNOPF_FARBE);
        rundesRechteck(stift, x, y, b, h, 7);
        Color farbe = aktiv ? TEXT_DUNKEL : TEXT;
        float tb = breite(schriften.fett, text);
        float my = y + h / 2;

        if (symbol == Symbol.KEINS)
        {
            textMittig(schriften.fett, text, x + (b - tb) / 2, my, farbe);
        }
        else
        {
            // Symbol links vom Text, beides zusammen mittig
            float sx = x + (b - (10 + 8 + tb)) / 2;
            stift.setColor(farbe);
            if (symbol == Symbol.PLAY)
                stift.triangle(sx, my - 6, sx, my + 6, sx + 10, my);
            else
            {
                stift.rect(sx + 1, my - 6, 3, 12);
                stift.rect(sx + 6, my - 6, 3, 12);
            }
            textMittig(schriften.fett, text, sx + 18, my, farbe);
        }
        return ueber && klick;
    }

    /** Abschnittsüberschrift mit feiner Linie darunter. @return neue y-Position */
    private float ueberschrift(ShapeRenderer stift, String text, float x, float b, float y)
    {
        text(schriften.klein, text, x, y, UEBERSCHRIFT);
        stift.setColor(LINIE);
        stift.rect(x, y - 16, b, 1);
        return y - 30;
    }

    /** Zeile "● Name ........ Zahl". @return neue y-Position */
    private float zeileMitPunkt(ShapeRenderer stift, Color punkt, String name, int zahl,
                                float links, float rechts, float y)
    {
        BitmapFont f = schriften.fett;
        stift.setColor(punkt);
        stift.circle(links + 6, y - f.getCapHeight() / 2, 5.5f, 20);
        text(f, name, links + 20, y, TEXT);
        textRechts(f, "" + zahl, rechts, y, TEXT);
        return y - 22;
    }

    /** Rechteck mit runden Ecken (nur für undurchsichtige Farben – Teile überlappen sich). */
    private static void rundesRechteck(ShapeRenderer stift, float x, float y, float b, float h, float r)
    {
        stift.rect(x + r, y, b - 2 * r, h);
        stift.rect(x, y + r, r, h - 2 * r);
        stift.rect(x + b - r, y + r, r, h - 2 * r);
        stift.circle(x + r, y + r, r, 16);
        stift.circle(x + b - r, y + r, r, 16);
        stift.circle(x + r, y + h - r, r, 16);
        stift.circle(x + b - r, y + h - r, r, 16);
    }

    // ---------- Text (wird gesammelt, später gezeichnet) ----------

    /** Text links bei x, Oberkante der Großbuchstaben bei y. */
    private void text(BitmapFont schrift, String text, float x, float y, Color farbe)
    {
        texte.add(new Text(text, x, y, farbe, schrift));
    }

    /** Text rechtsbündig an x. */
    private void textRechts(BitmapFont schrift, String text, float x, float y, Color farbe)
    {
        texte.add(new Text(text, x - breite(schrift, text), y, farbe, schrift));
    }

    /** Text links bei x, senkrecht mittig um my. */
    private void textMittig(BitmapFont schrift, String text, float x, float my, Color farbe)
    {
        texte.add(new Text(text, x, my + schrift.getCapHeight() / 2, farbe, schrift));
    }

    private float breite(BitmapFont schrift, String text)
    {
        textMass.setText(schrift, text);
        return textMass.width;
    }

    // ---------- Hilfen ----------

    private boolean drin(float x, float y, float b, float h)
    {
        return mausX >= x && mausX <= x + b && mausY >= y && mausY <= y + h;
    }

    /** Monatsname mit Umlaut (der Kalender schreibt "Maerz", weil die alte Schrift keine Umlaute hatte). */
    private static String monat(Schnappschuss s)
    {
        return Kalender.monatsName(s.tick()).replace("Maerz", "März");
    }

    private static String jahreszeit(Schnappschuss s)
    {
        return Kalender.jahreszeit(s.tick()).anzeige.replace("Fruehling", "Frühling");
    }

    private static int zaehle(boolean[] werte)
    {
        int n = 0;
        for (boolean w : werte)
            if (w)
                n++;
        return n;
    }
}
