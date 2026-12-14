package com.example.servicedesk.modele;


public enum KategoriaPozycji {
    MIERNIK("Miernik", true),
    CZESC_ZAMIENNA("Część zamienna", false),
    MATERIAL_EKSPLOATACYJNY("Materiał eksploatacyjny", false);

    private final String etykieta;
    private final boolean zwrotna;

    KategoriaPozycji(String etykieta, boolean zwrotna) {
        this.etykieta = etykieta;
        this.zwrotna = zwrotna;
    }

    public boolean czyZwrotna() {
        return zwrotna;
    }

    @Override
    public String toString() {
        return etykieta;
    }
}
