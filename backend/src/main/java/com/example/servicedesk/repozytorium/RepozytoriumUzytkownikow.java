package com.example.servicedesk.repozytorium;

import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.KontoUzytkownika;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


public class RepozytoriumUzytkownikow {
    private final PlikDanych plik;

    public RepozytoriumUzytkownikow(Path folderDanych) {
        this.plik = new PlikDanych(folderDanych.resolve("uzytkownicy.csv"), "nazwaUzytkownika;hasloHash;rola;pracownikId");
    }

    public List<KontoUzytkownika> wczytajWszystko() throws IOException {
        List<KontoUzytkownika> wynik = new ArrayList<>();
        for (List<String> f : plik.wczytajWiersze()) {
            Integer pracownikId = f.get(3).isEmpty() ? null : Integer.valueOf(f.get(3));
            wynik.add(new KontoUzytkownika(f.get(0), f.get(1), Rola.valueOf(f.get(2)), pracownikId));
        }
        return wynik;
    }

    public void zapiszWszystko(List<KontoUzytkownika> konta) throws IOException {
        List<List<String>> wiersze = new ArrayList<>();
        for (KontoUzytkownika a : konta) {
            wiersze.add(List.of(
                    a.nazwaUzytkownika(),
                    a.hasloHash(),
                    a.rola().name(),
                    a.powiazanyPracownikId().map(String::valueOf).orElse("")));   // "" = brak powiązania
        }
        plik.zapiszWiersze(wiersze);
    }
}
