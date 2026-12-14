package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.KontoUzytkownika;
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

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testy negatywne - odpowiednik test_03 z TaxLab.
 * Odrzucenie niepoprawnej operacji to PASS. Dodatkowo sprawdzamy, że po odrzuceniu stan się NIE zmienił.
 */
@DisplayName("T03 Testy negatywne")
class T03_NegatywneTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;
    Pracownik technik;
    ZgloszenieSerwisowe z;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
        technik = s.technik("Tomasz Technik", "tomasz");
        z = s.zgloszenie(TypZgloszenia.AWARIA);
    }

    private void zakoncz(ZgloszenieSerwisowe zg) throws ValidationException {
        s.biuro.przydziel(zg.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.rozpocznijPrace(zg.getId(), technik.id());
        s.biuro.zlozRaport(zg.getId(), technik.id(), "Naprawiono", RezultatRaportu.NAPRAWIONE, 2, List.of());
    }

    // ---------- zgłoszenia ----------

    @Test
    @DisplayName("Zgłoszenie bez klienta, adresu lub sprzętu jest odrzucane")
    void zgloszenieBezWymaganychPol() {
        assertThrows(ValidationException.class, () -> s.biuro.addZgloszenie(TypZgloszenia.AWARIA, " ", "adres", "", "sprzęt", ""));
        assertThrows(ValidationException.class, () -> s.biuro.addZgloszenie(TypZgloszenia.AWARIA, "klient", "", "", "sprzęt", ""));
        assertThrows(ValidationException.class, () -> s.biuro.addZgloszenie(TypZgloszenia.AWARIA, "klient", "adres", "", null, ""));
        assertThrows(ValidationException.class, () -> s.biuro.addZgloszenie(null, "klient", "adres", "", "sprzęt", ""));
        assertEquals(1, s.biuro.getZgloszenia().size(), "odrzucone zgłoszenia nie mogą trafić na listę");
    }

    @Test
    @DisplayName("Nieistniejące zgłoszenie: czytelny błąd zamiast wyjątku systemowego")
    void nieistniejaceZgloszenie() {
        assertThrows(ValidationException.class, () -> s.biuro.rozpocznijPrace(999, technik.id()));
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(999, technik.id(), SrodowiskoTestowe.DZIS, 1, List.of()));
    }

    // ---------- przydział ----------

    @Test
    @DisplayName("Zakończonego zgłoszenia nie można ponownie przydzielić ani cofnąć mu przydziału")
    void przydzialZakonczonego() throws Exception {
        zakoncz(z);

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.JUTRO, 1, List.of()));
        assertThrows(ValidationException.class, () -> s.biuro.cofnijPrzydzial(z.getId()));
        assertEquals(StatusZgloszenia.ZAKONCZONE, s.zgloszenieNr(z.getId()).getStatus());
    }

    @Test
    @DisplayName("Nie można przydzielić osoby bez konta technika (np. dyspozytora)")
    void przydzialBezKontaTechnika() throws Exception {
        Pracownik dyspozytor = s.dyspozytor("Daria Dyspozytor", "daria");
        Pracownik bezKonta = s.biuro.addPracownika("Bez Konta", "", "");

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), dyspozytor.id(), SrodowiskoTestowe.DZIS, 1, List.of()));
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), bezKonta.id(), SrodowiskoTestowe.DZIS, 1, List.of()));
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), 999, SrodowiskoTestowe.DZIS, 1, List.of()));
        assertEquals(StatusZgloszenia.NOWE, s.zgloszenieNr(z.getId()).getStatus());
    }

    @Test
    @DisplayName("Brak daty przydziału jest odrzucany")
    void przydzialBezDaty() {
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), null, 1, List.of()));
    }

    @Test
    @DisplayName("Odrzucony przydział (za mało w magazynie) nie zostawia częściowych zmian")
    void odrzuconyPrzydzialBezSkutkow() throws Exception {
        var grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 1);

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2,
                List.of(new IloscPozycji(grzalka.id(), 5))));

        ZgloszenieSerwisowe poOdrzuceniu = s.zgloszenieNr(z.getId());
        assertEquals(StatusZgloszenia.NOWE, poOdrzuceniu.getStatus());
        assertTrue(poOdrzuceniu.getIdPrzydzielonyPracownikId().isEmpty());
        assertTrue(poOdrzuceniu.getPrzydzielonePozycje().isEmpty());
        assertEquals(0, s.biuro.zarezerwowane(grzalka.id()));
    }

    @Test
    @DisplayName("Pozycja spoza magazynu jest odrzucana")
    void nieistniejacaPozycja() {
        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2,
                List.of(new IloscPozycji(404, 1))));
    }

    // ---------- praca technika ----------

    @Test
    @DisplayName("Pracę może rozpocząć tylko przydzielony technik i tylko w statusie PRZYDZIELONE")
    void rozpoczecieCudzegoZgloszenia() throws Exception {
        Pracownik inny = s.technik("Inny Technik", "inny");
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        assertThrows(ValidationException.class, () -> s.biuro.rozpocznijPrace(z.getId(), inny.id()));

        s.biuro.rozpocznijPrace(z.getId(), technik.id());
        assertThrows(ValidationException.class, () -> s.biuro.rozpocznijPrace(z.getId(), technik.id()), "drugie rozpoczęcie");
    }

    @Test
    @DisplayName("Raportu nie można złożyć bez rozpoczęcia pracy ani za kogoś innego")
    void raportBezRozpoczecia() throws Exception {
        Pracownik inny = s.technik("Inny Technik", "inny");
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        assertThrows(ValidationException.class,
                () -> s.biuro.zlozRaport(z.getId(), technik.id(), "x", RezultatRaportu.NAPRAWIONE, 1, List.of()));
        s.biuro.rozpocznijPrace(z.getId(), technik.id());
        assertThrows(ValidationException.class,
                () -> s.biuro.zlozRaport(z.getId(), inny.id(), "x", RezultatRaportu.NAPRAWIONE, 1, List.of()));
        assertThrows(ValidationException.class,
                () -> s.biuro.zlozRaport(z.getId(), technik.id(), "   ", RezultatRaportu.NAPRAWIONE, 1, List.of()), "pusty opis");
        assertThrows(ValidationException.class,
                () -> s.biuro.zlozRaport(z.getId(), technik.id(), "opis", null, 1, List.of()), "brak rezultatu");
    }

    @Test
    @DisplayName("W raporcie nie można zużyć więcej, niż przydzielono, ani pozycji nieprzydzielonej")
    void raportZaDuzoPozycji() throws Exception {
        var grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        var bezpiecznik = s.pozycja("Bezpiecznik", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(grzalka.id(), 2)));
        s.biuro.rozpocznijPrace(z.getId(), technik.id());

        assertThrows(ValidationException.class, () -> s.biuro.zlozRaport(z.getId(), technik.id(), "x",
                RezultatRaportu.NAPRAWIONE, 1, List.of(new IloscPozycji(grzalka.id(), 3))));
        assertThrows(ValidationException.class, () -> s.biuro.zlozRaport(z.getId(), technik.id(), "x",
                RezultatRaportu.NAPRAWIONE, 1, List.of(new IloscPozycji(bezpiecznik.id(), 1))));
        // ta sama pozycja dwa razy na liście jest sumowana: 1 + 2 = 3 > 2
        assertThrows(ValidationException.class, () -> s.biuro.zlozRaport(z.getId(), technik.id(), "x",
                RezultatRaportu.NAPRAWIONE, 1, List.of(new IloscPozycji(grzalka.id(), 1), new IloscPozycji(grzalka.id(), 2))));
        assertEquals(5, s.stan(grzalka.id()), "odrzucony raport nie może zmienić magazynu");
    }

    @Test
    @DisplayName("Edycja raportu, którego nie ma, jest odrzucana")
    void edycjaNieistniejacegoRaportu() {
        assertThrows(ValidationException.class, () -> s.biuro.edytujRaport(z.getId(), "x", RezultatRaportu.NAPRAWIONE, 1));
    }

    // ---------- pracownicy i konta ----------

    @Test
    @DisplayName("Nie można usunąć pracownika z otwartym zgłoszeniem")
    void usunieciePracownikaZPraca() throws Exception {
        Pracownik bezKonta = s.biuro.addPracownika("Pracownik", "", "");
        // przydział wymaga konta technika, więc sprawdzamy na techniku; konto usuwamy w R2a - tu wystarczy blokada pracy
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        assertThrows(ValidationException.class, () -> s.biuro.delPracownika(technik.id()));
        assertTrue(s.biuro.znajdzPracownika(technik.id()).isPresent());
        assertThrows(ValidationException.class, () -> s.biuro.delPracownika(9999));
        s.biuro.delPracownika(bezKonta.id());   // kontrola: bez pracy i konta usunięcie działa
    }

    @Test
    @DisplayName("Konto: nie można usunąć własnego ani technika z otwartą pracą")
    void usuniecieKonta() throws Exception {
        KontoUzytkownika admin = s.konta.utworzKonto("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.ADMINISTRATOR, null);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        assertThrows(ValidationException.class, () -> s.konta.usunKonto("admin", admin));
        assertThrows(ValidationException.class, () -> s.konta.usunKonto("tomasz", admin));
        assertEquals(2, s.konta.getKonta().size());
    }

    @Test
    @DisplayName("Konto: drugi 'pierwszy administrator', różne hasła, konto technika bez pracownika, drugie konto tej samej osoby")
    void bledneTworzenieKont() throws Exception {
        assertThrows(ValidationException.class,
                () -> s.konta.utworzPierwszegoAdministratora("drugi", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO));
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto("nowy", SrodowiskoTestowe.HASLO, "InneHasloDlugie", Rola.ADMINISTRATOR, null));
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto("nowy", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.TECHNIK, null));
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto("nowy", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.TECHNIK, technik.id()));
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto("nowy", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.TECHNIK, 999));
        assertThrows(ValidationException.class,
                () -> s.konta.utworzKonto("nowy", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, null, null));
    }

    @Test
    @DisplayName("Błędny login i błędne hasło dają TEN SAM komunikat (nie zdradzamy, które konto istnieje)")
    void komunikatLogowania() {
        ValidationException zleHaslo = assertThrows(ValidationException.class, () -> s.konta.zaloguj("tomasz", "zle-haslo-123"));
        ValidationException brakKonta = assertThrows(ValidationException.class, () -> s.konta.zaloguj("nieistnieje", "zle-haslo-123"));
        ValidationException nullHaslo = assertThrows(ValidationException.class, () -> s.konta.zaloguj("tomasz", null));

        assertEquals(zleHaslo.getMessage(), brakKonta.getMessage());
        assertEquals(zleHaslo.getMessage(), nullHaslo.getMessage());
    }

    @Test
    @DisplayName("Zmiana hasła wymaga znajomości starego hasła")
    void zmianaHaslaZlymStarym() {
        assertThrows(ValidationException.class,
                () -> s.konta.zmienHaslo("tomasz", "niepoprawne-stare", "NoweHasloDlugie1", "NoweHasloDlugie1"));
    }

    // ---------- magazyn ----------

    @Test
    @DisplayName("Magazyn: nie można usunąć pozycji użytej w zgłoszeniu ani zmienić jej kategorii")
    void magazynPozycjaUzyta() throws Exception {
        var grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(grzalka.id(), 1)));

        assertThrows(ValidationException.class, () -> s.biuro.delPozycje(grzalka.id()));
        assertThrows(ValidationException.class,
                () -> s.biuro.updatePozycje(grzalka.id(), "Grzałka", KategoriaPozycji.MATERIAL_EKSPLOATACYJNY, 5));
        assertThrows(ValidationException.class, () -> s.biuro.delPozycje(404));
    }

    @Test
    @DisplayName("Magazyn: stanu nie można zmniejszyć poniżej sztuk zarezerwowanych dla otwartych zgłoszeń")
    void magazynStanPonizejRezerwacji() throws Exception {
        var grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(grzalka.id(), 3)));

        assertThrows(ValidationException.class,
                () -> s.biuro.updatePozycje(grzalka.id(), "Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 2));
        s.biuro.updatePozycje(grzalka.id(), "Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 3);   // granica: dokładnie tyle, ile zarezerwowano
        assertEquals(3, s.stan(grzalka.id()));
    }
}
