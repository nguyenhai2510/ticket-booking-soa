# 6.4 · Kiểm tra kết nối ngày 16/12/2026

Windows localhost, nhánh codex/sprint-7-auth. Chỉ kiểm tra cấu hình và HTTP công khai, chưa mở cổng ra Internet. Không có biến cho dịch vụ ngoài trong .env dự án hoặc môi trường tiến trình khi kiểm tra.

| Hạng mục | Bằng chứng và giới hạn | Cách tiếp tục trong ngân sách 0 đồng |
|---|---|---|
| SePay | HTTPS sepay.vn trả 200, my.sepay.vn trả 403 với curl ẩn danh. [Free](https://sepay.vn/bang-gia.html) có webhook, API và 50 giao dịch/tháng, có thể tính phí vượt. Chủ tài khoản xác nhận Free ngày 16/12, chưa rõ cách kiểm soát phí vượt. | Chủ tài khoản kiểm tra hạn mức, các giao dịch được tính và khả năng chặn vượt phí. Nếu chưa kiểm soát được chi phí, giữ chế độ thử. |
| VPBank | [VPBank NEO cá nhân](https://developer.sepay.vn/vi/sepay-webhooks/tai-khoan-ngan-hang) hỗ trợ VA. Nhận vào số chính tùy liên kết. Chủ tài khoản xác nhận đã liên kết VPBank ngày 16/12. | Kiểm tra liên kết và loại số nhận thực tế trước khi cấu hình QR. Không suy ra hạn mức từ số đơn. |
| Webhook và HTTPS | Không thấy listener 443, cloudflared hay ngrok trên PATH. Chưa có endpoint SePay của Booking. | 8.3 dùng [Test mode hoặc CLI](https://developer.sepay.vn/vi/tien-ich-khac/test-mode/tao-webhook) với dữ liệu thử, kiểm tra HMAC, gửi lặp theo T09. 11.3 dùng HTTPS sẵn có hoặc tunnel miễn phí chỉ cho route cần thiết. Xác minh từ ngoài trước 12.1. |
| Google | Discovery accounts.google.com và JWKS www.googleapis.com/oauth2/v3/certs trả 200. Chưa có OAuth Client ID. | Đăng ký Web client đúng origin, cấu hình theo DEPLOYMENT.md. Test chữ ký cục bộ tại 7.4, tài khoản thật ở 12.2. |
| Email | Không có listener 1025. GreenMail trong test 7.3 hoạt động. Chưa có SMTP ngoài. | Dùng GreenMail khi phát triển. Chủ dự án kiểm tra quota và TLS của SMTP có sẵn, kiểm chứng hộp thư ở 12.2. |
| Ảnh | MVP lưu URL. Có tài nguyên frontend/public, chưa có kho upload bền vững. | 10.1 dùng thư mục trên volume máy triển khai, kiểm tra ghi, đọc sau restart và sao lưu cùng DB ở 11.4. |

Để đóng 6.4, ghi ngày, trạng thái xác nhận của chủ tài khoản và kết quả cấu hình từng mục còn thiếu vào #4. Không đưa OTP, thông tin nhận tiền, khóa hay nội dung thư vào bằng chứng. Kiểm thử tiền thật thuộc 12.1.
