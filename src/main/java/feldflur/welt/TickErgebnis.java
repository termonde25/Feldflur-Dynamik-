package feldflur.welt;

import java.util.List;

/**
 * Was in einem Tick passiert ist, damit der UmweltAgent die Agenten benachrichtigen kann.
 *
 * @param angekommen   Tiere, die ihr Ziel erreicht haben
 * @param unterbrochen Tiere, die stehen geblieben sind, weil unterwegs
 *                     etwas Wichtiges aufgetaucht ist
 * @param gestorben    Tiere, die in diesem Tick gestorben sind (verhungert, altersschwach)
 */
public record TickErgebnis(List<Integer> angekommen, List<Integer> unterbrochen, List<Todesfall> gestorben)
{
    /** Ein Tier ist gestorben: wer, welche Art, woran. */
    public record Todesfall(int id, Art art, String ursache)
    {
    }
}