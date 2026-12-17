# HANDOFF — Bàn giao phiên làm việc

## 1. Thông tin bàn giao

- Cập nhật: 18/12/2026 khoảng 00:41, UTC+07:00 (Asia/Bangkok).
- Nhánh: `codex/sprint-7-auth`; commit triển khai trước bàn giao: `cbb0373` (`feat: process simulated SePay payment webhooks`). Chưa merge vào `main`.
- Người dùng đã yêu cầu commit và đẩy file bàn giao, `AGENTS.md` cùng skill. Khi tiếp quản, dùng `git status -sb` và đối chiếu nhánh từ xa để xác nhận commit và tình trạng đồng bộ thực tế; commit ghi chính file này không thể tự chứa mã hash của nó.

## 2. Cách bắt đầu phiên mới

1. Đọc file này và yêu cầu mới nhất của người dùng; làm theo yêu cầu đó, không tự bắt đầu mã hóa chỉ vì có bước đề xuất.
2. Kiểm tra nhánh, commit và `git status`; bảo toàn các thay đổi cục bộ có sẵn.
3. Đọc [kế hoạch](plan.md), [bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và issue Sprint liên quan khi GitHub khả dụng. Nếu không khớp, đối chiếu bằng chứng mới nhất và ghi rõ khác biệt.
4. Cập nhật bàn giao này khi kết thúc phiên hoặc tại điểm ngắt quan trọng. Xem skill [session-handoff](.agents/skills/session-handoff/SKILL.md).

## 3. Trạng thái dự án

- EventPass là dự án outsourcing cho một ban tổ chức nhiều sự kiện; mục tiêu bàn giao 22/12/2026, một người phát triển, ưu tiên dịch vụ 0 đồng. Trọn luồng dự kiến từ mở bán, chuyển khoản, nhận QR vé đến báo cáo; người nhận tự triển khai được.
- 18/12: **11/29 SubSprint đạt theo giai đoạn**. Sprint 6: 3/4; Sprint 7: 5/5; Sprint 8: 3/4. [Bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và [Sprint 8 #6](https://github.com/nguyenhai2510/ticket-booking-soa/issues/6) đã đối chiếu trong phiên này.
- 8.1–8.3 đạt mức API/tích hợp, SePay dùng dữ liệu giả lập. 8.4 đối soát chưa bắt đầu. [6.4 #4](https://github.com/nguyenhai2510/ticket-booking-soa/issues/4) còn mở: đã xác nhận SePay Free và liên kết VPBank, chưa rõ kiểm soát phí vượt mức; OAuth Google, SMTP, HTTPS và lưu ảnh còn cần cấu hình/kiểm tra.

## 4. Công việc đã thực hiện trong phiên

- Hoàn tất kiểm thử giả lập 8.3 và ca webhook cạnh tranh hủy/hết hạn để đóng 8.2; cập nhật GitHub sau từng SubSprint. Mã ở [commit cbb0373](https://github.com/nguyenhai2510/ticket-booking-soa/commit/cbb0373) trên nhánh hiện tại.
- Tạo API thông tin/URL QR thanh toán cho chủ đơn và webhook SePay: xác thực API Key, chống trùng ID, đối chiếu tài khoản/ngân hàng, chiều, tiền, mã, thời điểm và chứng cứ kho. Các giao dịch chưa khớp lưu `REVIEW`; lỗi gọi kho trả lỗi để có thể thử lại.
- Thống nhất mẫu và quy trình bàn giao với người dùng; tạo file này, bổ sung quy tắc vào `AGENTS.md` và tạo skill dự án `session-handoff`. Người dùng yêu cầu commit và đẩy riêng các file đó.

## 5. Kiểm thử và nghiệm thu

| Nội dung | Kết quả | Môi trường và giới hạn |
|---|---|---|
| Booking / Event / Gateway | 37 / 6 / 1 test đạt tại các lần kiểm thử gần nhất | PostgreSQL thử cổng 55432; test Booking gồm hai ca webhook cạnh tranh hủy/hết hạn lặp 10 lần mỗi ca với Event giả lập |
| `scripts/check-booking-82.ps1` | 20 yêu cầu tranh 10 vé: 10 thành công, 10 bị từ chối | Qua Gateway, Event và PostgreSQL thử |
| `scripts/check-sepay-83.ps1` | Đạt thông tin QR, khóa sai, webhook trùng, cạnh tranh hủy và hết hạn | HTTP qua Gateway, Event và PostgreSQL thử; tài khoản, khóa và webhook đều giả lập |
| Preflight sổ kho | Đạt khi không có đơn mở; chặn đơn mở trong giao dịch thử tự hoàn tác | Migration sổ kho chỉ chạy trên DB thử; xem [hướng dẫn](docs/INVENTORY-UPGRADE.md) |

- Chưa thử SePay thật, quét QR, chuyển tiền thật, SMTP/Google tương tác hoặc hành trình trên trình duyệt. Không mở thu tiền thật khi chưa hoàn thiện phát vé, đối soát và nghiệm thu.
- Sprint 6–11: API và kiểm thử tích hợp với dữ liệu thử; kiểm thử trình duyệt và giao dịch thật giá nhỏ dồn sang Sprint 12. Không có test mã mới trong lượt viết tài liệu bàn giao này.

## 6. Công việc còn dở và rủi ro

- **8.4:** tiền đúng hạn báo chậm sau khi trả kho phải thử giữ lại đủ; nếu không đủ kho, sai mã/số tiền, chuyển thừa/lặp hoặc quá hạn thì chuyển đối soát. ADMIN xử lý có lý do, người, thời điểm và kết quả. Không tự mở lại đơn khách đã chủ động hủy. Xem [SRD](docs/SRD.md), [thiết kế](docs/SDD.md) và [ma trận kiểm thử](docs/TEST-PLAN.md).
- QR thanh toán chỉ mới có API; UI sao chép/checkout thuộc 9.2. Phát mỗi vé QR và gửi thư thuộc 9.3–9.4; chưa đủ luồng giao vé sau thanh toán.
- Webhook SePay hiện diễn giải `transactionDate` không có múi giờ theo `Asia/Ho_Chi_Minh`, ở độ chính xác giây; giây trùng hạn đưa vào đối soát. Cần xác minh điều kiện nhà cung cấp/tài khoản khi tích hợp thực tế.
- Chuyển sang sổ kho: phải dừng ghi và đối soát các đơn cũ đang xử lý trước nâng cấp, không suy đoán hoặc tạo chứng cứ giữ kho. Migration SePay và sổ kho chỉ mới áp dụng DB thử; xem [DEPLOYMENT.md](DEPLOYMENT.md) và [quy trình chuyển đổi](docs/INVENTORY-UPGRADE.md).

## 7. Bước tiếp theo đề xuất

1. Khi người dùng yêu cầu tiếp tục: đọc issue Sprint 8 và triển khai **8.4**, gồm đối soát giao dịch bất thường, thử giữ lại đủ vé khi báo chậm hợp lệ và lưu lịch sử thao tác ADMIN; kiểm thử API/tích hợp với dữ liệu thử theo tiêu chí trong `plan.md`.
2. Sau mỗi SubSprint đạt, ghi kết quả, giới hạn, commit/PR vào issue Sprint và [bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3). Chỉ đánh dấu hoàn tất khi đủ bằng chứng theo giai đoạn.
3. Tiếp tục Sprint 9–12 theo kế hoạch; rà soát nguy cơ deadline và điều kiện 6.4 khi triển khai thực tế.

## 8. Trạng thái workspace và môi trường

- Trước lượt viết bàn giao: `README.md` và `frontend/package-lock.json` đã sửa; `AGENTS.md` và `docs/SPEC-DRIVEN-DEVELOPMENT.md` chưa được Git theo dõi. README và tài liệu Spec-Driven Development là công việc tài liệu từ phiên trước; không tự hoàn nguyên hoặc đưa `frontend/package-lock.json` vào commit khác.
- Commit bàn giao được yêu cầu chỉ gồm `HANDOFF.md`, `AGENTS.md` và `.agents/skills/session-handoff/`. `README.md`, `frontend/package-lock.json` và `docs/SPEC-DRIVEN-DEVELOPMENT.md` vẫn là thay đổi cục bộ ngoài phạm vi commit này; đầu phiên sau kiểm tra lại `git status` vì trạng thái có thể thay đổi.
- Lúc khoảng 00:35 UTC+07 ngày 18/12, Docker có `eventpass-test-postgres` trên `127.0.0.1:55432` và `ticket-booking-postgres-dev` trên cổng 5432; không thấy các cổng ứng dụng 8761, 8080–8083 đang lắng nghe. Đây chỉ là ảnh chụp, phải kiểm tra lại trước khi dùng. DB thử có dữ liệu do các bài thử tạo ra; không nhầm với DB thật.
- Maven Wrapper từng lỗi trong môi trường sandbox; bản Maven 3.9.14 đã dùng được với cache sao chép trong `booking-service/target/maven-cache`. Đây là thư mục build tạm, có thể không còn sau khi clean. Xem [README](README.md) và `plan.md` trước khi chạy.

## 9. Quyết định và tài liệu quan trọng

- Giữ vé **5 phút**; xác minh email trước khi tạo đơn; ưu tiên SePay Free; một đơn vị tổ chức nhiều sự kiện. Không tích hợp quét vé ngoài hoặc hoàn tiền sau phát vé trong đợt này.
- Không ghi bí mật, OTP, token, API key hoặc số tài khoản thật vào file dự án. Tên biến cấu hình và hướng dẫn có trong [DEPLOYMENT.md](DEPLOYMENT.md).
- Tài liệu: `docs/SPEC-DRIVEN-DEVELOPMENT.md` hiện chỉ có ở workspace, chưa có trên GitHub; [SRD](docs/SRD.md), [thiết kế hệ thống](docs/SDD.md), [kiểm thử](docs/TEST-PLAN.md), [kế hoạch](plan.md) và [GitHub #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3).
