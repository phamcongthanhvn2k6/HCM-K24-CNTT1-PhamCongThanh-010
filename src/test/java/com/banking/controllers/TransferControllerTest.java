package com.banking.controllers;

import com.banking.models.constant.KYCStatus;
import com.banking.models.entities.Customer;
import com.banking.models.repositories.CustomerRepository;
import com.banking.models.dto.TransferRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CustomerRepository customerRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Customer verifiedCustomer;
    private Customer unverifiedCustomer;

    @BeforeEach
    void setUp() {
        verifiedCustomer = Customer.builder()
                .id(1L)
                .email("user@verified.com")
                .fullName("User Verified")
                .kycStatus(KYCStatus.VERIFIED)
                .role("CUSTOMER")
                .build();

        unverifiedCustomer = Customer.builder()
                .id(2L)
                .email("user@unverified.com")
                .fullName("User Unverified")
                .kycStatus(KYCStatus.UNVERIFIED)
                .role("CUSTOMER")
                .build();
    }

    @Test
    @WithMockUser(username = "user@unverified.com", roles = "CUSTOMER")
    void testTransferUnder1000Usd_forUnverifiedUser_success() throws Exception {
        when(customerRepository.findByEmail("user@unverified.com")).thenReturn(Optional.of(unverifiedCustomer));

        TransferRequest request = TransferRequest.builder()
                .amount(BigDecimal.valueOf(900))
                .currency("USD")
                .build();

        mockMvc.perform(post("/api/v1/transfers/cross-border")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.amountInUsd").value(900.0));
    }

    @Test
    @WithMockUser(username = "user@unverified.com", roles = "CUSTOMER")
    void testTransferOver1000Usd_forUnverifiedUser_forbidden() throws Exception {
        when(customerRepository.findByEmail("user@unverified.com")).thenReturn(Optional.of(unverifiedCustomer));

        TransferRequest request = TransferRequest.builder()
                .amount(BigDecimal.valueOf(1100))
                .currency("USD")
                .build();

        mockMvc.perform(post("/api/v1/transfers/cross-border")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC"));
    }

    @Test
    @WithMockUser(username = "user@verified.com", roles = "CUSTOMER")
    void testTransferOver1000Usd_forVerifiedUser_success() throws Exception {
        when(customerRepository.findByEmail("user@verified.com")).thenReturn(Optional.of(verifiedCustomer));

        TransferRequest request = TransferRequest.builder()
                .amount(BigDecimal.valueOf(2000))
                .currency("USD")
                .build();

        mockMvc.perform(post("/api/v1/transfers/cross-border")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.amountInUsd").value(2000.0));
    }

    @Test
    @WithMockUser(username = "user@unverified.com", roles = "CUSTOMER")
    void testTransferVndUnder1000UsdEquivalent_forUnverifiedUser_success() throws Exception {
        when(customerRepository.findByEmail("user@unverified.com")).thenReturn(Optional.of(unverifiedCustomer));

        // 24.000.000 VND / 25.000 = 960 USD <= 1000 USD
        TransferRequest request = TransferRequest.builder()
                .amount(BigDecimal.valueOf(24000000))
                .currency("VND")
                .build();

        mockMvc.perform(post("/api/v1/transfers/cross-border")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.amountInUsd").value(960.0));
    }

    @Test
    @WithMockUser(username = "user@unverified.com", roles = "CUSTOMER")
    void testTransferVndOver1000UsdEquivalent_forUnverifiedUser_forbidden() throws Exception {
        when(customerRepository.findByEmail("user@unverified.com")).thenReturn(Optional.of(unverifiedCustomer));

        // 26.000.000 VND / 25.000 = 1040 USD > 1000 USD
        TransferRequest request = TransferRequest.builder()
                .amount(BigDecimal.valueOf(26000000))
                .currency("VND")
                .build();

        mockMvc.perform(post("/api/v1/transfers/cross-border")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.message").value("Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC"));
    }
}
