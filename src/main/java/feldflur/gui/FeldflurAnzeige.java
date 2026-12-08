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

        kamera.update();
        stift.setProjectionMatrix(kamera.combined);
        stift.begin(ShapeRenderer.ShapeType.Filled);

        // Raster: Hecke dunkelgrün, sonst Gras (Menge + Jahreszeit bestimmen die Farbe)
        for (int sx = 0; sx < Welt.SPALTEN; sx++)
        {
            for (int sy = 0; sy < Welt.ZEILEN; sy++)
            {
                if (s.hecke()[sx][sy])
                    stift.setColor(0.05f, 0.25f, 0.08f, 1);
                else
                    setzeGrasFarbe(s.vegetation()[sx][sy], jahreszeit);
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
        float[] h = s.hasenXY();
        boolean[] versteckt = s.hasenVersteckt();
        boolean[] jung = s.hasenJung();
        boolean[] liegt = s.hasenLiegt();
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
     * Grasfarbe: Grundfarbe von braun (wenig Gras) bis grün (viel Gras),
     * dann je nach Jahreszeit leicht eingefärbt:
     * Frühling frisch, Sommer etwas gelblicher, Herbst bräunlich, Winter fahl.
     */
    private void setzeGrasFarbe(float gras, Jahreszeit jahreszeit)
    {
        float r = 0.55f - 0.35f * gras;
        float g = 0.45f + 0.15f * gras;
        float b = 0.25f - 0.10f * gras;

        // Farbton der Jahreszeit und wie stark er eingemischt wird
        float tr, tg, tb, anteil;
        switch (jahreszeit)
        {
            case SOMMER -> { tr = 0.55f; tg = 0.55f; tb = 0.20f; anteil = 0.15f; }
            case HERBST -> { tr = 0.60f; tg = 0.45f; tb = 0.20f; anteil = 0.35f; }
            case WINTER -> { tr = 0.62f; tg = 0.62f; tb = 0.56f; anteil = 0.45f; }
            default     -> { tr = r;     tg = g;     tb = b;     anteil = 0f;    }   // Frühling
        }

        stift.setColor(
            r + (tr - r) * anteil,
            g + (tg - g) * anteil,
            b + (tb - b) * anteil,
            1);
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
            "Jahr %d  %s (%s)      Hasen %d (davon %d jung)    Fuechse %d",
            Kalender.jahr(s.tick()),
            Kalender.monatsName(s.tick()),
            Kalender.jahreszeit(s.tick()).anzeige,
            hasen, jungeHasen,
            s.fuchsXY().length / 2);

        // Zeile 2 links: Geburten und Todesursachen
        String unten = String.format(
            "Geboren %d      Tote: %d gefressen, %d verhungert, %d alt, %d verwaist",
            s.geboren(), s.gefressen(), s.verhungert(), s.altersschwach(), s.verwaist());

        // Zeile 1 rechts: Zustand und kurze Tastenhilfe
        String zustand = s.pausiert() ? "PAUSE" : "x" + s.tempo();
        String rechts = zustand + "    Leertaste: Pause   1/2/3: Tempo";
        textMass.setText(schrift, rechts);

        // y = Oberkante des Textes; zwei Zeilen gleichmäßig verteilt
        float zeilenAbstand = LEISTE_HOEHE / 2f;
        float yOben = LEISTE_HOEHE - zeilenAbstand / 2f + schrift.getCapHeight() / 2f;
        float yUnten = zeilenAbstand / 2f + schrift.getCapHeight() / 2f;

        leistenKamera.update();
        textStift.setProjectionMatrix(leistenKamera.combined);
        textStift.begin();
        schrift.draw(textStift, oben, 12, yOben);
        schrift.draw(textStift, unten, 12, yUnten);
        schrift.draw(textStift, rechts, breite - textMass.width - 12, yOben);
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