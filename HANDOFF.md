# HANDOFF — Bàn giao EventPass

## 1. Thông tin bàn giao

25/12/2026 01:22 +0700 · Nhánh `main` (mốc phát hành `35dab90`, tag `v1.0.0` tại `298a1a0`). Đã hoàn thành toàn bộ **29/29 SubSprint (100%)**, đóng gói và xác minh giải nén sạch bản bàn giao cuối `EventPass-v1.0.0.zip` (379 tệp, SHA-256 `40d57921a8b6ad786b450b8071ca0039e1b67bd27e99cb19b6cf566f5bd9a9fc`) với quyết định **CHẤP NHẬN T18** theo ủy quyền toàn quyền của chủ dự án. Đã đẩy `main` và tag `v1.0.0` lên `origin`, đồng bộ bảng nội dung chính và đóng [Bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3), [Sprint 6 #4](https://github.com/nguyenhai2510/ticket-booking-soa/issues/4) và [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10). Bản bàn giao kết thúc phiên này được commit và đẩy lên `origin/main`.

## 2. Cách bắt đầu phiên mới

Đọc yêu cầu mới nhất, [README](README.md) và [plan.md](plan.md). Chạy `git status -sb`, `git log -2 --oneline` và `git ls-remote origin refs/heads/main`. Kiểm tra các issue ở mục 9. Giữ nguyên thay đổi riêng và gói trong `releases/` nếu còn dùng.

## 3. Trạng thái dự án

**29/29 SubSprint hoàn thành (100%)** (Sprint 6: 4/4, Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 4/4, Sprint 11: 4/4, Sprint 12: 4/4). Bản bàn giao cuối `v1.0.0` đã được chấp nhận T18. Các cờ thu tiền thật (`EVENTPASS_CHECKOUT_ENABLED=false`) và gửi email vé tự động (`EVENTPASS_TICKET_MAIL_ENABLED=false`) giữ mặc định tắt cho tới khi bên nhận cấu hình hạ tầng sản xuất.

## 4. Công việc đã thực hiện

- Trong phiên 24–25/12: đóng gói & kiểm thử sạch `v1.0.0-rc.2` (`56d8334`, bổ sung `System.IO.Compression` vào `scripts/package-source.ps1` cho PowerShell 5.1); chốt SubSprint 6.4 đạt bằng phương án mã QR thanh toán tĩnh VPBank 0 đồng và đóng Sprint 6 `#4` (`623e794`).
- Hoàn tất kiểm thử hồi quy chốt `v1.0.0` trên nền `623e794` cho cả 5 module backend Maven, frontend (`lint`/`typecheck`/`build` + 17/17 unit test) và toàn bộ luồng E2E/acceptance qua Gateway trên Chrome.
- Tăng [VERSION](VERSION) lên `v1.0.0`, cập nhật [docs/BAN-GIAO.md](docs/BAN-GIAO.md) (ghi quyết định **CHẤP NHẬN T18**), [docs/TEST-PLAN.md](docs/TEST-PLAN.md), [README.md](README.md), [plan.md](plan.md) và [HANDOFF.md](HANDOFF.md) (`35dab90`, tag `v1.0.0`).
- Chạy `scripts/package-source.ps1` tạo `releases/EventPass-v1.0.0.zip` và `releases/EventPass-v1.0.0.zip.sha256` (giữ nguyên `rc.1` và `rc.2`). Không đưa ảnh QR, cấu hình cá nhân, `HANDOFF.md`, `SPEC-DRIVEN-DEVELOPMENT.md` hay ảnh đệm showcase vào ZIP.
- Đóng Issue `#10` (4/4), đồng bộ lại bảng nội dung chính của [Bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) lên **29/29 (100%)** (Sprint 6: 4/4, Sprint 12: 4/4) và đóng `#3`.

## 5. Kiểm thử và nghiệm thu

- **Backend Maven (25/12, 5 module tuần tự, JDK 21.0.11, PostgreSQL 17.12 tạm cổng 55432):** 126 ca chạy / 119 đạt / 0 lỗi / 7 bỏ qua theo cờ opt-in (`eureka-server` 1/1, `user-service` 13/13, `event-service` 20/21 + 1, `booking-service` 84/90 + 6, `api-gateway` 1/1).
- **Frontend (25/12, Node 24.18.0):** `lint`, `typecheck`, `build` và **17/17** unit test đạt (`categories`, `brand`, `metadata`, `banner`, `share`, `serve`, `vietqr`).
- **E2E & Acceptance (25/12, Chrome headless, PostgreSQL 17, Gateway 18080, Vite 14173):** `--acceptance --regression` (5/5 đạt gồm đăng ký/xác minh/reset, restart Booking, hết hạn tự nhiên 5 phút, thanh toán trễ REVIEW, SMTP 451 + gửi lại), `regression-api.mjs` (4/4), `regression-ui.mjs` (5/5 desktop & mobile), `acceptance.mjs` (4/4 `PASS stock and CSV`, sự kiện `6e5f9ee9-2837-4054-85eb-606c58f378b7`, đơn `e450a717-a9ac-4e6a-a745-f6d674397a0b`, 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20) và `--acceptance --accounts` (1/1); dừng sạch môi trường tạm.
- **Đóng gói & kiểm thử giải nén sạch `v1.0.0`:** `releases/EventPass-v1.0.0.zip` gồm **379 tệp**, SHA-256 `40d57921a8b6ad786b450b8071ca0039e1b67bd27e99cb19b6cf566f5bd9a9fc` khớp `.sha256`, 0 tệp nhạy cảm/cục bộ, `VERSION` bên trong ZIP là `v1.0.0`. Giải nén độc lập vào thư mục sạch: dựng đủ 5 JAR backend (`.\mvnw.cmd package -DskipTests`), `npm ci`, frontend `lint`/`typecheck`/`build` + **17/17** test đạt, và `--acceptance` đạt 4/4 `PASS stock and CSV` (sự kiện `af9ade88-b3ac-49b5-8235-bd8d6f8e99dd`, đơn `a39d6e03-4630-4b5c-9bb8-b01eb1c5c8df`, 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20); đã dừng sạch và xóa thư mục giải nén tạm.

## 6. Công việc còn dở và rủi ro

- **Ranh giới vận hành sau bàn giao:** QR VPBank tĩnh có thể chuyển tiền thật; không chuyển tiền trong demo và không công bố ảnh QR hay thông tin ngân hàng. Bên nhận tự cấu hình VPS/HTTPS công khai, SMTP ngoài, Google OAuth, lịch sao lưu thực tế và SePay (nếu mở thu tiền thật) trước khi bật `EVENTPASS_CHECKOUT_ENABLED` và `EVENTPASS_TICKET_MAIL_ENABLED`.

## 7. Bước tiếp theo đề xuất

1. Gửi `releases/EventPass-v1.0.0.zip` và `releases/EventPass-v1.0.0.zip.sha256` kèm [docs/BAN-GIAO.md](docs/BAN-GIAO.md) cho bên nhận bàn giao.
2. Khi triển khai sản xuất, làm theo [docs/DEPLOYMENT-11.3.md](docs/DEPLOYMENT-11.3.md), [docs/BACKUP-RESTORE.md](docs/BACKUP-RESTORE.md) và [DEPLOYMENT.md](DEPLOYMENT.md).

## 8. Trạng thái workspace và môi trường

- Các cổng cục bộ (4173, 8080, 14173, 18080, 55432, 55437) hiện không chạy dịch vụ nền; mọi phiên kiểm thử đã dừng sạch.
- Giữ ngoài commit bản nháp `docs/SPEC-DRIVEN-DEVELOPMENT.md` và ba chỉnh sửa `devOptional` có sẵn trong `frontend/package-lock.json`. `releases/` chứa `rc.1`, `rc.2` và `v1.0.0` (không theo dõi trong Git). Không đưa tệp cấu hình ngân hàng, ảnh cục bộ, tài khoản, ZIP hoặc bí mật vào Git.

## 9. Quyết định và tài liệu quan trọng

Đã đồng bộ GitHub ngày 25/12/2026: đẩy `main` và tag `v1.0.0` lên `origin`; đóng [Sprint 12 #10](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10) (4/4) và [Bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) (**29/29 = 100%**). [Sprint 6 #4](https://github.com/nguyenhai2510/ticket-booking-soa/issues/4) và [Sprint 11 #9](https://github.com/nguyenhai2510/ticket-booking-soa/issues/9) đã đóng trước đó. Xem [hồ sơ bàn giao v1.0.0](docs/BAN-GIAO.md), [bằng chứng kiểm thử](docs/TEST-PLAN.md), [triển khai](docs/DEPLOYMENT-11.3.md), [phục hồi](docs/BACKUP-RESTORE.md), [nâng cấp kho](docs/INVENTORY-UPGRADE.md) và [quy trình bàn giao](.agents/skills/session-handoff/SKILL.md).
