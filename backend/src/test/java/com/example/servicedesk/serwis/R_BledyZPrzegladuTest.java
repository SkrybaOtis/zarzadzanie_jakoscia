package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testy błędów znalezionych w przeglądzie kodu (numeracja = rejestr ryzyk w dokumentacji).
 *
 * Każdy test opisuje POPRAWNE zachowanie. Na kodzie sprzed poprawek testy R1-R4 były CZERWONE
 * (wynik zapisany w dokumentacji, sekcja "Realizacja i wyniki testów"), po poprawkach są zielone
 * i od tej pory pilnują, żeby błąd nie wrócił (test regresyjny).
 */
@DisplayName("R Błędy z przeglądu kodu (testy regresyjne)")
class R_BledyZPrzegladuTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
    }

    // ===================== R1: wielkość liter w nazwie użytkownika =====================

    @Test
    @DisplayName("R1a Administrator utworzony jako 'Admin' może się zalogować (także jako 'admin')")
    void r1_logowanieZWielkaLitera() throws Exception {
        s.konta.utworzPierwszegoAdministratora("Admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);

        assertDoesNotThrow(() -> s.konta.zaloguj("Admin", SrodowiskoTestowe.HASLO));
        assertDoesNotThrow(() -> s.konta.zaloguj("admin", SrodowiskoTestowe.HASLO));
    }

    @Test
    @DisplayName("R1b Nazwy kont są unikalne bez rozróżniania wielkości liter ('Jan' i 'jan' to to samo konto)")
    void r1_unikalnoscBezWielkosciLiter() throws Exception {
        s.konta.utworzPierwszegoAdministratora("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);
        s.konta.utworzKonto("Jan", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO,
                com.example.servicedesk.modele.Rola.ADMINISTRATOR, null);

        assertThrows(ValidationException.class, () -> s.konta.utworzKonto("jan", SrodowiskoTestowe.HASLO,
                SrodowiskoTestowe.HASLO, com.example.servicedesk.modele.Rola.ADMINISTRATOR, null));
        assertEquals(2, s.konta.getKonta().size());
    }

    @Test
    @DisplayName("R1c Konto 'Jan' da się zresetować i usunąć przez panel administratora")
    void r1_resetIUsuniecie() throws Exception {
        KontoUzytkownika admin = s.konta.utworzPierwszegoAdministratora("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);
        KontoUzytkownika jan = s.konta.utworzKonto("Jan", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO,
                com.example.servicedesk.modele.Rola.ADMINISTRATOR, null);

        assertDoesNotThrow(() -> s.konta.resetujHaslo(jan.nazwaUzytkownika(), "NoweHasloDlugie1", "NoweHasloDlugie1"));
        assertDoesNotThrow(() -> s.konta.usunKonto(jan.nazwaUzytkownika(), admin));
        assertEquals(1, s.konta.getKonta().size());
    }

    // ===================== R2: ponowne użycie ID pracownika =====================

    @Test
    @DisplayName("R2a Nie można usunąć pracownika, który ma konto (konto zostałoby 'osierocone')")
    void r2_usuniecieZKontem() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");

        ValidationException blad = assertThrows(ValidationException.class, () -> s.biuro.delPracownika(t.id()));

        assertTrue(blad.getMessage().contains("konto"), "komunikat powinien wyjaśniać przyczynę: " + blad.getMessage());
        assertTrue(s.biuro.znajdzPracownika(t.id()).isPresent());
    }

    @Test
    @DisplayName("R2b Nowy pracownik nie dziedziczy ID ani historii zgłoszeń usuniętego pracownika")
    void r2_nowyPracownikNieDziedziczyHistorii() throws Exception {
        s.biuro.addPracownika("Anna Pierwsza", "Technik", "");
        Pracownik stary = s.technik("Stary Technik", "stary");
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(z.getId(), stary.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.rozpocznijPrace(z.getId(), stary.id());
        s.biuro.zlozRaport(z.getId(), stary.id(), "Diagnoza wykonana", RezultatRaportu.NAPRAWIONE, 2, List.of());
        // konto usuwamy zgodnie z regułami (brak otwartej pracy), potem pracownika
        KontoUzytkownika admin = s.konta.utworzKonto("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO,
                com.example.servicedesk.modele.Rola.ADMINISTRATOR, null);
        s.konta.usunKonto("stary", admin);
        s.biuro.delPracownika(stary.id());

        Pracownik nowy = s.biuro.addPracownika("Nowa Osoba", "Technik", "");

        assertTrue(nowy.id() != stary.id(), "ID " + stary.id() + " zostało użyte ponownie");
        assertTrue(s.biuro.getHarmonogram(nowy.id()).isEmpty(), "nowa osoba 'przejęła' cudze zgłoszenia");
    }

    // ===================== R3: zapis nie jest atomowy =====================

    @Test
    @DisplayName("R3 Awaria zapisu w trakcie raportu: ani pamięć, ani pliki nie zostają w stanie połowicznym")
    void r3_atomowoscZapisu() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka 2 kW", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), t.id(), SrodowiskoTestowe.DZIS, 3, List.of(new IloscPozycji(grzalka.id(), 2)));
        s.biuro.rozpocznijPrace(z.getId(), t.id());

        // Wstrzyknięcie awarii (odpowiednik simulate_failure=True z TaxLab):
        // katalog o nazwie pliku tymczasowego sprawia, że zapis zgloszenia.csv się nie uda.
        Path blokada = folder.resolve("zgloszenia.csv.tmp");
        Files.createDirectories(blokada.resolve("zajete"));

        assertThrows(UncheckedIOException.class, () -> s.biuro.zlozRaport(z.getId(), t.id(), "Wymiana grzałki",
                RezultatRaportu.NAPRAWIONE, 3, List.of(new IloscPozycji(grzalka.id(), 2))));

        // 1) stan w pamięci = stan sprzed operacji
        assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(z.getId()).getStatus(), "pamięć: status");
        assertEquals(5, s.stan(grzalka.id()), "pamięć: magazyn");

        // 2) stan na dysku jest spójny (po "restarcie" aplikacji)
        Files.delete(blokada.resolve("zajete"));
        Files.delete(blokada);
        s.otworzPonownie();
        assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(z.getId()).getStatus(), "dysk: status");
        assertEquals(5, s.stan(grzalka.id()), "dysk: magazyn pomniejszony bez raportu");
    }

    @Test
    @DisplayName("R3b Awaria zapisu pliku kont: konto nie pojawia się w pamięci ani na dysku")
    void r3_atomowoscZapisuKont() throws Exception {
        s.konta.utworzPierwszegoAdministratora("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);
        Path blokada = folder.resolve("uzytkownicy.csv.tmp");
        Files.createDirectories(blokada.resolve("zajete"));

        assertThrows(UncheckedIOException.class, () -> s.konta.utworzKonto("drugi", SrodowiskoTestowe.HASLO,
                SrodowiskoTestowe.HASLO, com.example.servicedesk.modele.Rola.ADMINISTRATOR, null));

        assertEquals(1, s.konta.getKonta().size(), "pamięć");
        assertTrue(s.konta.znajdzKonto("drugi").isEmpty(), "pamięć");
        Files.delete(blokada.resolve("zajete"));
        Files.delete(blokada);
        s.otworzPonownie();
        assertEquals(1, s.konta.getKonta().size(), "dysk");
    }

    // ===================== R4: uszkodzony hash =====================

    @Test
    @DisplayName("R4a Uszkodzony hash hasła daje 'nie pasuje', a nie wyjątek")
    void r4_uszkodzonyHash() {
        assertDoesNotThrow(() -> HasherHasel.pasuje("cokolwiek", "abc:!!!nie-base64!!!"));
        assertFalse(HasherHasel.pasuje("cokolwiek", "abc:!!!nie-base64!!!"));
        assertFalse(HasherHasel.pasuje("cokolwiek", "bez-dwukropka"));
    }

    @Test
    @DisplayName("R4b Logowanie na konto z uszkodzoną linią w pliku kończy się zwykłym komunikatem")
    void r4_logowanieUszkodzonaLinia() throws Exception {
        Files.writeString(folder.resolve("uzytkownicy.csv"),
                "nazwaUzytkownika;hasloHash;rola;pracownikId\nadmin;$$$:###;ADMINISTRATOR;\n", StandardCharsets.UTF_8);
        s.otworzPonownie();

        assertThrows(ValidationException.class, () -> s.konta.zaloguj("admin", SrodowiskoTestowe.HASLO));
    }

    // ===================== R6: dwie instancje (ryzyko zaakceptowane) =====================

    @Test
    @Disabled("R6 - ryzyko ZAAKCEPTOWANE (aplikacja jednostanowiskowa na ten moment, "
            + "trzeba to przekminić przed rozwojem na wielostnowiskowe). "
            + "Test pokazuje oczekiwane zachowanie, gdyby ryzyko zostało zmitygowane.")
    @DisplayName("R6 Dwie instancje na jednym folderze nie gubią zmian")
    void r6_dwieInstancje() throws Exception {
        SrodowiskoTestowe druga = new SrodowiskoTestowe(folder);

        s.biuro.addPracownika("Z pierwszej instancji", "", "");
        druga.biuro.addPracownika("Z drugiej instancji", "", "");

        s.otworzPonownie();
        assertEquals(2, s.biuro.getPracownikow().size());
    }
}
