package feldflur.welt;

/** Unveränderliche Kopie der Welt für die Grafik. */
public record Schnappschuss(
    long tick,                  // daraus berechnet die Anzeige Jahr, Monat, Jahreszeit (Kalender)
    float[][] vegetation,
    boolean[][] hecke,
    float[] hasenXY,
    boolean[] hasenVersteckt,   // pro Hase: sitzt er gerade im Busch?
    float[] fuchsXY,
    boolean[] fuchsLauert,      // pro Fuchs: liegt er auf der Lauer?
    float[] bauXY,              // Fuchsbaue, gleiche Reihenfolge wie fuchsXY
    int gefressen,              // Todesursachen, seit Start gezählt
    int verhungert,
    int altersschwach,
    boolean pausiert,           // Simulation angehalten?
    int tempo)                  // Zeitraffer: 1, 2 oder 5
{
}