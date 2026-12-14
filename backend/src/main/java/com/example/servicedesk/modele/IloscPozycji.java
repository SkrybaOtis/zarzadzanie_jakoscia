package com.example.servicedesk.modele;


public record IloscPozycji(int pozycjaId, int ilosc) {

    public IloscPozycji {
        if (ilosc < 1) {
            throw new IllegalArgumentException("Ilość musi wynosić co najmniej 1");
        }
    }
}
