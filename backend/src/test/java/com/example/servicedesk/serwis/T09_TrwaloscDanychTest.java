package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testy integracyjne z prawdziwymi plikami - odpowiednik test_09_sqlite z TaxLab.
 *
 * Kluczowy ruch: zapisujemy przez jedną instancję Zaplecza, a sprawdzamy przez NOWĄ instancję
 * otwartą na tym samym folderze (= restart aplikacji). Dopiero to dowodzi trwałości, a nie tylko
 * tego, że obiekt w pamięci ma dobre pola.
 */
@DisplayName("T09 Trwałość danych (integracja z plikami CSV)")
class T09_TrwaloscDanychTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
    }

    @Test
    @DisplayName("Pełne zgłoszenie z przydziałem, pozycjami i raportem przetrwa restart aplikacji")
    void pelneZgloszeniePoRestarcie() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka 2 kW", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        PozycjaMagazynowa miernik = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 2);
        ZgloszenieSerwisowe z = s.biuro.addZgloszenie(TypZgloszenia.AWARIA, "Firma; \"Kłos\" Sp. z o.o.",
                "ul. Długa 5\\7", "", "Piec", "Linia 1\nLinia 2; średnik");
        s.biuro.przydziel(z.getId(), t.id(), SrodowiskoTestowe.DZIS, 3,
                List.of(new IloscPozycji(grzalka.id(), 2), new IloscPozycji(miernik.id(), 1)));
        s.biuro.rozpocznijPrace(z.getId(), t.id());
        s.biuro.zlozRaport(z.getId(), t.id(), "Wymiana;\ngrzałki", RezultatRaportu.DALSZE_DZIALANIA, 3,
                List.of(new IloscPozycji(grzalka.id(), 1)));

        s.otworzPonownie();

        ZgloszenieSerwisowe w = s.zgloszenieNr(z.getId());
        assertEquals("Firma; \"Kłos\" Sp. z o.o.", w.getNazwaKlienta());
        assertEquals("ul. Długa 5\\7", w.getAdres());
        assertEquals("Linia 1\nLinia 2; średnik", w.getOpis());
        assertEquals(StatusZgloszenia.ZAKONCZONE, w.getStatus());
        assertEquals(t.id(), w.getIdPrzydzielonyPracownikId().orElseThrow());
        assertEquals(SrodowiskoTestowe.DZIS, w.getPlanowanaDate().orElseThrow());
        assertEquals(3, w.getPlanowaneGodziny());
        assertEquals(List.of(new IloscPozycji(grzalka.id(), 2), new IloscPozycji(miernik.id(), 1)), w.getPrzydzielonePozycje());
        RaportSerwisowy r = w.getRaport().orElseThrow();
        assertEquals("Wymiana;\ngrzałki", r.wykonanePrace());
        assertEquals(RezultatRaportu.DALSZE_DZIALANIA, r.rezultat());
        assertEquals(List.of(new IloscPozycji(grzalka.id(), 1)), r.uzytePozycje());
        assertEquals(4, s.stan(grzalka.id()));
    }

    @Test
    @DisplayName("Statusy pośrednie (PRZYDZIELONE, W_TOKU) i rezerwacje też przetrwają restart")
    void statusyPosrednie() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.AWARIA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(a.getId(), t.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(grzalka.id(), 2)));
        s.biuro.przydziel(b.getId(), t.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.rozpocznijPrace(b.getId(), t.id());

        s.otworzPonownie();

        assertEquals(StatusZgloszenia.PRZYDZIELONE, s.zgloszenieNr(a.getId()).getStatus());
        assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(b.getId()).getStatus());
        assertEquals(2, s.biuro.zarezerwowane(grzalka.id()));
        assertEquals(4, s.biuro.getHarmonogram(t.id()).stream().mapToInt(ZgloszenieSerwisowe::getPlanowaneGodziny).sum());
    }

    @Test
    @DisplayName("Konta przetrwają restart: można się zalogować, a hasło NIE jest zapisane jawnie")
    void kontaPoRestarcie() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");

        s.otworzPonownie();

        KontoUzytkownika k = assertDoesNotThrow(() -> s.konta.zaloguj("tomasz", SrodowiskoTestowe.HASLO));
        assertEquals(Rola.TECHNIK, k.rola());
        assertEquals(t.id(), k.pracownikId());
        assertTrue(s.konta.czyTechnik(t.id()));
        String plik = Files.readString(folder.resolve("uzytkownicy.csv"), StandardCharsets.UTF_8);
        assertFalse(plik.contains(SrodowiskoTestowe.HASLO), "hasło jawnym tekstem w pliku!");
    }

    @Test
    @DisplayName("Po zapisie nie zostają pliki tymczasowe .tmp, a każdy plik ma nagłówek")
    void brakPlikowTymczasowych() throws Exception {
        s.technik("Tomasz Technik", "tomasz");
        s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        s.zgloszenie(TypZgloszenia.AWARIA);

        try (Stream<Path> pliki = Files.list(folder)) {
            List<String> nazwy = pliki.map(p -> p.getFileName().toString()).sorted().toList();
            assertTrue(nazwy.stream().noneMatch(n -> n.endsWith(".tmp")), "pozostałości: " + nazwy);
            assertTrue(nazwy.containsAll(List.of("magazyn.csv", "pracownicy.csv", "uzytkownicy.csv", "zgloszenia.csv")), nazwy.toString());
        }
        assertTrue(Files.readAllLines(folder.resolve("pracownicy.csv")).get(0).startsWith("id;"));
    }

    @Test
    @DisplayName("Folder danych, który jeszcze nie istnieje, oznacza pierwszy start (bez błędu)")
    void nieistniejacyFolder() throws Exception {
        Path nowy = folder.resolve("nie").resolve("istnieje");

        Zaplecze z = Zaplecze.otworz(nowy, SrodowiskoTestowe.zegarNa(SrodowiskoTestowe.DZIS));

        assertTrue(z.konta().wymagaPierwszegoAdministratora());
        assertTrue(z.biuro().getZgloszenia().isEmpty());
        z.biuro().addPracownika("Anna", "", "");
        assertTrue(Files.exists(nowy.resolve("pracownicy.csv")), "folder zostaje utworzony przy pierwszym zapisie");
    }

    @Test
    @DisplayName("Uszkodzona linia w pliku: aplikacja odmawia startu zamiast po cichu zgubić dane")
    void uszkodzonyPlik() throws Exception {
        Files.writeString(folder.resolve("magazyn.csv"),
                "id;nazwa;kategoria;naStanie\n1;Grzałka;CZESC_ZAMIENNA;dużo\n", StandardCharsets.UTF_8);

        assertThrows(RuntimeException.class, () -> s.otworzPonownie());
    }

    @Test
    @DisplayName("Puste linie w pliku (np. po ręcznej edycji) są pomijane")
    void pusteLinie() throws Exception {
        Files.writeString(folder.resolve("pracownicy.csv"),
                "id;nazwa;stanowisko;telefon\n\n1;Anna;Technik;\n   \n2;Jan;;\n", StandardCharsets.UTF_8);

        s.otworzPonownie();

        assertEquals(2, s.biuro.getPracownikow().size());
    }
}
