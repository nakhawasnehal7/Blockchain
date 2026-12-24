package com.example.certificates.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public final class Dtos {

    private Dtos() {
    }

    public record TxResult(String txHash, long blockNumber) {
    }

    public record IssueResponse(String certificateHash, String txHash, long blockNumber) {
    }

    public record VerifyResponse(String certificateHash, String status, boolean exists,
                                 boolean revoked, String issuer, Instant issuedAt) {
    }

    public record AddIssuerRequest(@NotBlank String address) {
    }

    public record ErrorResponse(String error) {
    }
}
