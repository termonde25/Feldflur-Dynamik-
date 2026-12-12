package feldflur.agenten;

import java.util.Random;

import feldflur.umwelt.IUmweltDienst;
import feldflur.welt.Art;
import feldflur.welt.Punkt;
import feldflur.welt.Sichtung;
import feldflur.welt.Wahrnehmung;
import feldflur.welt.Welt;
import jadex.core.IComponent;
import jadex.execution.IExecutionFeature;
import jadex.injection.annotation.OnStart;
import jadex.requiredservice.IRequiredServiceFeature;

/**
 * Hase mit Subsumption-Architektur (PP4).
 *
 * Die Schichten werden von oben nach unten geprüft. Die erste, die zuständig
 * ist, handelt – alle darunter werden unterdrückt:
 *
 *   L0 Fliehen        – Fuchs in Sicht: in den Busch, dort bleiben, oder weglaufen
 *   L1 Fressen        – hungrig: Gras fressen bzw. zur besten Grasstelle laufen
 *   L2 Partner suchen – paarungsbereites Männchen: zu einem bereiten Weibchen
 *                       laufen und sich paaren (Weibchen warten einfach ab)
 *   L3 Streifen       – sonst: ein Stück umherlaufen
 *
 * Die Reihenfolge ist die Rangfolge: erst überleben, dann satt werden,
 * dann Nachwuchs. Ein Männchen auf Brautschau lässt also sofort alles
 * stehen, wenn ein Fuchs auftaucht.
 *
 * Ganz oben steht ein Zwang: Wer zu lange im Busch saß (die Welt zählt mit),
 * muss raus – der Hase sucht sich nur aus, auf welcher Seite.
 *
 * Davor steht noch ein Instinkt für Junghasen in der Liegephase:
 * still liegen und sich auf die Tarnung verlassen – auch wenn ein Fuchs
 * kommt (Wegrennen könnten sie noch gar nicht). Das unterdrückt alle Schichten.
 *
 * Hunger gegen Angst: Ein hungriger Hase verlässt den Busch zum Fressen –
 * aber nur, solange kein Fuchs in Sicht ist (L0 steht über L1).
 */
public class HasenAgent
{
    private static final float STREIF_SCHRITT = 3f;  // kurz, damit er oft neu hinschaut
    private static final float FLUCHT_SCHRITT = 4f;
    /** So weit läuft ein Hase, der den Busch verlassen muss, aus ihm heraus (Meter). */
    private static final float BUSCH_AUSGANG = 3f;

    /** Unter dieser Energie fängt er an zu fressen ... */
    private static final float HUNGRIG = 60f;
    /** ... und frisst dann am Stück, bis er so satt ist (Hysterese). */
    private static final float SATT = 95f;

    /** Kennzeichen für "noch keine ID – erst bei der Umwelt anmelden". */
    private static final int NEU = -1;

    private final Random zufall = new Random();
    private IUmweltDienst umwelt;
    private int id;

    /** Hase aus dem Startbestand: meldet sich selbst bei der Umwelt an. */
    public HasenAgent()
    {
        this(NEU);
    }

    /**
     * Neugeborener Hase: Die Welt hat seinen Körper schon angelegt,
     * der UmweltAgent startet nur noch das "Gehirn" mit der fertigen ID.
     */
    public HasenAgent(int id)
    {
        this.id = id;
    }

    /** Frisst er gerade? (damit er nicht nach einem Bissen wieder aufhört) */
    private boolean amFressen = false;

    @OnStart
    protected void start(IComponent agent)
    {
        umwelt = agent.getFeature(IRequiredServiceFeature.class).getLocalService(IUmweltDienst.class);
        if (id == NEU)
            id = umwelt.anmelden(Art.HASE).get();

        IExecutionFeature exe = agent.getFeature(IExecutionFeature.class);
        exe.scheduleStep(new Runnable()
        {
            public void run()
            {
                // 1. Wahrnehmen
                Wahrnehmung w = umwelt.wasIstInMeinerNaehe(id).get();
                if (!w.lebendig())
                {
                    agent.terminate();   // gefressen -> Agent beendet sich
                    return;
                }

                // 2.+3. Schichten von oben nach unten: die erste zuständige handelt
                if (w.liegt())
                    stillLiegen(w);   // Junghase: unterdrückt alle Schichten
                else if (w.inHecke() && w.buschGesperrt())
                    buschVerlassen(w);   // zu lange im Busch: muss raus, unterdrückt alles
                else if (!schichtFliehen(w))
                    if (!schichtFressen(w))
                        if (!schichtPartnerSuchen(w))
                            schichtStreifen(w);

                exe.scheduleStep(this);
            }
        });
    }

    /**
     * Liegephase: ein Tick lang still liegen (sich "drücken").
     * Echte Junghasen tun genau das: Sie haben fast keinen Geruch,
     * sind gut getarnt und bleiben selbst dann liegen, wenn ein Fuchs vorbeikommt.
     */
    private void stillLiegen(Wahrnehmung w)
    {
        umwelt.bewegeZu(id, w.x(), w.y()).get();
    }

    /**
     * Zwang: Der Hase saß zu lange im Busch und muss raus (die Welt erzwingt das).
     * Er entscheidet nur, WOHIN: auf der dem Fuchs abgewandten Seite hinaus,
     * zu einem Punkt, der nicht mehr im Busch liegt.
     */
    private void buschVerlassen(Wahrnehmung w)
    {
        Sichtung fuchs = w.naechstes(Art.FUCHS);
        double basis = fuchs != null
            ? Math.atan2(w.y() - fuchs.y(), w.x() - fuchs.x())   // weg vom Fuchs
            : zufall.nextDouble() * 2 * Math.PI;
        float breite = Welt.SPALTEN * Welt.ZELLE, hoehe = Welt.ZEILEN * Welt.ZELLE;

        // Richtungen abwechselnd links/rechts von der Wunschrichtung durchprobieren
        for (int i = 0; i < 16; i++)
        {
            double winkel = basis + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8;
            float x = w.x() + (float) Math.cos(winkel) * BUSCH_AUSGANG;
            float y = w.y() + (float) Math.sin(winkel) * BUSCH_AUSGANG;
            if (x < 0 || y < 0 || x > breite || y > hoehe)
                continue;
            if (!imBusch(w, x, y))
            {
                umwelt.bewegeZu(id, x, y).get();
                return;
            }
        }
        // Nichts gefunden (sehr großer Busch): einfach ein Stück weiter in Wunschrichtung
        umwelt.bewegeZu(id, w.x() + (float) Math.cos(basis) * 2 * BUSCH_AUSGANG,
                            w.y() + (float) Math.sin(basis) * 2 * BUSCH_AUSGANG).get();
    }

    /** Liegt der Punkt in einer der Buschzellen, die der Hase sieht? */
    private static boolean imBusch(Wahrnehmung w, float x, float y)
    {
        float halb = Welt.ZELLE / 2;
        for (Punkt b : w.buesche())
            if (Math.abs(x - b.x()) < halb && Math.abs(y - b.y()) < halb)
                return true;
        return false;
    }

    /** L0: Überleben geht vor. @return true, wenn diese Schicht gehandelt hat */
    private boolean schichtFliehen(Wahrnehmung w)
    {
        Sichtung fuchs = w.naechstes(Art.FUCHS);
        if (fuchs == null)
            return false;   // nicht zuständig -> nächste Schicht

        amFressen = false;  // Flucht unterbricht das Fressen

        if (w.inHecke())
        {
            umwelt.bewegeZu(id, w.x(), w.y()).get();            // im Busch: still sitzen bleiben
        }
        else if (w.hatHecke())
        {
            umwelt.bewegeZu(id, w.heckeX(), w.heckeY()).get();  // zum nächsten Busch rennen
        }
        else
        {
            // kein Busch in Sicht: vom Fuchs weg
            float dx = w.x() - fuchs.x();
            float dy = w.y() - fuchs.y();
            float d = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
            umwelt.bewegeZu(id, w.x() + dx / d * FLUCHT_SCHRITT, w.y() + dy / d * FLUCHT_SCHRITT).get();
        }
        return true;
    }

    /** L1: Hunger stillen. @return true, wenn diese Schicht gehandelt hat */
    private boolean schichtFressen(Wahrnehmung w)
    {
        boolean hungrig = w.energie() < HUNGRIG;
        boolean nochNichtSatt = amFressen && w.energie() < SATT;
        if (!hungrig && !nochNichtSatt)
        {
            amFressen = false;
            return false;   // nicht zuständig -> nächste Schicht
        }
        amFressen = true;

        // Genug Gras unter mir (und nicht im Busch)? -> fressen
        if (!w.inHecke() && w.grasHier() >= Welt.MIN_GRAS)
        {
            umwelt.fressen(id).get();
            return true;
        }

        // Sonst zur besten Grasstelle in Sicht laufen
        if (w.hatFutter())
        {
            umwelt.bewegeZu(id, w.futterX(), w.futterY()).get();
            return true;
        }

        // Kein Futter in Sicht -> L2 soll herumlaufen, um welches zu finden
        return false;
    }

    /**
     * L2: Partner suchen. Nur paarungsbereite Männchen werden aktiv:
     * nächstes bereites Weibchen in Sicht ansteuern, und wenn es nah genug ist,
     * die Umwelt um die Paarung bitten. Ob es klappt, entscheidet die Welt.
     *
     * @return true, wenn diese Schicht gehandelt hat
     */
    private boolean schichtPartnerSuchen(Wahrnehmung w)
    {
        if (w.weiblich() || !w.paarungsbereit())
            return false;   // nicht zuständig -> nächste Schicht

        Sichtung partnerin = naechstesBereitesWeibchen(w);
        if (partnerin == null)
            return false;   // keine in Sicht -> L3 streift weiter (und findet vielleicht eine)

        if (partnerin.abstand() <= Welt.PAARUNGS_RADIUS)
        {
            boolean geklappt = umwelt.paaren(id, partnerin.id()).get();
            if (!geklappt)
                umwelt.bewegeZu(id, w.x(), w.y()).get();   // einen Tick warten, dann neu schauen
        }
        else
        {
            // Ein kurzes Stück auf sie zu (sie bewegt sich ja auch)
            float dx = partnerin.x() - w.x();
            float dy = partnerin.y() - w.y();
            float schritt = Math.min(STREIF_SCHRITT, partnerin.abstand()) / partnerin.abstand();
            umwelt.bewegeZu(id, w.x() + dx * schritt, w.y() + dy * schritt).get();
        }
        return true;
    }

    /** Das nächste paarungsbereite Weibchen in Sicht, oder null. */
    private Sichtung naechstesBereitesWeibchen(Wahrnehmung w)
    {
        Sichtung beste = null;
        for (Sichtung s : w.sichtungen())
            if (s.art() == Art.HASE && s.weiblich() && s.paarungsbereit()
                && (beste == null || s.abstand() < beste.abstand()))
                beste = s;
        return beste;
    }

    /** L3: Wenn sonst nichts zu tun ist, ein kurzes Stück herumlaufen. */
    private void schichtStreifen(Wahrnehmung w)
    {
        double winkel = zufall.nextDouble() * 2 * Math.PI;
        umwelt.bewegeZu(id,
            w.x() + (float) Math.cos(winkel) * STREIF_SCHRITT,
            w.y() + (float) Math.sin(winkel) * STREIF_SCHRITT).get();
    }
}