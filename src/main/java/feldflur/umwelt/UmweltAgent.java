package feldflur.umwelt;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import feldflur.agenten.FuchsAgent;
import feldflur.agenten.HasenAgent;
import feldflur.welt.Art;
import feldflur.welt.TickErgebnis;
import feldflur.welt.Wahrnehmung;
import feldflur.welt.Welt;
import jadex.core.IComponent;
import jadex.core.IComponentManager;
import jadex.execution.IExecutionFeature;
import jadex.future.Future;
import jadex.future.IFuture;
import jadex.injection.annotation.OnStart;

/**
 * Die Umwelt als eigener Agent: besitzt die Welt, tickt regelmäßig
 * und bietet den Tieren den Dienst IUmweltDienst an.
 *
 * Steuerung von außen (Pause, Zeitraffer) kommt von der Grafik –
 * aber nie direkt, sondern über IComponentHandle.scheduleStep(...).
 * Dadurch laufen auch diese Befehle im Thread des Agenten.
 */
public class UmweltAgent implements IUmweltDienst
{
    /** Wartezeit zwischen zwei Ticks in ms für die Tempostufen x1, x2, x5. */
    private static final int[] TEMPO_MS = { 50, 25, 10 };

    private final Welt welt = new Welt();
    private final SchnappschussKanal kanal;

    /** Tiere mit laufendem Auftrag: ID -> Future, das bei Erledigung/Abbruch erfüllt wird */
    private final Map<Integer, Future<Boolean>> unterwegs = new HashMap<>();

    // ---------- Steuerung (nur im Agenten-Thread ändern!) ----------
    private boolean pausiert = false;
    private int tempoStufe = 0;

    public UmweltAgent(SchnappschussKanal kanal)
    {
        this.kanal = kanal;
    }

    @OnStart
    protected void start(IComponent agent)
    {
        System.out.println("Umwelt gestartet: " + welt.breite() + " x " + welt.hoehe() + " m");
        IExecutionFeature exe = agent.getFeature(IExecutionFeature.class);

        // Tick-Schleife als kurzer, wiederholter Step (Muster wie SellerAgent, Blatt 5)
        exe.scheduleStep(new Runnable()
        {
            public void run()
            {
                if (!pausiert)
                {
                    TickErgebnis ergebnis = welt.tick();

                    // Angekommen -> true, unterwegs unterbrochen -> false
                    for (int id : ergebnis.angekommen())
                        melde(id, true);
                    for (int id : ergebnis.unterbrochen())
                        melde(id, false);

                    // Gestorben -> wartendes Future mit false erfüllen. Der Agent nimmt
                    // dann wahr, sieht "tot" und beendet sich selbst (wie beim Gefressenwerden).
                    for (TickErgebnis.Todesfall tod : ergebnis.gestorben())
                    {
                        melde(tod.id(), false);
                        System.out.println((tod.art() == Art.HASE ? "Hase " : "Fuchs ")
                            + tod.id() + " ist " + tod.ursache() + ".");
                    }

                    // Geboren -> den Körper gibt es schon, jetzt das "Gehirn" dazu starten
                    starteNeugeborene(ergebnis);
                }
                // Bei Pause passiert in der Welt nichts: Alle Tiere warten auf ihre
                // Futures und stehen deshalb still. Die Anzeige läuft aber weiter.

                // Kopie für die Grafik ablegen (auch in der Pause, damit "PAUSE" erscheint)
                kanal.setze(welt.schnappschuss(pausiert, tempoFaktor()));

                exe.waitForDelay(TEMPO_MS[tempoStufe]).get();  // je nach Tempo warten
                exe.scheduleStep(this);                         // nächsten Tick einplanen
            }
        });
    }

    /**
     * Für jedes neugeborene Tier einen Agenten starten – mit der ID, die die
     * Welt schon vergeben hat. Kein .get(): Wir warten nicht, bis der Agent
     * läuft, sonst würde der Tick stocken. Er meldet sich ein paar ms später
     * von selbst mit wasIstInMeinerNaehe(id).
     */
    private void starteNeugeborene(TickErgebnis ergebnis)
    {
        Map<Integer, Integer> wuerfe = new LinkedHashMap<>();   // Mutter -> Anzahl Junge
        Map<Integer, Art> artDerMutter = new HashMap<>();
        for (TickErgebnis.Geburt g : ergebnis.geboren())
        {
            Object agent = g.art() == Art.HASE ? new HasenAgent(g.id()) : new FuchsAgent(g.id());
            IComponentManager.get().create(agent);
            wuerfe.merge(g.mutterId(), 1, Integer::sum);   // zählt die Jungen pro Mutter
            artDerMutter.put(g.mutterId(), g.art());
        }
        for (Map.Entry<Integer, Integer> wurf : wuerfe.entrySet())
            System.out.println((artDerMutter.get(wurf.getKey()) == Art.HASE ? "Hase " : "Fuchs ")
                + wurf.getKey() + " hat " + wurf.getValue()
                + (wurf.getValue() == 1 ? " Junges" : " Junge") + " bekommen.");
    }

    // ---------- Steuerung durch die Grafik ----------
    // Diese Methoden NICHT direkt aus dem Grafik-Thread aufrufen, sondern über
    // umweltHandle.scheduleStep(() -> umwelt.schaltePause());

    /** Pause an/aus. */
    public void schaltePause()
    {
        pausiert = !pausiert;
        System.out.println(pausiert ? "Simulation angehalten" : "Simulation läuft weiter");
    }

    /** Zeitraffer: 0 = normal (x1), 1 = doppelt (x2), 2 = fünffach (x5). */
    public void setzeTempo(int stufe)
    {
        tempoStufe = Math.max(0, Math.min(TEMPO_MS.length - 1, stufe));
        System.out.println("Tempo x" + tempoFaktor());
    }

    private int tempoFaktor()
    {
        return TEMPO_MS[0] / TEMPO_MS[tempoStufe];
    }

    // ---------- Futures ----------

    /** Das wartende Future eines Tieres erfüllen -> dessen .get() kehrt zurück. */
    private void melde(int id, boolean erfolg)
    {
        Future<Boolean> f = unterwegs.remove(id);
        if (f != null)
            f.setResult(erfolg);
    }

    /** Neues Future für einen Auftrag anlegen, das im Tick erfüllt wird. */
    private IFuture<Boolean> neuerAuftrag(int id)
    {
        Future<Boolean> f = new Future<>();
        unterwegs.put(id, f);
        return f;
    }

    // ---------- Dienstmethoden ----------

    public IFuture<Integer> anmelden(Art art)
    {
        int id = welt.neuesTier(art);
        return new Future<>(id);
    }

    public IFuture<Wahrnehmung> wasIstInMeinerNaehe(int id)
    {
        return new Future<>(welt.wahrnehmung(id));
    }

    public IFuture<Boolean> bewegeZu(int id, float x, float y)
    {
        // Tote Tiere laufen nirgendwo mehr hin
        if (!welt.lebt(id))
            return new Future<>(false);

        melde(id, false);            // alter Auftrag wird abgebrochen
        welt.setzeZiel(id, x, y);
        return neuerAuftrag(id);     // erfüllt bei Ankunft/Unterbrechung
    }

    public IFuture<Boolean> lauern(int id)
    {
        melde(id, false);            // alter Auftrag wird abgebrochen
        if (!welt.lauern(id))
            return new Future<>(false);  // kein lebender Fuchs
        return neuerAuftrag(id);     // erfüllt im nächsten Tick
    }

    public IFuture<Boolean> springeAn(int id, float x, float y)
    {
        melde(id, false);            // alter Auftrag wird abgebrochen
        if (!welt.springeAn(id, x, y))
            return new Future<>(false);  // lauert nicht -> kein Ansprung
        System.out.println("Fuchs " + id + " sprintet los!");
        return neuerAuftrag(id);     // erfüllt bei Ankunft/Unterbrechung
    }

    public IFuture<Boolean> fressen(int id)
    {
        melde(id, false);            // alter Auftrag wird abgebrochen
        if (!welt.fressen(id))
            return new Future<>(false);  // geht gerade nicht
        return neuerAuftrag(id);     // erfüllt im nächsten Tick
    }

    public IFuture<Boolean> paaren(int id, int partnerId)
    {
        boolean erfolg = welt.paaren(id, partnerId);
        if (erfolg)
            System.out.println("Hase " + id + " hat sich mit Hase " + partnerId + " gepaart.");
        return new Future<>(erfolg);
    }

    public IFuture<Boolean> fangen(int fuchsId, int haseId)
    {
        int fehlgriffeVorher = welt.getFehlgriffe();
        boolean erfolg = welt.fangen(fuchsId, haseId);
        if (erfolg)
        {
            // Der Hase wartet evtl. gerade auf seine Ankunft -> aufwecken mit "false"
            melde(haseId, false);
            System.out.println("Fuchs " + fuchsId + " hat Hase " + haseId + " gefangen.");
        }
        else if (welt.getFehlgriffe() > fehlgriffeVorher)
            System.out.println("Fuchs " + fuchsId + " greift daneben – Hase " + haseId + " schlägt einen Haken!");
        return new Future<>(erfolg);
    }
}