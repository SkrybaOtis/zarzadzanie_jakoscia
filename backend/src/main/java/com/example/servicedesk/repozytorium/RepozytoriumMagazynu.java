package com.example.servicedesk.repozytorium;


import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.PozycjaMagazynowa;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class RepozytoriumMagazynu {
    private final PlikDanych plik;

    public RepozytoriumMagazynu(Path folderDanych) {
        this.plik = new PlikDanych(folderDanych.resolve("magazyn.csv"), "id;nazwa;kategoria;naStanie");
    }

    public List<PozycjaMagazynowa> wczytajWszystko() throws IOException {
        List<PozycjaMagazynowa> wynik = new ArrayList<>();
        for (List<String> f : plik.wczytajWiersze()) {
            wynik.add(new PozycjaMagazynowa(Integer.parseInt(f.get(0)), f.get(1),
                    KategoriaPozycji.valueOf(f.get(2)),          // enum zapisany przez name(): "CZESC_ZAMIENNA"
                    Integer.parseInt(f.get(3))));
        }
        return wynik;
    }

    public void zapiszWszystko(List<PozycjaMagazynowa> pozycje) throws IOException {
        przygotujZapis(pozycje).zatwierdz();
    }

    public PrzygotowanyZapis przygotujZapis(List<PozycjaMagazynowa> pozycje) throws IOException {
        List<List<String>> wiersze = new ArrayList<>();
        for (PozycjaMagazynowa i : pozycje) {
            wiersze.add(List.of(String.valueOf(i.id()), i.nazwa(), i.kategoria().name(), String.valueOf(i.naStanie())));
        }
        return plik.przygotuj(wiersze);
    }
}
