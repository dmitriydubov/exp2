package com.example.billing.adapter.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Status of an idempotent write: 201 for the first write of a key, 200 for a replay that returns the stored result.
 */
final class IdempotentResponses {

    private IdempotentResponses() {
    }

    static <T> ResponseEntity<T> of(boolean replayed, T body) {
        return ResponseEntity.status(replayed ? HttpStatus.OK : HttpStatus.CREATED).body(body);
    }
}
