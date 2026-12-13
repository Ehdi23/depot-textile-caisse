package com.depottextile.caisse.api;

public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ApiException(String messageForTheCashier) {
        super(messageForTheCashier);
    }
}
