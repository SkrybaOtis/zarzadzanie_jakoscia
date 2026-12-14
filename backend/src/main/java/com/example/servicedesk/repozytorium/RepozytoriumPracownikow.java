package com.example.servicedesk.repozytorium;

import com.example.servicedesk.modele.Pracownik;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class RepozytoriumPracownikow {
    private final PlikDanych plik;

    public RepozytoriumPracownikow(Path folderDanych) {
        this.plik = new PlikDanych(folderDanych.resolve("pracownicy.csv"), "id;nazwa;stanowisko;telefon");
    }

    public List<Pracownik> wczytajWszystko() throws IOException {
        List<Pracownik> wynik = new ArrayList<>();
        for (List<String> f : plik.wczytajWiersze()) {
            wynik.add(new Pracownik(Integer.parseInt(f.get(0)), f.get(1), f.get(2), f.get(3)));
        }
        return wynik;
    }

    public void zapiszWszystko(List<Pracownik> pracownik) throws IOException {
        przygotujZapis(pracownik).zatwierdz();
    }

    public PrzygotowanyZapis przygotujZapis(List<Pracownik> pracownik) throws IOException {
        List<List<String>> wiersze = new ArrayList<>();
        for (Pracownik s : pracownik) {
            wiersze.add(List.of(String.valueOf(s.id()), s.nazwa(), s.stanowisko(), s.telefon()));
        }
        return plik.przygotuj(wiersze);
    }
}
