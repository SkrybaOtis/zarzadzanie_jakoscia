package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Sterowanie czasem - odpowiednik test_07 (monkeypatch daty) z TaxLab.
 * ServiceDesk dostaje Clock z zewnątrz, więc test może ustawić "dziś" na dowolny dzień
 * zamiast zależeć od daty uruchomienia (test działa tak samo dziś i za rok).
 */
@DisplayName("T07 Zegar wstrzykiwany (sterowanie czasem)")
class T07_ZegarTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("Data utworzenia zgłoszenia i data raportu pochodzą z wstrzykniętego zegara")
    void datyZZegara() throws Exception {
        LocalDate sylwester = LocalDate.of(2031, 12, 31);
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder, sylwester);
        Pracownik t = s.technik("Tomasz Technik", "tomasz");

        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(z.getId(), t.id(), sylwester, 1, List.of());
        s.biuro.rozpocznijPrace(z.getId(), t.id());
        s.biuro.zlozRaport(z.getId(), t.id(), "ok", RezultatRaportu.NAPRAWIONE, 1, List.of());

        assertEquals(sylwester, s.zgloszenieNr(z.getId()).getDataUtworzenia());
        assertEquals(sylwester, s.zgloszenieNr(z.getId()).getRaport().orElseThrow().dataRaportu());
    }

    @Test
    @DisplayName("Termin zaplanowany na 'jutro' staje się przeszłością, gdy zegar przesunie się o 2 dni")
    void uplywCzasu() throws Exception {
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        Pracownik t = s.technik("Tomasz Technik", "tomasz");
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), t.id(), SrodowiskoTestowe.JUTRO, 2, List.of()));

        s.otworz(SrodowiskoTestowe.DZIS.plusDays(2));   // aplikacja uruchomiona pojutrze

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), t.id(), SrodowiskoTestowe.JUTRO, 2, List.of()));
        assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), t.id(), SrodowiskoTestowe.DZIS.plusDays(2), 2, List.of()));
    }

    @Test
    @DisplayName("Przełom roku: 31.12 -> 01.01 jest traktowany jako kolejny dzień")
    void przelomRoku() throws Exception {
        LocalDate sylwester = LocalDate.of(2030, 12, 31);
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder, sylwester);
        Pracownik t = s.technik("Tomasz Technik", "tomasz");
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);

        s.biuro.przydziel(a.getId(), t.id(), sylwester, 8, List.of());

        assertDoesNotThrow(() -> s.biuro.przydziel(b.getId(), t.id(), LocalDate.of(2031, 1, 1), 8, List.of()));
    }
}
