package feldflur.welt;

import jadex.core.annotation.NoCopy;

/** Die vier Jahreszeiten (meteorologisch: Frühling = März bis Mai usw.). */
@NoCopy
public enum Jahreszeit
{
    FRUEHLING("Fruehling"),
    SOMMER("Sommer"),
    HERBST("Herbst"),
    WINTER("Winter");

    /** Name für die Anzeige (ohne Umlaut, falls die Schrift keine hat). */
    public final String anzeige;

    Jahreszeit(String anzeige)
    {
        this.anzeige = anzeige;
    }
}