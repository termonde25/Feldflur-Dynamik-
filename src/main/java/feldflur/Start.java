package feldflur;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

import feldflur.agenten.FuchsAgent;
import feldflur.agenten.HasenAgent;
import feldflur.gui.FeldflurAnzeige;
import feldflur.umwelt.SchnappschussKanal;
import feldflur.umwelt.UmweltAgent;
import jadex.core.IComponentHandle;
import jadex.core.IComponentManager;

public class Start
{
    /** Startbestand. Getestet (Stufe 5): mit 40 Hasen und 2 Füchsen überleben meist beide Arten. */
    public static final int START_HASEN = 40;
    public static final int START_FUECHSE = 2;

    public static void main(String[] args)
    {
        SchnappschussKanal kanal = new SchnappschussKanal();

        // Erst die Umwelt – und warten, bis sie wirklich läuft (.get()).
        // Das Handle brauchen wir, um ihr später Befehle zu schicken (Pause, Tempo).
        UmweltAgent umwelt = new UmweltAgent(kanal);
        IComponentHandle umweltHandle = IComponentManager.get().create(umwelt).get();

        for (int i = 0; i < START_HASEN; i++)
            IComponentManager.get().create(new HasenAgent());
        for (int i = 0; i < START_FUECHSE; i++)
            IComponentManager.get().create(new FuchsAgent());

        // libGDX läuft im main-Thread und blockiert, bis das Fenster geschlossen wird
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Feldflur-Dynamik");
        config.setWindowedMode(1000, 600 + FeldflurAnzeige.LEISTE_HOEHE);  // Feld + Statusleiste
        config.setForegroundFPS(60);
        new Lwjgl3Application(new FeldflurAnzeige(kanal, umweltHandle, umwelt), config);

        System.exit(0); // Fenster zu -> alle Agenten beenden
    }
}