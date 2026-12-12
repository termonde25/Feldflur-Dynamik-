package feldflur.gui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;

/**
 * Die Schriften des Menüs, erzeugt aus der TTF-Schrift "Inter" (SIL Open Font License,
 * siehe resources/schrift/Inter-LICENSE.txt).
 *
 * Warum nicht einfach new BitmapFont()? Die eingebaute Schrift ist ein fertiges
 * 15-Pixel-Bild ohne Umlaute. Auf einem Retina-Bildschirm wird sie hochskaliert
 * und wirkt pixelig. Hier rendert FreeType jede Schrift in der echten Pixelgröße
 * des Bildschirms (Größe x Pixeldichte) und skaliert sie dann für das Layout
 * wieder auf "logische" Pixel herunter – dadurch bleibt sie scharf.
 */
class Schriften
{
    final BitmapFont klein;    // Überschriften, Nebeninfos
    final BitmapFont normal;   // Fließtext
    final BitmapFont fett;     // Zahlen, Knöpfe, Info oben
    final BitmapFont gross;    // Datum im Panel
    final BitmapFont titel;    // "Feldflur-Dynamik"

    Schriften()
    {
        // Pixeldichte: 2 auf Retina-Bildschirmen, sonst 1
        float dichte = (float) Gdx.graphics.getBackBufferWidth() / Gdx.graphics.getWidth();

        FreeTypeFontGenerator regular = new FreeTypeFontGenerator(Gdx.files.classpath("schrift/Inter-Regular.ttf"));
        FreeTypeFontGenerator semibold = new FreeTypeFontGenerator(Gdx.files.classpath("schrift/Inter-SemiBold.ttf"));

        klein = erzeuge(semibold, 11, dichte);
        normal = erzeuge(regular, 14, dichte);
        fett = erzeuge(semibold, 14, dichte);
        gross = erzeuge(semibold, 20, dichte);
        titel = erzeuge(semibold, 16, dichte);

        regular.dispose();
        semibold.dispose();
    }

    private static BitmapFont erzeuge(FreeTypeFontGenerator generator, int groesse, float dichte)
    {
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = Math.round(groesse * dichte);   // in echten Bildschirm-Pixeln rendern
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        p.kerning = true;
        BitmapFont schrift = generator.generateFont(p);   // Standard-Zeichensatz enthält ä ö ü ß ·
        schrift.getData().setScale(1f / dichte);          // zurück auf logische Pixel
        schrift.setUseIntegerPositions(false);
        return schrift;
    }

    void dispose()
    {
        klein.dispose();
        normal.dispose();
        fett.dispose();
        gross.dispose();
        titel.dispose();
    }
}
