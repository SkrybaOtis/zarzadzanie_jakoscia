package com.example.servicedesk.modele;

/** Jak zakończyło się zgłoszenie serwisowe. DALSZE_DZIALANIA oznacza, że dyspozytor ma zaplanować kolejną wizytę. */
public enum RezultatRaportu {
    NAPRAWIONE("Naprawione"),
    DALSZE_DZIALANIA("Wymaga dalszych działań");

    private final String etykieta;

    RezultatRaportu(String etykieta) {
        this.etykieta = etykieta;
    }

    @Override
    public String toString() {
        return etykieta;
    }
}
