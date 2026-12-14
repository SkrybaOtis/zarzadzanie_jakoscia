package com.example.servicedesk.modele;

import java.util.Optional;

/**
 * Konto logowania. Rekord - czyli aby zmienić hasło, tworzy się nowe KontoUzytkownika z tą samą nazwą użytkownika.
 *
 * WAŻNE: nigdy nie przechowujemy samego hasła, tylko jego hash (HasherHasel).
 *    - Nawet jeśli ktoś skopiuje uzytkownicy.csv, nie odczyta haseł.
 *
 * pracownikId łączy konto z pracownikiem (null = brak powiązania).
 * Technik i dyspozytor MUSZĄ być powiązani - apka musi wiedzieć, kim są
 * (czyj harmonogram albo imie pokazać).
 */

public record KontoUzytkownika(String nazwaUzytkownika, String hasloHash, Rola rola, Integer pracownikId) {

    public KontoUzytkownika {
        if (nazwaUzytkownika == null || nazwaUzytkownika.isBlank()) {
            throw new IllegalArgumentException("Nazwa użytkownika jest wymagana");
        }
        // R1: nazwa jest przechowywana ZAWSZE małymi literami - "Admin" i "admin" to to samo konto.
        // Normalizacja w konstruktorze rekordu działa też dla kont wczytanych ze starych plików.
        nazwaUzytkownika = nazwaUzytkownika.trim().toLowerCase(java.util.Locale.ROOT);
        if (!nazwaUzytkownika.matches("[a-z0-9._-]{3,20}")) {
            throw new IllegalArgumentException("Nazwa użytkownika: 3-20 znaków, tylko litery, cyfry oraz . _ -");
        }
        if (hasloHash == null || hasloHash.isBlank()) {
            throw new IllegalArgumentException("Hasło jest wymagane");
        }
        if (rola == null) {
            throw new IllegalArgumentException("Wybierz rolę");
        }
        if ((rola == Rola.TECHNIK || rola == Rola.DYSPOZYTOR) && pracownikId == null) {
            throw new IllegalArgumentException("Konto technika lub dyspozytora musi być powiązane z istniejącym pracownikiem");
        }
    }

    public Optional<Integer> powiazanyPracownikId() {
        return Optional.ofNullable(pracownikId);
    }

    public boolean czyAdministrator() {
        return rola == Rola.ADMINISTRATOR;
    }

    /**
     * Rekord dla funkcji toString domyślnie wypisuje WSZYSTKIE pola - to obejmowałoby hash hasła.
     * Stąd nadpisanie, żeby hash nigdy nie trafił w niepowołane miejsce np. do logu albo do ComboBoxa.
     */
    @Override
    public String toString() {
        return nazwaUzytkownika;
    }
}
