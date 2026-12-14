package com.example.frontend.views;


import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.serwis.SerwisKont;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.stream.Collectors;

/**
 * Zakładka "Zgłoszenia" (dyspozytor): zapisz zgłoszenie awarii, przydziel technika z pozycjami z magazynu
 * i śledź postęp każdego zgłoszenia (kolory + liczniki nad tabelą).
 */
public class WidokZgloszen extends BorderPane {
    private final ServiceDesk biuro;
    private final SerwisKont konta;   // wie, kim są technicy
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final ObservableList<ZgloszenieSerwisowe> wszystkieZgloszenia = FXCollections.observableArrayList();
    private final FilteredList<ZgloszenieSerwisowe> widoczneZgloszenia = new FilteredList<>(wszystkieZgloszenia);
    // FilteredList nie da się sortować bezpośrednio -> owiń go w SortedList, by nagłówki kolumn można było klikać
    private final SortedList<ZgloszenieSerwisowe> posortowaneZgloszenia = new SortedList<>(widoczneZgloszenia);
    private final TableView<ZgloszenieSerwisowe> tabela = new TableView<>(posortowaneZgloszenia);
    private final CheckBox ukryjZakonczone = new CheckBox("Ukryj zakończone");
    private final Label postep = new Label();
    private final TextArea szczegoly = new TextArea();

    // formularz nowego zgłoszenia
    private final ComboBox<TypZgloszenia> listaTypow = new ComboBox<>(FXCollections.observableArrayList(TypZgloszenia.values()));
    private final Label podpowiedzTypu = new Label();
    private final TextField poleKlienta = new TextField();
    private final TextField poleAdresu = new TextField();
    private final TextField poleTelefonu = new TextField();
    private final TextField poleSprzetu = new TextField();
    private final TextArea poleOpisu = new TextArea();

    public WidokZgloszen(ServiceDesk biuro, SerwisKont konta) {
        this.biuro = biuro;
        this.konta = konta;
        posortowaneZgloszenia.comparatorProperty().bind(tabela.comparatorProperty());
        zbudujTabele();
        setLeft(zbudujFormularzNowegoZgloszenia());
        setCenter(new VBox(8, new HBox(16, ukryjZakonczone, postep), tabela, szczegoly));
        setBottom(zbudujPasekPrzydzialu());
        setPadding(new Insets(12));

        biuro.addChangeListener(przyZmianie);
        refresh();
    }

    /** Wywoływane przy wylogowaniu: przestań nasłuchiwać, ten widok jest wyrzucany. */
    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    // ===================== układ =====================

    private void zbudujTabele() {
        PomocnikiInterfejsu.dodajKolumne(tabela, "#", r -> String.valueOf(r.getId())).setPrefWidth(45);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Typ", r -> r.getTyp().toString());
        PomocnikiInterfejsu.dodajKolumne(tabela, "Klient", ZgloszenieSerwisowe::getNazwaKlienta).setPrefWidth(140);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Adres", ZgloszenieSerwisowe::getAdres).setPrefWidth(170);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Status", r -> r.getStatus().toString());
        PomocnikiInterfejsu.dodajKolumne(tabela, "Technik", this::nazwaWykonawcy).setPrefWidth(140);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Planowane", r -> r.getPlanowanaDate().map(LocalDate::toString).orElse(""));
        PomocnikiInterfejsu.dodajKolumne(tabela, "Godziny", r -> r.getPlanowaneGodziny() == 0 ? "" : String.valueOf(r.getPlanowaneGodziny()));
        tabela.setPlaceholder(new Label("Brak zgłoszeń. Zapisz zgłoszenie po lewej."));
        VBox.setVgrow(tabela, Priority.ALWAYS);

        // pokoloruj każdy wiersz według statusu (zob. styl.css: .status-nowe, .status-zakonczone ...)
        tabela.setRowFactory(widokTabeli -> new TableRow<>() {
            @Override
            protected void updateItem(ZgloszenieSerwisowe r, boolean empty) {
                super.updateItem(r, empty);
                getStyleClass().removeAll("status-nowe", "status-przydzielone", "status-w_toku", "status-zakonczone");
                if (!empty && r != null) {
                    getStyleClass().add("status-" + r.getStatus().name().toLowerCase());
                }
            }
        });

        postep.getStyleClass().add("podpowiedz");
        szczegoly.setEditable(false);
        szczegoly.setWrapText(true);
        szczegoly.setPrefRowCount(6);
        szczegoly.setPromptText("Wybierz zgłoszenie, aby zobaczyć szczegóły.");
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, stary, r) -> pokazSzczegoly(r));

        ukryjZakonczone.selectedProperty().addListener((obs, stary, now) -> zastosujFiltr());
    }

    private VBox zbudujFormularzNowegoZgloszenia() {
        listaTypow.setPromptText("Typ *");
        listaTypow.setMaxWidth(Double.MAX_VALUE);
        podpowiedzTypu.getStyleClass().add("podpowiedz");
        podpowiedzTypu.setWrapText(true);
        listaTypow.valueProperty().addListener((obs, stary, typ) ->
                podpowiedzTypu.setText(typ == null ? "" : "Pozycje dla tego typu: " + typ.opiszPozycje()));
        poleKlienta.setPromptText("Nazwa klienta *");
        poleAdresu.setPromptText("Adres lokalu *");
        poleTelefonu.setPromptText("Telefon kontaktowy");
        poleSprzetu.setPromptText("Instalacja, np. Rozdzielnica główna *");
        poleOpisu.setPromptText("Co jest nie tak?");
        poleOpisu.setWrapText(true);
        poleOpisu.setPrefRowCount(5);

        Button przyciskDodaj = new Button("Zapisz zgłoszenie");
        przyciskDodaj.setMaxWidth(Double.MAX_VALUE);
        przyciskDodaj.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            biuro.addZgloszenie(listaTypow.getValue(), poleKlienta.getText(), poleAdresu.getText(),
                    poleTelefonu.getText(), poleSprzetu.getText(), poleOpisu.getText());
            listaTypow.setValue(null);
            poleKlienta.clear();
            poleAdresu.clear();
            poleTelefonu.clear();
            poleSprzetu.clear();
            poleOpisu.clear();
        }));

        VBox formularz = new VBox(8, new Label("Nowe zgłoszenie"), listaTypow, podpowiedzTypu, poleKlienta, poleAdresu,
                poleTelefonu, poleSprzetu, poleOpisu, przyciskDodaj);
        formularz.getStyleClass().add("panel-boczny");
        formularz.setPrefWidth(270);
        BorderPane.setMargin(formularz, new Insets(0, 12, 0, 0));
        return formularz;
    }

    private HBox zbudujPasekPrzydzialu() {
        Button przyciskPrzydziel = new Button("Przydziel technika i pozycje...");
        Button przyciskCofnij = new Button("Cofnij przydział");
        przyciskCofnij.getStyleClass().add("drugorzedny");
        przyciskPrzydziel.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskCofnij.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());

        przyciskPrzydziel.setOnAction(e ->
                DialogPrzydzialu.pokaz(getScene().getWindow(), biuro, konta.getTechnikow(), zaznaczone()));
        przyciskCofnij.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> biuro.cofnijPrzydzial(zaznaczone().getId())));

        HBox pasek = new HBox(8, przyciskPrzydziel, przyciskCofnij);
        pasek.setAlignment(Pos.CENTER_LEFT);
        pasek.getStyleClass().add("pasek-dolny");
        BorderPane.setMargin(pasek, new Insets(12, 0, 0, 0));
        return pasek;
    }

    // ===================== dane =====================

    private void refresh() {
        ZgloszenieSerwisowe zaznaczone = zaznaczone();
        wszystkieZgloszenia.setAll(biuro.getZgloszenia());
        tabela.refresh();   // wiersze to te same obiekty z nowym stanem -> przerysuj komórki
        if (zaznaczone != null && posortowaneZgloszenia.contains(zaznaczone)) {
            tabela.getSelectionModel().select(zaznaczone);
        }
        pokazSzczegoly(zaznaczone());
        postep.setText(biuro.liczbaWgStatusu().entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("     ")));
    }

    private void pokazSzczegoly(ZgloszenieSerwisowe r) {
        szczegoly.setText(r == null ? "" : "#" + r.getId() + " " + r.getTyp() + "\n" + PomocnikiInterfejsu.szczegolyZgloszenia(biuro, r));
    }

    private void zastosujFiltr() {
        widoczneZgloszenia.setPredicate(r -> !ukryjZakonczone.isSelected() || r.getStatus().czyOtwarte());
    }

    private ZgloszenieSerwisowe zaznaczone() {
        return tabela.getSelectionModel().getSelectedItem();
    }

    private String nazwaWykonawcy(ZgloszenieSerwisowe r) {
        return r.getIdPrzydzielonyPracownikId()
                .flatMap(biuro::znajdzPracownika)
                .map(Pracownik::nazwa)
                .orElse("");
    }
}
