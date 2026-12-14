package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Analiza wartości granicznych - odpowiednik test_02 z TaxLab.
 * Dla każdej reguły sprawdzamy: ostatnią wartość niepoprawną, pierwszą poprawną (i odwrotnie na górnej granicy).
 */
@DisplayName("T02 Wartości graniczne")
class T02_WartosciGraniczneTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;
    Pracownik technik;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
        technik = s.technik("Tomasz Technik", "tomasz");
    }

    @ParameterizedTest(name = "{0} h -> dozwolone: {1}")
    @CsvSource({"0, false", "1, true", "8, true", "9, false"})
    @DisplayName("Godziny przydziału: dozwolone 1..8")
    void godzinyPrzydzialu(int godziny, boolean dozwolone) throws Exception {
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, godziny, List.of()));
            assertEquals(StatusZgloszenia.PRZYDZIELONE, s.zgloszenieNr(z.getId()).getStatus());
        } else {
            assertThrows(ValidationException.class,
                    () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, godziny, List.of()));
            assertEquals(StatusZgloszenia.NOWE, s.zgloszenieNr(z.getId()).getStatus());
        }
    }

    @ParameterizedTest(name = "{0} h + {1} h tego samego dnia -> dozwolone: {2}")
    @CsvSource({"7, 1, true", "7, 2, false", "4, 4, true", "8, 1, false"})
    @DisplayName("Suma godzin technika w jednym dniu: maks. 8")
    void sumaGodzinDnia(int pierwsze, int drugie, boolean dozwolone) throws Exception {
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(a.getId(), technik.id(), SrodowiskoTestowe.DZIS, pierwsze, List.of());

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.przydziel(b.getId(), technik.id(), SrodowiskoTestowe.DZIS, drugie, List.of()));
        } else {
            assertThrows(ValidationException.class,
                    () -> s.biuro.przydziel(b.getId(), technik.id(), SrodowiskoTestowe.DZIS, drugie, List.of()));
        }
    }

    @Test
    @DisplayName("Limit 8 h dotyczy jednego dnia: 8 h dziś i 8 h jutro są dozwolone")
    void limitDziennyNiePrzechodziNaKolejnyDzien() throws Exception {
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(a.getId(), technik.id(), SrodowiskoTestowe.DZIS, 8, List.of());

        assertDoesNotThrow(() -> s.biuro.przydziel(b.getId(), technik.id(), SrodowiskoTestowe.JUTRO, 8, List.of()));
    }

    @ParameterizedTest(name = "dziś {0} dni -> dozwolone: {1}")
    @CsvSource({"-1, false", "0, true", "1, true"})
    @DisplayName("Data przydziału: nie w przeszłości (dziś jest dozwolone)")
    void dataPrzydzialu(int przesuniecieDni, boolean dozwolone) throws Exception {
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        var data = SrodowiskoTestowe.DZIS.plusDays(przesuniecieDni);

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), technik.id(), data, 2, List.of()));
        } else {
            assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), data, 2, List.of()));
        }
    }

    @ParameterizedTest(name = "hasło {0} znaków -> dozwolone: {1}")
    @CsvSource({"11, false", "12, true", "64, true"})
    @DisplayName("Długość hasła: min. 12 znaków")
    void dlugoscHasla(int dlugosc, boolean dozwolone) {
        String haslo = "a".repeat(dlugosc);

        if (dozwolone) {
            assertDoesNotThrow(() -> s.konta.utworzKonto("nowy", haslo, haslo, Rola.ADMINISTRATOR, null));
        } else {
            assertThrows(ValidationException.class, () -> s.konta.utworzKonto("nowy", haslo, haslo, Rola.ADMINISTRATOR, null));
        }
    }

    @ParameterizedTest(name = "login ''{0}'' jest odrzucany")
    @ValueSource(strings = {"ab", "abcdefghijklmnopqrstu", "jan kowalski", "jan@firma", "zażółć", ""})
    @DisplayName("Nazwa użytkownika: 3-20 znaków, tylko litery łacińskie, cyfry, . _ -")
    void niepoprawnyLogin(String login) {
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto(login, SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.ADMINISTRATOR, null));
    }

    @ParameterizedTest(name = "login ''{0}'' jest przyjmowany")
    @ValueSource(strings = {"abc", "abcdefghijklmnopqrst", "jan.kowalski", "j_k-2"})
    @DisplayName("Nazwa użytkownika: granice poprawne")
    void poprawnyLogin(String login) {
        assertDoesNotThrow(
                () -> s.konta.utworzKonto(login, SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.ADMINISTRATOR, null));
    }

    @ParameterizedTest(name = "raport {0} h -> dozwolone: {1}")
    @CsvSource({"0, false", "1, true", "24, true", "25, false"})
    @DisplayName("Przepracowane godziny w raporcie: 1..24")
    void godzinyRaportu(int godziny, boolean dozwolone) throws Exception {
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.rozpocznijPrace(z.getId(), technik.id());

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.zlozRaport(z.getId(), technik.id(), "Zrobione", RezultatRaportu.NAPRAWIONE, godziny, List.of()));
            assertEquals(StatusZgloszenia.ZAKONCZONE, s.zgloszenieNr(z.getId()).getStatus());
        } else {
            assertThrows(ValidationException.class,
                    () -> s.biuro.zlozRaport(z.getId(), technik.id(), "Zrobione", RezultatRaportu.NAPRAWIONE, godziny, List.of()));
            assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(z.getId()).getStatus());
        }
    }

    @ParameterizedTest(name = "stan {0} -> dozwolony: {1}")
    @CsvSource({"-1, false", "0, true", "1, true"})
    @DisplayName("Stan magazynowy: nie może być ujemny")
    void stanMagazynu(int stan, boolean dozwolony) {
        if (dozwolony) {
            assertDoesNotThrow(() -> s.pozycja("Uszczelka", KategoriaPozycji.CZESC_ZAMIENNA, stan));
        } else {
            assertThrows(ValidationException.class, () -> s.pozycja("Uszczelka", KategoriaPozycji.CZESC_ZAMIENNA, stan));
        }
    }

    @ParameterizedTest(name = "chcę {0} z 3 sztuk -> dozwolone: {1}")
    @CsvSource({"2, true", "3, true", "4, false"})
    @DisplayName("Rezerwacja pozycji: nie więcej niż wolne sztuki")
    void iloscRezerwacji(int ilosc, boolean dozwolone) throws Exception {
        var miernik = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 3);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        List<IloscPozycji> lista = List.of(new IloscPozycji(miernik.id(), ilosc));

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, lista));
        } else {
            assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, lista));
        }
    }

    @Test
    @DisplayName("Ilość w linii pozycji: 0 sztuk jest odrzucane już przez model")
    void zeroSztuk() {
        assertThrows(IllegalArgumentException.class, () -> new IloscPozycji(1, 0));
        assertDoesNotThrow(() -> new IloscPozycji(1, 1));
    }
}
