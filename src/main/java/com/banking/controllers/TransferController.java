package com.banking.controllers;

import com.banking.advice.ApiResponse;
import com.banking.exceptions.BusinessException;
import com.banking.models.constant.KYCStatus;
import com.banking.models.dto.TransferRequest;
import com.banking.models.dto.TransferResponse;
import com.banking.models.entities.Customer;
import com.banking.models.repositories.CustomerRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final CustomerRepository customerRepository;

    @PostMapping("/cross-border")
    public ResponseEntity<ApiResponse<TransferResponse>> initCrossBorderTransfer(
            @Valid @RequestBody TransferRequest request,
            Principal principal) {

        if (principal == null) {
            throw new BusinessException(401, "Yêu cầu chưa được xác thực");
        }

        Customer customer = customerRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy thông tin khách hàng"));

        BigDecimal amount = request.getAmount();
        String currency = request.getCurrency().trim().toUpperCase();

        BigDecimal amountInUsd;
        if ("USD".equals(currency)) {
            amountInUsd = amount;
        } else if ("VND".equals(currency)) {
            // Tỷ giá quy đổi mặc định: 1 USD = 25.000 VND
            amountInUsd = amount.divide(BigDecimal.valueOf(25000), 4, RoundingMode.HALF_UP);
        } else {
            throw new BusinessException(400, "Hệ thống chỉ hỗ trợ chuyển khoản quốc tế bằng USD hoặc VND");
        }

        // Logic check KYC:
        // Chuyển khoản quốc tế trên $1.000 yêu cầu KYCStatus.VERIFIED
        if (amountInUsd.compareTo(BigDecimal.valueOf(1000)) > 0) {
            if (customer.getKycStatus() != KYCStatus.VERIFIED) {
                throw new BusinessException(403, "Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC");
            }
        }

        TransferResponse response = TransferResponse.builder()
                .message("Khởi tạo lệnh chuyển tiền quốc tế thành công")
                .amount(amount)
                .currency(currency)
                .amountInUsd(amountInUsd)
                .status("PENDING")
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Giao dịch chuyển khoản quốc tế đang được xử lý"));
    }
}
