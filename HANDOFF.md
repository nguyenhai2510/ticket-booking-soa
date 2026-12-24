# HANDOFF — Bàn giao EventPass

## 1. Thông tin bàn giao

24/12/2026 21:20 +0700 · Nhánh `main`. Đã đóng gói và kiểm thử bản `v1.0.0-rc.2` trên nền `6902bef` (gồm tính năng `029d1f6`). Bản bàn giao này được commit cùng cập nhật tài liệu `rc.2` và đẩy lên `origin/main` kèm cập nhật Issue #3, #10. Xác minh lại GitHub trước khi tiếp tục.

## 2. Cách bắt đầu phiên mới

Đọc yêu cầu mới nhất, [README](README.md) và [plan.md](plan.md). Chạy `git status -sb`, `git log -2 --oneline` và `git ls-remote origin refs/heads/main`. Kiểm tra các issue ở mục 9. Giữ nguyên thay đổi riêng và gói trong `releases/` nếu còn dùng.

## 3. Trạng thái dự án

**25/29 SubSprint đạt theo giai đoạn**, Sprint 12 đạt 1/4. Chủ dự án duyệt đo tải 12.3 cục bộ. 6.4, 12.1, 12.2 và 12.4 còn mở. Chưa nghiệm thu thu tiền thật hoặc triển khai công khai.

## 4. Công việc đã thực hiện

- Tăng [VERSION](VERSION) lên `v1.0.0-rc.2`, cập nhật [hồ sơ bàn giao](docs/BAN-GIAO.md), [README](README.md), [plan.md](plan.md) và [kế hoạch kiểm thử](docs/TEST-PLAN.md#đóng-gói-và-kiểm-thử-v100-rc2-ngày-24122026). Sửa `scripts/package-source.ps1` nạp thêm `System.IO.Compression` để chạy được trên Windows PowerShell 5.1.
- Đóng gói mới `releases/EventPass-v1.0.0-rc.2.zip` và `.sha256` (giữ nguyên `rc.1` cũ trong `releases/`), gồm [showcase](docs/PAYMENT-SIMULATOR.md#trải-nghiệm-sự-kiện-có-thật) 7 sự kiện và [VietQR VPBank theo đơn kèm ADMIN xác nhận thủ công](docs/PAYMENT-SIMULATOR.md#qr-và-xác-nhận-thủ-công-trong-demo). Không đưa ảnh QR, cấu hình cá nhân hay ảnh đệm showcase vào ZIP.
- Đồng bộ tiến độ ngày 24/12 lên [Bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10).

## 5. Kiểm thử và nghiệm thu

- Giải nén sạch `EventPass-v1.0.0-rc.2.zip` (379 tệp, SHA-256 khớp, 0 tệp nhạy cảm) trên Windows x64, Node 24.18.0: dựng đủ 5 JAR backend qua Maven Wrapper, `npm ci` cho `frontend` và `scripts/payment-demo`, đạt `lint`, `typecheck`, `build` (cảnh báo chunk 750,54 kB > 500 kB) và **17/17** kiểm thử frontend (gồm `vietqr.test.mjs`).
- Chạy `--acceptance` trên bản giải nén (PostgreSQL 17 tạm, Gateway 18080, Vite 14173, Chrome headless): đạt `PASS stock and CSV` (sự kiện `9dda501d-c0a0-4aab-b38a-9e05502ad0a7`, đơn `73bc1aa6-03db-48f7-a157-c0c7902a91dd`, đóng checkout, đăng nhập mới, 2 PNG khác nhau + 2 PDF, 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20; dừng sạch DB tạm).
- Đối chiếu gói `releases/EventPass-v1.0.0-rc.2.zip` cuối cùng khớp toàn bộ tệp ngoài tài liệu với bản đã thử. Chưa chạy trên máy nhận, chưa chạy lại Maven test sau `029d1f6` (không đổi mã Java).

## 6. Công việc còn dở và rủi ro

**QR VPBank có thể chuyển tiền thật**, kể cả ảnh chụp khi đơn đã hết hạn. Không chuyển tiền trong demo. Chưa kiểm tra bằng ứng dụng ngân hàng, chưa có đối soát số dư. Không công bố ảnh QR, tài khoản hoặc cấu hình riêng. Kiểm tra quyền sử dụng ảnh sự kiện trước khi công bố. Chưa tạo Git tag hoặc Release công khai. Chưa ghi quyết định T18.

## 7. Bước tiếp theo đề xuất

1. Gửi `releases/EventPass-v1.0.0-rc.2.zip` và `.sha256` để người nhận kiểm tra giải nén, dựng và chạy thử trên máy nhận theo [docs/BAN-GIAO.md](docs/BAN-GIAO.md).
2. Nếu tiếp tục demo VietQR, chủ tài khoản quét xem trước hai đơn khác nhau trên app ngân hàng (kiểm tra người nhận, số tiền, nội dung 25 ký tự rồi thoát trước khi xác nhận chuyển) và kiểm tra ADMIN tìm đúng từng đơn.
3. Trước khi nghiệm thu thật, hoàn tất 6.4 (VPBank VA, phí SePay, OAuth, SMTP, HTTPS), các ca còn thiếu của 12.1 và 12.2 theo [kế hoạch kiểm thử](docs/TEST-PLAN.md), rồi ghi quyết định T18 trước khi đóng đợt.

## 8. Trạng thái workspace và môi trường

- Các cổng cục bộ (4173, 8080, 14173, 18080) hiện không chạy dịch vụ nền; phiên `--acceptance` đã dừng sạch.
- Giữ ngoài commit bản nháp `docs/SPEC-DRIVEN-DEVELOPMENT.md` và ba chỉnh sửa `devOptional` có sẵn trong `frontend/package-lock.json`. `releases/` chứa cả `rc.1` và `rc.2` (không theo dõi trong Git). Không đưa tệp cấu hình ngân hàng, ảnh cục bộ, tài khoản, ZIP hoặc bí mật vào Git.

## 9. Quyết định và tài liệu quan trọng

Đã đồng bộ GitHub ngày 24/12. [Bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10) mở. [Sprint 11 #9](https://github.com/nguyenhai2510/ticket-booking-soa/issues/9) đã đóng theo giai đoạn. Xem [hồ sơ bàn giao rc.2](docs/BAN-GIAO.md), [triển khai](docs/DEPLOYMENT-11.3.md), [phục hồi](docs/BACKUP-RESTORE.md), [nâng cấp kho](docs/INVENTORY-UPGRADE.md) và [quy trình bàn giao](.agents/skills/session-handoff/SKILL.md).
