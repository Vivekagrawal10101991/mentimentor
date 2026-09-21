package com.mentormarketplace.payment.cashfree;

public class CashfreeApiException extends RuntimeException {

    private final int statusCode;

    public CashfreeApiException(String message) {
        this(message, 0);
    }

    public CashfreeApiException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public CashfreeApiException(String message, Throwable cause) {
        super(message, cause);
        this.statusCode = 0;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
