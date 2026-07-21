package com.banking.models.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferResponse {
    private String message;
    private BigDecimal amount;
    private String currency;
    private BigDecimal amountInUsd;
    private String status;
}
