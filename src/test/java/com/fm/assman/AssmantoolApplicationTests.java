package com.fm.assman;

import com.fm.assman.entities.Player;
import com.fm.assman.services.FmrteParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssmantoolApplicationTests {

    private final FmrteParser parser = new FmrteParser();

    @Test
    void parse_emptyInput_returnsEmptyList() {
        List<Player> result = parser.parse("");
        assertTrue(result.isEmpty());
    }

    @Test
    void parse_nullInput_returnsEmptyList() {
        List<Player> result = parser.parse(null);
        assertTrue(result.isEmpty());
    }

    @Test
    void parse_tooFewColumns_skipsLine() {
        // Ligne avec seulement 5 colonnes — doit être ignorée
        List<Player> result = parser.parse("Messi\t36\tArgentina\tInterMiami\tKey Player");
        assertTrue(result.isEmpty());
    }

    @Test
    void parse_validLine_returnsPlayer() {
        // Ligne TSV minimale valide (70+ colonnes)
        String line = buildMinimalTsvLine("Test Player", "25", "France", "FC Test");
        List<Player> result = parser.parse(line);

        assertFalse(result.isEmpty());
        Player p = result.get(0);
        assertEquals("Test Player", p.name);
        assertEquals("185 cm", p.height);
        assertEquals(25, p.age);
        assertEquals("France", p.nationalities);
        assertEquals("FC Test", p.club);
        assertEquals("12/03/2001", p.born);
        assertEquals(150, p.ca);
        assertEquals(175, p.pa);
        assertEquals("7.25", p.rating);
    }

    /** Construit une ligne TSV avec 71 colonnes (valeurs numériques à 10). */
    private static String buildMinimalTsvLine(String name, String age, String nat, String club) {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append('\t');   // 0  name
        sb.append(age).append('\t');    // 1  age
        sb.append(nat).append('\t');    // 2  nationality
        sb.append(club).append('\t');   // 3  club
        sb.append("185 cm\t");          // 4  height
        sb.append("Key Player\t");      // 5  agreed playing time
        sb.append("50000\t");           // 6  wages
        sb.append("0\t");               // 7  asking price
        sb.append("false\t");           // 8  injured
        sb.append("false\t");           // 9  regen
        for (int i = 0; i < 3; i++) sb.append("10\t");  // 10-12 professionalism, pressure, ambition
        for (int i = 0; i < 5; i++) sb.append("10\t");  // 13-17 consistency..dirtiness
        sb.append("10\t");              // 18  aggression
        sb.append("10\t");              // 19  versatility
        sb.append("2028-06-30\t");      // 20  expire date
        for (int i = 0; i < 14; i++) sb.append("10\t"); // 21-34 positions
        for (int i = 0; i < 32; i++) sb.append("10\t"); // 35-66 stats (pace..marking)
        sb.append("12/03/2001\t");      // 67  born
        sb.append("150\t");             // 68  CA
        sb.append("175\t");             // 69  PA
        sb.append("7.25");              // 70  rating
        return sb.toString();
    }
}
