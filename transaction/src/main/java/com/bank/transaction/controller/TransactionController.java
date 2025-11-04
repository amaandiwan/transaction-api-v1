package com.bank.transaction.controller;

import com.bank.common_domain.model.TransactionListResponse;
import com.bank.common_domain.model.TransactionRequest;
import com.bank.common_domain.model.TransactionResponse;
import com.bank.transaction.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.text.ParseException;
import java.text.SimpleDateFormat;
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
	public ResponseEntity<TransactionListResponse> getTransactionsByFilters(@PathVariable("accountId") String accountId,
			@RequestParam(name = "forDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date forDate,
			@RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date fromDate,
			@RequestParam(name = "tillDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date tillDate) {

		// Normalize accountId if it starts with zeros
	    String normalizedAccountId = accountId.replaceFirst("^0+", "");
	    if (normalizedAccountId.isEmpty()) {
	        throw new IllegalArgumentException("Account ID cannot be empty after normalization.");
	    }

	    if (forDate != null) {
	        // Call single date filter service method directly using the parsed Date
	        return ResponseEntity.ok(transactionService.getTransactionsByAccountIdForSingleDate(normalizedAccountId, forDate));
	    }

	    if ((fromDate != null) ^ (tillDate != null)) {
	        throw new IllegalArgumentException("Both fromDate and tillDate must be provided together.");
	    }

	    if (fromDate != null && tillDate != null) {
	        return ResponseEntity.ok(transactionService.getTransactionsByAccountIdAndDateRange(normalizedAccountId, fromDate, tillDate));
	    }

	    // No date filters provided, return all transactions
	    return ResponseEntity.ok(transactionService.getTransactionsByAccountId(normalizedAccountId));
	}
}
