package com.bank.transaction.service;

import com.bank.transaction.entity.TransactionEntity;
import com.bank.transaction.model.TransactionRequest;
import com.bank.transaction.model.TransactionResponse;
import com.bank.transaction.repository.TransactionRepository;
import reactor.core.publisher.Mono;
import com.bank.account.model.AccountModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class TransactionService {

	private final TransactionRepository transactionRepository;
	private final WebClient webClient;

	@Value("${spring.dependencies.account.apiUrl}")
	private String accountServiceUrl;

	public TransactionService(TransactionRepository transactionRepository, WebClient.Builder webClientBuilder,
			@Value("${spring.dependencies.account.apiUrl}") String accountServiceUrl) {
		this.transactionRepository = transactionRepository;
		this.accountServiceUrl = accountServiceUrl;
		this.webClient = webClientBuilder.baseUrl(this.accountServiceUrl).build();
	}

	public TransactionResponse makeTransaction(TransactionRequest request) {

		TransactionEntity transaction = new TransactionEntity();
		transaction.setFromAccountId(request.getFromAccountId());
		transaction.setFromIfscCode(request.getFromIfscCode());
		transaction.setToAccountId(request.getToAccountId());
		transaction.setToIfscCode(request.getToIfscCode());
		transaction.setAmount(request.getAmount());
		transaction.setMessage(request.getMessage());

		try {
			AccountModel toAccount = webClient.get().uri("/{accountId}", request.getToAccountId()).retrieve()
					.onStatus(status -> status.is4xxClientError() || status.is5xxServerError(), clientResponse -> {
						// Log error or handle specific status if needed
						return Mono.error(new RuntimeException(
								"Account service returned error status: " + clientResponse.statusCode()));
					}).bodyToMono(AccountModel.class).block();

			if (toAccount == null) {
				transaction.setPaymentStatus("PAYMENT_FAILED");
				transaction.setFailedReason("To account not found");
			} else if (!toAccount.getIfscCode().equals(request.getToIfscCode())) {
				transaction.setPaymentStatus("PAYMENT_FAILED");
				transaction.setFailedReason("IFSC Code mismatch");
			} else if (!"OPEN".equalsIgnoreCase(toAccount.getAccountStatus())) {
				transaction.setPaymentStatus("PAYMENT_FAILED");
				transaction.setFailedReason("Account is not OPEN");
			} else if (Boolean.TRUE.equals(toAccount.getTransactionBlock())) {
				transaction.setPaymentStatus("PAYMENT_FAILED");
				transaction.setFailedReason("Transactions blocked on this account");
			} else {
				transaction.setPaymentStatus("PAYMENT_COMPLETED");
			}
		} catch (Exception e) {
			transaction.setPaymentStatus("PAYMENT_FAILED");
			transaction.setFailedReason("Error validating account: " + e.getMessage());
		}

		transactionRepository.save(transaction);

		return new TransactionResponse(transaction.getTransactionId(), transaction.getPaymentStatus(),
				transaction.getFailedReason());
	}
}
