package com.example.frontend.views;


import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.List;

/**
 * Krok 3 procesu, dla dyspozytora: kto jedzie, kiedy i jakie pozycje z magazynu jadą z nim.
 */

public final class DialogPrzydzialu {

    private DialogPrzydzialu() { }

    public static void pokaz(Window wlasciciel, ServiceDesk biuro, List<Pracownik> technicy, ZgloszenieSerwisowe zgloszenie) {
        // ---------- technik, dzień, godziny ----------
        ComboBox<Pracownik> listaTechnikow = new ComboBox<>(FXCollections.observableArrayList(technicy));
        listaTechnikow.setPromptText("Technik *");
        listaTechnikow.setMaxWidth(Double.MAX_VALUE);
        zgloszenie.getIdPrzydzielonyPracownikId().flatMap(biuro::znajdzPracownika).ifPresent(listaTechnikow::setValue);

        DatePicker wybieraczDaty = new DatePicker(zgloszenie.getPlanowanaDate().orElse(LocalDate.now().plusDays(1)));
        Spinner<Integer> pokretloGodzin = new Spinner<>(1, ServiceDesk.MAKS_GODZIN_NA_DZIEN,
                zgloszenie.getPlanowaneGodziny() == 0 ? 2 : zgloszenie.getPlanowaneGodziny());
        pokretloGodzin.setPrefWidth(70);

        // ---------- pozycje z magazynu ----------
        ObservableList<IloscPozycji> wybrane = FXCollections.observableArrayList(zgloszenie.getPrzydzielonePozycje());

        ComboBox<PozycjaMagazynowa> listaPozycji = new ComboBox<>(FXCollections.observableArrayList(
                biuro.getMagazyn().stream().filter(i -> zgloszenie.getTyp().czyTaKategoriaPozycjiJestOK(i.kategoria())).toList()));
        listaPozycji.setPromptText("Pozycja");
        listaPozycji.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(listaPozycji, Priority.ALWAYS);
        Spinner<Integer> pokretloIlosci = new Spinner<>(1, 999, 1);
        pokretloIlosci.setPrefWidth(80);

        // "Wolne w dniu <dzień>: n" - miernik jest znów wolny innego dnia, część zamienna nie
        Label etykietaWolnych = new Label();
        etykietaWolnych.getStyleClass().add("podpowiedz");
        Runnable pokazWolne = () -> {
            PozycjaMagazynowa pozycja = listaPozycji.getValue();
            LocalDate data = wybieraczDaty.getValue();
            etykietaWolnych.setText(pozycja == null || data == null ? ""
                    : "Wolne w dniu " + data + ": " + biuro.dostepne(pozycja.id(), data, zgloszenie.getId()));
        };
        listaPozycji.valueProperty().addListener((obs, stary, now) -> pokazWolne.run());
        wybieraczDaty.valueProperty().addListener((obs, stary, now) -> pokazWolne.run());

        ListView<IloscPozycji> listaWybranych = new ListView<>(wybrane);
        listaWybranych.setPrefHeight(110);
        listaWybranych.setPlaceholder(new Label("Brak pozycji. Dodaj je powyżej, jeśli technik ich potrzebuje."));
        listaWybranych.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(IloscPozycji q, boolean empty) {
                super.updateItem(q, empty);
                setText(empty || q == null ? null : biuro.nazwaPozycji(q.pozycjaId()) + " x " + q.ilosc());
            }
        });

        Button przyciskDodaj = new Button("Dodaj");
        przyciskDodaj.setOnAction(e -> {
            PozycjaMagazynowa pozycja = listaPozycji.getValue();
            if (pozycja == null) return;
            int suma = pokretloIlosci.getValue();
            for (IloscPozycji q : wybrane) {
                if (q.pozycjaId() == pozycja.id()) suma += q.ilosc();   // ta sama pozycja ponownie = więcej sztuk
            }
            wybrane.removeIf(q -> q.pozycjaId() == pozycja.id());
            wybrane.add(new IloscPozycji(pozycja.id(), suma));
        });
        Button przyciskUsunWybrane = new Button("Usuń zaznaczone");
        przyciskUsunWybrane.getStyleClass().add("drugorzedny");
        przyciskUsunWybrane.disableProperty().bind(listaWybranych.getSelectionModel().selectedItemProperty().isNull());
        przyciskUsunWybrane.setOnAction(e -> wybrane.remove(listaWybranych.getSelectionModel().getSelectedItem()));

        // ---------- dialog ----------
        VBox zawartosc = new VBox(8,
                new Label("Technik"), listaTechnikow,
                wiersz(new Label("Dzień"), wybieraczDaty, new Label("Godziny"), pokretloGodzin),
                new Label("Pozycje z magazynu (" + zgloszenie.getTyp().opiszPozycje() + ")"),
                wiersz(listaPozycji, pokretloIlosci, przyciskDodaj),
                etykietaWolnych, listaWybranych, przyciskUsunWybrane);
        zawartosc.setPrefWidth(460);

        Dialog<ButtonType> dialog = PomocnikiInterfejsu.utworzDialog(wlasciciel, "Przydziel zgłoszenie nr " + zgloszenie.getId(),
                zgloszenie.getTyp() + " - " + zgloszenie.getNazwaKlienta() + ", " + zgloszenie.getAdres(), zawartosc);
        PomocnikiInterfejsu.zostawOtwarteDopokiBlad(dialog, () -> {
            Pracownik technik = listaTechnikow.getValue();
            biuro.przydziel(zgloszenie.getId(), technik == null ? -1 : technik.id(),
                    wybieraczDaty.getValue(), pokretloGodzin.getValue(), List.copyOf(wybrane));
        });
        dialog.showAndWait();   // widoki odświeżają się same przez listenera zmian ServiceDesk
    }

    private static HBox wiersz(Node... wezly) {
        HBox pojemnik = new HBox(8, wezly);
        pojemnik.setAlignment(Pos.CENTER_LEFT);
        return pojemnik;
    }
}
