package feldflur.welt;

/** Unveränderliche Kopie der Welt für die Grafik. */
public record Schnappschuss(
    long tick,                  // daraus berechnet die Anzeige Jahr, Monat, Jahreszeit (Kalender)
    float[][] vegetation,
    boolean[][] hecke,
    float[] hasenXY,
    boolean[] hasenVersteckt,   // pro Hase: sitzt er gerade im Busch?
    boolean[] hasenJung,        // pro Hase: noch nicht erwachsen?
    boolean[] hasenLiegt,       // pro Hase: Junghase in der Liegephase?
    boolean[] hasenWeiblich,    // pro Hase: Weibchen?
    boolean[] hasenTraechtig,   // pro Hase: trächtiges Weibchen?
    int traechtig,              // wie viele Weibchen gerade trächtig sind
    float[] fuchsXY,
    boolean[] fuchsLauert,      // pro Fuchs: liegt er auf der Lauer?
    float[] bauXY,              // Fuchsbaue, gleiche Reihenfolge wie fuchsXY
    int geboren,                // seit Start gezählt
    int gefressen,              // Todesursachen, seit Start gezählt
    int verhungert,
    int altersschwach,
    int verwaist,
    boolean pausiert,           // Simulation angehalten?
    int tempo)                  // Zeitraffer: 1, 2 oder 5
{
}