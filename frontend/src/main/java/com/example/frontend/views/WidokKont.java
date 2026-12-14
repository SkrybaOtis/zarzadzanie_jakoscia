package com.example.frontend.views;


import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.serwis.SerwisKont;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Zakładka "Konta" (tylko administrator): kto może się logować, z jaką rolą, powiązany z którym pracownikiem. */
public class WidokKont extends BorderPane {
    private final SerwisKont konta;
    private final ServiceDesk biuro;
    private final KontoUzytkownika biezacyUzytkownik;
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final TableView<KontoUzytkownika> tabela = new TableView<>();
    private final TextField poleNazwyUzytkownika = new TextField();
    private final PasswordField poleHasla = new PasswordField();
    private final PasswordField polePowtorzenia = new PasswordField();
    private final ComboBox<Rola> listaRol = new ComboBox<>(FXCollections.observableArrayList(Rola.values()));
    private final ComboBox<Pracownik> listaPracownikow = new ComboBox<>();

    public WidokKont(SerwisKont konta, ServiceDesk biuro, KontoUzytkownika biezacyUzytkownik) {
        this.konta = konta;
        this.biuro = biuro;
        this.biezacyUzytkownik = biezacyUzytkownik;

        // ---------- tabela ----------
        PomocnikiInterfejsu.dodajKolumne(tabela, "Nazwa użytkownika", KontoUzytkownika::nazwaUzytkownika).setPrefWidth(160);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Rola", a -> a.rola().toString()).setPrefWidth(130);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Pracownik", this::nazwaPracownika).setPrefWidth(220);
        tabela.setPlaceholder(new Label("Brak kont."));

        // ---------- formularz: nowe konto ----------
        poleNazwyUzytkownika.setPromptText("Nazwa użytkownika *");
        poleHasla.setPromptText("Hasło * (min. " + SerwisKont.MIN_DLUGOSC_HASLA + ")");
        polePowtorzenia.setPromptText("Powtórz hasło *");
        listaRol.setPromptText("Rola *");
        listaRol.setMaxWidth(Double.MAX_VALUE);
        listaPracownikow.setPromptText("Pracownik (technik, dyspozytor: wymagane)");
        listaPracownikow.setMaxWidth(Double.MAX_VALUE);

        Button przyciskUtworz = new Button("Utwórz konto");
        Button przyciskBezPracownika = new Button("Bez pracownika");
        przyciskBezPracownika.getStyleClass().add("drugorzedny");
        przyciskUtworz.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            Pracownik s = listaPracownikow.getValue();
            konta.utworzKonto(poleNazwyUzytkownika.getText(), poleHasla.getText(), polePowtorzenia.getText(),
                    listaRol.getValue(), s == null ? null : s.id());
            wyczyscFormularz();
            refresh();
        }));
        przyciskBezPracownika.setOnAction(e -> listaPracownikow.setValue(null));

        // ---------- przyciski dla zaznaczonego konta ----------
        Button przyciskReset = new Button("Resetuj hasło");
        Button przyciskUsun = new Button("Usuń");
        przyciskUsun.getStyleClass().add("niebezpieczny");
        przyciskReset.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskUsun.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());

        przyciskReset.setOnAction(e ->
                DialogHasla.resetujHaslo(getScene().getWindow(), konta, zaznaczone().nazwaUzytkownika()));
        przyciskUsun.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> {
            KontoUzytkownika a = zaznaczone();
            if (PomocnikiInterfejsu.potwierdz("Usunąć konto " + a.nazwaUzytkownika() + "?")) {
                konta.usunKonto(a.nazwaUzytkownika(), biezacyUzytkownik);
                refresh();
            }
        }));

        VBox formularz = new VBox(8,
                new Label("Nowe konto"),
                poleNazwyUzytkownika, poleHasla, polePowtorzenia, listaRol,
                new HBox(8, listaPracownikow),
                new HBox(8, przyciskBezPracownika, przyciskUtworz),
                new Label("Zaznaczone konto"),
                new HBox(8, przyciskReset, przyciskUsun));
        formularz.getStyleClass().add("panel-boczny");
        formularz.setPrefWidth(300);

        setCenter(tabela);
        setRight(formularz);
        setPadding(new Insets(12));
        BorderPane.setMargin(formularz, new Insets(0, 0, 0, 12));

        biuro.addChangeListener(przyZmianie);   // pracownik zmieniony/usunięty -> zmieniają się nazwy w tabeli
        refresh();
    }

    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    private void refresh() {
        KontoUzytkownika zaznaczone = zaznaczone();
        tabela.getItems().setAll(konta.getKonta());
        listaPracownikow.getItems().setAll(biuro.getPracownikow());
        if (zaznaczone != null) {
            konta.znajdzKonto(zaznaczone.nazwaUzytkownika()).ifPresent(a -> tabela.getSelectionModel().select(a));
        }
    }

    private KontoUzytkownika zaznaczone() {
        return tabela.getSelectionModel().getSelectedItem();
    }

    private String nazwaPracownika(KontoUzytkownika a) {
        return a.powiazanyPracownikId()
                .map(id -> biuro.znajdzPracownika(id).map(Pracownik::nazwa).orElse("(usunięty)"))
                .orElse("");
    }

    private void wyczyscFormularz() {
        poleNazwyUzytkownika.clear();
        poleHasla.clear();
        polePowtorzenia.clear();
        listaRol.setValue(null);
        listaPracownikow.setValue(null);
    }
}
