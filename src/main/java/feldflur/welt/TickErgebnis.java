package feldflur.welt;

import java.util.List;

/**
 * Was in einem Tick passiert ist, damit der UmweltAgent die Agenten benachrichtigen kann.
 *
 * @param angekommen   Tiere, die ihr Ziel erreicht haben
 * @param unterbrochen Tiere, die stehen geblieben sind, weil unterwegs
 *                     etwas Wichtiges aufgetaucht ist
 * @param gestorben    Tiere, die in diesem Tick gestorben sind (verhungert, altersschwach, verwaist)
 * @param geboren      Tiere, die in diesem Tick geboren wurden – für sie muss
 *                     der UmweltAgent noch einen Agenten (ein "Gehirn") starten
 */
public record TickErgebnis(
    List<Integer> angekommen,
    List<Integer> unterbrochen,
    List<Todesfall> gestorben,
    List<Geburt> geboren)
{
    /** Ein Tier ist gestorben: wer, welche Art, woran. */
    public record Todesfall(int id, Art art, String ursache)
    {
    }

    /** Ein Tier wurde geboren: neue ID, welche Art, wer die Mutter ist. */
    public record Geburt(int id, Art art, int mutterId)
    {
    }
}