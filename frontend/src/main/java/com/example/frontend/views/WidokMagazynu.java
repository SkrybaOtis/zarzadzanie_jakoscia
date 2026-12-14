package com.example.frontend.views;


import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Zakładka "Magazyn": mierniki, części zamienne i materiały eksploatacyjne oraz ile jest sztuk.
 * "Zarezerwowane" = sztuki przydzielone do zgłoszeń, które nie są jeszcze zakończone.
 */

public class WidokMagazynu extends BorderPane {
    private final ServiceDesk biuro;
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final TableView<PozycjaMagazynowa> tabela = new TableView<>();
    private final TextField poleNazwy = new TextField();
    private final ComboBox<KategoriaPozycji> listaKategorii = new ComboBox<>(FXCollections.observableArrayList(KategoriaPozycji.values()));
    private final TextField poleStanu = new TextField();

    public WidokMagazynu(ServiceDesk biuro, boolean edytowalny) {
        this.biuro = biuro;

        // ---------- tabela ----------
        PomocnikiInterfejsu.dodajKolumne(tabela, "ID", i -> String.valueOf(i.id())).setPrefWidth(50);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Nazwa", PozycjaMagazynowa::nazwa).setPrefWidth(240);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Kategoria", i -> i.kategoria().toString()).setPrefWidth(120);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Na stanie", i -> String.valueOf(i.naStanie())).setPrefWidth(80);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Zarezerwowane", i -> String.valueOf(biuro.zarezerwowane(i.id()))).setPrefWidth(80);
        tabela.setPlaceholder(new Label(edytowalny
                ? "Magazyn jest pusty. Dodaj pierwszą pozycję po prawej."
                : "Magazyn jest pusty. Pozycje dodaje administrator."));

        Label podpowiedz = new Label("Mierniki wracają po zgłoszeniu. Części zamienne i materiały eksploatacyjne są zużywane "
                + "gdy technik złoży raport.");
        podpowiedz.getStyleClass().add("podpowiedz");
        BorderPane.setMargin(podpowiedz, new Insets(0, 0, 8, 0));

        setTop(podpowiedz);
        setCenter(tabela);
        setPadding(new Insets(12));
        if (edytowalny) {
            setRight(zbudujFormularz());
        }

        biuro.addChangeListener(przyZmianie);
        refresh();
    }

    /** Wywoływane przy wylogowaniu: przestań nasłuchiwać, ten widok jest wyrzucany. */
    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    // ===================== formularz (administrator) =====================

    private VBox zbudujFormularz() {
        tabela.getSelectionModel().selectedItemProperty()
                .addListener((obs, staraWartosc, zaznaczone) -> wypelnijFormularz(zaznaczone));

        poleNazwy.setPromptText("Nazwa *, np. Multimetr Fluke 117");
        listaKategorii.setPromptText("Kategoria *");
        listaKategorii.setMaxWidth(Double.MAX_VALUE);
        poleStanu.setPromptText("Sztuk na stanie *");

        Button przyciskDodaj = new Button("Dodaj nową");
        Button przyciskZapisz = new Button("Zapisz zmiany");
        Button przyciskUsun = new Button("Usuń");
        Button przyciskWyczysc = new Button("Wyczyść");
        przyciskUsun.getStyleClass().add("niebezpieczny");
        przyciskZapisz.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskUsun.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());

        przyciskDodaj.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            biuro.addPozycje(poleNazwy.getText(), listaKategorii.getValue(), PomocnikiInterfejsu.parsujLiczbe(poleStanu.getText(), "Stan"));
            wyczyscFormularz();
        }));
        przyciskZapisz.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> biuro.updatePozycje(zaznaczoneId(), poleNazwy.getText(),
                listaKategorii.getValue(), PomocnikiInterfejsu.parsujLiczbe(poleStanu.getText(), "Stan"))));
        przyciskUsun.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            PozycjaMagazynowa pozycja = tabela.getSelectionModel().getSelectedItem();
            if (PomocnikiInterfejsu.potwierdz("Usunąć " + pozycja.nazwa() + "?")) {
                biuro.delPozycje(pozycja.id());
                wyczyscFormularz();
            }
        }));
        przyciskWyczysc.setOnAction(e -> wyczyscFormularz());

        VBox formularz = new VBox(8,
                new Label("Pozycja magazynowa"),
                poleNazwy, listaKategorii, poleStanu,
                new HBox(8, przyciskDodaj, przyciskZapisz),
                new HBox(8, przyciskUsun, przyciskWyczysc));
        formularz.getStyleClass().add("panel-boczny");
        formularz.setPrefWidth(300);
        BorderPane.setMargin(formularz, new Insets(0, 0, 0, 12));
        return formularz;
    }

    // ===================== dane =====================

    private void refresh() {
        Integer zaznaczone = tabela.getSelectionModel().getSelectedItem() == null ? null : zaznaczoneId();
        tabela.getItems().setAll(biuro.getMagazyn());
        tabela.refresh();   // kolumna "Zarezerwowane" zależy od zgłoszeń, nie tylko od pozycji
        if (zaznaczone != null) {
            biuro.znajdzPozycje(zaznaczone).ifPresent(i -> tabela.getSelectionModel().select(i));
        }
    }

    private int zaznaczoneId() {
        return tabela.getSelectionModel().getSelectedItem().id();
    }

    private void wypelnijFormularz(PozycjaMagazynowa pozycja) {
        if (pozycja == null) return;
        poleNazwy.setText(pozycja.nazwa());
        listaKategorii.setValue(pozycja.kategoria());
        poleStanu.setText(String.valueOf(pozycja.naStanie()));
    }

    private void wyczyscFormularz() {
        tabela.getSelectionModel().clearSelection();
        poleNazwy.clear();
        listaKategorii.setValue(null);
        poleStanu.clear();
    }
}

