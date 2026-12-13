package com.depottextile.caisse.api;

public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final int NOT_FOUND = 404;
    private static final int NO_ANSWER = 0;

    private final int status;

    public ApiException(String messageForTheCashier) {
        this(NO_ANSWER, messageForTheCashier);
    }

    public ApiException(int status, String messageForTheCashier) {
        super(messageForTheCashier);
        this.status = status;
    }

    public boolean isNoAnswer() {
        return status == NO_ANSWER;
    }

    public boolean isNotFound() {
        return status == NOT_FOUND;
    }
}
