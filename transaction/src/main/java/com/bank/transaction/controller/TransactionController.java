package com.bank.transaction.controller;

import com.bank.common_domain.model.TransactionListResponse;
import com.bank.common_domain.model.TransactionRequest;
import com.bank.common_domain.model.TransactionResponse;
import com.bank.transaction.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Date;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bank/transaction")
@Validated
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(@Valid @RequestBody TransactionRequest request) {
        TransactionResponse response = transactionService.makeTransaction(request);
        if ("PAYMENT_FAILED".equalsIgnoreCase(response.getPaymentStatus())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<TransactionResponse> getTransactionById(
            @PathVariable @NotBlank(message = "Transaction ID cannot be blank") String transactionId) {
        TransactionResponse response = transactionService.getTransactionById(transactionId);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/account/{accountId}")
    public ResponseEntity<TransactionListResponse> getTransactionsByFilters(
            @PathVariable("accountId") String accountId,
            @RequestParam(name = "fromDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date fromDate,
            @RequestParam(name = "tillDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date tillDate) {

        // Normalize accountId if it starts with zero
        String normalizedAccountId = accountId.replaceFirst("^0+", "");
        if (normalizedAccountId.isEmpty()) {
            throw new IllegalArgumentException("Account ID cannot be empty after normalization.");
        }

        // Validate date range
        if ((fromDate != null) ^ (tillDate != null)) {
            throw new IllegalArgumentException("Both fromDate and toDate must be provided together.");
        }

        if (fromDate != null && tillDate != null) {
            // direct call with date range
            return ResponseEntity.ok(transactionService.getTransactionsByAccountIdAndDateRange(
                    normalizedAccountId, fromDate, tillDate));
        }

        // call without date filters
        return ResponseEntity.ok(transactionService.getTransactionsByAccountId(normalizedAccountId));
    }


}
