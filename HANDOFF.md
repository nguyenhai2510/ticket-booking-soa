# HANDOFF — Bàn giao EventPass

## 1. Thông tin bàn giao

24/12/2026 15:45 +0700 · Nhánh `main`. Mốc tính năng `029d1f6`. Lúc ghi, GitHub main ở `3f668e9`. Bản bàn giao này được commit sau tính năng và trước lần push cùng phiên. Xác minh lại GitHub trước khi tiếp tục.

## 2. Cách bắt đầu phiên mới

Đọc yêu cầu mới nhất, [README](README.md) và [plan.md](plan.md). Chạy `git status -sb`, `git log -2 --oneline` và `git ls-remote origin refs/heads/main`. Kiểm tra các issue ở mục 9. Giữ nguyên thay đổi riêng và dữ liệu demo nếu còn dùng.

## 3. Trạng thái dự án

**25/29 SubSprint đạt theo giai đoạn**, Sprint 12 đạt 1/4. Chủ dự án duyệt đo tải 12.3 cục bộ. 6.4, 12.1, 12.2 và 12.4 còn mở. Chưa nghiệm thu thu tiền thật hoặc triển khai công khai.

## 4. Công việc đã thực hiện

- [Showcase](docs/PAYMENT-SIMULATOR.md#trải-nghiệm-sự-kiện-có-thật) có bảy sự kiện từ nguồn công khai. Lịch trải nghiệm, giá, kho và vé đều là DEMO. Cập nhật trang chủ, chi tiết, hồ sơ và điều hướng đăng nhập ADMIN.
- [Thanh toán thử](docs/PAYMENT-SIMULATOR.md#qr-và-xác-nhận-thủ-công-trong-demo) dùng ảnh VPBank riêng trên máy để tạo VietQR theo đơn. Máy chủ Vite lấy số tiền qua Gateway. ADMIN tra bằng nội dung 25 ký tự, tự đối chiếu và xác nhận để phát vé thử. Không cần SePay. Nếu không cấu hình ảnh thì dùng QR văn bản.

## 5. Kiểm thử và nghiệm thu

Windows, Node 24, Chrome, DB và SMTP tạm. Đạt 17 kiểm thử frontend, typecheck, lint, build và kiểm tra diff. Build cảnh báo kích thước chunk. ZXing đọc đúng QR ở hai kích thước màn hình. Đã kiểm tra quyền truy cập ẩn danh, tra đơn, ADMIN xác nhận và khách thấy vé. Xem [bằng chứng và giới hạn](docs/TEST-PLAN.md#kiểm-tra-vietqr-cục-bộ-ngày-24122026). Chưa chạy lại toàn bộ hồi quy backend hoặc dựng gói mới sau thay đổi.

## 6. Công việc còn dở và rủi ro

**QR VPBank có thể chuyển tiền thật**, kể cả ảnh chụp khi đơn đã hết hạn. Không chuyển tiền trong demo. Chưa kiểm tra bằng ứng dụng ngân hàng, chưa có đối soát số dư. Không công bố ảnh QR, tài khoản hoặc cấu hình riêng. Kiểm tra quyền sử dụng ảnh sự kiện trước khi công bố. Gói [rc.1](docs/BAN-GIAO.md) cũ chưa chứa tính năng mới. Chưa tạo tag hoặc Release mới.

## 7. Bước tiếp theo đề xuất

1. Nếu tiếp tục demo, chủ tài khoản quét xem trước, kiểm tra người nhận, số tiền và nội dung của hai đơn khác nhau rồi thoát trước khi xác nhận chuyển. Kiểm tra ADMIN tìm đúng từng đơn.
2. Trước khi nghiệm thu thật, hoàn tất 6.4, xác minh VPBank VA, phí và cấu hình SePay, OAuth, SMTP, HTTPS. Hoàn thành các ca còn thiếu của 12.1 và 12.2 theo [kế hoạch kiểm thử](docs/TEST-PLAN.md).
3. Khi chốt phạm vi 12.4, tạo lại ZIP và SHA-256, kiểm tra trên máy nhận và ghi quyết định T18 trước khi đóng đợt.

## 8. Trạng thái workspace và môi trường

- Khoảng 15:42 ngày 24/12, cổng 4173 và 8080 đang lắng nghe. Giữ [phiên showcase](http://127.0.0.1:4173/) chạy. Kiểm tra lại trước khi dùng. Dừng trình chạy có thể mất dữ liệu tạm.
- Giữ ngoài commit bản nháp `docs/SPEC-DRIVEN-DEVELOPMENT.md` và ba chỉnh sửa `devOptional` có sẵn trong `frontend/package-lock.json`. Không đưa tệp cấu hình ngân hàng, ảnh cục bộ, tài khoản, ZIP hoặc bí mật vào Git.

## 9. Quyết định và tài liệu quan trọng

Đã kiểm tra GitHub ngày 24/12. [Bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10) mở. [Sprint 11 #9](https://github.com/nguyenhai2510/ticket-booking-soa/issues/9) đã đóng theo giai đoạn. Xem [triển khai](docs/DEPLOYMENT-11.3.md), [phục hồi](docs/BACKUP-RESTORE.md), [nâng cấp kho](docs/INVENTORY-UPGRADE.md) và [quy trình bàn giao](.agents/skills/session-handoff/SKILL.md).
