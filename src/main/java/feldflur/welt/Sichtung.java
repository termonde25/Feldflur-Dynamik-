package feldflur.welt;

import jadex.core.annotation.NoCopy;

/**
 * Ein anderes Tier, das ein Agent gerade sehen kann.
 *
 * @param weiblich       Weibchen? (nur bei Hasen von Bedeutung)
 * @param paarungsbereit Ist dieses Tier gerade bereit zur Paarung? (Hasen sehen das
 *                       einander an – in echt am Verhalten und am Geruch)
 */
@NoCopy
public record Sichtung(int id, Art art, float x, float y, float abstand,
    boolean weiblich, boolean paarungsbereit)
{
}
