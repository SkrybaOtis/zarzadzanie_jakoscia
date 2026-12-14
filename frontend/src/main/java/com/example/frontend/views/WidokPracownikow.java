package com.example.frontend.views;


import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Zakładka "Pracownicy": lista pracowników + formularz dodawania, edycji i usuwania. */
public class WidokPracownikow extends BorderPane {
    private final ServiceDesk biuro;
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final TableView<Pracownik> tabela = new TableView<>();
    private final TextField poleNazwy = new TextField();
    private final TextField poleStanowiska = new TextField();
    private final TextField poleTelefonu = new TextField();

    public WidokPracownikow(ServiceDesk biuro) {
        this.biuro = biuro;

        // ---------- tabela ----------
        PomocnikiInterfejsu.dodajKolumne(tabela, "ID", s -> String.valueOf(s.id())).setPrefWidth(50);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Nazwa", Pracownik::nazwa).setPrefWidth(200);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Stanowisko", Pracownik::stanowisko).setPrefWidth(180);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Telefon", Pracownik::telefon).setPrefWidth(140);
        tabela.setPlaceholder(new Label("Brak pracowników. Dodaj pierwszą osobę po prawej."));
        tabela.getSelectionModel().selectedItemProperty()
                .addListener((obs, staraWartosc, zaznaczone) -> wypelnijFormularz(zaznaczone));

        // ---------- formularz ----------
        poleNazwy.setPromptText("Imię i nazwisko *");
        poleStanowiska.setPromptText("Stanowisko, np. Elektryk");
        poleTelefonu.setPromptText("Telefon");

        Button przyciskDodaj = new Button("Dodaj nowego");
        Button przyciskZapisz = new Button("Zapisz zmiany");
        Button przyciskUsun = new Button("Usuń");
        Button przyciskWyczysc = new Button("Wyczyść");
        przyciskUsun.getStyleClass().add("niebezpieczny");

        // przyciski wymagające zaznaczonego wiersza są wyłączone, gdy nic nie zaznaczono
        przyciskZapisz.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskUsun.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());

        przyciskDodaj.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            biuro.addPracownika(poleNazwy.getText(), poleStanowiska.getText(), poleTelefonu.getText());
            wyczyscFormularz();
        }));
        przyciskZapisz.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> biuro.updatePracownika(
                zaznaczoneId(), poleNazwy.getText(), poleStanowiska.getText(), poleTelefonu.getText())));
        przyciskUsun.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            Pracownik s = tabela.getSelectionModel().getSelectedItem();
            if (PomocnikiInterfejsu.potwierdz("Usunąć " + s.nazwa() + "?")) {
                biuro.delPracownika(s.id());
                wyczyscFormularz();
            }
        }));
        przyciskWyczysc.setOnAction(e -> wyczyscFormularz());

        VBox formularz = new VBox(8,
                new Label("Pracownik"),
                poleNazwy, poleStanowiska, poleTelefonu,
                new HBox(8, przyciskDodaj, przyciskZapisz),
                new HBox(8, przyciskUsun, przyciskWyczysc));
        formularz.getStyleClass().add("panel-boczny");
        formularz.setPrefWidth(280);

        setCenter(tabela);
        setRight(formularz);
        setPadding(new Insets(12));
        BorderPane.setMargin(formularz, new Insets(0, 0, 0, 12));

        biuro.addChangeListener(przyZmianie);   // obserwator: odśwież po każdej zmianie
        refresh();
    }

    /** Wywoływane przy wylogowaniu: przestań nasłuchiwać, ten widok jest wyrzucany. */
    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    private void refresh() {
        Integer zaznaczone = tabela.getSelectionModel().getSelectedItem() == null ? null : zaznaczoneId();
        tabela.getItems().setAll(biuro.getPracownikow());
        if (zaznaczone != null) {
            biuro.znajdzPracownika(zaznaczone).ifPresent(s -> tabela.getSelectionModel().select(s));
        }
    }

    private int zaznaczoneId() {
        return tabela.getSelectionModel().getSelectedItem().id();
    }

    private void wypelnijFormularz(Pracownik s) {
        if (s == null) return;
        poleNazwy.setText(s.nazwa());
        poleStanowiska.setText(s.stanowisko());
        poleTelefonu.setText(s.telefon());
    }

    private void wyczyscFormularz() {
        tabela.getSelectionModel().clearSelection();
        poleNazwy.clear();
        poleStanowiska.clear();
        poleTelefonu.clear();
    }
}

