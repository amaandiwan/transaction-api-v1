package com.bank.transaction.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "transaction")
public class TransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id")
    private Long id;

    @Column(name = "transaction_id", length = 20, unique = true, nullable = false)
    private String transactionId;

    @Column(name = "from_account_id", length = 12, nullable = false)
    private String fromAccountId;

    @Column(name = "from_ifsc_code", length = 11, nullable = false)
    private String fromIfscCode;

    @Column(name = "to_account_id", length = 12, nullable = false)
    private String toAccountId;

    @Column(name = "to_ifsc_code", length = 11, nullable = false)
    private String toIfscCode;

    @Column(name = "amount", nullable = false)
    private float amount;

    @Column(name = "message", length = 50)
    private String message;

    @Column(name = "payment_status", length = 20)
    private String paymentStatus;

    @Column(name = "failed_reason", length = 255)
    private String failedReason;

    @Column(name = "transaction_type", length = 10, nullable = false)
    private String transactionType;

    @CreationTimestamp
    @Column(name = "initiated_timestamp", nullable = false, updatable = false)
    private LocalDateTime initiatedTimestamp;

    @UpdateTimestamp
    @Column(name = "last_updated_timestamp", nullable = false)
    private LocalDateTime lastUpdatedTimestamp;

    public TransactionEntity() {
        // Default constructor
    }

    // Getters and setters...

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

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public LocalDateTime getInitiatedTimestamp() {
        return initiatedTimestamp;
    }

    public void setInitiatedTimestamp(LocalDateTime initiatedTimestamp) {
        this.initiatedTimestamp = initiatedTimestamp;
    }

    public LocalDateTime getLastUpdatedTimestamp() {
        return lastUpdatedTimestamp;
    }

    public void setLastUpdatedTimestamp(LocalDateTime lastUpdatedTimestamp) {
        this.lastUpdatedTimestamp = lastUpdatedTimestamp;
    }

    // Optional: Override equals and hashCode

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TransactionEntity)) return false;
        TransactionEntity that = (TransactionEntity) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(transactionId, that.transactionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, transactionId);
    }

    // Optional: Override toString

    @Override
    public String toString() {
        return "TransactionEntity{" +
                "id=" + id +
                ", transactionId='" + transactionId + '\'' +
                ", fromAccountId='" + fromAccountId + '\'' +
                ", fromIfscCode='" + fromIfscCode + '\'' +
                ", toAccountId='" + toAccountId + '\'' +
                ", toIfscCode='" + toIfscCode + '\'' +
                ", amount=" + amount +
                ", message='" + message + '\'' +
                ", paymentStatus='" + paymentStatus + '\'' +
                ", failedReason='" + failedReason + '\'' +
                ", transactionType='" + transactionType + '\'' +
                ", initiatedTimestamp=" + initiatedTimestamp +
                ", lastUpdatedTimestamp=" + lastUpdatedTimestamp +
                '}';
    }
}
