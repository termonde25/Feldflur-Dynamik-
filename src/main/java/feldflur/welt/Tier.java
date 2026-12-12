package feldflur.welt;

/**
 * Der Körper eines Tieres in der Welt.
 * Gehört der Welt, nicht dem Agenten: Der Agent entscheidet nur,
 * die Welt rechnet aus, was passiert.
 */
class Tier
{
    final int id;
    final Art art;
    float x, y;
    float zielX, zielY;
    boolean unterwegs = false;

    /**
     * Hat das Tier beim Loslaufen schon etwas Wichtiges gesehen
     * (Fuchs: einen Hasen, Hase: einen Fuchs)? Wenn nein, wird die
     * Bewegung unterbrochen, sobald etwas Wichtiges auftaucht.
     */
    boolean sahWichtigesBeimStart = false;

    /** Lage des Baus (nur bei Füchsen gesetzt, sonst NaN). */
    float bauX = Float.NaN, bauY = Float.NaN;

    /** Fuchs liegt geduckt auf der Lauer (Hasen sehen ihn dann schlechter). */
    boolean lauert = false;

    /** Wie viele Ticks der Sprint noch anhält (0 = normales Tempo). */
    int sprintTicks = 0;

    /** So viele Ticks steht der Fuchs nach einem Fehlgriff noch still (muss sich fangen). */
    int pauseTicks = 0;

    /** Energie 0..100. Bei 0 verhungert das Tier. */
    float energie = 100f;

    /** In welchem Tick das Tier geboren wurde (kann beim Startbestand negativ sein = schon älter). */
    long geborenTick = 0;

    /** Wie alt dieses Tier höchstens wird (in Ticks) – für jedes Tier etwas anders. */
    long maxAlterTicks = Long.MAX_VALUE;

    /** Ab diesem Tick ist das Tier erwachsen (vorher Jungtier, kann sich nicht fortpflanzen). */
    long erwachsenAbTick = 0;

    /** Bis zu diesem Tick liegt ein Junghase still in der Sasse (Liegephase). */
    long liegtBisTick = 0;

    /** ID der Mutter (-1 = Tier aus dem Startbestand). */
    int mutterId = -1;

    /** Wann das Tier zuletzt Junge bekommen hat. */
    long letzterWurfTick = Long.MIN_VALUE / 2;

    /** Weibchen? (nur bei Hasen wichtig) */
    boolean weiblich = false;

    /** In welchem Tick die Jungen kommen (-1 = nicht trächtig). */
    long wurfTick = -1;

    /** Wann sich das Tier zuletzt gepaart hat (Männchen brauchen danach eine Pause). */
    long letztePaarungTick = Long.MIN_VALUE / 2;

    /** Hase: wie viele Ticks er schon am Stück im Busch sitzt. */
    int buschTicks = 0;

    /** Hase: war zu lange im Busch und muss jetzt raus (darf keinen Busch betreten). */
    boolean mussRaus = false;

    /** Hase: bis zu diesem Tick darf er nach dem Rausmüssen keinen Busch betreten. */
    long buschSperreBis = 0;

    /** Fuchswelpe: bleibt am Bau, jagt nicht, verbraucht keine Energie (die Mutter füttert). */
    boolean welpe = false;

    /** Jungfuchs ohne freien Bauplatz: läuft zum Kartenrand (bauX/bauY) und verlässt die Karte. */
    boolean abwandern = false;

    Tier(int id, Art art, float x, float y)
    {
        this.id = id;
        this.art = art;
        this.x = x;
        this.y = y;
    }
}