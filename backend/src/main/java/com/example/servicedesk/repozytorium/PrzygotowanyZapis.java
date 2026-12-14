package com.example.servicedesk.repozytorium;

import java.io.IOException;

/**
 * Zapis podzielony na dwie fazy (R3 - spójność kilku plików):
 *   1. przygotowanie: cała zawartość trafia do pliku tymczasowego (.tmp); prawdziwy plik jest nietknięty,
 *   2. zatwierdzenie: plik tymczasowy zastępuje prawdziwy (szybka operacja zmiany nazwy).
 * Serwis najpierw przygotowuje WSZYSTKIE pliki, a zatwierdza dopiero, gdy każde przygotowanie się udało.
 * Gdy coś zawiedzie w fazie 1, porzuć() usuwa pliki tymczasowe i żaden plik danych się nie zmienia.
 */
public interface PrzygotowanyZapis {
    void zatwierdz() throws IOException;

    void porzuc();
}
