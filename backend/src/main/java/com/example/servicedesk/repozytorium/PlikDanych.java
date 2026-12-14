package com.example.servicedesk.repozytorium;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Czyta i zapisuje jeden plik danych jako listę wierszy (wiersz = lista pól).
 * Pierwsza linia pliku to nagłówek, więc da się otworzyć plik w edytorze tekstu lub w Excelu.
 */

final class PlikDanych {
    private final Path sciezka;
    private final String naglowek;

    PlikDanych(Path sciezka, String naglowek) {
        this.sciezka = sciezka;
        this.naglowek = naglowek;
    }

    List<List<String>> wczytajWiersze() throws IOException {
        List<List<String>> wiersze = new ArrayList<>();
        if (Files.notExists(sciezka)) {
            return wiersze;                      // pierwszy start -> jeszcze brak danych
        }
        List<String> linie = Files.readAllLines(sciezka, StandardCharsets.UTF_8);
        for (int i = 1; i < linie.size(); i++) {   // i = 1 -> pomijamy nagłówek
            String linia = linie.get(i);
            if (!linia.isBlank()) {
                wiersze.add(FormatCsv.podzielLinie(linia));
            }
        }
        return wiersze;
    }

    /**
     * Bezpieczny zapis: najpierw zapisuje wszystko do pliku tymczasowego, potem zastępuje nim stary plik.
     * Jeśli apka zawiesi się w trakcie, stary plik nadal jest kompletny.
     */
    void zapiszWiersze(List<List<String>> wiersze) throws IOException {
        przygotuj(wiersze).zatwierdz();
    }

    /** Faza 1: zapis do pliku tymczasowego. Prawdziwy plik pozostaje bez zmian. */
    PrzygotowanyZapis przygotuj(List<List<String>> wiersze) throws IOException {
        Path folder = sciezka.toAbsolutePath().getParent();
        Files.createDirectories(folder);
        List<String> linie = new ArrayList<>();
        linie.add(naglowek);
        for (List<String> wiersz : wiersze) {
            linie.add(FormatCsv.polaczLinie(wiersz));
        }
        Path tymczasowy = folder.resolve(sciezka.getFileName() + ".tmp");
        Files.write(tymczasowy, linie, StandardCharsets.UTF_8);
        return new PrzygotowanyZapis() {
            @Override
            public void zatwierdz() throws IOException {
                // Faza 2: podmiana pliku - jeśli system plików pozwala, atomowo
                try {
                    Files.move(tymczasowy, sciezka, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    Files.move(tymczasowy, sciezka, StandardCopyOption.REPLACE_EXISTING);
                }
            }

            @Override
            public void porzuc() {
                try {
                    Files.deleteIfExists(tymczasowy);
                } catch (IOException ignorowany) {
                    // plik .tmp zostanie nadpisany przy następnym zapisie
                }
            }
        };
    }
}
