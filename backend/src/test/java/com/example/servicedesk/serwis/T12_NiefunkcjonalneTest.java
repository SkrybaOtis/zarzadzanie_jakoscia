package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.repozytorium.RepozytoriumZgloszen;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testy niefunkcjonalne (Performance efficiency) - odpowiednik ćwiczenia z Locust/SQLite w TaxLab.
 *
 * Aplikacja jest desktopowa (jeden użytkownik naraz), więc zamiast obciążenia równoległego mierzymy:
 *  - czas logowania (PBKDF2 jest CELOWO wolne - konflikt Security vs Performance),
 *  - czas startu i czas jednej zmiany przy dużym pliku (każda zmiana nadpisuje cały plik).
 * Progi są wartościami z kryteriów akceptacji (dokumentacja, sekcja 3), a nie z normy ISO.
 * Wyniki zależą od sprzętu (a korzystałem z mojego (Acer Swift 3 (dla zainteresowanych hehe))); to nie jest uniwersalny benchmark.
 */
@Tag("wydajnosc")
@DisplayName("T12 Testy niefunkcjonalne (wydajność)")
class T12_NiefunkcjonalneTest {

    static final long MAKS_LOGOWANIE_MS = 1000;
    static final long MAKS_START_MS = 3000;
    static final long MAKS_ZMIANA_MS = 1000;
    static final int DUZA_LICZBA_ZGLOSZEN = 10_000;

    @TempDir
    Path folder;

    @Test
    @DisplayName("K-P1 Logowanie trwa krócej niż 1 s (mediana z 5 prób)")
    void czasLogowania() throws Exception {
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        s.technik("Tomasz Technik", "tomasz");
        s.konta.zaloguj("tomasz", SrodowiskoTestowe.HASLO);   // rozgrzewka JVM

        List<Long> czasy = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            long start = System.nanoTime();
            s.konta.zaloguj("tomasz", SrodowiskoTestowe.HASLO);
            czasy.add((System.nanoTime() - start) / 1_000_000);
        }
        czasy.sort(null);
        long mediana = czasy.get(2);
        System.out.println("    [pomiar] logowanie, mediana z 5: " + mediana + " ms, wszystkie: " + czasy);

        assertTrue(mediana < MAKS_LOGOWANIE_MS, "logowanie trwało " + mediana + " ms");
    }

    @Test
    @DisplayName("K-P2 Przy 10 000 zgłoszeń start < 3 s, a dodanie zgłoszenia (pełny zapis plików) < 1 s")
    void duzyPlik() throws Exception {
        List<ZgloszenieSerwisowe> duzo = new ArrayList<>();
        for (int i = 1; i <= DUZA_LICZBA_ZGLOSZEN; i++) {
            duzo.add(new ZgloszenieSerwisowe(i, TypZgloszenia.AWARIA, "Klient " + i, "ul. Testowa " + i, "",
                    "Urządzenie " + i, "Opis zgłoszenia numer " + i + "; z separatorem", SrodowiskoTestowe.DZIS));
        }
        new RepozytoriumZgloszen(folder).zapiszWszystko(duzo);

        long t0 = System.nanoTime();
        SrodowiskoTestowe s = new SrodowiskoTestowe(folder);
        long startMs = (System.nanoTime() - t0) / 1_000_000;

        long t1 = System.nanoTime();
        s.zgloszenie(TypZgloszenia.DIAGNOSTYKA);
        long zmianaMs = (System.nanoTime() - t1) / 1_000_000;
        System.out.println("    [pomiar] " + DUZA_LICZBA_ZGLOSZEN + " zgłoszeń: start " + startMs + " ms, jedna zmiana " + zmianaMs + " ms");

        assertEquals(DUZA_LICZBA_ZGLOSZEN + 1, s.biuro.getZgloszenia().size());
        assertTrue(startMs < MAKS_START_MS, "start trwał " + startMs + " ms");
        assertTrue(zmianaMs < MAKS_ZMIANA_MS, "zmiana trwała " + zmianaMs + " ms");
    }
}
