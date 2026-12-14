package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Scenariusze biznesowe w stylu BDD (Mając / Kiedy / Wtedy) - odpowiednik test_11_bdd z TaxLab.
 *
 * Treść scenariuszy w języku biznesowym jest w pliku docs/scenariusze.feature (Gherkin).
 * Tutaj każdy scenariusz jest wykonywalnym testem JUnit - bez biblioteki Cucumber,
 * bo w TaxLab pytest-bdd również był opcjonalny. Nazwy metod = tytuły scenariuszy z pliku .feature.
 */
@DisplayName("T11 Scenariusze biznesowe (Mając / Kiedy / Wtedy)")
class T11_ScenariuszeBddTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("Scenariusz 1: Dyspozytor nie może przeciążyć technika ponad 8 godzin dziennie")
    void scenariusz1_przeciazenieTechnika() throws Exception {
        // Mając technika Tomasza z 7 godzinami zaplanowanymi na 14.05.2030
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        Pracownik tomasz = s.technik("Tomasz Technik", "tomasz");
        ZgloszenieSerwisowe pierwsze = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(pierwsze.getId(), tomasz.id(), SrodowiskoTestowe.DZIS, 7, List.of());
        ZgloszenieSerwisowe nowe = s.zgloszenie(TypZgloszenia.AWARIA);

        // Kiedy dyspozytor przydziela mu nowe zgłoszenie na 2 godziny tego samego dnia
        ValidationException blad = assertThrows(ValidationException.class,
                () -> s.biuro.przydziel(nowe.getId(), tomasz.id(), SrodowiskoTestowe.DZIS, 2, List.of()));

        // Wtedy system odmawia, podaje liczbę wolnych godzin, a zgłoszenie pozostaje NOWE
        assertTrue(blad.getMessage().contains("Wolne: 1 h"), blad.getMessage());
        assertEquals(StatusZgloszenia.NOWE, s.zgloszenieNr(nowe.getId()).getStatus());
    }

    @Test
    @DisplayName("Scenariusz 2: Jedyny miernik nie może jechać do dwóch klientów tego samego dnia")
    void scenariusz2_jedenMiernik() throws Exception {
        // Mając jeden multimetr w magazynie, zarezerwowany przez Tomasza na 14.05.2030
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        Pracownik tomasz = s.technik("Tomasz Technik", "tomasz");
        Pracownik anna = s.technik("Anna Technik", "anna");
        PozycjaMagazynowa multimetr = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 1);
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(a.getId(), tomasz.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(multimetr.id(), 1)));

        // Kiedy dyspozytor próbuje dać ten multimetr Annie na ten sam dzień
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(b.getId(), anna.id(), SrodowiskoTestowe.DZIS, 2,
                List.of(new IloscPozycji(multimetr.id(), 1))));

        // Wtedy rezerwacja jest odrzucona, ale na następny dzień multimetr jest dostępny
        s.biuro.przydziel(b.getId(), anna.id(), SrodowiskoTestowe.JUTRO, 2, List.of(new IloscPozycji(multimetr.id(), 1)));
        assertEquals(StatusZgloszenia.PRZYDZIELONE, s.zgloszenieNr(b.getId()).getStatus());
    }

    @Test
    @DisplayName("Scenariusz 3: Zakończona naprawa zdejmuje zużyte części ze stanu magazynu")
    void scenariusz3_naprawaZuzywaCzesci() throws Exception {
        // Mając 5 grzałek w magazynie i awarię przydzieloną Tomaszowi z 2 grzałkami
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        Pracownik tomasz = s.technik("Tomasz Technik", "tomasz");
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), tomasz.id(), SrodowiskoTestowe.DZIS, 3, List.of(new IloscPozycji(grzalka.id(), 2)));
        s.biuro.rozpocznijPrace(z.getId(), tomasz.id());

        // Kiedy Tomasz składa raport z użyciem 1 grzałki
        s.biuro.zlozRaport(z.getId(), tomasz.id(), "Wymiana grzałki", RezultatRaportu.NAPRAWIONE, 3,
                List.of(new IloscPozycji(grzalka.id(), 1)));

        // Wtedy zgłoszenie jest ZAKOŃCZONE, w magazynie zostają 4 grzałki i żadna nie jest zarezerwowana
        assertEquals(StatusZgloszenia.ZAKONCZONE, s.zgloszenieNr(z.getId()).getStatus());
        assertEquals(4, s.stan(grzalka.id()));
        assertEquals(0, s.biuro.zarezerwowane(grzalka.id()));
    }

    @Test
    @DisplayName("Scenariusz 4: Technik nie może zamknąć cudzego zgłoszenia")
    void scenariusz4_cudzeZgloszenie() throws Exception {
        // Mając zgłoszenie przydzielone i rozpoczęte przez Tomasza
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        Pracownik tomasz = s.technik("Tomasz Technik", "tomasz");
        Pracownik anna = s.technik("Anna Technik", "anna");
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(z.getId(), tomasz.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.rozpocznijPrace(z.getId(), tomasz.id());

        // Kiedy Anna próbuje złożyć do niego raport
        assertThrows(ValidationException.class,
                () -> s.biuro.zlozRaport(z.getId(), anna.id(), "To nie moje", RezultatRaportu.NAPRAWIONE, 1, List.of()));

        // Wtedy zgłoszenie dalej jest W TOKU u Tomasza i nie ma raportu
        assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(z.getId()).getStatus());
        assertTrue(s.zgloszenieNr(z.getId()).getRaport().isEmpty());
    }
}
