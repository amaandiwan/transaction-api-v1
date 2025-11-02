package com.bank.transaction.controller;

import com.bank.transaction.model.TransactionRequest;
import com.bank.transaction.model.TransactionResponse;
import com.bank.transaction.service.TransactionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bank/transaction")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(@RequestBody TransactionRequest request) {
        TransactionResponse response = transactionService.makeTransaction(request);

        if ("PAYMENT_FAILED".equalsIgnoreCase(response.getPaymentStatus())) {
            // Return 400 Bad Request when payment failed
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        } else {
            // Return 201 Created when payment succeeded
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }
    }

}
