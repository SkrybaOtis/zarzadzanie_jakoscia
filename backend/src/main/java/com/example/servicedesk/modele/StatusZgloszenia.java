package com.example.servicedesk.modele;

/**
 * Rodzaje statusu obsługiwanego zgłoszenia:
 *   NOWE         - zgłoszenie jest zapisane, nikt jeszcze nie został do niego przydzielony
 *   PRZYDZIELONE - przydzielono technika i ew. rzeczy z magazynu
 *   W_TOKU       - technik jest w trakcie obsługiwania zgłoszenia klienta
 *   ZAKONCZONE  - technik złożył raport po zakończeniu prac danego dnia
 *                  (może być tak, że wszystko zrobione, ale też, że wymagana jest kontynuacja)
 */

public enum StatusZgloszenia {
    NOWE("Nowe"),
    PRZYDZIELONE("Przydzielone"),
    W_TOKU("W toku"),
    ZAKONCZONE("Zakończone");

    private final String etykieta;

    StatusZgloszenia(String etykieta) {
        this.etykieta = etykieta;
    }

    public boolean czyOtwarte() {
        return this != ZAKONCZONE;
    }

    @Override
    public String toString() {
        return etykieta;
    }
}
