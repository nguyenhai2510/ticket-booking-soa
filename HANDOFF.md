# HANDOFF — Bàn giao EventPass

## 1. Thông tin bàn giao

25/12/2026 00:36 +0700 · Nhánh `main`. Đã chốt SubSprint 6.4 (26/29 SubSprint đạt) theo xác nhận của chủ dự án về phương án mã QR thanh toán tĩnh VPBank (0 đồng), không sửa code. Bản `v1.0.0-rc.2` đã kiểm thử sạch ở `56d8334`. Bản bàn giao này được commit cùng cập nhật tài liệu 6.4 và đẩy lên `origin/main` kèm đóng Issue #4 và cập nhật #3. Xác minh lại GitHub trước khi tiếp tục.

## 2. Cách bắt đầu phiên mới

Đọc yêu cầu mới nhất, [README](README.md) và [plan.md](plan.md). Chạy `git status -sb`, `git log -2 --oneline` và `git ls-remote origin refs/heads/main`. Kiểm tra các issue ở mục 9. Giữ nguyên thay đổi riêng và gói trong `releases/` nếu còn dùng.

## 3. Trạng thái dự án

**26/29 SubSprint đạt theo giai đoạn** (Sprint 6 hoàn thành 4/4, Sprint 12 đạt 1/4). Chủ dự án duyệt đo tải 12.3 cục bộ và chốt 6.4 bằng QR thanh toán tĩnh VPBank. Chỉ còn **12.1, 12.2 và 12.4** mở. Chưa nghiệm thu thu tiền thật hoặc triển khai công khai.

## 4. Công việc đã thực hiện

- Ghi nhận quyết định của chủ dự án ngày 25/12 chốt **SubSprint 6.4 đạt** nhờ phương án mã QR thanh toán tĩnh VPBank (0 đồng, không cần SePay); cập nhật [docs/EXTERNAL-SERVICES.md](docs/EXTERNAL-SERVICES.md), [plan.md](plan.md), [README.md](README.md), [docs/BAN-GIAO.md](docs/BAN-GIAO.md), đóng Issue `#4` và cập nhật Bảng `#3`.
- Tăng [VERSION](VERSION) lên `v1.0.0-rc.2`, sửa `scripts/package-source.ps1` cho PowerShell 5.1 và đóng gói `releases/EventPass-v1.0.0-rc.2.zip` + `.sha256` (giữ nguyên `rc.1` cũ). Không đưa ảnh QR, cấu hình cá nhân hay ảnh đệm showcase vào ZIP.

## 5. Kiểm thử và nghiệm thu

- Giải nén sạch `EventPass-v1.0.0-rc.2.zip` (379 tệp, SHA-256 khớp, 0 tệp nhạy cảm) trên Windows x64, Node 24.18.0: dựng đủ 5 JAR backend qua Maven Wrapper, `npm ci` cho `frontend` và `scripts/payment-demo`, đạt `lint`, `typecheck`, `build` (cảnh báo chunk 750,54 kB > 500 kB) và **17/17** kiểm thử frontend (gồm `vietqr.test.mjs`).
- Chạy `--acceptance` trên bản giải nén (PostgreSQL 17 tạm, Gateway 18080, Vite 14173, Chrome headless): đạt `PASS stock and CSV` (sự kiện `9dda501d-c0a0-4aab-b38a-9e05502ad0a7`, đơn `73bc1aa6-03db-48f7-a157-c0c7902a91dd`, đóng checkout, đăng nhập mới, 2 PNG khác nhau + 2 PDF, 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20; dừng sạch DB tạm).
- Đối chiếu gói `releases/EventPass-v1.0.0-rc.2.zip` cuối cùng khớp toàn bộ tệp ngoài tài liệu với bản đã thử. Chưa chạy trên máy nhận, chưa chạy lại Maven test sau `029d1f6` (không đổi mã Java).

## 6. Công việc còn dở và rủi ro

**QR VPBank có thể chuyển tiền thật**, kể cả ảnh chụp khi đơn đã hết hạn. Không chuyển tiền trong demo. Chưa kiểm tra bằng ứng dụng ngân hàng, chưa có đối soát số dư. Không công bố ảnh QR, tài khoản hoặc cấu hình riêng. Kiểm tra quyền sử dụng ảnh sự kiện trước khi công bố. Chưa tạo Git tag hoặc Release công khai. Chưa ghi quyết định T18.

## 7. Bước tiếp theo đề xuất

1. Gửi `releases/EventPass-v1.0.0-rc.2.zip` và `.sha256` để người nhận kiểm tra giải nén, dựng và chạy thử trên máy nhận theo [docs/BAN-GIAO.md](docs/BAN-GIAO.md).
2. Nếu tiếp tục demo VietQR, chủ tài khoản quét xem trước hai đơn khác nhau trên app ngân hàng (kiểm tra người nhận, số tiền, nội dung 25 ký tự rồi thoát trước khi xác nhận chuyển) và kiểm tra ADMIN tìm đúng từng đơn.
3. Trước khi đóng đợt bàn giao, hoàn tất các ca còn thiếu của 12.1 và 12.2 (cấu hình SMTP/OAuth/HTTPS nếu triển khai công khai) theo [kế hoạch kiểm thử](docs/TEST-PLAN.md), rồi ghi quyết định T18.

## 8. Trạng thái workspace và môi trường

- Các cổng cục bộ (4173, 8080, 14173, 18080) hiện không chạy dịch vụ nền; phiên `--acceptance` đã dừng sạch.
- Giữ ngoài commit bản nháp `docs/SPEC-DRIVEN-DEVELOPMENT.md` và ba chỉnh sửa `devOptional` có sẵn trong `frontend/package-lock.json`. `releases/` chứa cả `rc.1` và `rc.2` (không theo dõi trong Git). Không đưa tệp cấu hình ngân hàng, ảnh cục bộ, tài khoản, ZIP hoặc bí mật vào Git.

## 9. Quyết định và tài liệu quan trọng

Đã đồng bộ GitHub ngày 25/12. [Sprint 6 #4](https://github.com/nguyenhai2510/ticket-booking-soa/issues/4) đã đóng (4/4). [Bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10) mở. [Sprint 11 #9](https://github.com/nguyenhai2510/ticket-booking-soa/issues/9) đã đóng theo giai đoạn. Xem [hồ sơ bàn giao rc.2](docs/BAN-GIAO.md), [triển khai](docs/DEPLOYMENT-11.3.md), [phục hồi](docs/BACKUP-RESTORE.md), [nâng cấp kho](docs/INVENTORY-UPGRADE.md) và [quy trình bàn giao](.agents/skills/session-handoff/SKILL.md).
