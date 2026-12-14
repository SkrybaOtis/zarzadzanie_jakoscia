package com.example.servicedesk.modele;

import java.time.LocalDate;
import java.util.List;

/**
 * Raport technika po wizycie serwisowej. Rekord bo tylko dane.
 * Technik pisze to raz; dyspozytor może poprawić tekst, rezultat i godziny (zTekstem tworzy poprawioną kopię).
 * Użyte rzeczy z magazynu zostają takie, jak zgłoszono, bo stan magazynu został już o nie pomniejszony.
 */

public record RaportSerwisowy(String wykonanePrace, RezultatRaportu rezultat, int przepracowaneGodziny,
                              LocalDate dataRaportu, List<IloscPozycji> uzytePozycje) {
    public static final int MAKS_GODZIN = 24;

    public RaportSerwisowy {
        if (wykonanePrace == null || wykonanePrace.isBlank()) {
            throw new IllegalArgumentException("Opisz wykonane prace");
        }
        wykonanePrace = wykonanePrace.trim();
        if (rezultat == null) {
            throw new IllegalArgumentException("Wybierz rezultat");
        }
        if (przepracowaneGodziny < 1 || przepracowaneGodziny > MAKS_GODZIN) {
            throw new IllegalArgumentException("Przepracowane godziny muszą mieścić się między 1 a " + MAKS_GODZIN);
        }
        uzytePozycje = List.copyOf(uzytePozycje);   // nikt nie może zmienić listy za naszymi plecami
    }

    public RaportSerwisowy zTekstem(String nowePrace, RezultatRaportu nowyRezultat, int noweGodziny) {
        return new RaportSerwisowy(nowePrace, nowyRezultat, noweGodziny, dataRaportu, uzytePozycje);
    }
}
