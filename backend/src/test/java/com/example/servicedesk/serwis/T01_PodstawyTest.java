package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pierwsze testy - wzorzec AAA (Arrange / Act / Assert), odpowiednik test_01 z TaxLab.
 */
@DisplayName("T01 Podstawy (AAA)")
class T01_PodstawyTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
    }

    @Test
    @DisplayName("Nowe zgłoszenie ma status NOWE, datę z zegara i nikogo przydzielonego")
    void noweZgloszenie() throws Exception {
        // Arrange - środowisko z @BeforeEach

        // Act
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);

        // Assert
        assertEquals(StatusZgloszenia.NOWE, z.getStatus());
        assertEquals(SrodowiskoTestowe.DZIS, z.getDataUtworzenia());
        assertTrue(z.getIdPrzydzielonyPracownikId().isEmpty());
        assertTrue(z.getRaport().isEmpty());
    }

    @Test
    @DisplayName("Kolejni pracownicy dostają kolejne numery ID, dane są przycinane ze spacji")
    void kolejneIdPracownikow() throws Exception {
        Pracownik a = s.biuro.addPracownika("  Anna Nowak  ", " Technik ", null);
        Pracownik b = s.biuro.addPracownika("Jan Kowalski", "", "");

        assertEquals(1, a.id());
        assertEquals(2, b.id());
        assertEquals("Anna Nowak", a.nazwa());
        assertEquals("Technik", a.stanowisko());
        assertEquals("", a.telefon());
    }

    @Test
    @DisplayName("Przegląd dyspozytora liczy zgłoszenia w każdym statusie (także zera)")
    void liczbaWgStatusu() throws Exception {
        s.zgloszenie(TypZgloszenia.AWARIA);
        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);

        Map<StatusZgloszenia, Long> liczby = s.biuro.liczbaWgStatusu();

        assertEquals(2L, (long) liczby.get(StatusZgloszenia.NOWE));
        assertEquals(0L, (long) liczby.get(StatusZgloszenia.ZAKONCZONE));
        assertEquals(StatusZgloszenia.values().length, liczby.size());
    }

    @Test
    @DisplayName("Pusty folder danych = pierwszy start, aplikacja wymaga utworzenia administratora")
    void pierwszyStart() throws Exception {
        assertTrue(s.konta.wymagaPierwszegoAdministratora());

        s.konta.utworzPierwszegoAdministratora("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);

        assertFalse(s.konta.wymagaPierwszegoAdministratora());
    }
}
