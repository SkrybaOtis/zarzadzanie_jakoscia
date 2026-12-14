package com.example.servicedesk.serwis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Własności haszowania haseł - odpowiednik test_08 (Hypothesis) z TaxLab.
 * Zamiast jednego przykładu sprawdzamy WŁASNOŚCI, które muszą zachodzić dla każdego hasła.
 */
@DisplayName("T08 Własności haszowania haseł")
class T08_WlasnosciHaslaTest {

    @ParameterizedTest(name = "hasło: {0}")
    @ValueSource(strings = {"BardzoDobreHaslo1", "zażółć gęślą jaźń", "spacje   w   środku", ";;;:::\\\\", "a"})
    @DisplayName("Własność 1: zahaszowane hasło zawsze pasuje do siebie i nie pasuje do innego")
    void hashPasujeDoSiebie(String haslo) {
        String hash = HasherHasel.zahaszuj(haslo);

        assertTrue(HasherHasel.pasuje(haslo, hash));
        assertFalse(HasherHasel.pasuje(haslo + "x", hash));
    }

    @Test
    @DisplayName("Własność 2: to samo hasło daje za każdym razem inny hash (losowa sól)")
    void solJestLosowa() {
        String a = HasherHasel.zahaszuj("BardzoDobreHaslo1");
        String b = HasherHasel.zahaszuj("BardzoDobreHaslo1");

        assertNotEquals(a, b);
        assertTrue(HasherHasel.pasuje("BardzoDobreHaslo1", a));
        assertTrue(HasherHasel.pasuje("BardzoDobreHaslo1", b));
    }

    @Test
    @DisplayName("Własność 3: hash nie zawiera hasła ani separatora CSV (';')")
    void hashBezpiecznyDlaCsv() {
        String hash = HasherHasel.zahaszuj("TajneHaslo;123");

        assertFalse(hash.contains("TajneHaslo"));
        assertFalse(hash.contains(";"));
        assertTrue(hash.split(":").length == 2, "format sol:skrot");
    }
}
