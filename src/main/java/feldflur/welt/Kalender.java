package feldflur.welt;

/**
 * Rechnet Ticks in Simulationszeit um: Jahr, Monat, Jahreszeit.
 *
 * Ein Simulationsjahr hat TICKS_PRO_JAHR Ticks. Bei 50 ms pro Tick
 * sind das 2 Minuten Echtzeit, also 30 Sekunden pro Jahreszeit.
 * Die Simulation beginnt am 1. März (Frühlingsanfang) im Jahr 1.
 *
 * Alle Methoden sind statisch und brauchen nur die Tick-Nummer.
 * So können Welt, Agenten und Grafik dieselbe Umrechnung benutzen.
 */
public final class Kalender
{
    /** Ticks pro Simulationsjahr (2400 x 50 ms = 2 Minuten). */
    public static final int TICKS_PRO_JAHR = 2400;

    /** In welchem Monat die Simulation startet (0 = Januar, 2 = März). */
    public static final int START_MONAT = 2;

    private static final String[] MONATE = {
        "Januar", "Februar", "Maerz", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember" };

    private Kalender()
    {
        // nur statische Methoden
    }

    /** Vergangene Monate seit dem 1. Januar von Jahr 1 (als Kommazahl). */
    private static double monateGesamt(long tick)
    {
        return START_MONAT + tick * 12.0 / TICKS_PRO_JAHR;
    }

    /** Das wievielte Jahr läuft gerade? (beginnt bei 1) */
    public static int jahr(long tick)
    {
        return (int) (monateGesamt(tick) / 12) + 1;
    }

    /**
     * Zeitpunkt im Jahr als Monat mit Kommastelle:
     * 0.0 = 1. Januar, 2.5 = Mitte März, 11.99 = Ende Dezember.
     * Praktisch für Zeitfenster wie "Setzzeit von Februar bis August" (1.0 bis 8.0).
     */
    public static float monat(long tick)
    {
        return (float) (monateGesamt(tick) % 12.0);
    }

    /** Name des aktuellen Monats, z. B. "Maerz". */
    public static String monatsName(long tick)
    {
        return MONATE[(int) monat(tick)];
    }

    /** Meteorologische Jahreszeit: Winter = Dez–Feb, Frühling = März–Mai usw. */
    public static Jahreszeit jahreszeit(long tick)
    {
        float m = monat(tick);
        if (m < 2f || m >= 11f)
            return Jahreszeit.WINTER;      // Dezember, Januar, Februar
        if (m < 5f)
            return Jahreszeit.FRUEHLING;   // März, April, Mai
        if (m < 8f)
            return Jahreszeit.SOMMER;      // Juni, Juli, August
        return Jahreszeit.HERBST;          // September, Oktober, November
    }
}