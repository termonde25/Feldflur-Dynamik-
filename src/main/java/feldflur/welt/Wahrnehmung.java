package feldflur.welt;

import java.util.List;

import jadex.core.annotation.NoCopy;

/**
 * Antwort der Umwelt auf "Was ist in meiner Nähe?".
 * Enthält nur, was das Tier selbst sehen bzw. spüren kann.
 *
 * @param energie          eigene Energie (0..100)
 * @param jahreszeit       aktuelle Jahreszeit (Tiere spüren, ob Frühling oder Winter ist)
 * @param liegt            Junghase in der Liegephase (kann noch nicht laufen)
 * @param erwachsen        ausgewachsen? (nur Erwachsene können sich fortpflanzen)
 * @param weiblich         Weibchen? (nur bei Hasen von Bedeutung)
 * @param traechtig        trägt gerade Junge aus
 * @param paarungsbereit   bin ich selbst gerade bereit zur Paarung?
 * @param grasHier         Gras in der eigenen Zelle (0..1, im Busch 0)
 * @param heckeX, heckeY   Mitte der nächsten Heckenzelle in Sichtweite (NaN = keine)
 * @param futterX, futterY beste Grasstelle in Sichtweite (NaN = keine) – nur für Hasen
 * @param sichtungen       andere Tiere in Sichtweite
 * @param buesche          Mitten aller Heckenzellen in Sichtweite
 */
@NoCopy
public record Wahrnehmung(
    boolean lebendig,
    float x, float y,
    float energie,
    Jahreszeit jahreszeit,
    boolean liegt,
    boolean erwachsen,
    boolean weiblich,
    boolean traechtig,
    boolean paarungsbereit,
    boolean inHecke,
    float grasHier,
    float heckeX, float heckeY,
    float futterX, float futterY,
    List<Sichtung> sichtungen,
    List<Punkt> buesche,
    float bauX, float bauY,     // Fuchs: wo sein Bau ist (Hase: NaN)
    boolean welpe,              // Fuchs: noch Welpe am Bau der Mutter?
    boolean abwandern,          // Fuchs: kein Bauplatz frei -> zum Rand (bauX/bauY) und weg
    boolean buschGesperrt)      // Hase: zu lange im Busch gesessen -> muss raus / darf kurz nicht hinein
{
    /** Wahrnehmung für ein Tier, das nicht mehr lebt (die Jahreszeit ist dann egal). */
    public static Wahrnehmung tot()
    {
        return new Wahrnehmung(false, 0, 0, 0, Jahreszeit.FRUEHLING, false, false, false, false, false, false, 0,
            Float.NaN, Float.NaN, Float.NaN, Float.NaN, List.of(), List.of(),
            Float.NaN, Float.NaN, false, false, false);
    }

    /** Ist ein Busch in Sicht? */
    public boolean hatHecke()
    {
        return !Float.isNaN(heckeX);
    }

    /** Ist eine lohnende Grasstelle in Sicht? */
    public boolean hatFutter()
    {
        return !Float.isNaN(futterX);
    }

    /** Das nächste gesehene Tier einer Art, oder null. */
    public Sichtung naechstes(Art art)
    {
        Sichtung beste = null;
        for (Sichtung s : sichtungen)
            if (s.art() == art && (beste == null || s.abstand() < beste.abstand()))
                beste = s;
        return beste;
    }
}