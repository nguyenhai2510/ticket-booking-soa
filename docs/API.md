# API EventPass qua Gateway

Mọi đường dẫn dưới đây tính từ origin HTTPS của ứng dụng, ví dụ `https://tickets.example.org`. Dữ liệu thường là JSON UTF-8. Với endpoint yêu cầu phiên, gửi `Authorization: Bearer <token>`; không ghi token, mã QR hoặc thông tin ngân hàng thật vào log. Trạng thái và cấu trúc chi tiết được quy định bởi controller/DTO trong mã nguồn và có thể thay đổi cùng phiên bản; bảng này là tài liệu vận hành, không phải OpenAPI được sinh tự động.

| Nhóm | Phương thức và đường dẫn | Quyền / tác dụng |
|---|---|---|
| Danh tính | `POST /api/users/register`, `POST /api/users/login`, `POST /api/users/google` | Công khai; Google cần cấu hình client ID. |
| Tài khoản | `POST /api/users/verify-email`, `POST /api/users/forgot-password`, `POST /api/users/reset-password` | Công khai với nội dung theo `AccountController`. |
| Tài khoản | `GET /api/users/me`, `POST /api/users/resend-verification`, `POST /api/users/change-password` | Phiên người dùng. |
| Quản trị người dùng | `GET/POST /api/users`, `GET/PUT/DELETE /api/users/{id}`, `GET /api/users/{id}/access-history` | ADMIN, quản lý tài khoản và xem lịch sử thay đổi quyền. |
| Sự kiện | `GET /api/events`, `GET /api/events/{id}`, `GET /api/events/images/{id}` | Công khai sự kiện/ảnh đã xuất bản. |
| Thương hiệu | `GET /api/events/branding`, `GET /api/events/branding/banners`, `GET /api/events/branding/images/{logo|favicon}` | Công khai. |
| Quản trị sự kiện | `GET /api/events/admin`, `POST /api/events/admin/drafts`, `PUT /api/events/admin/drafts/{id}`, `POST /api/events/admin/drafts/{id}/publish` | ADMIN; tạo/sửa/xuất bản nháp. |
| Xem trước | `GET /api/events/admin/{id}`, `POST /api/events/admin/images`, `GET /api/events/admin/images/{id}` | ADMIN, xem chi tiết và tải ảnh multipart hoặc xem ảnh nháp. |
| Vòng đời | `PUT /api/events/admin/{id}/schedule`, `POST /api/events/admin/{id}/cancel`, `GET /api/events/admin/{id}/changes`, `PUT /api/events/admin/{id}/categories/{categoryId}/capacity` | ADMIN; xem DTO/kiểm tra xác nhận và phiên bản trong `EventAdminController`. |
| Thương hiệu | `GET/PUT /api/events/admin/branding`, `GET/POST /api/events/admin/branding/banners`, `PUT/DELETE /api/events/admin/branding/banners/{id}` | ADMIN; PUT cấu hình dùng multipart `settings` và ảnh tùy chọn, xác nhận và phiên bản. |
| Đơn | `POST /api/bookings`, `GET /api/bookings/mine`, `GET /api/bookings/{id}`, `POST /api/bookings/{id}/cancel` | Chủ đơn hoặc ADMIN theo từng endpoint; tạo đơn cần email đã xác minh. |
| Thanh toán | `GET /api/bookings/{id}/payment-info` | Chủ đơn hoặc ADMIN; trả thông tin chỉ khi checkout được bật và trạng thái hợp lệ. |
| Vé | `GET /api/bookings/{bookingId}/tickets`, `GET .../{ticketId}/qr.png`, `GET .../{ticketId}/ticket.pdf` | Chủ đơn hoặc ADMIN; QR là dữ liệu nhạy cảm. |
| Hỗ trợ khách | `POST /api/bookings/{bookingId}/ticket-email/resend`, `GET /api/bookings/admin/orders/{id}/actions` | ADMIN, yêu cầu gửi lại email vé hoặc xem lịch sử xử lý đơn. |
| Vận hành | `GET /api/bookings/admin/orders`, `GET /api/bookings/admin/tickets`, `GET /api/bookings/admin/transactions`; `POST /api/bookings/admin/orders/{id}/cancel` | ADMIN; hủy yêu cầu xác nhận/lý do. |
| Báo cáo | `GET /api/bookings/admin/reports`, `GET /api/bookings/admin/reports/csv` | ADMIN; dùng cùng bộ lọc thời gian, sự kiện và dataset. |
| Đối soát | `GET /api/bookings/reconciliation`, `POST /api/bookings/reconciliation/{providerId}/approve`, `POST .../resolve-externally`, `GET .../actions` | ADMIN; xem quy trình trong [DEPLOYMENT.md](../DEPLOYMENT.md). |
| Mô phỏng | `POST /api/bookings/admin/payment-simulator` | ADMIN, chỉ ở môi trường mô phỏng, chỉ đơn DEMO. |
| Nhà cung cấp | `POST /api/webhooks/sepay` | Webhook SePay có API key riêng và tài khoản/ngân hàng hợp lệ; không dùng phiên người mua. |

API `/api/inventory/**` là giao tiếp nội bộ giữa dịch vụ, không đưa ra Gateway công khai. Không dùng `POST /api/bookings/{id}/confirm-payment` để tự xác nhận thanh toán: API này bị từ chối. Đơn giữ tối đa 5 phút, tính theo máy chủ; webhook và đối soát quyết định phát vé.

Ví dụ chỉ đọc, không cần đăng nhập:

```sh
curl --fail https://tickets.example.org/api/events
curl --fail https://tickets.example.org/api/events/branding
```

Ví dụ tạo đơn: `POST /api/bookings` có `userId`, `eventId`, `items` gồm `ticketCategoryId` và `quantity`, `contactName`, `contactPhone`, `expectedTotal` tùy chọn. `contactEmail` được lấy/đối chiếu với tài khoản đã xác minh; giá và tồn được xác nhận phía máy chủ. Xem `CreateBookingRequest`, `CreateBookingItemRequest` và các test Booking để biết các kiểm tra cụ thể. Tránh chạy ví dụ đặt đơn hoặc thanh toán trên môi trường thật khi chưa được nghiệm thu.

## Payment Simulator

Chạy theo [hướng dẫn môi trường cô lập](PAYMENT-SIMULATOR.md). Body JSON gồm `bookingId` (UUID) và `scenario` thuộc SUCCESS, UNDERPAY, OVERPAY, WRONG_CONTENT, DUPLICATE, LATE. Server quyết định số tiền, nội dung, thời gian và mã giao dịch. Kết quả 200 gồm `providerId` dạng chuỗi số âm, `bookingId` đơn được yêu cầu, `amount`, `outcome`, `reason` có thể null. Xem outcome để phân biệt MATCHED, REVIEW và PENDING. WRONG_CONTENT không tự liên kết khoản tiền với đơn.

401 khi chưa đăng nhập, 403 nếu thiếu quyền hoặc sai dataset, 404 khi tắt mô phỏng hoặc không tìm thấy đơn, 409 nếu trạng thái/thời gian chưa phù hợp. Kiểm tra lại trước khi gửi lặp nếu dịch vụ tạm lỗi. Khi mô phỏng, payment-info trả bank SIMULATOR cùng account và qrUrl rỗng. Endpoint webhook thật không xử lý giao dịch trong chế độ này.
