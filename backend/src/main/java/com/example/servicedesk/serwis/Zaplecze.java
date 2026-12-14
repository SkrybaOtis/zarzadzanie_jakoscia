package com.example.servicedesk.serwis;


import com.example.servicedesk.repozytorium.RepozytoriumZgloszen;
import com.example.servicedesk.repozytorium.RepozytoriumPracownikow;
import com.example.servicedesk.repozytorium.RepozytoriumUzytkownikow;
import com.example.servicedesk.repozytorium.RepozytoriumMagazynu;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;

/**
 * JEDYNE drzwi z interfejsu do backendu.
 * Interfejs mówi "otwórz dane z tego folderu" i dostaje trzy gotowe serwisy.
 * JAK dane są zapisywane (pliki CSV, repozytoria) pozostaje ukryte wewnątrz modułu zaplecza,
 * więc zmiana sposobu przechowywania (np. SQLite) nie wymaga zmian w interfejsie użytkownika.
 *
 * Dla testów: folder i zegar są parametrami - test podaje pusty folder tymczasowy
 * i zamrożony zegar (Clock.fixed), więc wynik nie zależy od daty ani od prawdziwych danych.
 */
public record Zaplecze(ServiceDesk biuro, SerwisKont konta, SerwisEksportu eksport) {

    public static Zaplecze otworz(Path folderDanych, Clock zegar) throws IOException {
        ServiceDesk biuro = new ServiceDesk(new RepozytoriumPracownikow(folderDanych), new RepozytoriumZgloszen(folderDanych),
                new RepozytoriumMagazynu(folderDanych), zegar);
        SerwisKont konta = new SerwisKont(new RepozytoriumUzytkownikow(folderDanych), biuro);
        biuro.ustawRegulaTechnika(konta::czyTechnik);
        biuro.ustawRegulaKonta(konta::czyMaKonto);
        return new Zaplecze(biuro, konta, new SerwisEksportu());
    }
}
