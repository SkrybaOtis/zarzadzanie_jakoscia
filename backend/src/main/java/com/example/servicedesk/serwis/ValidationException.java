package com.example.servicedesk.serwis;

/**
 * Rzucany, gdy użytkownik żąda czegoś, na co reguły biznesowe nie pozwalają.
 * Wyjątek sprawdzany (jak InsufficientFundsException):
 * kompilator zmusza interfejs do jego obsłużenia i pokazania komunikatu.
 */

public class ValidationException extends Exception {
    public ValidationException(String komunikat) {
        super(komunikat);
    }
}

