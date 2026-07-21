# ĐẶC TẢ YÊU CẦU PHẦN MỀM (SRS)
## HỆ THỐNG KIỂM TRA ĐIỀU KIỆN CHUYỂN TIỀN QUỐC TẾ (CROSS-BORDER TRANSFER)

### THÔNG TIN SINH VIÊN
- **Họ và tên**: Phạm Công Thành
- **Mã sinh viên / Lớp**: N24DTCN079

---

## 1. Thiết Kế Cấu Trúc Dữ Liệu eKYC

Để quản lý trạng thái xác minh danh tính (KYC) của khách hàng, hệ thống bổ sung thêm trường `kycStatus` vào thực thể `Customer` dưới dạng một Enum.

### 1.1. Định nghĩa Enum `KYCStatus`
Enum `KYCStatus` đại diện cho các trạng thái eKYC của khách hàng bao gồm:
*   `UNVERIFIED`: Chưa được xác minh danh tính. Đây là trạng thái mặc định của mọi tài khoản mới sau khi đăng ký thành công.
*   `PENDING`: Hồ sơ định danh đang trong quá trình chờ phê duyệt/xác minh.
*   `VERIFIED`: Đã xác minh danh tính thành công. Tài khoản ở trạng thái này được hưởng đầy đủ các quyền lợi giao dịch hạn mức cao.

### 1.2. Ánh xạ cơ sở dữ liệu (Database Schema)
Trường `kycStatus` được ánh xạ trực tiếp thành cột `kyc_status` trong bảng `customers` của cơ sở dữ liệu MySQL:

```sql
ALTER TABLE customers 
ADD COLUMN kyc_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED';
```

#### Chi tiết ánh xạ thực thể `Customer` (JPA):
*   Tên cột: `kyc_status`
*   Kiểu dữ liệu: `VARCHAR(20)`
*   Ràng buộc: `NOT NULL`
*   Ánh xạ Java: `@Enumerated(EnumType.STRING)` giúp lưu tên của Enum dưới dạng text trong database nhằm dễ dàng đọc hiểu và mở rộng sau này.

---

## 2. Luồng Kiểm Tra Điều Kiện Chuyển Tiền Quốc Tế

Quy định phòng chống rửa tiền quốc tế yêu cầu siết chặt hạn mức giao dịch chuyển tiền quốc tế đối với các tài khoản chưa được xác minh danh tính (KYC). Hạn mức tối đa cho tài khoản chưa xác minh là **$1.000 USD**.

### 2.1. Sơ đồ luồng xử lý (Mermaid Diagram)

```mermaid
graph TD
    A([Bắt đầu]) --> B[Nhận yêu cầu chuyển tiền quốc tế <br> amount, currency]
    B --> C{Kiểm tra xác thực <br> Principal / JWT?}
    C -- No --> D[Ném lỗi 401 Unauthorized]
    C -- Yes --> E[Lấy thông tin Customer từ DB]
    E --> F{Quy đổi tiền tệ sang USD <br> tỷ giá 1 USD = 25.000 VND}
    F --> G{Số tiền quy đổi <br> amountInUsd > 1000 USD?}
    G -- No --> H[Cho phép giao dịch]
    G -- Yes --> I{Trạng thái KYC của <br> Customer là VERIFIED?}
    I -- Yes --> H
    I -- No --> J[Chặn giao dịch <br> Ném lỗi BusinessException 403]
    J --> K[GlobalExceptionHandler xử lý <br> Không in stack-trace ra console]
    K --> L[Trả về HTTP 403 Forbidden <br> kèm thông báo lỗi eKYC]
    H --> M[Tạo lệnh chuyển tiền <br> Trạng thái PENDING]
    M --> N([Kết thúc])
    D --> N
    L --> N
```

### 2.2. Luồng kiểm tra điều kiện (Flowchart dạng chữ)

1.  **Bước 1: Tiếp nhận yêu cầu**
    *   Hệ thống tiếp nhận yêu cầu chuyển tiền quốc tế từ phía khách hàng (Client gửi request chứa `amount` và `currency` lên API `/api/v1/transfers/cross-border`).
2.  **Bước 2: Xác thực tài khoản (Authentication & Authorization)**
    *   Hệ thống kiểm tra thông tin đăng nhập từ token JWT trong header.
    *   Nếu không hợp lệ hoặc thiếu token $\rightarrow$ Trả về lỗi `401 Unauthorized`.
    *   Nếu hợp lệ $\rightarrow$ Lấy thông tin `email` của khách hàng và truy vấn dữ liệu `Customer` từ cơ sở dữ liệu.
3.  **Bước 3: Quy đổi giá trị tiền tệ sang USD**
    *   Hệ thống kiểm tra đơn vị tiền tệ (`currency`):
        *   Nếu `currency` là `"USD"` $\rightarrow$ `amountInUsd = amount`.
        *   Nếu `currency` là `"VND"` $\rightarrow$ `amountInUsd = amount / 25.000` (làm tròn toán học `HALF_UP` với 4 chữ số thập phân để đảm bảo độ chính xác).
        *   Nếu là các loại tiền tệ khác $\rightarrow$ Chặn lại và ném lỗi `400 Bad Request` do chưa hỗ trợ.
4.  **Bước 4: Kiểm tra hạn mức giao dịch và KYC**
    *   So sánh `amountInUsd` với hạn mức quy định **$1.000 USD**:
        *   **Trường hợp 1:** Số tiền quy đổi $\le 1.000$ USD:
            *   Hệ thống cho phép thực hiện giao dịch mà không cần kiểm tra trạng thái KYC.
            *   Chuyển đến **Bước 5**.
        *   **Trường hợp 2:** Số tiền quy đổi $> 1.000$ USD:
            *   Hệ thống kiểm tra trường `kycStatus` của khách hàng:
                *   Nếu `kycStatus == VERIFIED` $\rightarrow$ Cho phép thực hiện giao dịch. Chuyển đến **Bước 5**.
                *   Nếu `kycStatus == UNVERIFIED` hoặc `PENDING` $\rightarrow$ Chặn giao dịch. Chuyển đến **Bước 6**.
5.  **Bước 5: Xử lý giao dịch thành công**
    *   Khởi tạo lệnh chuyển tiền quốc tế thành công với trạng thái giao dịch ban đầu là `PENDING` (chờ xử lý nghiệp vụ chuyển tiền thực tế).
    *   Trả về HTTP Status `200 OK` kèm thông tin chi tiết giao dịch.
6.  **Bước 6: Chặn giao dịch và xử lý ngoại lệ**
    *   Hệ thống ném ra ngoại lệ `BusinessException` với mã lỗi `403` và thông điệp: *"Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC"*.
    *   `GlobalExceptionHandler` bắt ngoại lệ này, chuyển thành HTTP Status `403 (Forbidden)` và trả về cấu trúc lỗi chuẩn `ApiResponse.error(403, message)`.
    *   **Tối ưu hệ thống:** Quá trình này không in ra lỗi Stack-trace rác trên console máy chủ nhằm tiết kiệm tài nguyên hệ thống và bảo mật thông tin.
