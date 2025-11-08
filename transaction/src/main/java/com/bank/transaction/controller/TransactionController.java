package com.bank.transaction.controller;

import com.bank.common_domain.model.TransactionListResponse;
import com.bank.common_domain.model.TransactionRequest;
import com.bank.common_domain.model.TransactionResponse;
import com.bank.transaction.service.TransactionService;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/bank/transaction")
public class TransactionController {

    private static final Logger logger = LoggerFactory.getLogger(TransactionController.class);
    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<?> createTransaction(@RequestBody TransactionRequest request) {
        logger.info("POST /bank/transaction - Creating new transaction");
        try {
            if (request == null) {
                return ResponseEntity.badRequest().body(createErrorResponse("Request body cannot be null"));
            }
            
            // Validate request
            String validationError = validateTransactionRequest(request);
            if (validationError != null) {
                return ResponseEntity.badRequest().body(createErrorResponse(validationError));
            }
            
            TransactionResponse response = transactionService.makeTransaction(request);
            logger.info("Transaction created successfully with ID: {}", response.getTransactionId());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error creating transaction: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to create transaction: " + e.getMessage()));
        }
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<?> getTransactionById(@PathVariable String transactionId) {
        logger.info("GET /bank/transaction/{} - Fetching transaction by ID", transactionId);
        try {
            TransactionResponse response = transactionService.getTransactionById(transactionId);
            return ResponseEntity.ok(response);
            
        } catch (EntityNotFoundException e) {
            logger.error("Transaction not found: {}", transactionId);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(createErrorResponse("Transaction not found with ID: " + transactionId));
        } catch (IllegalArgumentException e) {
            logger.error("Invalid transaction ID: {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error fetching transaction: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to fetch transaction: " + e.getMessage()));
        }
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<?> getTransactionsByAccountId(@PathVariable String accountId) {
        logger.info("GET /bank/transaction/account/{} - Fetching all transactions for account", accountId);
        try {
            TransactionListResponse response = transactionService.getTransactionsByAccountId(accountId);
            logger.info("Returning {} transactions for accountId: {}", response.getTotalCount(), accountId);
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid account ID: {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error fetching transactions for account {}: {}", accountId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to fetch transactions: " + e.getMessage()));
        }
    }

    @GetMapping("/account/{accountId}/daterange")
    public ResponseEntity<?> getTransactionsByAccountIdAndDateRange(
            @PathVariable String accountId,
            @RequestParam("fromDate") @DateTimeFormat(pattern = "yyyy-MM-dd") Date fromDate,
            @RequestParam("tillDate") @DateTimeFormat(pattern = "yyyy-MM-dd") Date tillDate) {
        
        logger.info("GET /bank/transaction/account/{}/daterange - From {} to {}", accountId, fromDate, tillDate);
        try {
            TransactionListResponse response = transactionService
                    .getTransactionsByAccountIdAndDateRange(accountId, fromDate, tillDate);
            logger.info("Returning {} transactions for accountId: {} in date range", 
                response.getTotalCount(), accountId);
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid request parameters: {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error fetching transactions for account {} with date range: {}", 
                accountId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to fetch transactions: " + e.getMessage()));
        }
    }

    @GetMapping("/account/{accountId}/date")
    public ResponseEntity<?> getTransactionsByAccountIdForSingleDate(
            @PathVariable String accountId,
            @RequestParam("date") @DateTimeFormat(pattern = "yyyy-MM-dd") Date date) {
        
        logger.info("GET /bank/transaction/account/{}/date - On date {}", accountId, date);
        try {
            TransactionListResponse response = transactionService
                    .getTransactionsByAccountIdForSingleDate(accountId, date);
            logger.info("Returning {} transactions for accountId: {} on date {}", 
                response.getTotalCount(), accountId, date);
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            logger.error("Invalid request parameters: {}", e.getMessage());
            return ResponseEntity.badRequest().body(createErrorResponse(e.getMessage()));
        } catch (Exception e) {
            logger.error("Error fetching transactions for account {} on date {}: {}", 
                accountId, date, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to fetch transactions: " + e.getMessage()));
        }
    }

    private String validateTransactionRequest(TransactionRequest request) {
        if (request.getFromAccountId() == null || request.getFromAccountId().trim().isEmpty()) {
            return "From Account ID is required";
        }
        if (request.getToAccountId() == null || request.getToAccountId().trim().isEmpty()) {
            return "To Account ID is required";
        }
        if (request.getFromIfscCode() == null || request.getFromIfscCode().trim().isEmpty()) {
            return "From IFSC Code is required";
        }
        if (request.getToIfscCode() == null || request.getToIfscCode().trim().isEmpty()) {
            return "To IFSC Code is required";
        }
        if (request.getAmount() <= 0) {
            return "Amount must be greater than zero";
        }
        if (request.getFromAccountId().equals(request.getToAccountId())) {
            return "From Account and To Account cannot be the same";
        }
        return null;
    }

    private Map<String, Object> createErrorResponse(String message) {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("error", message);
        errorResponse.put("timestamp", new Date());
        return errorResponse;
    }
}
