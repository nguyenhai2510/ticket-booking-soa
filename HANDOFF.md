# HANDOFF — Bàn giao phiên làm việc

## 1. Thông tin bàn giao

- Cập nhật 18/12/2026, UTC+07 (Asia/Bangkok). 9.3, 9.4 và 10.1 đã triển khai; kiểm tra nhánh, commit và đồng bộ khi bắt đầu phiên mới.

## 2. Cách bắt đầu phiên mới

1. Đọc file này và yêu cầu mới nhất; bước gợi ý không tự cho phép bắt đầu công việc mới.
2. Kiểm tra nhánh, commit, thay đổi cục bộ; đối chiếu [plan.md](plan.md), [bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và issue Sprint. Bảo toàn thay đổi không liên quan.
3. Khi kết thúc hoặc có điểm ngắt quan trọng, cập nhật snapshot này theo [session-handoff](.agents/skills/session-handoff/SKILL.md); không ghi bí mật.

## 3. Trạng thái dự án

- EventPass là dự án outsourcing cho một ban tổ chức nhiều sự kiện, mục tiêu 22/12/2026, một người phát triển, ưu tiên 0 đồng. Phạm vi từ mở bán đến nhận QR vé và báo cáo, bàn giao để người nhận tự triển khai.
- **17/29 SubSprint đạt theo giai đoạn:** Sprint 6: 3/4, Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 1/4. 6.4 còn cấu hình dịch vụ và làm rõ phí vượt SePay. 8.4–10.1 đạt API/tích hợp giả lập; không đồng nghĩa nghiệm thu tiền thật hay trình duyệt.

## 4. Công việc đã thực hiện

- 10.2 đang làm: trạng thái tính từ lịch và tồn, hiển thị trong danh sách quản trị; API ADMIN thay sức chứa khóa cùng dòng tồn, không giảm dưới số đã giữ/phát. Chưa có UI chỉnh sức chứa, đổi ngày/địa điểm/hủy có xác nhận, lý do, lịch sử và email; chưa đạt 10.2. Trạng thái hoàn tất hiện lấy giờ bắt đầu vì chưa có giờ kết thúc; kiểm tra quy tắc này và điều kiện chặn bán khi tiếp tục.

- 10.1: form tạo sự kiện 5 bước, lưu nháp và xem trước, xuất bản có kiểm tra dữ liệu; ảnh lưu DB Event, nháp và ảnh chưa công khai chỉ ADMIN xem, nháp không giữ kho. Migration `2026-12-20-event-drafts.sql` bắt buộc; dữ liệu cũ được giữ trạng thái xuất bản. Sửa/xóa sự kiện xuất bản đang chặn để bảo toàn lịch sử; xem DEPLOYMENT.md, tiếp tục 10.2.

- 9.4: hàng đợi email ghi cùng giao dịch phát vé, gửi lại khi SMTP lỗi; ADMIN yêu cầu gửi lại qua API hoặc nút trên trang đơn. Migration `2026-12-19-ticket-email.sql` bắt buộc, mặc định tắt gửi thư; xem DEPLOYMENT.md. SMTP có thể gửi trùng thư nếu mất tiến trình sau khi SMTP nhận, không phát trùng vé.

- 9.3: phát vé trong giao dịch xác nhận tiền, mỗi dòng/số thứ tự duy nhất, QR bí mật ngẫu nhiên; tải PNG/PDF qua API chủ đơn/ADMIN. Bộ phục hồi chỉ tạo vé thiếu cho đơn CONFIRMED có giao dịch MATCHED. Migration `2026-12-19-issued-tickets.sql` bắt buộc trước khi chạy Booking; xem DEPLOYMENT.md.
- 9.2: checkout lấy thông tin QR cho chủ đơn, cho sao chép, hiển thị hạn theo giờ server, thăm dò trạng thái và chuyển trang khi xác nhận. Có cảnh báo đối soát, hủy, tìm lại đơn từ API trong hồ sơ và header không cache. Cấp QR mặc định tắt bằng `EVENTPASS_CHECKOUT_ENABLED`; chỉ bật với cấu hình giả lập trước Sprint 12. Xem DEPLOYMENT.md và migration chỉ mục checkout.
- 9.1: chọn nhiều hạng vé, giới hạn theo sự kiện; mobile có nút cố định và bảng chọn; xác nhận tên, điện thoại, email đã xác minh và tổng trước khi giữ. Booking lưu liên hệ, lấy email từ User và kiểm tra giá/tồn phía server. Migration contact và thay đổi hợp đồng API được ghi trong DEPLOYMENT.md.
- 8.4: webhook được ghi `PENDING` bền vững trước khi xử lý; tác vụ định kỳ phục hồi cả yêu cầu ADMIN. Tiền đúng hạn báo chậm sau hết hạn được thử giữ lại bằng ID kho riêng, an toàn với lệnh trả kho cũ. Không tự mở đơn khách hủy; dữ liệu cũ thiếu nguyên nhân không suy đoán.
- API ADMIN xem, liên kết và duyệt khoản hợp lệ khi đủ tiền và kho hoặc ghi xử lý ngoài hệ thống; lưu người, lý do, thời điểm, kết quả. Hai migration Booking phải chạy theo [DEPLOYMENT.md](DEPLOYMENT.md). Không tự cộng gộp khoản thiếu.
- Commit 9.3 `b9c01ad`, 9.4 `06123bb` và 10.1 `09c13e8` đã đẩy; đối chiếu issue #3, #7, #8 cùng Git để biết trạng thái đồng bộ mới nhất.

## 5. Kiểm thử và nghiệm thu

- 10.2 một phần: 11 test Event/PostgreSQL thử đạt, gồm quyền API đổi sức chứa, tồn sau giữ/trả và một lượt giảm sức chứa cạnh tranh giữ vé; frontend lint/build đạt. Chưa kiểm API mới qua Gateway hay trình duyệt, chưa có kiểm thử đổi/hủy và email.

- 10.1: 8 test Event trên PostgreSQL thử, 11 test Booking gọi Event HTTP thật qua adapter thử và 1 test khởi động Gateway đạt; migration chạy lặp, frontend build/lint đạt. Chưa thử toàn luồng qua Gateway hoặc trình duyệt. Tiến trình Event thử đã dừng.

- 9.4: 64 test Booking (3 opt-in bỏ qua), thêm 2 test SMTP GreenMail và rollback chạy riêng; kiểm lỗi SMTP, thử lại, phân quyền ADMIN, webhook lặp và hai worker cạnh tranh. Migration chạy lặp trên DB thử; frontend build/lint đạt. Chưa thử Gateway, browser hay SMTP thật.

- 9.3: PostgreSQL thử 55432, 62 test Booking (3 test liên dịch vụ opt-in bỏ qua ở lượt tổng), chạy riêng 11 test Event HTTP giả lập qua adapter đạt. Test 3 PNG giải mã khác nhau, PDF chứa QR tương ứng, bảo vệ owner/ADMIN, replay, rollback/phục hồi, đúng hạn báo chậm và ADMIN duyệt. Migration thử schema mới/chạy lặp; frontend build/lint đạt. Chưa thử qua Gateway, browser, quét bằng phần mềm ngoài hay tiền thật; `tsc` riêng vẫn lỗi cũ.
- 9.2: 59 test Booking chạy, 3 test liên dịch vụ opt-in bỏ qua; MockMvc/PostgreSQL kiểm quyền QR, số tiền/nội dung, hạn giữ, trạng thái, hủy/hết hạn, danh sách chủ đơn và gate mặc định. Migration chỉ mục thử mới/chạy lặp, Compose config, frontend build/lint đạt. Chưa thử browser, quét QR, API 9.2 xuyên Gateway hoặc SePay/tiền thật. `tsc` riêng còn lỗi đã có ở các phần khác.
- 9.1: 55 test Booking chạy, 3 test liên dịch vụ opt-in bỏ qua; test MockMvc/PostgreSQL mới và migration thử trên schema mới chạy lặp đạt. Frontend build/lint đạt. Typecheck độc lập báo lỗi đã có ở cấu hình và các phần khác; chưa thử UI trên trình duyệt hoặc API 9.1 xuyên Gateway. Checkout và QR thanh toán vẫn ở 9.2.
- PostgreSQL thử 55432, Java 21, Maven 3.9.14: **62 test Booking, 7 Event** đạt. MockMvc kiểm các giao dịch, quyền ADMIN, đồng thời và nhật ký. Booking test gọi HTTP Event thật thông qua adapter kiểm thử: mất phản hồi sau Event commit, instance xử lý mới phục hồi, 5 lượt tranh vé cuối, 5 lượt hai khoản cùng đơn; 5 lượt ADMIN tranh duyệt. Migration kiểm trên schema thử mới, chạy lặp, rồi rollback.
- Chưa thử API mới qua Gateway hoặc restart tiến trình thật; Event được gọi qua adapter thử thay vì Feign/Eureka. Chưa thử SePay thật, quét QR, tiền thật, SMTP/Google tương tác hay trình duyệt. Sprint 12 dành cho các nghiệm thu đó. Không mở thu tiền thật trước khi hoàn thiện phát vé và nghiệm thu.

## 6. Công việc còn dở và rủi ro

- 6.4: SePay Free/VPBank đã được người dùng xác nhận liên kết, chưa rõ phí vượt; OAuth, SMTP, HTTPS và lưu ảnh chưa được cấu hình/nghiệm thu. Email vé mặc định tắt đến khi cấu hình SMTP. Không mở QR tiền thật trước nghiệm thu.
- Thời gian SePay không có múi giờ được diễn giải theo Asia/Ho_Chi_Minh ở độ chính xác giây; giây trùng hạn chuyển REVIEW. Cần xác minh với tài khoản nhà cung cấp thật ở Sprint 12.
- Chuyển sang sổ kho phải dừng ghi, đối soát các đơn cũ trước migration; không tạo chứng cứ giữ kho giả. Xem [quy trình](docs/INVENTORY-UPGRADE.md).

## 7. Bước tiếp theo đề xuất

1. Tiếp tục 10.2 theo [plan.md](plan.md): UI sức chứa; điều kiện trạng thái/chặn bán; đổi/hủy có xác nhận, lý do, lịch sử và email bền vững đến các đơn liên quan; kiểm thử cạnh tranh, phục hồi và phân quyền trước khi đánh dấu đạt.
2. Chuẩn bị dữ liệu, tài khoản dịch vụ và lịch khôi phục/kiểm thử thực tế cho Sprint 12; không tự dùng dịch vụ trả phí.

## 8. Trạng thái workspace và môi trường

- Thay đổi có sẵn `frontend/package-lock.json` và file chưa theo dõi `docs/SPEC-DRIVEN-DEVELOPMENT.md` cần được giữ nguyên. README đã được cập nhật theo tiến độ; kiểm tra trạng thái mới nhất bằng Git.
- `eventpass-test-postgres` trên 127.0.0.1:55432 và `ticket-booking-postgres-dev` trên 5432 là môi trường phát triển. Maven cache từng dùng tại `booking-service/target/maven-cache`, có thể mất sau clean. Các migration mới chỉ chạy trên DB thử.

## 9. Quyết định và tài liệu quan trọng

- Giữ vé **5 phút**, xác minh email trước đặt vé, ưu tiên SePay Free, một ban tổ chức nhiều sự kiện. Ngoài phạm vi: tích hợp quét vé ngoài và hoàn tiền sau phát vé.
- Tài liệu: [SRD](docs/SRD.md), [SDD](docs/SDD.md), [ma trận kiểm thử](docs/TEST-PLAN.md), [kế hoạch](plan.md), [triển khai](DEPLOYMENT.md), [GitHub #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3). `docs/SPEC-DRIVEN-DEVELOPMENT.md` hiện chỉ ở workspace.
