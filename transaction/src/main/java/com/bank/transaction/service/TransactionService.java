package com.bank.transaction.service;

import com.bank.common_domain.model.AccountModel;
import com.bank.common_domain.entity.TransactionEntity;
import com.bank.common_domain.model.TransactionListResponse;
import com.bank.common_domain.model.TransactionRequest;
import com.bank.common_domain.model.TransactionResponse;
import com.bank.common_repository.repository.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Service
public class TransactionService {

	private static final Logger logger = LoggerFactory.getLogger(TransactionService.class);

	private final TransactionRepository transactionRepository;
	private final WebClient webClient;

	public TransactionService(TransactionRepository transactionRepository, WebClient.Builder webClientBuilder,
			@Value("${spring.dependencies.account.apiUrl}") String accountServiceUrl) {
		this.transactionRepository = transactionRepository;
		this.webClient = webClientBuilder.baseUrl(accountServiceUrl).build();
	}

	public TransactionResponse makeTransaction(TransactionRequest request) {
		logger.info("Received transaction request fromAccountId={} toAccountId={} amount={}",
				request.getFromAccountId(), request.getToAccountId(), request.getAmount());
		var now = LocalDateTime.now();
		var debitTransaction = new TransactionEntity();
		debitTransaction.setFromAccountId(request.getFromAccountId());
		debitTransaction.setFromIfscCode(request.getFromIfscCode());
		debitTransaction.setToAccountId(request.getToAccountId());
		debitTransaction.setToIfscCode(request.getToIfscCode());
		debitTransaction.setAmount(request.getAmount());
		debitTransaction.setMessage(request.getMessage());
		debitTransaction.setTransactionType("DEBIT");
		debitTransaction.setInitiatedTimestamp(now);

		var toAccount = fetchAccount(request.getToAccountId());
		var fromAccount = fetchAccount(request.getFromAccountId());

		if (toAccount == null) {
			logger.error("To account not found: {}", request.getToAccountId());
		}
		if (fromAccount == null) {
			logger.error("From account not found: {}", request.getFromAccountId());
		}

		var validationError = validateAccounts(toAccount, fromAccount, request);
		if (validationError != null) {
			logger.error("Validation failed: {}", validationError);
			debitTransaction.setPaymentStatus("PAYMENT_FAILED");
			debitTransaction.setFailedReason(validationError);
			debitTransaction.setLastUpdatedTimestamp(LocalDateTime.now());
			createTransaction(debitTransaction);
			return buildTransactionResponse(debitTransaction);
		}

		if (fromAccount.getBalance() < request.getAmount()) {
			String failReason = "Insufficient balance in From Account";
			logger.error(failReason + " for account: {}", request.getFromAccountId());
			debitTransaction.setPaymentStatus("PAYMENT_FAILED");
			debitTransaction.setFailedReason(failReason);
			debitTransaction.setLastUpdatedTimestamp(LocalDateTime.now());
			createTransaction(debitTransaction);
			return buildTransactionResponse(debitTransaction);
		}

		// Update balances
		float newFromBalance = fromAccount.getBalance() - request.getAmount();
		float newToBalance = toAccount.getBalance() + request.getAmount();

		updateAccountBalance(fromAccount.getAccountId(), newFromBalance);
		updateAccountBalance(toAccount.getAccountId(), newToBalance);
		logger.info("Updated balances - fromAccountId: {}, newBalance: {}, toAccountId: {}, newBalance: {}",
				fromAccount.getAccountId(), newFromBalance, toAccount.getAccountId(), newToBalance);

		debitTransaction.setPaymentStatus("PAYMENT_COMPLETED");
		debitTransaction.setLastUpdatedTimestamp(LocalDateTime.now());
		createTransaction(debitTransaction);
		logger.info("Saved debit transaction with id: {}", debitTransaction.getTransactionId());

		var creditTransaction = createCreditTransaction(debitTransaction);
		creditTransaction.setInitiatedTimestamp(now);
		creditTransaction.setLastUpdatedTimestamp(LocalDateTime.now());
		createTransaction(creditTransaction);
		logger.info("Saved credit transaction with id: {}", creditTransaction.getTransactionId());

		return buildTransactionResponse(debitTransaction);
	}

	private TransactionResponse buildTransactionResponse(TransactionEntity entity) {
		TransactionResponse response = new TransactionResponse();
		response.setTransactionId(entity.getTransactionId());
		response.setFromAccountId(entity.getFromAccountId());
		response.setFromIfscCode(entity.getFromIfscCode());
		response.setToAccountId(entity.getToAccountId());
		response.setToIfscCode(entity.getToIfscCode());
		response.setAmount(entity.getAmount());
		response.setMessage(entity.getMessage());
		response.setPaymentStatus(entity.getPaymentStatus());
		response.setTransactionType(entity.getTransactionType());
		response.setInitiatedTimestamp(entity.getInitiatedTimestamp());
		response.setLastUpdatedTimestamp(entity.getLastUpdatedTimestamp());
		response.setFailedReason(entity.getFailedReason());
		return response;
	}

	private AccountModel fetchAccount(String accountId) {
		logger.info("Fetching account details for accountId: {}", accountId);
		try {
			return webClient.get().uri("/{accountId}", accountId).retrieve()
					.onStatus(status -> status.is4xxClientError() || status.is5xxServerError(), cr -> {
						logger.error("Account service error: status code {}", cr.statusCode());
						return Mono.error(new RuntimeException("Account service error: " + cr.statusCode()));
					}).bodyToMono(AccountModel.class).block();
		} catch (Exception e) {
			logger.error("Exception fetching account details for accountId: {}", accountId, e);
			return null;
		}
	}

	private void updateAccountBalance(String accountId, float newBalance) {
		logger.info("Updating balance for accountId: {} with new balance: {}", accountId, newBalance);
		try {
			webClient.put().uri("/{accountId}", accountId).contentType(MediaType.APPLICATION_JSON)
					.bodyValue(Map.of("balance", newBalance)).retrieve().bodyToMono(Void.class).block();
		} catch (Exception e) {
			logger.error("Exception updating balance for accountId: {}", accountId, e);
		}
	}

	private String validateAccounts(AccountModel toAccount, AccountModel fromAccount, TransactionRequest request) {
		if (toAccount == null)
			return "To account not found";
		if (fromAccount == null)
			return "From account not found";
		if (!toAccount.getIfscCode().equals(request.getToIfscCode()))
			return "To IFSC Code mismatch";
		if (!fromAccount.getIfscCode().equals(request.getFromIfscCode()))
			return "From IFSC Code mismatch";
		if (!"OPEN".equalsIgnoreCase(toAccount.getAccountStatus()))
			return "To Account is not OPEN";
		if (!"OPEN".equalsIgnoreCase(fromAccount.getAccountStatus()))
			return "From Account is not OPEN";
		if (Boolean.TRUE.equals(toAccount.getTransactionBlock()))
			return "Transactions blocked on To Account";
		if (Boolean.TRUE.equals(fromAccount.getTransactionBlock()))
			return "Transactions blocked on From Account";
		return null;
	}

	private TransactionEntity createCreditTransaction(TransactionEntity debitTransaction) {
		var creditTransaction = new TransactionEntity();
		creditTransaction.setFromAccountId(debitTransaction.getToAccountId());
		creditTransaction.setFromIfscCode(debitTransaction.getToIfscCode());
		creditTransaction.setToAccountId(debitTransaction.getFromAccountId());
		creditTransaction.setToIfscCode(debitTransaction.getFromIfscCode());
		creditTransaction.setAmount(debitTransaction.getAmount());
		creditTransaction.setMessage("Credit for " + debitTransaction.getTransactionId());
		creditTransaction.setTransactionType("CREDIT");
		creditTransaction.setPaymentStatus("PAYMENT_COMPLETED");
		return creditTransaction;
	}

	public TransactionResponse getTransactionById(String transactionId) {
		logger.info("Fetching transaction by ID: {}", transactionId);
		TransactionEntity entity = transactionRepository.findByTransactionId(transactionId).orElseThrow(() -> {
			logger.error("Transaction not found with ID: {}", transactionId);
			return new EntityNotFoundException("Transaction not found with ID: " + transactionId);
		});
		return buildTransactionResponse(entity);
	}

	public TransactionListResponse getTransactionsByAccountIdAndDateRange(String accountId, Date fromDate,
			Date tillDate) {
		logger.info("Fetching transactions with accountId={} fromDate={} tillDate={}", accountId, fromDate, tillDate);

		String effectiveAccountId = accountId;
		if (accountId != null && accountId.matches("\\d+")) {
			if (accountId.length() < 12) {
				effectiveAccountId = String.format("%012d", Long.parseLong(accountId));
				logger.info("Converted accountId to padded format: '{}'", effectiveAccountId);
			}
		}

		try {
			LocalDateTime fromTimestamp = fromDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
			LocalDateTime toTimestamp = tillDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();

			logger.info("Converted timestamps to fromTimestamp={} toTimestamp={}", fromTimestamp, toTimestamp);

			List<TransactionEntity> entities = transactionRepository
					.findByFromAccountIdAndInitiatedTimestampBetween(effectiveAccountId, fromTimestamp, toTimestamp);

			logger.info("Fetched {} transactions for accountId={} in given date range", entities.size(),
					effectiveAccountId);

			List<TransactionResponse> dtos = entities.stream().map(entity -> {
				TransactionResponse dto = new TransactionResponse();
				dto.setTransactionId(entity.getTransactionId());
				dto.setFromAccountId(entity.getFromAccountId());
				dto.setFromIfscCode(entity.getFromIfscCode());
				dto.setToAccountId(entity.getToAccountId());
				dto.setToIfscCode(entity.getToIfscCode());
				dto.setAmount(entity.getAmount());
				dto.setMessage(entity.getMessage());
				dto.setPaymentStatus(entity.getPaymentStatus());
				dto.setTransactionType(entity.getTransactionType());
				dto.setInitiatedTimestamp(entity.getInitiatedTimestamp());
				dto.setLastUpdatedTimestamp(entity.getLastUpdatedTimestamp());
				dto.setFailedReason(entity.getFailedReason());
				return dto;
			}).toList();

			int totalCount = dtos.size();
			logger.info("Returning {} transactions in response DTO for fromAccountId='{}'", totalCount,
					effectiveAccountId);

			TransactionListResponse response = new TransactionListResponse();
			response.setTransactions(dtos);
			response.setTotalCount(totalCount);
			return response;

		} catch (Exception ex) {
			logger.error("Exception while fetching transactions for accountId='{}' in date range: {}",
					effectiveAccountId, ex.getMessage(), ex);
			TransactionListResponse response = new TransactionListResponse();
			response.setTransactions(List.of());
			response.setTotalCount(0);
			return response;
		}
	}

	public TransactionListResponse getTransactionsByAccountId(String accountId) {
		logger.info("Received request to fetch transactions for fromAccountId='{}'", accountId);

		String effectiveAccountId = accountId;
		if (accountId != null && accountId.matches("\\d+")) {
			if (accountId.length() < 12) {
				effectiveAccountId = String.format("%012d", Long.parseLong(accountId));
				logger.info("Converted accountId to padded format: '{}'", effectiveAccountId);
			}
		}

		try {
			List<TransactionEntity> entities = transactionRepository.findByFromAccountId(effectiveAccountId);
			logger.info("Query returned {} transactions for fromAccountId='{}'", entities.size(), effectiveAccountId);

			if (entities.isEmpty()) {
				logger.warn("No transactions found in database for fromAccountId='{}'", effectiveAccountId);
			} else {
				entities.forEach(e -> logger.debug("Transaction found: id={}, transactionId={}, amount={}", e.getId(),
						e.getTransactionId(), e.getAmount()));
			}

			List<TransactionResponse> dtos = entities.stream().map(entity -> {
				TransactionResponse dto = new TransactionResponse();
				dto.setTransactionId(entity.getTransactionId());
				dto.setFromAccountId(entity.getFromAccountId());
				dto.setFromIfscCode(entity.getFromIfscCode());
				dto.setToAccountId(entity.getToAccountId());
				dto.setToIfscCode(entity.getToIfscCode());
				dto.setAmount(entity.getAmount());
				dto.setMessage(entity.getMessage());
				dto.setPaymentStatus(entity.getPaymentStatus());
				dto.setTransactionType(entity.getTransactionType());
				dto.setInitiatedTimestamp(entity.getInitiatedTimestamp());
				dto.setLastUpdatedTimestamp(entity.getLastUpdatedTimestamp());
				dto.setFailedReason(entity.getFailedReason());
				return dto;
			}).toList();

			int totalCount = dtos.size();
			logger.info("Returning {} transactions in response DTO for fromAccountId='{}'", totalCount,
					effectiveAccountId);

			TransactionListResponse response = new TransactionListResponse();
			response.setTransactions(dtos);
			response.setTotalCount(totalCount); // set count field
			return response;
		} catch (Exception ex) {
			logger.error("Exception while fetching transactions for fromAccountId='{}': {}", effectiveAccountId,
					ex.getMessage(), ex);
			TransactionListResponse response = new TransactionListResponse();
			response.setTransactions(List.of());
			response.setTotalCount(0);
			return response;
		}
	}

	public TransactionListResponse getTransactionsByAccountIdForSingleDate(String accountId, Date date) {
		logger.info("Fetching transactions for accountId={} on single date={}", accountId, date);

		String effectiveAccountId = accountId;
		if (accountId != null && accountId.matches("\\d+")) {
			if (accountId.length() < 12) {
				effectiveAccountId = String.format("%012d", Long.parseLong(accountId));
				logger.info("Converted accountId to padded format: '{}'", effectiveAccountId);
			}
		}

		LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
		LocalDateTime startOfDay = localDate.atStartOfDay();
		LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);

		logger.info("Query transactions from {} to {}", startOfDay, endOfDay);

		List<TransactionEntity> entities = transactionRepository
				.findByFromAccountIdAndInitiatedTimestampBetween(effectiveAccountId, startOfDay, endOfDay);

		logger.info("Found {} transactions for accountId={} on date={}", entities.size(), effectiveAccountId, date);

		List<TransactionResponse> dtos = entities.stream().map(entity -> {
			TransactionResponse dto = new TransactionResponse();
			dto.setTransactionId(entity.getTransactionId());
			dto.setFromAccountId(entity.getFromAccountId());
			dto.setFromIfscCode(entity.getFromIfscCode());
			dto.setToAccountId(entity.getToAccountId());
			dto.setToIfscCode(entity.getToIfscCode());
			dto.setAmount(entity.getAmount());
			dto.setMessage(entity.getMessage());
			dto.setPaymentStatus(entity.getPaymentStatus());
			dto.setTransactionType(entity.getTransactionType());
			dto.setInitiatedTimestamp(entity.getInitiatedTimestamp());
			dto.setLastUpdatedTimestamp(entity.getLastUpdatedTimestamp());
			dto.setFailedReason(entity.getFailedReason());
			return dto;
		}).toList();

		TransactionListResponse response = new TransactionListResponse();
		response.setTransactions(dtos);
		response.setTotalCount(dtos.size());

		return response;
	}

	public TransactionEntity createTransaction(TransactionEntity transaction) {
		Long maxNumeric = transactionRepository.findMaxTransactionNumericPart();
		Long nextId = (maxNumeric == null ? 0L : maxNumeric) + 1;
		String transactionId = "DFCL" + String.format("%016d", nextId);
		transaction.setTransactionId(transactionId);
		logger.info("Creating transaction with transactionId: {}", transactionId);
		return transactionRepository.save(transaction);
	}
}
