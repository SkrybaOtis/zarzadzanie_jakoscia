package com.example.frontend.views;


import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.serwis.Zaplecze;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;

/**
 * Okno po zalogowaniu: górny pasek (kto jest zalogowany, zmiana hasła, wylogowanie)
 * i zakładki, które ten użytkownik MOŻE zobaczyć:
 *
 *   ADMINISTRATOR -> Pracownicy, Konta    = zarządza aplikacją
 *   DYSPOZYTOR     -> Zgłoszenia, Raporty, Magazyn = przyjmuje zgłoszenia, planuje pracę, sprawdza raporty
 *   TECHNIK        -> Moja praca                          = obsługuje własne zgłoszenia, składa raporty
 */
public class WidokGlowny extends BorderPane {
    private final List<Runnable> sprzatanie = new ArrayList<>();   // zwolnij() każdej zakładki

    public WidokGlowny(Zaplecze zaplecze, KontoUzytkownika uzytkownik, Runnable przyWylogowaniu) {
        TabPane zakladki = new TabPane();
        zakladki.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        ServiceDesk biuro = zaplecze.biuro();

        switch (uzytkownik.rola()) {
            case ADMINISTRATOR -> {
                WidokPracownikow pracownik = new WidokPracownikow(biuro);
                WidokKont konta = new WidokKont(zaplecze.konta(), biuro, uzytkownik);
                zakladki.getTabs().addAll(new Tab("Pracownicy", pracownik), new Tab("Konta", konta));
                sprzatanie.add(pracownik::zwolnij);
                sprzatanie.add(konta::zwolnij);
            }
            case DYSPOZYTOR -> {
                WidokZgloszen zgloszenia = new WidokZgloszen(biuro, zaplecze.konta());
                WidokRaportow raporty = new WidokRaportow(biuro, zaplecze.eksport());
                WidokMagazynu magazyn = new WidokMagazynu(biuro, true);
                zakladki.getTabs().addAll(new Tab("Zgłoszenia", zgloszenia), new Tab("Raporty", raporty),
                        new Tab("Magazyn", magazyn));
                sprzatanie.add(zgloszenia::zwolnij);
                sprzatanie.add(raporty::zwolnij);
                sprzatanie.add(magazyn::zwolnij);
            }
            case TECHNIK -> {
                WidokMojejPracy mojaPraca = new WidokMojejPracy(biuro, zaplecze.eksport(), uzytkownik.pracownikId());   // technik jest zawsze powiązany
                zakladki.getTabs().add(new Tab("Moja praca", mojaPraca));
                sprzatanie.add(mojaPraca::zwolnij);
            }
        }

        setTop(zbudujGornyPasek(zaplecze, uzytkownik, przyWylogowaniu));
        setCenter(zakladki);
    }

    private HBox zbudujGornyPasek(Zaplecze zaplecze, KontoUzytkownika uzytkownik, Runnable przyWylogowaniu) {
        String kto = uzytkownik.powiazanyPracownikId()
                .flatMap(zaplecze.biuro()::znajdzPracownika)
                .map(s -> s.nazwa() + " (" + uzytkownik.nazwaUzytkownika() + ")")
                .orElse(uzytkownik.nazwaUzytkownika());
        Label etykietaUzytkownika = new Label("Zalogowano jako " + kto + " - " + uzytkownik.rola());

        Region odstep = new Region();               // przesuwa przyciski w prawo
        HBox.setHgrow(odstep, Priority.ALWAYS);

        Button przyciskHasla = new Button("Zmień hasło");
        przyciskHasla.setOnAction(e -> DialogHasla.zmienWlasneHaslo(getScene().getWindow(), zaplecze.konta(), uzytkownik));

        Button przyciskWylogowania = new Button("Wyloguj");
        przyciskWylogowania.getStyleClass().add("drugorzedny");
        przyciskWylogowania.setOnAction(e -> przyWylogowaniu.run());

        HBox pasek = new HBox(8, etykietaUzytkownika, odstep, przyciskHasla, przyciskWylogowania);
        pasek.setAlignment(Pos.CENTER_LEFT);
        pasek.getStyleClass().add("pasek-gorny");
        pasek.setPadding(new Insets(8, 12, 8, 12));
        return pasek;
    }

    /** Wywoływane przy wylogowaniu: każda zakładka przestaje nasłuchiwać ServiceDesk. */
    public void zwolnij() {
        sprzatanie.forEach(Runnable::run);
    }
}
