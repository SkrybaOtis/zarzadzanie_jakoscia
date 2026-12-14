package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Wspólne przygotowanie danych dla testów - odpowiednik conftest.py z TaxLab.
 *
 * Każdy test dostaje WŁASNY pusty folder (JUnit @TempDir), więc testy nie wpływają na siebie
 * i nigdy nie dotykają prawdziwych danych.
 * Zegar jest zamrożony na 14.05.2030 - "dziś" jest zawsze tą samą datą (odpowiednik monkeypatch).
 */
final class SrodowiskoTestowe {
    static final ZoneId STREFA = ZoneId.of("Europe/Warsaw");
    static final LocalDate DZIS = LocalDate.of(2030, 5, 14);
    static final LocalDate JUTRO = DZIS.plusDays(1);
    static final String HASLO = "BA$DZ(d9b43HASL(";   // 17 znaków, spełnia regułę min. 12

    final Path folder;
    Zaplecze zaplecze;
    ServiceDesk biuro;
    SerwisKont konta;

    SrodowiskoTestowe(Path folder) throws IOException {
        this(folder, DZIS);
    }

    SrodowiskoTestowe(Path folder, LocalDate dzis) throws IOException {
        this.folder = folder;
        otworz(dzis);
    }

    static Clock zegarNa(LocalDate dzien) {
        return Clock.fixed(dzien.atTime(9, 0).atZone(STREFA).toInstant(), STREFA);
    }

    /** Symuluje zamknięcie i ponowne uruchomienie aplikacji na tym samym folderze danych. */
    void otworz(LocalDate dzis) throws IOException {
        zaplecze = Zaplecze.otworz(folder, zegarNa(dzis));
        biuro = zaplecze.biuro();
        konta = zaplecze.konta();
    }

    void otworzPonownie() throws IOException {
        otworz(DZIS);
    }

    // ---------- gotowe dane ----------

    /** Pracownik + konto technika (login małymi literami, żeby testy niezwiązane z R1 od niego nie zależały). */
    Pracownik technik(String nazwa, String login) throws ValidationException {
        Pracownik p = biuro.addPracownika(nazwa, "Technik", "600100200");
        konta.utworzKonto(login, HASLO, HASLO, Rola.TECHNIK, p.id());
        return p;
    }

    Pracownik dyspozytor(String nazwa, String login) throws ValidationException {
        Pracownik p = biuro.addPracownika(nazwa, "Dyspozytor", "");
        konta.utworzKonto(login, HASLO, HASLO, Rola.DYSPOZYTOR, p.id());
        return p;
    }

    ZgloszenieSerwisowe zgloszenie(TypZgloszenia typ) throws ValidationException {
        return biuro.addZgloszenie(typ, "Piekarnia Kłos", "ul. Testowa 1, Łódź", "42 600 00 00", "Piec konwekcyjny", "Nie grzeje");
    }

    PozycjaMagazynowa pozycja(String nazwa, KategoriaPozycji kategoria, int naStanie) throws ValidationException {
        return biuro.addPozycje(nazwa, kategoria, naStanie);
    }

    ZgloszenieSerwisowe zgloszenieNr(int id) {
        return biuro.getZgloszenia().stream().filter(z -> z.getId() == id).findFirst().orElseThrow();
    }

    int stan(int pozycjaId) {
        return biuro.znajdzPozycje(pozycjaId).orElseThrow().naStanie();
    }
}
