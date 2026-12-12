package feldflur.agenten;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Random;
import java.util.Set;

import feldflur.umwelt.IUmweltDienst;
import feldflur.welt.Art;
import feldflur.welt.Punkt;
import feldflur.welt.Sichtung;
import feldflur.welt.Wahrnehmung;
import feldflur.welt.Welt;
import jadex.bdi.IBDIAgentFeature;
import jadex.bdi.IPlan;
import jadex.bdi.PlanFailureException;
import jadex.bdi.annotation.BDIAgent;
import jadex.bdi.annotation.Belief;
import jadex.bdi.annotation.Deliberation;
import jadex.bdi.annotation.ExcludeMode;
import jadex.bdi.annotation.Goal;
import jadex.bdi.annotation.GoalCreationCondition;
import jadex.bdi.annotation.GoalTargetCondition;
import jadex.bdi.annotation.Plan;
import jadex.bdi.annotation.Trigger;
import jadex.core.IComponent;
import jadex.injection.Val;
import jadex.injection.annotation.Inject;
import jadex.injection.annotation.OnStart;
import jadex.requiredservice.IRequiredServiceFeature;

/**
 * Fuchs als BDI-Agent (Belief – Desire – Intention, Aufgabenblatt 5).
 *
 * BELIEFS (was der Fuchs über die Welt glaubt; @Belief-Felder werden von Jadex
 * beobachtet – ändern sie sich, prüft Jadex die Ziel-Bedingungen neu):
 *   phase        – Welpe, erwachsen oder Abwanderer
 *   haseInSicht  – sieht er gerade einen Hasen?
 *   versteck     – Busch, in dem er einen Hasen vermutet und vor dem er lauern will
 * Dazu weiteres Wissen als normale Felder: Bau, bekannte Büsche im Revier,
 * letzte Hasen-Sichtung, Lauerplatz.
 *
 * GOALS (was er will) und PLANS (wie er es erreicht):
 *   SattWerden     – Hauptziel, immer da (ein Fuchs ruht nie).
 *                    Plan: revierAbsuchen
 *   HaseJagen      – entsteht, sobald ein Hase in Sicht ist; erreicht, wenn keiner
 *                    mehr zu sehen ist (gefangen oder entwischt).
 *                    Pläne: ausDerLauer (nur auf dem Lauerplatz), hetzjagd.
 *                    Gibt ausDerLauer auf, scheitert der Plan -> Jadex nimmt
 *                    automatisch den Ersatzplan hetzjagd ("Plan B").
 *   HaseAuflauern  – entsteht, wenn ein Hase in einem bekannten Busch verschwand
 *                    (und der Fuchs sich die Lauer zutraut). Plan: lauern
 *   AmBauBleiben   – solange er Welpe ist. Plan: tollen
 *   Abwandern      – kein Bauplatz frei. Plan: zumRand
 *
 * DELIBERATION (welches Ziel Vorrang hat): Ein Ziel kann andere unterdrücken
 * ("inhibits"). Welpe/Abwandern unterdrücken alles Jagen, HaseJagen unterdrückt
 * Lauern und Suchen, HaseAuflauern unterdrückt Suchen. Unterdrückte Ziele
 * bleiben bestehen und laufen weiter, sobald das stärkere Ziel erledigt ist.
 *
 * INTENTION: der Plan, der gerade läuft. Jeder Plan arbeitet in Runden:
 * wahrnehmen (Beliefs aktualisieren) -> eine Handlung bei der Umwelt -> warten,
 * bis die Umwelt sie im Tick erledigt hat. Ändern sich beim Wahrnehmen die
 * Beliefs so, dass das Ziel erreicht oder unterdrückt ist, bricht Jadex den Plan
 * ab und startet den passenden anderen.
 *
 * Hinweis Jadex 5.0-beta16: Ziele, die per Drop-Bedingung verworfen werden,
 * geben unterdrückte Ziele nicht wieder frei (Fehler in der Beta). Darum enden
 * hier alle Ziele über eine Ziel-Bedingung (@GoalTargetCondition).
 * Beliefs, die eine Erzeugungsbedingung auslösen, haben verschiedene Typen
 * (Phase, Boolean, Punkt), weil Jadex den Parameter über den Typ zuordnet.
 */
@BDIAgent
public class FuchsAgent
{
    /** Schalter zum Vergleichen der Strategien. */
    public static final boolean STRATEGIE_ABSCHNEIDEN = true;
    public static final boolean STRATEGIE_LAUERN = true;

    private static final float JAGD_SCHRITT = 2f;   // kurze Schritte -> oft neu hinschauen
    private static final float SUCH_SCHRITT = 6f;   // Etappen beim Suchen -> unterwegs lernen

    /** Wohin auf der Linie Hase -> Busch der Fuchs sich stellt (0 = beim Hasen, 1 = am Busch). */
    private static final float ABSCHNEIDEN_ANTEIL = 0.6f;

    /** Suchziele halten so viel Abstand zum Kartenrand (Meter). */
    private static final float RAND = 1f;


    // ---------- Lauern ----------

    /** War der Hase zuletzt so nah an einem bekannten Busch, nimmt der Fuchs an: "Der ist da rein!" */
    private static final float VERSTECK_ERKENNEN = 3f;

    /** Mit dieser Wahrscheinlichkeit legt er sich auf die Lauer (sonst zieht er weiter). */
    private static final float LAUER_WAHRSCHEINLICHKEIT = 0.35f;

    /** Abstand des Lauerplatzes vom Busch (Meter) – weit genug, dass der Hase ihn nicht bemerkt. */
    private static final float LAUER_ABSTAND = 7f;

    /** Ohne Hasen in Sicht gibt er nach so vielen Ticks auf (140 x 50 ms = 7 s). */
    private static final int LAUER_MAX_OHNE_HASE = 140;

    /** Mit Hasen in Sicht wartet er bis zu so vielen Ticks auf den richtigen Moment (15 s). */
    private static final int LAUER_MAX_MIT_HASE = 300;

    /** Nach einem Lauern so viele Runden lang nicht wieder lauern. */
    private static final int LAUER_PAUSE_RUNDEN = 60;

    // ---------- Angriffsentscheidung ----------

    /** Tempo beim Ansprung (gilt nur für die kurze Sprint-Phase). */
    private static final float SPRINT_TEMPO = Art.FUCHS.tempo * Welt.SPRINT_FAKTOR;

    /** Der Fuchs muss so viel schneller sein als der Hase (1.5 = 50 % Puffer). */
    private static final float SICHERHEIT = 1.5f;

    /** Ist der Hase näher als das an einer Deckung, greift er aus der Lauer gar nicht erst an (Meter). */
    private static final float MIN_DECKUNGSABSTAND = 5f;

    /**
     * Der Hase ist schon sicher, sobald er die KANTE des Busches erreicht –
     * etwa so viel früher als die Mitte der Buschzelle (Meter).
     */
    private static final float DECKUNGS_RAND = 1f;

    // ---------- Welpen ----------

    /** So weit entfernt sich ein Welpe höchstens vom Bau (Meter). */
    private static final float WELPEN_RADIUS = 3f;

    /** Mit dieser Wahrscheinlichkeit pro Runde tollt ein Welpe los (sonst sitzt er still). */
    private static final float TOLL_CHANCE = 0.03f;

    /** Kennzeichen für "noch keine ID – erst bei der Umwelt anmelden". */
    private static final int NEU = -1;

    private final Random zufall = new Random();
    private IUmweltDienst umwelt;
    private int id;

    @Inject
    private IComponent agent;

    // ---------- Beliefs (von Jadex beobachtet) ----------

    /** Lebensabschnitt des Fuchses. */
    public enum Phase { WELPE, ERWACHSEN, ABWANDERER }

    @Belief
    private Val<Phase> phase = new Val<>(null);

    @Belief
    private Val<Boolean> haseInSicht = new Val<>(false);

    /** Busch, vor dem er lauert (null = lauert gerade nicht). */
    @Belief
    private Val<Punkt> versteck = new Val<>(null);

    // ---------- Weiteres Wissen ----------
    private float bauX, bauY;
    private final Set<Punkt> bekannteBuesche = new LinkedHashSet<>();

    /** Der nächste Hase aus der letzten Wahrnehmung (null = keiner in Sicht). */
    private Sichtung hase = null;

    /** Wo er in der letzten Runde einen Hasen gesehen hat (NaN = keinen). */
    private float letzterHaseX = Float.NaN, letzterHaseY = Float.NaN;

    private float lauerX, lauerY;
    private int lauerTicks;

    /** Wie viele Runden er noch nicht wieder lauern darf. */
    private int lauerPause = 0;

    /** Aktuelles Suchziel im Revier (NaN = noch keins). */
    private float suchZielX = Float.NaN, suchZielY = Float.NaN;

    /** Fuchs aus dem Startbestand: meldet sich selbst bei der Umwelt an. */
    public FuchsAgent()
    {
        this(NEU);
    }

    /**
     * Neugeborener Fuchs: Die Welt hat seinen Körper schon angelegt,
     * der UmweltAgent startet nur noch das "Gehirn" mit der fertigen ID.
     */
    public FuchsAgent(int id)
    {
        this.id = id;
    }

    // ------------------------------------------------------------------
    // Ziele (Goals)
    // ------------------------------------------------------------------

    /** Hauptziel: satt werden. Wird nie erreicht – der Fuchs jagt immer. */
    @Goal(excludemode = ExcludeMode.Never)
    public class SattWerden
    {
    }

    /**
     * Ein Hase ist in Sicht: ihn fangen. Erreicht, wenn keiner mehr zu sehen ist.
     * WhenFailed: Ein gescheiterter Plan wird für dieses Ziel nicht noch einmal
     * gewählt -> Jadex nimmt den nächsten (ausDerLauer zuerst, sonst hetzjagd).
     */
    @Goal(excludemode = ExcludeMode.WhenFailed,
          deliberation = @Deliberation(inhibits = { SattWerden.class, HaseAuflauern.class }))
    public class HaseJagen
    {
        @GoalCreationCondition(factchanged = "haseInSicht")
        public static boolean neu(Boolean inSicht)
        {
            return inSicht;
        }

        @GoalTargetCondition
        public boolean keinHaseMehr()
        {
            return !haseInSicht.get();
        }
    }

    /** Ein Hase ist im Busch verschwunden: davor lauern. Erreicht, wenn das Lauern vorbei ist. */
    @Goal(excludemode = ExcludeMode.Never,
          deliberation = @Deliberation(inhibits = { SattWerden.class }))
    public class HaseAuflauern
    {
        @GoalCreationCondition(factchanged = "versteck")
        public static boolean neu(Punkt busch)
        {
            return busch != null;
        }

        @GoalTargetCondition
        public boolean vorbei()
        {
            return versteck.get() == null;
        }
    }

    /** Welpe: beim Bau bleiben. Erreicht, sobald er kein Welpe mehr ist. */
    @Goal(excludemode = ExcludeMode.Never,
          deliberation = @Deliberation(inhibits = { SattWerden.class, HaseJagen.class, HaseAuflauern.class }))
    public class AmBauBleiben
    {
        @GoalCreationCondition(factchanged = "phase")
        public static boolean neu(Phase p)
        {
            return p == Phase.WELPE;
        }

        @GoalTargetCondition
        public boolean erwachsen()
        {
            return phase.get() != Phase.WELPE;
        }
    }

    /** Kein Bauplatz frei: die Karte verlassen. Endet mit dem Tod des Agenten am Rand. */
    @Goal(excludemode = ExcludeMode.Never,
          deliberation = @Deliberation(inhibits = { SattWerden.class, HaseJagen.class, HaseAuflauern.class }))
    public class Abwandern
    {
        @GoalCreationCondition(factchanged = "phase")
        public static boolean neu(Phase p)
        {
            return p == Phase.ABWANDERER;
        }
    }

    // ------------------------------------------------------------------
    // Start
    // ------------------------------------------------------------------

    @OnStart
    protected void start()
    {
        umwelt = agent.getFeature(IRequiredServiceFeature.class).getLocalService(IUmweltDienst.class);
        if (id == NEU)
            id = umwelt.anmelden(Art.FUCHS).get();

        // Erste Wahrnehmung: Wo ist mein Bau, bin ich Welpe? (Welpen wohnen im Bau der Mutter)
        Wahrnehmung erste = umwelt.wasIstInMeinerNaehe(id).get();
        bauX = erste.bauX();
        bauY = erste.bauY();
        System.out.printf("Fuchs %d %s bei (%.0f | %.0f)%n", id,
            erste.welpe() ? "ist ein Welpe im Bau" : "hat seinen Bau", bauX, bauY);
        aktualisiereWissen(erste);   // setzt u. a. phase -> ggf. Ziel AmBauBleiben

        // Das Hauptziel ist immer da
        agent.getFeature(IBDIAgentFeature.class).dispatchTopLevelGoal(new SattWerden());
    }

    // ------------------------------------------------------------------
    // Pläne (Plans)
    // ------------------------------------------------------------------

    /** SattWerden: Revier in Etappen absuchen (außerhalb des Reviers erst zum Bau). */
    @Plan(trigger = @Trigger(goals = SattWerden.class))
    protected void revierAbsuchen(IPlan plan)
    {
        while (true)
        {
            Wahrnehmung w = nimmWahr(plan);
            if (w == null)
                return;
            suchSchritt(w);
        }
    }

    /**
     * HaseJagen, Plan A: Der Fuchs liegt schon auf dem Lauerplatz. Geduckt bleiben,
     * bis sich ein Angriff lohnt, dann anspringen und weiterjagen.
     * Dauert es zu lange, gibt er auf -> Plan scheitert -> Jadex wählt hetzjagd.
     */
    @Plan(trigger = @Trigger(goals = HaseJagen.class))
    protected void ausDerLauer(IPlan plan)
    {
        Wahrnehmung w = nimmWahr(plan);
        if (w == null)
            return;
        if (!aufDerLauer(w))
            throw new PlanFailureException();   // nicht zuständig -> anderer Plan

        while (true)
        {
            if (hase != null && lohntAngriff(w, hase, true))
            {
                // Gelegenheit: aus der Lauer anspringen (mit kurzem Sprint), dann normal weiter
                beendeLauern("springt aus dem Hinterhalt!");
                ansprung(w, hase);
                while (true)
                {
                    w = nimmWahr(plan);
                    if (w == null)
                        return;
                    jagdSchritt(w);
                }
            }
            if (lauerTicks >= LAUER_MAX_MIT_HASE)
            {
                beendeLauern("hat lange genug gelauert und gibt auf");
                throw new PlanFailureException();   // Plan gescheitert -> Ersatzplan hetzjagd
            }

            // Beute im Blick, aber noch keine Chance: geduckt bleiben und geduldig sein
            lauerTicks++;
            umwelt.lauern(id).get();
            w = nimmWahr(plan);
            if (w == null)
                return;
        }
    }

    /** HaseJagen, Plan B: Hetzjagd mit Abschneiden des Fluchtwegs. Scheitert nie. */
    @Plan(trigger = @Trigger(goals = HaseJagen.class))
    protected void hetzjagd(IPlan plan)
    {
        Wahrnehmung w = nimmWahr(plan);
        if (w == null)
            return;

        if (versteck.get() != null)
            beendeLauern("bricht das Lauern ab und jagt");

        while (true)
        {
            jagdSchritt(w);
            w = nimmWahr(plan);
            if (w == null)
                return;
        }
    }

    /** HaseAuflauern: zum Lauerplatz, dort geduckt warten; ohne Hasen nach 7 s aufgeben. */
    @Plan(trigger = @Trigger(goals = HaseAuflauern.class))
    protected void lauern(IPlan plan)
    {
        while (true)
        {
            Wahrnehmung w = nimmWahr(plan);
            if (w == null)
                return;

            if (!amLauerplatz(w))
                umwelt.bewegeZu(id, lauerX, lauerY).get();   // hinlaufen (noch nicht geduckt)
            else if (lauerTicks >= LAUER_MAX_OHNE_HASE)
                beendeLauern("hat lange genug gelauert und gibt auf");   // -> Ziel erreicht, Plan endet
            else
            {
                lauerTicks++;
                umwelt.lauern(id).get();   // ducken und einen Tick warten
            }
        }
    }

    /** AmBauBleiben: meistens still sitzen, ab und zu ein Stück tollen. */
    @Plan(trigger = @Trigger(goals = AmBauBleiben.class))
    protected void tollen(IPlan plan)
    {
        while (true)
        {
            Wahrnehmung w = nimmWahr(plan);
            if (w == null)
                return;
            tollSchritt(w);
        }
    }

    /** Abwandern: direkt zum Rand, dort entfernt die Welt ihn ("abgewandert"). */
    @Plan(trigger = @Trigger(goals = Abwandern.class))
    protected void zumRand(IPlan plan)
    {
        while (true)
        {
            Wahrnehmung w = nimmWahr(plan);
            if (w == null)
                return;
            umwelt.bewegeZu(id, bauX, bauY).get();
        }
    }

    // ------------------------------------------------------------------
    // Wahrnehmen
    // ------------------------------------------------------------------

    /**
     * Wahrnehmen und alle Beliefs aktualisieren. "Atomar": Jadex darf den Plan
     * erst abbrechen, wenn ALLE Beliefs neu gesetzt sind (sonst wäre das Wissen
     * halb alt, halb neu). Bricht Jadex ab, kommt diese Methode nicht zurück.
     *
     * @return die Wahrnehmung, oder null, wenn der Fuchs tot ist (Agent beendet sich)
     */
    private Wahrnehmung nimmWahr(IPlan plan)
    {
        Wahrnehmung w = umwelt.wasIstInMeinerNaehe(id).get();
        if (!w.lebendig())
        {
            agent.terminate();   // verhungert, altersschwach, gefressen? -> Agent beendet sich
            return null;
        }
        plan.startAtomic();
        aktualisiereWissen(w);
        plan.endAtomic();   // hier bricht Jadex ggf. ab (Ziel erreicht / unterdrückt)
        return w;
    }

    /** Belief-Revision: Wissen an die neue Wahrnehmung anpassen. */
    private void aktualisiereWissen(Wahrnehmung w)
    {
        if (lauerPause > 0)
            lauerPause--;

        pruefeBau(w);
        lerneBuesche(w);

        phase.set(w.abwandern() ? Phase.ABWANDERER : w.welpe() ? Phase.WELPE : Phase.ERWACHSEN);

        hase = w.naechstes(Art.HASE);
        if (hase != null)
        {
            letzterHaseX = hase.x();
            letzterHaseY = hase.y();
            suchZielX = Float.NaN;
        }
        else
        {
            // Kein Hase zu sehen. Ist gerade einer in einem bekannten Busch verschwunden?
            // Dann (manchmal) auf die Lauer legen -> Belief versteck -> Ziel HaseAuflauern
            if (versteck.get() == null && STRATEGIE_LAUERN && lauerPause == 0 && phase.get() == Phase.ERWACHSEN)
            {
                Punkt busch = erkenneVersteck();
                if (busch != null && zufall.nextFloat() < LAUER_WAHRSCHEINLICHKEIT)
                    beginneLauern(w, busch);
            }
            letzterHaseX = Float.NaN;   // Sichtung ist verarbeitet
            letzterHaseY = Float.NaN;
        }
        haseInSicht.set(hase != null);
    }

    // ------------------------------------------------------------------
    // Wissen aktualisieren
    // ------------------------------------------------------------------

    /**
     * Gedächtnis pflegen:
     * - Vergessen: gemerkte Büsche, die gerade in Sicht sein müssten,
     *   aber nicht mehr da sind (z. B. später vom Landwirt gemäht)
     * - Lernen: sichtbare Büsche im eigenen Revier merken
     */
    private void lerneBuesche(Wahrnehmung w)
    {
        int vorher = bekannteBuesche.size();
        float sicherSichtbar = Art.FUCHS.sicht - 0.5f;   // kleiner Puffer am Sichtrand

        bekannteBuesche.removeIf(b ->
            b.abstandZu(w.x(), w.y()) <= sicherSichtbar && !w.buesche().contains(b));

        for (Punkt b : w.buesche())
            if (b.abstandZu(bauX, bauY) <= Welt.REVIER_RADIUS)
                bekannteBuesche.add(b);

        if (bekannteBuesche.size() != vorher)
            System.out.printf("Fuchs %d kennt jetzt %d Busch-Zellen in seinem Revier%n",
                id, bekannteBuesche.size());
    }

    /**
     * Ist der Hase, den ich eben noch gesehen habe, in einen bekannten Busch gelaufen?
     * (Bekannte Büsche liegen immer im eigenen Revier.)
     *
     * @return der Busch, in dem der Hase verschwunden ist, oder null
     */
    private Punkt erkenneVersteck()
    {
        if (Float.isNaN(letzterHaseX))
            return null;   // in der letzten Runde war kein Hase zu sehen

        Punkt busch = naechsterBusch(letzterHaseX, letzterHaseY, bekannteBuesche);

        // Hase war nicht an einem bekannten Busch -> wohl nur aus der Sicht gelaufen
        if (busch == null || busch.abstandZu(letzterHaseX, letzterHaseY) > VERSTECK_ERKENNEN)
            return null;
        return busch;
    }

    // ------------------------------------------------------------------
    // Handlungen
    // ------------------------------------------------------------------

    /** Ein Jagdschritt: zuschlagen, wenn nah genug, sonst (strategisch) hinterher. */
    private void jagdSchritt(Wahrnehmung w)
    {
        if (hase == null)
        {
            umwelt.bewegeZu(id, w.x(), w.y()).get();   // (kommt praktisch nicht vor) kurz stehen
            return;
        }
        jagen(w, hase);
    }

    private void jagen(Wahrnehmung w, Sichtung hase)
    {
        if (hase.abstand() <= Welt.FANG_RADIUS)
        {
            umwelt.fangen(id, hase.id()).get();
            return;
        }
        float[] ziel = STRATEGIE_ABSCHNEIDEN
            ? planAbschneiden(w, hase)
            : planDirektHinterher(w, hase);
        umwelt.bewegeZu(id, ziel[0], ziel[1]).get();
    }

    /**
     * ANSPRUNG aus der Lauer: mit kurzem Sprint zum Abfangpunkt zwischen
     * Hase und Deckung (bzw. direkt auf den Hasen, wenn der Weg schon zu ist).
     * Nicht mehr einfach hinterher – von hinten holt er den Hasen nach dem
     * Sprint kaum noch ein.
     */
    private void ansprung(Wahrnehmung w, Sichtung hase)
    {
        if (hase.abstand() <= Welt.FANG_RADIUS)
        {
            umwelt.fangen(id, hase.id()).get();
            return;
        }
        float[] ziel = planAbschneiden(w, hase);
        umwelt.springeAn(id, ziel[0], ziel[1]).get();
        // Danach jagt er normal weiter (ebenfalls mit Abschneiden).
    }

    /** Lauerplatz festlegen: LAUER_ABSTAND vor dem Busch, auf der Seite des Fuchses. */
    private void beginneLauern(Wahrnehmung w, Punkt busch)
    {
        float dx = w.x() - busch.x(), dy = w.y() - busch.y();
        float d = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
        lauerX = klemme(busch.x() + dx / d * LAUER_ABSTAND, RAND, Welt.SPALTEN * Welt.ZELLE - RAND);
        lauerY = klemme(busch.y() + dy / d * LAUER_ABSTAND, RAND, Welt.ZEILEN * Welt.ZELLE - RAND);
        lauerTicks = 0;
        System.out.printf("Fuchs %d hat gesehen, wie ein Hase im Busch verschwand – er legt sich auf die Lauer%n", id);
        versteck.set(busch);   // Belief -> Jadex legt das Ziel HaseAuflauern an
    }

    /** Lauern beenden und eine Pause einlegen (damit er nicht vor dem Busch "festklebt"). */
    private void beendeLauern(String grund)
    {
        System.out.printf("Fuchs %d %s%n", id, grund);
        lauerPause = LAUER_PAUSE_RUNDEN;
        versteck.set(null);    // Belief -> Ziel HaseAuflauern ist erreicht
    }

    /** Ein Suchschritt: eine Etappe zu einem Suchziel im Revier. */
    private void suchSchritt(Wahrnehmung w)
    {
        if (Math.hypot(bauX - w.x(), bauY - w.y()) > Welt.REVIER_RADIUS)
        {
            // Außerhalb des Reviers (z. B. nach dem Umzug): erst zum neuen Bau
            float[] ziel = schrittRichtung(w.x(), w.y(), bauX, bauY, SUCH_SCHRITT);
            umwelt.bewegeZu(id, ziel[0], ziel[1]).get();
            return;
        }
        float[] ziel = planRevierAbsuchen(w);
        umwelt.bewegeZu(id, ziel[0], ziel[1]).get();
    }

    /**
     * Ein Welpen-Schritt: meistens still am Bau sitzen, ab und zu ein kleines Stück
     * tollen. Hat er sich zu weit entfernt, zurück zum Bau.
     */
    private void tollSchritt(Wahrnehmung w)
    {
        double vomBau = Math.hypot(bauX - w.x(), bauY - w.y());
        if (vomBau > WELPEN_RADIUS)
        {
            float[] ziel = schrittRichtung(w.x(), w.y(), bauX, bauY, 1f);
            umwelt.bewegeZu(id, ziel[0], ziel[1]).get();
        }
        else if (zufall.nextFloat() < TOLL_CHANCE)
        {
            // Zufälliger Punkt im Umkreis des Baus
            double winkel = zufall.nextDouble() * 2 * Math.PI;
            float weite = zufall.nextFloat() * WELPEN_RADIUS;
            umwelt.bewegeZu(id, bauX + (float) Math.cos(winkel) * weite,
                                bauY + (float) Math.sin(winkel) * weite).get();
        }
        else
            umwelt.bewegeZu(id, w.x(), w.y()).get();   // einen Tick sitzen bleiben
    }

    // ------------------------------------------------------------------
    // Entscheidungshilfen
    // ------------------------------------------------------------------

    /**
     * Hat die Welt mir einen neuen Bau gegeben (Abwandern im Herbst)?
     * Dann ist das alte Wissen wertlos: Büsche, Lauerplatz und Suchziel gehören
     * zum alten Revier -> vergessen (Belief-Revision).
     */
    private void pruefeBau(Wahrnehmung w)
    {
        if (w.bauX() == bauX && w.bauY() == bauY)
            return;
        bauX = w.bauX();
        bauY = w.bauY();
        bekannteBuesche.clear();
        suchZielX = Float.NaN;
        suchZielY = Float.NaN;
        if (w.abwandern())
            System.out.printf("Fuchs %d findet keinen freien Bauplatz und wandert ab%n", id);
        else
            System.out.printf("Fuchs %d verlässt den Bau der Mutter und zieht nach (%.0f | %.0f)%n", id, bauX, bauY);
        versteck.set(null);   // Lauerplatz gehört zum alten Revier
    }

    /** Liegt er gerade auf seinem Lauerplatz (und darf noch warten)? */
    private boolean aufDerLauer(Wahrnehmung w)
    {
        return versteck.get() != null && amLauerplatz(w) && lauerTicks < LAUER_MAX_MIT_HASE;
    }

    private boolean amLauerplatz(Wahrnehmung w)
    {
        return Math.hypot(lauerX - w.x(), lauerY - w.y()) < 0.5;
    }

    /**
     * Lohnt sich der Angriff? Ja, wenn EINER der beiden Wege mit Puffer klappt:
     *
     *   1. Direkt:      Fuchs erreicht den Hasen, bevor der Hase am Buschrand ist.
     *   2. Abschneiden: Fuchs ist vor dem Hasen am Abfangpunkt zwischen Hase und Busch
     *                   (dann ist der Fluchtweg versperrt).
     *
     * Nie, wenn der Hase ohnehin direkt an einer Deckung sitzt.
     *
     * @param mitSprint true beim Ansprung aus der Lauer (kurze Sprint-Phase)
     */
    private boolean lohntAngriff(Wahrnehmung w, Sichtung hase, boolean mitSprint)
    {
        Punkt deckung = naechsterBusch(hase.x(), hase.y(), alleBuesche(w));
        if (deckung == null)
            return true;   // keine Deckung bekannt -> Hase hat keine Fluchtmöglichkeit

        float haseZurDeckung = deckung.abstandZu(hase.x(), hase.y());
        if (haseZurDeckung < MIN_DECKUNGSABSTAND)
            return false;  // Hase ist mit zwei Sprüngen wieder drin -> sinnlos

        // Weg 1: direkt erwischen, bevor er am Buschrand (nicht der Mitte!) ist
        float zeitHaseZurDeckung = (haseZurDeckung - DECKUNGS_RAND) / Art.HASE.tempo;
        float zeitDirekt = zeitBis(hase.abstand() - Welt.FANG_RADIUS, mitSprint);
        if (zeitDirekt * SICHERHEIT < zeitHaseZurDeckung)
            return true;

        // Weg 2: Fluchtweg abschneiden – vor dem Hasen am Abfangpunkt sein
        float abfangX = hase.x() + (deckung.x() - hase.x()) * ABSCHNEIDEN_ANTEIL;
        float abfangY = hase.y() + (deckung.y() - hase.y()) * ABSCHNEIDEN_ANTEIL;
        float fuchsZumAbfang = (float) Math.hypot(abfangX - w.x(), abfangY - w.y());
        float haseZumAbfang = (float) Math.hypot(abfangX - hase.x(), abfangY - hase.y());

        float zeitFuchs = zeitBis(fuchsZumAbfang, mitSprint);
        float zeitHase = haseZumAbfang / Art.HASE.tempo;
        return zeitFuchs * SICHERHEIT < zeitHase;
    }

    /**
     * Wie viele Ticks braucht der Fuchs für diese Strecke?
     * Mit Sprint: die ersten SPRINT_TICKS schnell, danach normales Tempo.
     */
    private float zeitBis(float strecke, boolean mitSprint)
    {
        if (strecke <= 0)
            return 0;
        if (!mitSprint)
            return strecke / Art.FUCHS.tempo;

        float sprintStrecke = Welt.SPRINT_TICKS * SPRINT_TEMPO;
        if (strecke <= sprintStrecke)
            return strecke / SPRINT_TEMPO;
        return Welt.SPRINT_TICKS + (strecke - sprintStrecke) / Art.FUCHS.tempo;
    }

    // ------------------------------------------------------------------
    // Pläne (berechnen nur Ziele)
    // ------------------------------------------------------------------

    /**
     * Revier absuchen: ein zufälliges Ziel im Revier wählen und in
     * Etappen dorthin laufen. Nach jeder Etappe schaut er neu hin
     * (und lernt dabei Büsche kennen).
     */
    private float[] planRevierAbsuchen(Wahrnehmung w)
    {
        boolean keinZiel = Float.isNaN(suchZielX);
        boolean zielErreicht = !keinZiel
            && Math.hypot(suchZielX - w.x(), suchZielY - w.y()) < 1f;

        if (keinZiel || zielErreicht)
        {
            // Zufälliger Punkt im Kreis um den Bau (sqrt -> gleichmäßig verteilt).
            // Ziel muss auf der Karte liegen, sonst hängt der Fuchs am Rand fest.
            double winkel = zufall.nextDouble() * 2 * Math.PI;
            double r = Math.sqrt(zufall.nextDouble()) * Welt.REVIER_RADIUS;
            suchZielX = klemme(bauX + (float) (Math.cos(winkel) * r), RAND, Welt.SPALTEN * Welt.ZELLE - RAND);
            suchZielY = klemme(bauY + (float) (Math.sin(winkel) * r), RAND, Welt.ZEILEN * Welt.ZELLE - RAND);
        }
        return schrittRichtung(w.x(), w.y(), suchZielX, suchZielY, SUCH_SCHRITT);
    }

    /** Einfach direkt auf den Hasen zu. */
    private float[] planDirektHinterher(Wahrnehmung w, Sichtung hase)
    {
        return schrittRichtung(w.x(), w.y(), hase.x(), hase.y(), JAGD_SCHRITT);
    }

    /**
     * Fluchtweg abschneiden (mit Gedächtnis):
     * 1. Welcher Busch ist für den Hasen der nächste? (bekannte + sichtbare Büsche)
     * 2. Ist der Fuchs näher an diesem Busch als der Hase?
     *    nein -> zuerst auf die Linie Hase -> Busch, Richtung Busch
     *    ja   -> Weg ist versperrt, direkt angreifen
     */
    private float[] planAbschneiden(Wahrnehmung w, Sichtung hase)
    {
        Punkt busch = naechsterBusch(hase.x(), hase.y(), alleBuesche(w));
        if (busch == null)
            return planDirektHinterher(w, hase);

        float fuchsZumBusch = busch.abstandZu(w.x(), w.y());
        float haseZumBusch = busch.abstandZu(hase.x(), hase.y());
        if (fuchsZumBusch < haseZumBusch)
            return planDirektHinterher(w, hase);   // Fluchtweg ist versperrt: angreifen

        float zielX = hase.x() + (busch.x() - hase.x()) * ABSCHNEIDEN_ANTEIL;
        float zielY = hase.y() + (busch.y() - hase.y()) * ABSCHNEIDEN_ANTEIL;
        return schrittRichtung(w.x(), w.y(), zielX, zielY, JAGD_SCHRITT);
    }

    // ------------------------------------------------------------------
    // Hilfsfunktionen
    // ------------------------------------------------------------------

    /** Alle Büsche, die der Fuchs kennt oder gerade sieht. */
    private Set<Punkt> alleBuesche(Wahrnehmung w)
    {
        Set<Punkt> alle = new HashSet<>(bekannteBuesche);
        alle.addAll(w.buesche());
        return alle;
    }

    /** Der Busch, der dem Punkt (x, y) am nächsten ist – oder null. */
    private Punkt naechsterBusch(float x, float y, Set<Punkt> buesche)
    {
        Punkt bester = null;
        float besterAbstand = Float.MAX_VALUE;
        for (Punkt b : buesche)
        {
            float d = b.abstandZu(x, y);
            if (d < besterAbstand)
            {
                besterAbstand = d;
                bester = b;
            }
        }
        return bester;
    }

    /** Ein Schritt von (vonX, vonY) Richtung (nachX, nachY), höchstens maxSchritt lang. */
    private float[] schrittRichtung(float vonX, float vonY, float nachX, float nachY, float maxSchritt)
    {
        float dx = nachX - vonX, dy = nachY - vonY;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 0.001f)
            return new float[] { vonX, vonY };
        float s = Math.min(maxSchritt, d);
        return new float[] { vonX + dx / d * s, vonY + dy / d * s };
    }

    /** Wert auf den Bereich [min, max] begrenzen. */
    private static float klemme(float wert, float min, float max)
    {
        return Math.max(min, Math.min(max, wert));
    }
}