package com.bank.transaction.model;

public class TransactionRequest {
    private String fromAccountId;
    private String toAccountId;
    private String fromIfscCode;
    private String toIfscCode;
    private float amount;
    private String message;

    public String getFromAccountId() {
        return fromAccountId;
    }

    public void setFromAccountId(String fromAccountId) {
        this.fromAccountId = fromAccountId;
    }

    public String getToAccountId() {
        return toAccountId;
    }

    public void setToAccountId(String toAccountId) {
        this.toAccountId = toAccountId;
    }

    public String getFromIfscCode() {
        return fromIfscCode;
    }

    public void setFromIfscCode(String fromIfscCode) {
        this.fromIfscCode = fromIfscCode;
    }

    public String getToIfscCode() {
        return toIfscCode;
    }

    public void setToIfscCode(String toIfscCode) {
        this.toIfscCode = toIfscCode;
    }

    public float getAmount() {
        return amount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
