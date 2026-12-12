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
    int traechtig,              // wie viele Weibchen gerade trächtig sind
    float[] fuchsXY,
    boolean[] fuchsLauert,      // pro Fuchs: liegt er auf der Lauer?
    boolean[] fuchsWelpe,       // pro Fuchs: Welpe am Bau der Mutter?
    float[] bauXY,              // Fuchsbaue, gleiche Reihenfolge wie fuchsXY
    int geboren,                // seit Start gezählt
    int gefressen,              // Todesursachen, seit Start gezählt
    int verhungert,
    int altersschwach,
    int verwaist,
    int abgewandert,            // Jungfüchse, die keinen Bauplatz fanden und die Karte verließen
    boolean pausiert,           // Simulation angehalten?
    int tempo)                  // Zeitraffer: 1, 2 oder 5
{
}