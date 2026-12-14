package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reguły biznesowe procesu serwisowego - odpowiednik test_04 (ryczałt/VAT) z TaxLab:
 * nie pojedyncze pola, tylko zasady, które definiują poprawne działanie systemu.
 */
@DisplayName("T04 Reguły biznesowe")
class T04_RegulyBiznesoweTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;
    Pracownik technik;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
        technik = s.technik("Tomasz Technik", "tomasz");
    }

    @ParameterizedTest(name = "{0} + {1} -> dozwolone: {2}")
    @CsvSource({
            "AWARIA,      MIERNIK,                 true",
            "AWARIA,      CZESC_ZAMIENNA,          true",
            "AWARIA,      MATERIAL_EKSPLOATACYJNY, false",
            "DIAGNOSTYKA, MIERNIK,                 true",
            "DIAGNOSTYKA, CZESC_ZAMIENNA,          false",
            "DIAGNOSTYKA, MATERIAL_EKSPLOATACYJNY, false",
            "KONSERWACJA, MIERNIK,                 true",
            "KONSERWACJA, CZESC_ZAMIENNA,          false",
            "KONSERWACJA, MATERIAL_EKSPLOATACYJNY, true"})
    @DisplayName("Typ zgłoszenia określa dozwolone kategorie pozycji (pełna tabela decyzyjna)")
    void typZgloszeniaIKategoria(TypZgloszenia typ, KategoriaPozycji kategoria, boolean dozwolone) throws Exception {
        PozycjaMagazynowa p = s.pozycja("Pozycja", kategoria, 10);
        ZgloszenieSerwisowe z = s.zgloszenie(typ);
        List<IloscPozycji> lista = List.of(new IloscPozycji(p.id(), 1));

        if (dozwolone) {
            assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, lista));
        } else {
            assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, lista));
        }
    }

    @Test
    @DisplayName("Miernik (zwrotny) jest zajęty tylko w dniu wizyty")
    void miernikZajetyTylkoWDniu() throws Exception {
        Pracownik drugi = s.technik("Drugi Technik", "drugi");
        PozycjaMagazynowa miernik = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 1);
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        List<IloscPozycji> jeden = List.of(new IloscPozycji(miernik.id(), 1));

        s.biuro.przydziel(a.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, jeden);

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(b.getId(), drugi.id(), SrodowiskoTestowe.DZIS, 2, jeden));
        assertDoesNotThrow(() -> s.biuro.przydziel(b.getId(), drugi.id(), SrodowiskoTestowe.JUTRO, 2, jeden));
        assertEquals(0, s.biuro.dostepne(miernik.id(), SrodowiskoTestowe.DZIS, -1));
        assertEquals(0, s.biuro.dostepne(miernik.id(), SrodowiskoTestowe.JUTRO, -1));
        assertEquals(1, s.biuro.dostepne(miernik.id(), SrodowiskoTestowe.DZIS.plusDays(2), -1));
    }

    @Test
    @DisplayName("Część zamienna (zużywana) jest zajęta przez każde otwarte zgłoszenie, niezależnie od daty")
    void czescZajetaNiezaleznieOdDaty() throws Exception {
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 2);
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.AWARIA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.AWARIA);

        s.biuro.przydziel(a.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of(new IloscPozycji(grzalka.id(), 2)));

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(b.getId(), technik.id(), SrodowiskoTestowe.DZIS.plusDays(5), 2,
                List.of(new IloscPozycji(grzalka.id(), 1))));
        assertEquals(2, s.biuro.zarezerwowane(grzalka.id()));
    }

    @Test
    @DisplayName("Po raporcie: zużyte części znikają z magazynu, mierniki wracają, rezerwacje są zwalniane")
    void raportAktualizujeMagazyn() throws Exception {
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        PozycjaMagazynowa miernik = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 1);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 3,
                List.of(new IloscPozycji(grzalka.id(), 3), new IloscPozycji(miernik.id(), 1)));
        s.biuro.rozpocznijPrace(z.getId(), technik.id());

        // użyto tylko 2 z 3 przydzielonych grzałek
        s.biuro.zlozRaport(z.getId(), technik.id(), "Wymiana grzałek", RezultatRaportu.NAPRAWIONE, 3,
                List.of(new IloscPozycji(grzalka.id(), 2), new IloscPozycji(miernik.id(), 1)));

        assertEquals(3, s.stan(grzalka.id()), "5 - 2 zużyte");
        assertEquals(1, s.stan(miernik.id()), "miernik wraca do magazynu");
        assertEquals(0, s.biuro.zarezerwowane(grzalka.id()), "zakończone zgłoszenie nic nie rezerwuje");
        assertEquals(StatusZgloszenia.ZAKONCZONE, s.zgloszenieNr(z.getId()).getStatus());
        assertEquals(SrodowiskoTestowe.DZIS, s.zgloszenieNr(z.getId()).getRaport().orElseThrow().dataRaportu());
    }

    @Test
    @DisplayName("Ponowny przydział tego samego zgłoszenia nie liczy jego starych godzin ani pozycji")
    void ponownyPrzydzial() throws Exception {
        PozycjaMagazynowa miernik = s.pozycja("Multimetr", KategoriaPozycji.MIERNIK, 1);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        List<IloscPozycji> jeden = List.of(new IloscPozycji(miernik.id(), 1));
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 8, jeden);

        // ten sam technik, ten sam dzień, znowu 8 h i ten sam miernik - to ZMIANA, a nie drugie zgłoszenie
        assertDoesNotThrow(() -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 8, jeden));
        assertEquals(8, s.zgloszenieNr(z.getId()).getPlanowaneGodziny());
    }

    @Test
    @DisplayName("Cofnięcie przydziału zwalnia technika, datę i zarezerwowane pozycje")
    void cofnieciePrzydzialu() throws Exception {
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 2);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 8, List.of(new IloscPozycji(grzalka.id(), 2)));

        s.biuro.cofnijPrzydzial(z.getId());

        ZgloszenieSerwisowe po = s.zgloszenieNr(z.getId());
        assertEquals(StatusZgloszenia.NOWE, po.getStatus());
        assertTrue(po.getIdPrzydzielonyPracownikId().isEmpty());
        assertTrue(po.getPlanowanaDate().isEmpty());
        assertEquals(0, s.biuro.zarezerwowane(grzalka.id()));
        assertEquals(0, s.biuro.liczbaOtwartychZgloszen(technik.id()));
    }

    @Test
    @DisplayName("Dyspozytor poprawia tekst raportu, ale użyte pozycje i data zostają bez zmian")
    void edycjaRaportu() throws Exception {
        PozycjaMagazynowa grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 3, List.of(new IloscPozycji(grzalka.id(), 1)));
        s.biuro.rozpocznijPrace(z.getId(), technik.id());
        s.biuro.zlozRaport(z.getId(), technik.id(), "wymiana grzalki", RezultatRaportu.NAPRAWIONE, 3,
                List.of(new IloscPozycji(grzalka.id(), 1)));

        s.biuro.edytujRaport(z.getId(), "Wymiana grzałki 2 kW", RezultatRaportu.DALSZE_DZIALANIA, 4);

        RaportSerwisowy r = s.zgloszenieNr(z.getId()).getRaport().orElseThrow();
        assertEquals("Wymiana grzałki 2 kW", r.wykonanePrace());
        assertEquals(RezultatRaportu.DALSZE_DZIALANIA, r.rezultat());
        assertEquals(4, r.przepracowaneGodziny());
        assertEquals(List.of(new IloscPozycji(grzalka.id(), 1)), r.uzytePozycje());
        assertEquals(4, s.stan(grzalka.id()), "edycja nie może drugi raz zdjąć części z magazynu");
        assertThrows(ValidationException.class, () -> s.biuro.edytujRaport(z.getId(), "x", RezultatRaportu.NAPRAWIONE, 0));
    }

    @Test
    @DisplayName("Harmonogram technika jest posortowany wg daty, a nieprzydzielone zgłoszenia go nie dotyczą")
    void harmonogram() throws Exception {
        ZgloszenieSerwisowe pozniej = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe wczesniej = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);   // nieprzydzielone
        s.biuro.przydziel(pozniej.getId(), technik.id(), SrodowiskoTestowe.DZIS.plusDays(3), 2, List.of());
        s.biuro.przydziel(wczesniej.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        List<ZgloszenieSerwisowe> plan = s.biuro.getHarmonogram(technik.id());

        assertEquals(List.of(wczesniej.getId(), pozniej.getId()), plan.stream().map(ZgloszenieSerwisowe::getId).toList());
    }

    @Test
    @DisplayName("Pełny przepływ: NOWE -> PRZYDZIELONE -> W_TOKU -> ZAKONCZONE")
    void pelnyPrzeplyw() throws Exception {
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.KONSERWACJA);
        assertEquals(StatusZgloszenia.NOWE, s.zgloszenieNr(z.getId()).getStatus());

        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 4, List.of());
        assertEquals(StatusZgloszenia.PRZYDZIELONE, s.zgloszenieNr(z.getId()).getStatus());

        s.biuro.rozpocznijPrace(z.getId(), technik.id());
        assertEquals(StatusZgloszenia.W_TOKU, s.zgloszenieNr(z.getId()).getStatus());

        s.biuro.zlozRaport(z.getId(), technik.id(), "Przegląd okresowy", RezultatRaportu.NAPRAWIONE, 4, List.of());
        assertEquals(StatusZgloszenia.ZAKONCZONE, s.zgloszenieNr(z.getId()).getStatus());
        assertEquals(0, s.biuro.liczbaOtwartychZgloszen(technik.id()));
    }
}
