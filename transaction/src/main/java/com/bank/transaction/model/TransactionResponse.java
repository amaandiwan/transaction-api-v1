package com.bank.transaction.model;

public class TransactionResponse {
    private String transactionId;
    private String paymentStatus;
    private String failedReason;

    public TransactionResponse(String transactionId, String paymentStatus, String failedReason) {
        this.transactionId = transactionId;
        this.paymentStatus = paymentStatus;
        this.failedReason = failedReason;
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
