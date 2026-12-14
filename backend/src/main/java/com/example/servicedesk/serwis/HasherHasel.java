package com.example.servicedesk.serwis;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Zamienia hasło w HASH.
 * Parametry zgodnie z zaleceniami OWASP Password Storage Cheat Sheet (PBKDF2-HMAC-SHA256, losowa sól).
 * Uwaga: OWASP zaleca obecnie znacznie więcej iteracji (rzędu 600 000) - zob. rejestr ryzyk (R8).
 *
 * Dlaczego nie zapisać po prostu hasła? Każdy, kto otworzy uzytkownicy.csv, by je przeczytał.
 * Dlaczego nie zwykły SHA-256?       Jest SZYBKI - komputer może wypróbować miliardy zgadnięć.
 * Dlatego używamy PBKDF2 (wbudowany w Javę, bez dodatkowych bibliotek):
 *   - SÓL: 16 losowych bajtów na konto -> dwaj użytkownicy z "123456" dostają różne skróty,
 *   - ITERACJE: skrót jest powtarzany 100 000 razy -> zgadywanie jest celowo wolne.
 *
 * Postać zapisana:  "sol:skrot"  (oba w Base64, więc bez ';', które mogłoby zepsuć nasz plik CSV).
 */
final class HasherHasel {
    private static final int ITERACJE = 100_000;
    private static final int DLUGOSC_KLUCZA = 256;
    private static final SecureRandom LOSOWY = new SecureRandom();

    private HasherHasel() { }   // klasa narzędziowa - bez obiektów

    static String zahaszuj(String haslo) {
        byte[] sol = new byte[16];
        LOSOWY.nextBytes(sol);
        return koduj(sol) + ":" + koduj(pbkdf2(haslo, sol));
    }

    static boolean pasuje(String haslo, String zapisane) {
        String[] czesci = zapisane.split(":");
        if (czesci.length != 2) {
            return false;   // uszkodzona linia w pliku -> nikt nie może się przez nią zalogować
        }
        byte[] sol;
        byte[] oczekiwane;
        try {
            sol = Base64.getDecoder().decode(czesci[0]);
            oczekiwane = Base64.getDecoder().decode(czesci[1]);
        } catch (IllegalArgumentException e) {
            return false;   // R4: niepoprawny Base64 to też uszkodzona linia, a nie awaria aplikacji
        }
        // isEqual porównuje ZAWSZE wszystkie bajty -> atakujący nie dowie się niczego z czasu odpowiedzi
        return MessageDigest.isEqual(oczekiwane, pbkdf2(haslo, sol));
    }

    private static byte[] pbkdf2(String haslo, byte[] sol) {
        try {
            PBEKeySpec specyfikacja = new PBEKeySpec(haslo.toCharArray(), sol, ITERACJE, DLUGOSC_KLUCZA);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specyfikacja).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 nie jest dostępne w tej wersji Javy", e);
        }
    }

    private static String koduj(byte[] bajty) {
        return Base64.getEncoder().encodeToString(bajty);
    }
}
