package com.bank.transaction.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "transaction")
public class TransactionEntity {

    private static final String PREFIX = "DFCL";

    @Transient
    private static long counter = 0L;

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Column(length = 20, unique = true, nullable = false)
    private String transactionId;

    @Column(length = 12, nullable = false)
    private String fromAccountId;

    @Column(length = 11, nullable = false)
    private String fromIfscCode;

    @Column(length = 12, nullable = false)
    private String toAccountId;

    @Column(length = 11, nullable = false)
    private String toIfscCode;

    @Column(nullable = false)
    private float amount;

    @Column(length = 50)
    private String message;

    @Column(length = 20)
    private String paymentStatus;

    @Column(length = 255)
    private String failedReason;

    public TransactionEntity() {
        this.transactionId = generateTransactionId();
    }

    private synchronized String generateTransactionId() {
        counter++;
        return PREFIX + String.format("%016d", counter);
    }

    // Getters and setters here

    public String getFromAccountId() {
        return fromAccountId;
    }

    public void setFromAccountId(String fromAccountId) {
        this.fromAccountId = fromAccountId;
    }

    public String getFromIfscCode() {
        return fromIfscCode;
    }

    public void setFromIfscCode(String fromIfscCode) {
        this.fromIfscCode = fromIfscCode;
    }

    public String getToAccountId() {
        return toAccountId;
    }

    public void setToAccountId(String toAccountId) {
        this.toAccountId = toAccountId;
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

    public Long getId() {
       return id;
    }

    public void setId(Long id) {
       this.id = id;
    }

    public String getTransactionId() {
       return transactionId;
    }

    public void setTransactionId(String transactionId) {
       this.transactionId = transactionId;
    }

    public String getPaymentStatus() {
       return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
       this.paymentStatus = paymentStatus;
    }

    public String getFailedReason() {
       return failedReason;
    }

    public void setFailedReason(String failedReason) {
       this.failedReason = failedReason;
    }
}
