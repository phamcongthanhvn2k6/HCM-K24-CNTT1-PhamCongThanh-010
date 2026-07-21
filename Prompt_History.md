# LỊCH SỬ TƯƠNG TÁC AI (PROMPT HISTORY)
## HỆ THỐNG KIỂM TRA ĐIỀU KIỆN CHUYỂN TIỀN QUỐC TẾ (CROSS-BORDER TRANSFER)

### THÔNG TIN SINH VIÊN
- **Họ và tên**: Phạm Công Thành
- **Mã sinh viên / Lớp**: N24DTCN079

---

## 1. Nhật Ký Tương Tác & Lịch Sử Prompts Theo Từng Nhiệm Vụ

Dưới đây là danh sách chi tiết các chuỗi prompts (Prompt Chaining) được chia nhỏ để thực hiện 3 nhiệm vụ chính của đề bài với sự trợ giúp của AI:

### Nhiệm vụ 1: Phân tích & Đặc tả Yêu cầu - SRS

*   **Chuỗi Prompts chi tiết gửi cho AI:**

    *   **Prompt 1.1 (Thiết kế thực thể & DB):**
        ```text
        Tôi đang xây dựng hệ thống Core Banking bằng Spring Boot và cần phát triển tính năng eKYC cho thực thể Customer. Hãy đề xuất cấu trúc Enum KYCStatus gồm các trạng thái: UNVERIFIED (chưa xác minh), PENDING (chờ duyệt), VERIFIED (đã xác minh). Đồng thời viết câu lệnh SQL ALTER TABLE để thêm trường kyc_status vào bảng customers sử dụng MySQL, đặt mặc định là 'UNVERIFIED' và ràng buộc NOT NULL.
        ```
    *   **Prompt 1.2 (Đặc tả nghiệp vụ chuyển tiền quốc tế):**
        ```text
        Quy định AML yêu cầu kiểm soát hạn mức chuyển tiền quốc tế. Tài khoản chưa VERIFIED eKYC chỉ được phép giao dịch tối đa $1.000 USD (hoặc VND quy đổi tương đương theo tỷ giá cố định 1 USD = 25.000 VND). Hãy viết flowchart dạng chữ mô tả chi tiết logic kiểm tra điều kiện này từ khi nhận request cho đến khi giao dịch thành công (trạng thái PENDING) hoặc bị chặn (ném BusinessException kèm lỗi 403).
        ```
    *   **Prompt 1.3 (Biểu đồ Mermaid):**
        ```text
        Dựa trên flowchart dạng chữ ở trên, hãy sinh mã biểu đồ Mermaid dạng 'graph TD' mô tả trực quan các nhánh rẽ điều kiện: xác thực tài khoản, kiểm tra currency (chỉ hỗ trợ USD/VND), quy đổi tỷ giá sang USD, kiểm tra số tiền quy đổi > 1000 USD, kiểm tra KYCStatus, trả về thành công hoặc lỗi 403 Forbidden.
        ```

*   **Bối cảnh:** Lên phương án kiến trúc, thiết kế cấu trúc dữ liệu và mô hình hóa luồng xử lý trước khi code.
*   **Kết quả:** Tài liệu đặc tả `SRS.md` tại thư mục gốc của dự án.

---

### Nhiệm vụ 2: Lập trình tính năng & Xử lý ngoại lệ (eKYC, API & Exception Handling)

*   **Chuỗi Prompts chi tiết gửi cho AI:**

    *   **Prompt 2.1 (Tạo Enum & Cập nhật Entity):**
        ```text
        Hãy tạo Enum KYCStatus có các giá trị UNVERIFIED, PENDING, VERIFIED trong package com.banking.models.constant. Tiếp theo, cập nhật thực thể Customer.java để thêm trường kycStatus, cấu hình JPA ánh xạ với cột kyc_status kiểu VARCHAR(20) trong Database. Hãy dùng Lombok Annotation (@Getter, @Setter, @Builder.Default) và đặt giá trị mặc định là KYCStatus.UNVERIFIED.
        ```
    *   **Prompt 2.2 (Thiết lập mặc định khi đăng ký tài khoản mới):**
        ```text
        Cập nhật class AuthService.java tại hàm register để gán giá trị mặc định cho kycStatus của khách hàng mới là KYCStatus.UNVERIFIED trước khi lưu đối tượng Customer vào cơ sở dữ liệu qua CustomerRepository.
        ```
    *   **Prompt 2.3 (Tạo Request/Response DTO):**
        ```text
        Hãy tạo 2 DTO trong package com.banking.models.dto:
        1. TransferRequest: gồm trường amount (BigDecimal, có validation @NotNull và @Positive) và currency (String, có @NotBlank).
        2. TransferResponse: gồm các trường message (String), amount (BigDecimal), currency (String), amountInUsd (BigDecimal), và status (String).
        ```
    *   **Prompt 2.4 (Tạo BusinessException):**
        ```text
        Tạo class BusinessException kế thừa từ RuntimeException nằm trong package com.banking.exceptions. Class này chứa thuộc tính 'code' (int) để đại diện cho mã lỗi HTTP status và nhận thông điệp qua super(message).
        ```
    *   **Prompt 2.5 (Cấu hình Exception Handler không có Stack-trace):**
        ```text
        Cập nhật GlobalExceptionHandler.java để bắt BusinessException.class bằng Annotation @ExceptionHandler. Hàm xử lý này phải trả về ResponseEntity với HTTP Status tương ứng với mã lỗi của exception và body là ApiResponse.error(code, message). Đặc biệt lưu ý: Không ghi log stack-trace lỗi này ra console máy chủ để tránh rác log và bảo mật thông tin.
        ```
    *   **Prompt 2.6 (Viết API Endpoint & Nghiệp vụ):**
        ```text
        Hãy viết API POST /api/v1/transfers/cross-border trong TransferController.java nhận vào TransferRequest và đối tượng Principal để xác thực. Thực hiện logic:
        - Lấy Customer từ cơ sở dữ liệu qua email của Principal.
        - Kiểm tra currency: nếu là VND, quy đổi ra USD bằng cách chia cho 25.000 (sử dụng divide với scale 4 và RoundingMode.HALF_UP). Nếu là USD, giữ nguyên. Các loại tiền tệ khác ném lỗi BusinessException (400).
        - Nếu số tiền quy đổi > 1000 USD và kycStatus của Customer không phải VERIFIED, ném BusinessException (403, "Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC").
        - Nếu hợp lệ, trả về TransferResponse thành công với status là "PENDING" và bọc trong lớp ApiResponse.
        ```

*   **Bối cảnh:** Cài đặt các class Java của Core Banking, thực thi logic kiểm duyệt hạn mức, eKYC và xây dựng cơ chế bắt ngoại lệ tập trung.
*   **Kết quả:** Hoàn thành các lớp Java trong `com.banking`, xử lý ngoại lệ HTTP 403 Forbidden chuẩn JSON và dọn sạch log console máy chủ.

---

### Nhiệm vụ 3: Kiểm thử và Xác minh tính năng (Testing)

*   **Chuỗi Prompts chi tiết gửi cho AI:**

    *   **Prompt 3.1 (Cấu hình H2 Database cho Unit Test):**
        ```text
        Hãy cấu hình file src/test/resources/application.properties sử dụng cơ sở dữ liệu in-memory H2 (jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1) để chạy độc lập không phụ thuộc vào máy chủ cơ sở dữ liệu MySQL cục bộ.
        ```
    *   **Prompt 3.2 (Cấu trúc lớp Test với MockMvc & Mockito):**
        ```text
        Tạo class TransferControllerTest.java trong src/test/java. Sử dụng @SpringBootTest và @AutoConfigureMockMvc để giả lập cuộc gọi HTTP API. Mock lớp CustomerRepository bằng @MockBean. Tạo dữ liệu mẫu trong phương thức setUp() gồm 2 khách hàng: một người đã xác minh danh tính (kycStatus = VERIFIED) và một người chưa xác minh (kycStatus = UNVERIFIED).
        ```
    *   **Prompt 3.3 (Hiện thực các kịch bản kiểm thử):**
        ```text
        Viết 5 kịch bản kiểm thử sử dụng MockMvc, Mockito when/thenReturn và @WithMockUser:
        1. Giao dịch dưới $1000 USD bằng USD cho khách hàng chưa KYC (Kỳ vọng: Thành công, trả về HTTP 200).
        2. Giao dịch trên $1000 USD bằng USD cho khách hàng chưa KYC (Kỳ vọng: Bị chặn, trả về HTTP 403 với thông báo eKYC).
        3. Giao dịch trên $1000 USD bằng USD cho khách hàng đã KYC (Kỳ vọng: Thành công, trả về HTTP 200).
        4. Giao dịch quy đổi VND tương đương dưới $1000 USD (ví dụ: 24.000.000 VND) cho khách hàng chưa KYC (Kỳ vọng: Thành công, trả về HTTP 200).
        5. Giao dịch quy đổi VND tương đương vượt hạn mức $1000 USD (ví dụ: 26.000.000 VND) cho khách hàng chưa KYC (Kỳ vọng: Bị chặn, trả về HTTP 403).
        ```

*   **Bối cảnh:** Viết và chạy test độc lập để kiểm thử hồi quy và bảo đảm chất lượng phần mềm.
*   **Kết quả:** Tỷ lệ test suite chạy qua thành công đạt 100%.

---

## 2. Tổng Kết Quá Trình Thực Hiện
*   **Tính module hóa cao:** Việc chia nhỏ prompts giúp giải quyết từng phần nhỏ, giảm thiểu rủi ro sinh mã lỗi của mô hình AI.
*   **Chất lượng mã nguồn:** Thực thi đúng nghiệp vụ quy đổi tiền tệ, hạn mức chuyển khoản, phân quyền và xử lý lỗi tập trung.
*   **Độ phủ kiểm thử:** Tất cả các kịch bản biên trong tài liệu SRS đều được tự động hóa kiểm thử thành công.
