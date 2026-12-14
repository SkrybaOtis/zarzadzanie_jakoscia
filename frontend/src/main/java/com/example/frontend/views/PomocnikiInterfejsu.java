package com.example.frontend.views;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.serwis.SerwisEksportu;
import com.example.servicedesk.serwis.ServiceDesk;
import com.example.servicedesk.serwis.ValidationException;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Małe pomocniki, żeby widoki pozostały krótkie, a ten sam kod nie był kopiowany po 100 razy. */
public final class PomocnikiInterfejsu {

    private PomocnikiInterfejsu() { }

    /** Akcja z przycisku, która może złamać regułę biznesową. */
    @FunctionalInterface
    public interface AkcjaUzytkownika {
        void run() throws ValidationException;
    }

    /**
     * Wykonuje akcję i pokazuje przyjazny komunikat, jeśli się nie uda.
     * Jedno miejsce na obsługę błędów zamiast try/catch w każdym przycisku.
     */
    public static boolean sprobuj(AkcjaUzytkownika akcja) {
        try {
            akcja.run();
            return true;
        } catch (ValidationException e) {
            pokazBlad(e.getMessage());
        } catch (UncheckedIOException e) {
            pokazBlad(e.getMessage());
        }
        return false;
    }

    public static void pokazBlad(String komunikat) {
        Alert okienko = new Alert(Alert.AlertType.ERROR, komunikat, ButtonType.OK);
        okienko.setTitle("Błąd");
        okienko.setHeaderText(null);
        okienko.showAndWait();
    }

    public static void pokazInformacje(String komunikat) {
        Alert okienko = new Alert(Alert.AlertType.INFORMATION, komunikat, ButtonType.OK);
        okienko.setTitle("Zakończone");
        okienko.setHeaderText(null);
        okienko.showAndWait();
    }

    public static boolean potwierdz(String komunikat) {
        Alert okienko = new Alert(Alert.AlertType.CONFIRMATION, komunikat, ButtonType.OK, ButtonType.CANCEL);
        okienko.setTitle("Potwierdź");
        okienko.setHeaderText(null);
        return okienko.showAndWait().filter(przycisk -> przycisk == ButtonType.OK).isPresent();
    }

    /** Otwiera "Zapisz jako..." dla pliku .txt. Pusty Optional = użytkownik nacisnął Anuluj. */
    public static Optional<Path> wybierzPlikTekstowy(Window wlasciciel, String proponowanaNazwa) {
        FileChooser wybieracz = new FileChooser();
        wybieracz.setTitle("Zapisz jako");
        wybieracz.setInitialFileName(proponowanaNazwa);
        wybieracz.getExtensionFilters().add(new FileChooser.ExtensionFilter("Pliki tekstowe (*.txt)", "*.txt"));
        File plik = wybieracz.showSaveDialog(wlasciciel);
        return Optional.ofNullable(plik).map(File::toPath);
    }

    /** "Zapisz jako..." + zapis tekstu + powiadomienie użytkownika. Używane przez każdy widok, który eksportuje raport. */
    public static void zapiszTekst(Window wlasciciel, SerwisEksportu eksport, String tekst, String proponowanaNazwa) {
        Optional<Path> plik = wybierzPlikTekstowy(wlasciciel, proponowanaNazwa);
        if (plik.isEmpty()) return;   // użytkownik nacisnął Anuluj
        try {
            eksport.zapiszDoPliku(tekst, plik.get());
            pokazInformacje("Zapisano w " + plik.get().getFileName());
        } catch (IOException blad) {
            pokazBlad("Nie udało się zapisać pliku: " + blad.getMessage());
        }
    }

    /**
     * Dodaje kolumnę tekstową do tabeli. Lambda mówi, CO pokazać:
     *   dodajKolumne(tabela, "Nazwa", Pracownik::nazwa);
     */
    public static <T> TableColumn<T, String> dodajKolumne(TableView<T> tabela, String tytul, Function<T, String> wartosc) {
        TableColumn<T, String> kolumna = new TableColumn<>(tytul);
        kolumna.setCellValueFactory(komorka -> new ReadOnlyStringWrapper(wartosc.apply(komorka.getValue())));
        tabela.getColumns().add(kolumna);
        return kolumna;
    }

    // ===================== dialogi =====================

    /** Okienko z OK / Anuluj, które używa styl.css. */
    public static Dialog<ButtonType> utworzDialog(Window wlasciciel, String tytul, String naglowek, Node zawartosc) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(wlasciciel);
        dialog.setTitle(tytul);
        dialog.setHeaderText(naglowek);
        dialog.getDialogPane().setContent(zawartosc);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStylesheets().addAll(wlasciciel.getScene().getStylesheets());
        return dialog;
    }

    /**
     * Sztuczka: jeśli backend powie "nie", POCHŁANIAMY kliknięcie OK -> dialog zostaje otwarty,
     * a użytkownik może poprawić błąd, żeby nie wpisywać wszystko od nowa.
     */
    public static void zostawOtwarteDopokiBlad(Dialog<ButtonType> dialog, AkcjaUzytkownika akcja) {
        Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(ActionEvent.ACTION, zdarzenie -> {
            if (!sprobuj(akcja)) {
                zdarzenie.consume();   // pokazano błąd -> zostaw dialog otwarty
            }
        });
    }

    // ===================== teksty na ekrany =====================

    public static int parsujLiczbe(String tekst, String nazwaPola) throws ValidationException {
        try {
            return Integer.parseInt(tekst == null ? "" : tekst.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(nazwaPola + " musi być liczbą całkowitą");
        }
    }

    public static String tekstPozycji(ServiceDesk biuro, List<IloscPozycji> pozycje) {
        if (pozycje.isEmpty()) {
            return "-";
        }
        return pozycje.stream()
                .map(q -> biuro.nazwaPozycji(q.pozycjaId()) + " x " + q.ilosc())
                .collect(Collectors.joining(", "));
    }

    public static String szczegolyZgloszenia(ServiceDesk biuro, ZgloszenieSerwisowe r) {
        return "Klient: " + r.getNazwaKlienta() + "\n"
                + "Adres: " + r.getAdres() + "\n"
                + "Telefon: " + (r.getTelefon().isEmpty() ? "-" : r.getTelefon()) + "\n"
                + "Sprzęt: " + r.getSprzet() + "\n"
                + "Pozycje: " + tekstPozycji(biuro, r.getPrzydzielonePozycje()) + "\n\n"
                + r.getOpis();
    }

    public static String szczegolyRaportu(ServiceDesk biuro, RaportSerwisowy raport) {
        return "Sporządzono: " + raport.dataRaportu() + "\n"
                + "Rezultat: " + raport.rezultat() + "\n"
                + "Czas pracy: " + raport.przepracowaneGodziny() + " h\n"
                + "Użyte pozycje: " + tekstPozycji(biuro, raport.uzytePozycje()) + "\n\n"
                + raport.wykonanePrace();
    }
}

