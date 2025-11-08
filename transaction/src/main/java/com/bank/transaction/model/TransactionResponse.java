package com.bank.transaction.model;

import java.time.LocalDateTime;

public class TransactionResponse {
	private String transactionId;
	private String fromAccountId;
	private String fromIfscCode;
	private String toAccountId;
	private String toIfscCode;
	private float amount;
	private String message;
	private String paymentStatus;
	private String transactionType;
	private LocalDateTime initiatedTimestamp;
	private LocalDateTime lastUpdatedTimestamp;
	private String failedReason;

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

	public String getFailedReason() {
		return failedReason;
	}

	public void setFailedReason(String failedReason) {
		this.failedReason = failedReason;
	}

}
