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
import org.springframework.web.reactive.function.client.WebClientResponseException;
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
        var transaction = new TransactionEntity();
        
        try {
            transaction.setFromAccountId(request.getFromAccountId());
            transaction.setFromIfscCode(request.getFromIfscCode());
            transaction.setToAccountId(request.getToAccountId());
            transaction.setToIfscCode(request.getToIfscCode());
            transaction.setAmount(request.getAmount());
            transaction.setMessage(request.getMessage());
            transaction.setInitiatedTimestamp(now);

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
                transaction.setPaymentStatus("PAYMENT_FAILED");
                transaction.setFailedReason(validationError);
                transaction.setLastUpdatedTimestamp(LocalDateTime.now());
                createTransaction(transaction);
                return buildTransactionResponse(transaction, null);
            }

            if (fromAccount.getBalance() < request.getAmount()) {
                String failReason = "Insufficient balance in From Account";
                logger.error(failReason + " for account: {}", request.getFromAccountId());
                transaction.setPaymentStatus("PAYMENT_FAILED");
                transaction.setFailedReason(failReason);
                transaction.setLastUpdatedTimestamp(LocalDateTime.now());
                createTransaction(transaction);
                return buildTransactionResponse(transaction, null);
            }

            // Update balances
            float newFromBalance = fromAccount.getBalance() - request.getAmount();
            float newToBalance = toAccount.getBalance() + request.getAmount();

            updateAccountBalance(fromAccount.getAccountId(), newFromBalance);
            updateAccountBalance(toAccount.getAccountId(), newToBalance);
            logger.info("Updated balances - fromAccountId: {}, newBalance: {}, toAccountId: {}, newBalance: {}",
                    fromAccount.getAccountId(), newFromBalance, toAccount.getAccountId(), newToBalance);

            transaction.setPaymentStatus("PAYMENT_COMPLETED");
            transaction.setLastUpdatedTimestamp(LocalDateTime.now());
            createTransaction(transaction);
            logger.info("Saved transaction with id: {}", transaction.getTransactionId());

            return buildTransactionResponse(transaction, null);
            
        } catch (Exception e) {
            logger.error("Unexpected error during transaction processing: {}", e.getMessage(), e);
            transaction.setPaymentStatus("PAYMENT_FAILED");
            transaction.setFailedReason("System error: " + e.getMessage());
            transaction.setLastUpdatedTimestamp(LocalDateTime.now());
            try {
                createTransaction(transaction);
            } catch (Exception saveEx) {
                logger.error("Failed to save failed transaction: {}", saveEx.getMessage(), saveEx);
            }
            return buildTransactionResponse(transaction, null);
        }
    }

    private TransactionResponse buildTransactionResponse(TransactionEntity entity, String queriedAccountId) {
        TransactionResponse response = new TransactionResponse();
        response.setTransactionId(entity.getTransactionId());
        response.setFromAccountId(entity.getFromAccountId());
        response.setFromIfscCode(entity.getFromIfscCode());
        response.setToAccountId(entity.getToAccountId());
        response.setToIfscCode(entity.getToIfscCode());
        response.setAmount(entity.getAmount());
        response.setMessage(entity.getMessage());
        response.setPaymentStatus(entity.getPaymentStatus());
        response.setInitiatedTimestamp(entity.getInitiatedTimestamp());
        response.setLastUpdatedTimestamp(entity.getLastUpdatedTimestamp());
        response.setFailedReason(entity.getFailedReason());
        
        // Determine transaction direction if queriedAccountId is provided
        if (queriedAccountId != null) {
            String direction = determineTransactionDirection(entity, queriedAccountId);
            response.setTransactionDirection(direction);
        }
        
        return response;
    }
    
    /**
     * Determines if the transaction is a DEBIT or CREDIT for the queried account
     */
    private String determineTransactionDirection(TransactionEntity entity, String queriedAccountId) {
        // Normalize both for comparison
        String normalizedQueried = normalizeAccountId(queriedAccountId);
        String normalizedFrom = normalizeAccountId(entity.getFromAccountId());
        String normalizedTo = normalizeAccountId(entity.getToAccountId());
        
        if (normalizedQueried.equals(normalizedFrom)) {
            return "DEBIT"; // Money going out
        } else if (normalizedQueried.equals(normalizedTo)) {
            return "CREDIT"; // Money coming in
        } else {
            return "UNKNOWN"; // Should not happen if query is correct
        }
    }
    
    /**
     * Normalizes account ID by removing leading zeros
     */
    private String normalizeAccountId(String accountId) {
        if (accountId == null || accountId.isEmpty()) {
            return "0";
        }
        String normalized = accountId.replaceFirst("^0+", "");
        return normalized.isEmpty() ? "0" : normalized;
    }

    private AccountModel fetchAccount(String accountId) {
        logger.info("Fetching account details for accountId: {}", accountId);
        try {
            AccountModel account = webClient.get()
                    .uri("/{accountId}", accountId)
                    .retrieve()
                    .onStatus(status -> status.is4xxClientError(), 
                        cr -> cr.bodyToMono(String.class).flatMap(errorBody -> {
                            logger.error("Client error fetching account {}: {} - {}", 
                                accountId, cr.statusCode(), errorBody);
                            return Mono.error(new RuntimeException(
                                "Account not found or client error: " + cr.statusCode()));
                        }))
                    .onStatus(status -> status.is5xxServerError(), 
                        cr -> cr.bodyToMono(String.class).flatMap(errorBody -> {
                            logger.error("Server error fetching account {}: {} - {}", 
                                accountId, cr.statusCode(), errorBody);
                            return Mono.error(new RuntimeException(
                                "Account service error: " + cr.statusCode()));
                        }))
                    .bodyToMono(AccountModel.class)
                    .block();
            
            logger.info("Successfully fetched account details for accountId: {}", accountId);
            return account;
            
        } catch (WebClientResponseException e) {
            logger.error("WebClient error fetching account {}: {} - {}", 
                accountId, e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            logger.error("Unexpected error fetching account details for accountId: {}", accountId, e);
            return null;
        }
    }

    private void updateAccountBalance(String accountId, float newBalance) {
        logger.info("Updating balance for accountId: {} with new balance: {}", accountId, newBalance);
        try {
            webClient.put()
                    .uri("/{accountId}", accountId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("balance", newBalance))
                    .retrieve()
                    .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(), 
                        cr -> cr.bodyToMono(String.class).flatMap(errorBody -> {
                            logger.error("Error updating balance for account {}: {} - {}", 
                                accountId, cr.statusCode(), errorBody);
                            return Mono.error(new RuntimeException(
                                "Failed to update account balance: " + cr.statusCode()));
                        }))
                    .bodyToMono(Void.class)
                    .block();
            
            logger.info("Successfully updated balance for accountId: {}", accountId);
            
        } catch (WebClientResponseException e) {
            logger.error("WebClient error updating balance for account {}: {} - {}", 
                accountId, e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException("Failed to update account balance", e);
        } catch (Exception e) {
            logger.error("Unexpected error updating balance for accountId: {}", accountId, e);
            throw new RuntimeException("Failed to update account balance", e);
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

    public TransactionResponse getTransactionById(String transactionId) {
        logger.info("Fetching transaction by ID: {}", transactionId);
        
        if (transactionId == null || transactionId.trim().isEmpty()) {
            logger.error("Transaction ID is null or empty");
            throw new IllegalArgumentException("Transaction ID cannot be null or empty");
        }
        
        try {
            TransactionEntity entity = transactionRepository.findByTransactionId(transactionId)
                    .orElseThrow(() -> {
                        logger.error("Transaction not found with ID: {}", transactionId);
                        return new EntityNotFoundException("Transaction not found with ID: " + transactionId);
                    });
            
            logger.info("Successfully fetched transaction with ID: {}", transactionId);
            return buildTransactionResponse(entity, null);
            
        } catch (EntityNotFoundException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Unexpected error fetching transaction by ID {}: {}", transactionId, e.getMessage(), e);
            throw new RuntimeException("Error fetching transaction: " + e.getMessage(), e);
        }
    }

    public TransactionListResponse getTransactionsByAccountId(String accountId) {
        logger.info("Received request to fetch transactions for accountId='{}'", accountId);

        if (accountId == null || accountId.trim().isEmpty()) {
            logger.error("Account ID is null or empty");
            throw new IllegalArgumentException("Account ID cannot be null or empty");
        }

        try {
            // Normalize: remove leading zeros
            String normalizedAccountId = normalizeAccountId(accountId);
            
            // Create padded version
            String paddedAccountId = String.format("%012d", Long.parseLong(normalizedAccountId));
            
            logger.info("Searching transactions with unpaddedId='{}' OR paddedId='{}'", 
                normalizedAccountId, paddedAccountId);

            // Search using BOTH formats and BOTH fromAccountId and toAccountId
            List<TransactionEntity> entities = transactionRepository.findByAccountIdFlexible(
                    normalizedAccountId, paddedAccountId);
            
            logger.info("Query returned {} transactions for accountId '{}'", entities.size(), accountId);

            if (entities.isEmpty()) {
                logger.info("No transactions found for accountId='{}'", accountId);
            }

            // Build response with transaction direction
            List<TransactionResponse> dtos = entities.stream()
                    .map(entity -> buildTransactionResponse(entity, normalizedAccountId))
                    .toList();

            TransactionListResponse response = new TransactionListResponse();
            response.setTransactions(dtos);
            response.setTotalCount(dtos.size());
            
            logger.info("Successfully returning {} transactions for accountId '{}'", dtos.size(), accountId);
            return response;
            
        } catch (NumberFormatException e) {
            logger.error("Invalid account ID format: {}", accountId, e);
            throw new IllegalArgumentException("Invalid account ID format: " + accountId, e);
        } catch (Exception ex) {
            logger.error("Exception while fetching transactions for accountId='{}': {}", 
                    accountId, ex.getMessage(), ex);
            throw new RuntimeException("Error fetching transactions for account: " + ex.getMessage(), ex);
        }
    }

    public TransactionListResponse getTransactionsByAccountIdAndDateRange(
            String accountId, Date fromDate, Date tillDate) {
        
        logger.info("Fetching transactions with accountId={} fromDate={} tillDate={}", 
                accountId, fromDate, tillDate);

        if (accountId == null || accountId.trim().isEmpty()) {
            logger.error("Account ID is null or empty");
            throw new IllegalArgumentException("Account ID cannot be null or empty");
        }
        
        if (fromDate == null || tillDate == null) {
            logger.error("Date range is invalid: fromDate={}, tillDate={}", fromDate, tillDate);
            throw new IllegalArgumentException("From date and till date cannot be null");
        }
        
        if (fromDate.after(tillDate)) {
            logger.error("From date {} is after till date {}", fromDate, tillDate);
            throw new IllegalArgumentException("From date cannot be after till date");
        }

        try {
            // Normalize: remove leading zeros
            String normalizedAccountId = normalizeAccountId(accountId);
            String paddedAccountId = String.format("%012d", Long.parseLong(normalizedAccountId));

            // Correct FULL days for range: from start of fromDate to end of tillDate
            LocalDate fromLocal = fromDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            LocalDate tillLocal = tillDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            LocalDateTime fromTimestamp = fromLocal.atStartOfDay();
            LocalDateTime toTimestamp = tillLocal.atTime(23, 59, 59, 999_999_999); // end of day

            logger.info("Searching with unpaddedId='{}' OR paddedId='{}' from {} to {}", 
                    normalizedAccountId, paddedAccountId, fromTimestamp, toTimestamp);

            List<TransactionEntity> entities = transactionRepository
                    .findByAccountIdFlexibleAndTimestampBetween(
                            normalizedAccountId, paddedAccountId, fromTimestamp, toTimestamp);

            logger.info("Fetched {} transactions for accountId '{}' in date range", entities.size(), accountId);

            List<TransactionResponse> dtos = entities.stream()
                    .map(entity -> buildTransactionResponse(entity, normalizedAccountId))
                    .toList();

            TransactionListResponse response = new TransactionListResponse();
            response.setTransactions(dtos);
            response.setTotalCount(dtos.size());
            return response;

        } catch (NumberFormatException e) {
            logger.error("Invalid account ID format: {}", accountId, e);
            throw new IllegalArgumentException("Invalid account ID format: " + accountId, e);
        } catch (Exception ex) {
            logger.error("Exception while fetching transactions for accountId='{}': {}", 
                    accountId, ex.getMessage(), ex);
            throw new RuntimeException("Error fetching transactions: " + ex.getMessage(), ex);
        }
    }


    public TransactionListResponse getTransactionsByAccountIdForSingleDate(String accountId, Date date) {
        logger.info("Fetching transactions for accountId={} on single date={}", accountId, date);

        if (accountId == null || accountId.trim().isEmpty()) {
            logger.error("Account ID is null or empty");
            throw new IllegalArgumentException("Account ID cannot be null or empty");
        }
        
        if (date == null) {
            logger.error("Date is null");
            throw new IllegalArgumentException("Date cannot be null");
        }

        try {
            // Normalize: remove leading zeros
            String normalizedAccountId = normalizeAccountId(accountId);
            
            // Create padded version
            String paddedAccountId = String.format("%012d", Long.parseLong(normalizedAccountId));

            LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            LocalDateTime startOfDay = localDate.atStartOfDay();
            LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);

            logger.info("Query transactions from {} to {} with unpaddedId='{}' OR paddedId='{}'", 
                    startOfDay, endOfDay, normalizedAccountId, paddedAccountId);

            List<TransactionEntity> entities = transactionRepository
                    .findByAccountIdFlexibleAndTimestampBetween(
                            normalizedAccountId, paddedAccountId, startOfDay, endOfDay);

            logger.info("Found {} transactions for accountId '{}' on date {}", entities.size(), accountId, date);

            List<TransactionResponse> dtos = entities.stream()
                    .map(entity -> buildTransactionResponse(entity, normalizedAccountId))
                    .toList();

            TransactionListResponse response = new TransactionListResponse();
            response.setTransactions(dtos);
            response.setTotalCount(dtos.size());
            return response;
            
        } catch (NumberFormatException e) {
            logger.error("Invalid account ID format: {}", accountId, e);
            throw new IllegalArgumentException("Invalid account ID format: " + accountId, e);
        } catch (Exception ex) {
            logger.error("Exception while fetching transactions for accountId='{}': {}", 
                    accountId, ex.getMessage(), ex);
            throw new RuntimeException("Error fetching transactions: " + ex.getMessage(), ex);
        }
    }

    public TransactionEntity createTransaction(TransactionEntity transaction) {
        try {
            Long maxNumeric = transactionRepository.findMaxTransactionNumericPart();
            Long nextId = (maxNumeric == null ? 0L : maxNumeric) + 1;
            String transactionId = "DFCL" + String.format("%016d", nextId);
            transaction.setTransactionId(transactionId);
            logger.info("Creating transaction with transactionId: {}", transactionId);
            
            TransactionEntity saved = transactionRepository.save(transaction);
            logger.info("Successfully saved transaction with ID: {}", transactionId);
            return saved;
            
        } catch (Exception e) {
            logger.error("Error creating transaction: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create transaction: " + e.getMessage(), e);
        }
    }
}
