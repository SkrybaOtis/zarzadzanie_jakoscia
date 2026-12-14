package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Atrapy (test doubles) - odpowiednik test_06 (mock) z TaxLab.
 *
 * W TaxLab mock zastępuje serwis e-mail. Tutaj zależnościami "z zewnątrz" są:
 *  - słuchacze zmian (widoki JavaFX)  -> spy liczący wywołania zamiast prawdziwego okna,
 *  - funkcja nazwaPozycji w eksporcie -> stub zwracający ustalone nazwy zamiast magazynu.
 * Atrapy są napisane ręcznie (lambdy), bez biblioteki Mockito - wystarczają, bo zależności są interfejsami funkcyjnymi.
 */
@DisplayName("T06 Atrapy (spy/stub) i eksport raportów")
class T06_AtrapyIEksportTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;
    Pracownik technik;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
        technik = s.technik("Tomasz Technik", "tomasz");
    }

    // ---------- spy: powiadomienia widoków ----------

    @Test
    @DisplayName("Każda udana zmiana powiadamia widoki dokładnie raz")
    void powiadomieniePoZmianie() throws Exception {
        AtomicInteger wywolania = new AtomicInteger();
        s.biuro.addChangeListener(wywolania::incrementAndGet);

        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());

        assertEquals(2, wywolania.get());
    }

    @Test
    @DisplayName("Odrzucona operacja NIE powiadamia widoków (nic się nie zmieniło)")
    void brakPowiadomieniaPrzyBledzie() throws Exception {
        AtomicInteger wywolania = new AtomicInteger();
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.addChangeListener(wywolania::incrementAndGet);

        assertThrows(ValidationException.class, () -> s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 99, List.of()));

        assertEquals(0, wywolania.get());
    }

    @Test
    @DisplayName("Po wylogowaniu (removeChangeListener) stary widok nie jest już powiadamiany")
    void wyrejestrowanieSluchacza() throws Exception {
        AtomicInteger wywolania = new AtomicInteger();
        Runnable widok = wywolania::incrementAndGet;
        s.biuro.addChangeListener(widok);
        s.biuro.removeChangeListener(widok);

        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);

        assertEquals(0, wywolania.get());
    }

    @Test
    @DisplayName("Słuchacz może wyrejestrować sam siebie w trakcie powiadamiania (brak ConcurrentModificationException)")
    void sluchaczWyrejestrowujeSiebie() throws Exception {
        List<String> log = new ArrayList<>();
        Runnable[] samoUsuwajacy = new Runnable[1];
        samoUsuwajacy[0] = () -> { log.add("A"); s.biuro.removeChangeListener(samoUsuwajacy[0]); };
        s.biuro.addChangeListener(samoUsuwajacy[0]);
        s.biuro.addChangeListener(() -> log.add("B"));

        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);

        assertEquals(List.of("A", "B", "B"), log);
    }

    // ---------- stub: eksport tekstowy ----------

    @Test
    @DisplayName("Raport zgłoszenia zawiera dane, pozycje (nazwy z stuba) i raport technika")
    void eksportZgloszenia() throws Exception {
        var grzalka = s.pozycja("Grzałka", KategoriaPozycji.CZESC_ZAMIENNA, 5);
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);
        s.biuro.przydziel(z.getId(), technik.id(), SrodowiskoTestowe.DZIS, 3, List.of(new IloscPozycji(grzalka.id(), 2)));
        s.biuro.rozpocznijPrace(z.getId(), technik.id());
        s.biuro.zlozRaport(z.getId(), technik.id(), "Wymieniono grzałkę", RezultatRaportu.NAPRAWIONE, 3,
                List.of(new IloscPozycji(grzalka.id(), 1)));
        Function<Integer, String> stubNazw = id -> "POZ-" + id;

        String tekst = s.zaplecze.eksport().raportZgloszenia(s.zgloszenieNr(z.getId()), technik, stubNazw);

        assertTrue(tekst.contains("ZGŁOSZENIE SERWISOWE nr " + z.getId()));
        assertTrue(tekst.contains("Piekarnia Kłos"));
        assertTrue(tekst.contains("Tomasz Technik"));
        assertTrue(tekst.contains("POZ-" + grzalka.id() + " x 2"), "przydzielone");
        assertTrue(tekst.contains("POZ-" + grzalka.id() + " x 1"), "użyte");
        assertTrue(tekst.contains("Wymieniono grzałkę"));
    }

    @Test
    @DisplayName("Raport zgłoszenia bez technika i raportu nie wywołuje błędu")
    void eksportPustegoZgloszenia() throws Exception {
        ZgloszenieSerwisowe z = s.zgloszenie(TypZgloszenia.AWARIA);

        String tekst = s.zaplecze.eksport().raportZgloszenia(z, null, id -> "?");

        assertTrue(tekst.contains("Technik:     -"));
        assertTrue(tekst.contains("Brak raportu."));
    }

    @Test
    @DisplayName("Harmonogram grupuje dni chronologicznie, sumuje godziny i pomija zakończone zgłoszenia")
    void eksportHarmonogramu() throws Exception {
        ZgloszenieSerwisowe a = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe b = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe c = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        ZgloszenieSerwisowe zakonczone = s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        s.biuro.przydziel(a.getId(), technik.id(), SrodowiskoTestowe.JUTRO, 3, List.of());
        s.biuro.przydziel(b.getId(), technik.id(), SrodowiskoTestowe.DZIS, 2, List.of());
        s.biuro.przydziel(c.getId(), technik.id(), SrodowiskoTestowe.DZIS, 4, List.of());
        s.biuro.przydziel(zakonczone.getId(), technik.id(), SrodowiskoTestowe.DZIS, 1, List.of());
        s.biuro.rozpocznijPrace(zakonczone.getId(), technik.id());
        s.biuro.zlozRaport(zakonczone.getId(), technik.id(), "ok", RezultatRaportu.NAPRAWIONE, 1, List.of());

        String tekst = s.zaplecze.eksport().raportHarmonogramu(technik, s.biuro.getHarmonogram(technik.id()));

        assertTrue(tekst.contains("(6 h)"), "dziś: 2 + 4, bez zakończonego");
        assertTrue(tekst.contains("(3 h)"));
        assertTrue(tekst.indexOf("(6 h)") < tekst.indexOf("(3 h)"), "dziś przed jutrem");
        assertTrue(!tekst.contains("#" + zakonczone.getId() + " "), "zakończone nie należy do harmonogramu");
    }

    @Test
    @DisplayName("Eksport do pliku zapisuje tekst w UTF-8 (polskie znaki)")
    void zapisDoPliku() throws Exception {
        Path plik = folder.resolve("raport.txt");

        s.zaplecze.eksport().zapiszDoPliku("Zażółć gęślą jaźń", plik);

        assertEquals("Zażółć gęślą jaźń", Files.readString(plik, StandardCharsets.UTF_8));
    }
}
