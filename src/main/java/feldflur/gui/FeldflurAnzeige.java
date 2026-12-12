package feldflur.gui;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.ScreenUtils;

import feldflur.umwelt.SchnappschussKanal;
import feldflur.umwelt.UmweltAgent;
import feldflur.welt.Jahreszeit;
import feldflur.welt.Kalender;
import feldflur.welt.Schnappschuss;
import feldflur.welt.Welt;
import jadex.core.IComponentHandle;

/**
 * libGDX-Fenster. Zeichnet nur den aktuellen Schnappschuss,
 * greift nie direkt auf Welt oder Agenten zu.
 *
 * Aufteilung des Fensters:
 *   oben  – das Feld (100 x 60 m), Grasfarbe je nach Jahreszeit
 *   unten – Statusleiste (2 Zeilen): Datum, Bestand, Tastenhilfe / Geburten, Tote
 *
 * Tasten:
 *   Leertaste – Pause an/aus
 *   1 / 2 / 3 – Tempo x1 / x2 / x5
 */
public class FeldflurAnzeige extends ApplicationAdapter
{
    /** Höhe der Statusleiste in Pixeln (Start.java macht das Fenster entsprechend höher). */
    public static final int LEISTE_HOEHE = 46;   // zwei Textzeilen

    private final SchnappschussKanal kanal;

    /** Zum Steuern der Umwelt – Befehle laufen über das Handle in den Agenten-Thread. */
    private final IComponentHandle umweltHandle;
    private final UmweltAgent umwelt;

    private OrthographicCamera kamera;        // Feld: rechnet in Metern
    private OrthographicCamera leistenKamera; // Statusleiste: rechnet in Pixeln
    private ShapeRenderer stift;
    private SpriteBatch textStift;
    private BitmapFont schrift;
    private final GlyphLayout textMass = new GlyphLayout();   // misst Textbreiten

    public FeldflurAnzeige(SchnappschussKanal kanal, IComponentHandle umweltHandle, UmweltAgent umwelt)
    {
        this.kanal = kanal;
        this.umweltHandle = umweltHandle;
        this.umwelt = umwelt;
    }

    @Override
    public void create()
    {
        // Feld: 100 x 60 m
        kamera = new OrthographicCamera();
        kamera.setToOrtho(false, Welt.SPALTEN * Welt.ZELLE, Welt.ZEILEN * Welt.ZELLE);

        // Statusleiste: volle Fensterbreite x LEISTE_HOEHE Pixel
        leistenKamera = new OrthographicCamera();
        leistenKamera.setToOrtho(false, Gdx.graphics.getWidth(), LEISTE_HOEHE);

        stift = new ShapeRenderer();
        textStift = new SpriteBatch();
        schrift = new BitmapFont();                    // eingebaute Standardschrift
        schrift.setColor(0.93f, 0.89f, 0.75f, 1);      // helles Sandbeige
    }

    @Override
    public void resize(int breite, int hoehe)
    {
        leistenKamera.setToOrtho(false, breite, LEISTE_HOEHE);
    }

    @Override
    public void render()
    {
        pruefeTasten();

        // Hintergrund = Farbe der Leiste (dunkles Olivgrün, passend zu den Hecken)
        ScreenUtils.clear(0.16f, 0.20f, 0.12f, 1);

        Schnappschuss s = kanal.hole();
        if (s == null)
            return; // Umwelt hat noch keinen Tick gemacht

        int breite = Gdx.graphics.getWidth();
        int hoehe = Gdx.graphics.getHeight();

        // Oberer Bereich: das Feld
        HdpiUtils.glViewport(0, LEISTE_HOEHE, breite, hoehe - LEISTE_HOEHE);
        zeichneFeld(s);

        // Unterer Bereich: die Statusleiste
        HdpiUtils.glViewport(0, 0, breite, LEISTE_HOEHE);
        zeichneLeiste(s, breite);
    }

    /**
     * Tastatur abfragen und Befehle an die Umwelt schicken.
     * WICHTIG: nicht umwelt.schaltePause() direkt aufrufen – das wäre ein
     * zweiter Thread im Agenten. scheduleStep reiht den Befehl in den
     * Agenten-Thread ein (genau wie im Designdokument geplant).
     */
    private void pruefeTasten()
    {
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE))
            umweltHandle.scheduleStep(() -> umwelt.schaltePause());
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1))
            umweltHandle.scheduleStep(() -> umwelt.setzeTempo(0));
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2))
            umweltHandle.scheduleStep(() -> umwelt.setzeTempo(1));
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3))
            umweltHandle.scheduleStep(() -> umwelt.setzeTempo(2));
    }

    /** Raster, Baue, Hasen und Füchse – in Metern. */
    private void zeichneFeld(Schnappschuss s)
    {
        Jahreszeit jahreszeit = Kalender.jahreszeit(s.tick());
        float monat = Kalender.monat(s.tick());
        float schnee = schneeDecke(monat);

        kamera.update();
        stift.setProjectionMatrix(kamera.combined);
        stift.begin(ShapeRenderer.ShapeType.Filled);

        // Raster: Büsche und Gras, Farbe je nach Grasmenge, Jahreszeit und Schnee
        for (int sx = 0; sx < Welt.SPALTEN; sx++)
        {
            for (int sy = 0; sy < Welt.ZEILEN; sy++)
            {
                float rauschen = rauschen(sx, sy);
                if (s.hecke()[sx][sy])
                    setzeBuschFarbe(jahreszeit, monat, schnee, rauschen);
                else
                    setzeGrasFarbe(s.vegetation()[sx][sy], jahreszeit, monat, schnee, rauschen);
                stift.rect(sx * Welt.ZELLE, sy * Welt.ZELLE, Welt.ZELLE, Welt.ZELLE);
            }
        }

        // Fuchsbaue: dunkelbraune Quadrate
        stift.setColor(0.3f, 0.15f, 0.05f, 1);
        float[] b = s.bauXY();
        for (int i = 0; i < b.length; i += 2)
            stift.rect(b[i] - 0.9f, b[i + 1] - 0.9f, 1.8f, 1.8f);

        // Hasen: braun auf dem Feld, hell sandfarben wenn im Busch versteckt.
        // Größe: Erwachsene groß, Jungtiere kleiner, liegende Junghasen winzig und graubraun.
        // Weibchen tragen einen kleinen weißen Punkt, trächtige Weibchen einen großen.
        float[] h = s.hasenXY();
        boolean[] versteckt = s.hasenVersteckt();
        boolean[] jung = s.hasenJung();
        boolean[] liegt = s.hasenLiegt();
        boolean[] weiblich = s.hasenWeiblich();
        boolean[] traechtig = s.hasenTraechtig();
        for (int i = 0; i < versteckt.length; i++)
        {
            float radius = 0.8f;
            if (liegt[i])
            {
                stift.setColor(0.45f, 0.40f, 0.30f, 1);  // getarnt in der Sasse
                radius = 0.45f;
            }
            else
            {
                if (versteckt[i])
                    stift.setColor(0.95f, 0.85f, 0.6f, 1);   // versteckt
                else
                    stift.setColor(0.55f, 0.35f, 0.15f, 1);  // offen sichtbar
                if (jung[i])
                    radius = 0.55f;
            }
            stift.circle(h[i * 2], h[i * 2 + 1], radius, 12);

            // Geschlecht als Punkt in der Mitte (liegende Junghasen ohne – die sind getarnt)
            if (weiblich[i] && !liegt[i])
            {
                stift.setColor(1f, 1f, 1f, 1);   // weiß
                stift.circle(h[i * 2], h[i * 2 + 1], traechtig[i] ? 0.45f : 0.2f, 10);
            }
        }

        // Füchse: rot; auf der Lauer dunkelrot und kleiner (geduckt)
        float[] f = s.fuchsXY();
        boolean[] lauert = s.fuchsLauert();
        for (int i = 0; i < lauert.length; i++)
        {
            if (lauert[i])
            {
                stift.setColor(0.45f, 0.05f, 0.05f, 1);
                stift.circle(f[i * 2], f[i * 2 + 1], 0.9f, 16);
            }
            else
            {
                stift.setColor(0.85f, 0.1f, 0.1f, 1);
                stift.circle(f[i * 2], f[i * 2 + 1], 1.2f, 16);
            }
        }

        stift.end();
    }

    /**
     * Wie dick liegt der Schnee? 0 = kein Schnee, 1 = geschlossene Decke.
     * Dezember: es schneit ein, Januar: volle Decke, Februar: Tauwetter.
     * (Nur Optik – die Spielregel "Gras unter Schnee" steht in der Welt.)
     */
    private static float schneeDecke(float monat)
    {
        if (monat >= 11f)
            return 0.5f + 0.5f * (monat - 11f);    // Dezember: 0.5 -> 1
        if (monat < 1f)
            return 1f;                             // Januar
        if (monat < 2f)
            return 1f - 0.6f * (monat - 1f);       // Februar: 1 -> 0.4
        return 0f;
    }

    /**
     * Fester Zufallswert 0..1 pro Zelle, damit Flächen nicht wie eine Farbe aussehen.
     * Immer derselbe Wert für dieselbe Zelle -> nichts flackert.
     */
    private static float rauschen(int sx, int sy)
    {
        int h = sx * 73856093 ^ sy * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xffff) / 65535f;
    }

    /**
     * Grasfarbe: Grundfarbe von braun (wenig Gras) bis grün (viel Gras),
     * dann je nach Jahreszeit eingefärbt:
     * Frühling frisch, Sommer etwas gelblicher, Herbst ocker bis rostbraun
     * (wird von September bis November kräftiger), Winter unter Schnee.
     */
    private void setzeGrasFarbe(float gras, Jahreszeit jahreszeit, float monat, float schnee, float rauschen)
    {
        float r = 0.55f - 0.35f * gras;
        float g = 0.45f + 0.15f * gras;
        float b = 0.25f - 0.10f * gras;

        // Farbton der Jahreszeit und wie stark er eingemischt wird
        float tr, tg, tb, anteil;
        switch (jahreszeit)
        {
            case SOMMER -> { tr = 0.55f; tg = 0.55f; tb = 0.20f; anteil = 0.15f; }
            case HERBST ->
            {
                // von goldgelb (September) zu rostbraun (November), Zellen leicht verschieden
                float spaet = (monat - 8f) / 3f;
                tr = 0.78f - 0.10f * spaet + 0.06f * rauschen;
                tg = 0.58f - 0.22f * spaet;
                tb = 0.18f;
                anteil = 0.45f + 0.25f * spaet;
            }
            case WINTER -> { tr = 0.45f; tg = 0.40f; tb = 0.30f; anteil = 0.5f; }   // welkes Gras unter dem Schnee
            default     -> { tr = r;     tg = g;     tb = b;     anteil = 0f;    }   // Frühling
        }
        r += (tr - r) * anteil;
        g += (tg - g) * anteil;
        b += (tb - b) * anteil;

        if (schnee > 0)
        {
            // Schneeweiß mit leichtem Blaustich. Wo Hasen das Gras abgefressen haben,
            // haben sie den Schnee weggescharrt -> dort scheint der Boden durch.
            float weiss = 0.88f + 0.08f * rauschen;
            float deckung = schnee * (0.55f + 0.45f * gras);
            r += (weiss - r) * deckung;
            g += (weiss + 0.02f - g) * deckung;
            b += (Math.min(1f, weiss + 0.06f) - b) * deckung;
        }

        stift.setColor(r, g, b, 1);
    }

    /**
     * Buschfarbe je nach Jahreszeit:
     * Frühling/Sommer dunkelgrün, Herbst bunt (rot, orange, gold – jede Zelle etwas
     * anders, gegen Ende brauner), Winter kahl graubraun mit Schnee auf den Zweigen.
     */
    private void setzeBuschFarbe(Jahreszeit jahreszeit, float monat, float schnee, float rauschen)
    {
        float r, g, b;
        switch (jahreszeit)
        {
            case HERBST ->
            {
                // Laubfarbe pro Zelle: rot, orange oder gold
                if (rauschen < 0.33f)      { r = 0.70f; g = 0.15f; b = 0.08f; }   // rot
                else if (rauschen < 0.66f) { r = 0.85f; g = 0.42f; b = 0.10f; }   // orange
                else                       { r = 0.80f; g = 0.62f; b = 0.12f; }   // gold
                // September noch mit etwas Grün, November schon welk-braun
                float spaet = (monat - 8f) / 3f;
                float gruen = Math.max(0f, 0.4f - spaet);
                r += (0.10f - r) * gruen;
                g += (0.30f - g) * gruen;
                b += (0.08f - b) * gruen;
                float welk = Math.max(0f, spaet - 0.6f);
                r += (0.40f - r) * welk;
                g += (0.25f - g) * welk;
                b += (0.12f - b) * welk;
            }
            case WINTER ->
            {
                // kahle Zweige, darauf etwas Schnee
                r = 0.30f + 0.05f * rauschen;
                g = 0.25f + 0.04f * rauschen;
                b = 0.22f;
                float decke = 0.35f * schnee;
                r += (0.92f - r) * decke;
                g += (0.94f - g) * decke;
                b += (0.97f - b) * decke;
            }
            default ->
            {
                r = 0.05f;
                g = 0.25f + 0.04f * rauschen;
                b = 0.08f;
            }
        }
        stift.setColor(r, g, b, 1);
    }

    /** Statusleiste unter dem Feld (zwei Zeilen) – in Pixeln. */
    private void zeichneLeiste(Schnappschuss s, int breite)
    {
        int hasen = s.hasenXY().length / 2;
        int jungeHasen = 0;
        for (boolean j : s.hasenJung())
            if (j)
                jungeHasen++;

        // Zeile 1 links: Datum und Bestand
        String oben = String.format(
            "Jahr %d  %s (%s)      Hasen %d (davon %d jung, %d traechtig)    Fuechse %d",
            Kalender.jahr(s.tick()),
            Kalender.monatsName(s.tick()),
            Kalender.jahreszeit(s.tick()).anzeige,
            hasen, jungeHasen, s.traechtig(),
            s.fuchsXY().length / 2);

        // Zeile 2 links: Geburten und Todesursachen
        String unten = String.format(
            "Geboren %d      Tote: %d gefressen, %d verhungert, %d alt, %d verwaist",
            s.geboren(), s.gefressen(), s.verhungert(), s.altersschwach(), s.verwaist());

        // Zeile 1 rechts: Zustand und kurze Tastenhilfe
        String zustand = s.pausiert() ? "PAUSE" : "x" + s.tempo();
        String rechts = zustand + "    Leertaste: Pause   1/2/3: Tempo";
        textMass.setText(schrift, rechts);
        float rechtsBreite = textMass.width;

        // Zeile 2 rechts: Legende für die Hasen-Markierung
        String legende = "weisser Punkt: Weibchen (gross = traechtig)";
        textMass.setText(schrift, legende);
        float legendeBreite = textMass.width;

        // y = Oberkante des Textes; zwei Zeilen gleichmäßig verteilt
        float zeilenAbstand = LEISTE_HOEHE / 2f;
        float yOben = LEISTE_HOEHE - zeilenAbstand / 2f + schrift.getCapHeight() / 2f;
        float yUnten = zeilenAbstand / 2f + schrift.getCapHeight() / 2f;

        leistenKamera.update();
        textStift.setProjectionMatrix(leistenKamera.combined);
        textStift.begin();
        schrift.draw(textStift, oben, 12, yOben);
        schrift.draw(textStift, unten, 12, yUnten);
        schrift.draw(textStift, rechts, breite - rechtsBreite - 12, yOben);
        schrift.draw(textStift, legende, breite - legendeBreite - 12, yUnten);
        textStift.end();
    }

    @Override
    public void dispose()
    {
        stift.dispose();
        textStift.dispose();
        schrift.dispose();
    }
}