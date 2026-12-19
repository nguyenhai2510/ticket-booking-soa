# HANDOFF — Bàn giao phiên làm việc

## 1. Thông tin bàn giao

- Cập nhật 19/12/2026, khoảng 13:00 UTC+07. 11.1 đạt theo giai đoạn API/tích hợp; 11.2 chờ người dùng duyệt giao diện. Kiểm tra nhánh, commit, trạng thái Git và issue #9/#3 khi bắt đầu phiên mới. 6.4 vẫn còn mở; chưa nghiệm thu tiền thật hay trình duyệt.

## 2. Cách bắt đầu phiên mới

1. Đọc file này và yêu cầu mới nhất; bước gợi ý không tự cho phép bắt đầu công việc mới.
2. Kiểm tra nhánh, commit, thay đổi cục bộ; đối chiếu [plan.md](plan.md), [bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và issue Sprint. Bảo toàn thay đổi không liên quan.
3. Khi kết thúc hoặc có điểm ngắt quan trọng, cập nhật snapshot này theo [session-handoff](.agents/skills/session-handoff/SKILL.md); không ghi bí mật.

## 3. Trạng thái dự án

- EventPass là dự án outsourcing cho một ban tổ chức nhiều sự kiện, mục tiêu 22/12/2026, một người phát triển, ưu tiên 0 đồng. Phạm vi từ mở bán đến nhận QR vé và báo cáo, bàn giao để người nhận tự triển khai.
- **21/29 SubSprint đạt theo giai đoạn:** Sprint 6: 3/4, Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 4/4, Sprint 11: 1/4. 6.4 còn cấu hình dịch vụ và làm rõ phí vượt SePay. API/tích hợp giả lập không đồng nghĩa nghiệm thu tiền thật hay trình duyệt.

## 4. Công việc đã thực hiện

- **11.1 đạt API/tích hợp theo giai đoạn:** dashboard và CSV tách REAL/DEMO/ACCEPTANCE, lọc sự kiện/ngày, đếm một lần đơn CONFIRMED có tiền vào MATCHED, xếp hạng, tồn theo hạng, vé giữ và khoản chờ. Kho lấy từ API Event; khoản chưa liên kết hiển thị riêng toàn hệ thống. CSV tạo lại theo cùng bộ lọc; dữ liệu thay đổi giữa hai lượt có thể làm kết quả khác. Tồn và vé giữ là ảnh chụp hiện tại, không có giao dịch phân tán giữa Event và Booking. Xem `docs/SDD.md`.
- **11.2 chờ người dùng duyệt giao diện:** Event có migration thương hiệu/banner; ADMIN xem trước, xác nhận, sửa theo phiên bản và tải ảnh; lưu nhật ký mỗi lần, trang công khai lấy cấu hình/chính sách/banner từ API. Bổ sung theme, favicon, logo, giảm chuyển động, menu quản trị mobile, policy và ảnh thay thế; các trang chuyển button, input, select, textarea sang component dùng chung. `frontend/share-server.mjs` trả HTML có metadata sự kiện cho bot không chạy JavaScript; cần cấu hình Node/Caddy trong `DEPLOYMENT.md`, chưa chạy trên môi trường triển khai. Chưa đóng 11.2 trước khi chủ dự án duyệt. Migration `event-service/migrations/2026-12-21-branding.sql` mới chạy trên DB thử; banner cũ localStorage không tự chuyển.
- Bổ sung bộ lọc đủ sáu danh mục đồng bộ biểu mẫu tạo sự kiện, hỗ trợ nhãn/dấu danh mục cũ và từ khóa; `npm run test:categories` có 2 test logic đạt, frontend lint/typecheck/build đạt. Chưa kiểm tương tác trên trình duyệt.
- Sửa màu thương hiệu sáng làm chữ khó đọc: giữ màu đã chọn cho nền nút, chọn chữ đen/trắng và dùng sắc chữ tối hơn cho nền sáng; trang ADMIN xem trước cả hai. `npm run test:brand` kiểm tương phản trên các màu mẫu; chưa thay cho kiểm tra giao diện thật.
- Metadata client dùng chung, tránh tiêu đề sự kiện bị thương hiệu ghi đè và xóa ảnh/URL cũ khi rời trang; chuyển ID sự kiện xóa dữ liệu cũ trước khi tải. `npm run test:metadata` có 2 test logic, lint/typecheck/build, 5 test share-server và test Gateway preview đạt; chưa kiểm chuyển trang trên trình duyệt.
- Quản trị banner dùng URL ảnh qua Gateway và ảnh thay thế, phân biệt lỗi tải với danh sách rỗng, có thử lại và chặn xóa lặp khi đang xử lý. Frontend lint/typecheck/build đạt; chưa kiểm trên trình duyệt.
- Biểu mẫu banner nhận thứ tự 0–10000 như API, có xác thực URL/tiêu đề; dialog chung có giới hạn chiều cao và cuộn trên màn hình nhỏ. `npm run test:banner` có 2 test xác thực đạt, lint/typecheck/build đạt; chưa kiểm mobile trên trình duyệt.
- Chuẩn bị [hướng dẫn duyệt 11.2](docs/UI-REVIEW-11.2.md): preview có 6 sự kiện công khai và 1 tài khoản ADMIN chưa khóa khi kiểm tra; dùng thông tin đăng nhập của bản sao, không lưu bí mật vào tài liệu. Chờ người dùng phản hồi giao diện.

- 10.4: bộ nạp chỉ thêm bảy sự kiện demo nhiều trạng thái, poster và bản nháp nghiệm thu riêng; không ghi đơn/giao dịch giả. Nạp lại không sửa các mẫu đã có hay tồn, collision rollback. `dataset` trên Event và đơn để Sprint 11 tách báo cáo; vé/giao dịch đã liên kết suy theo đơn, chưa liên kết chưa phân loại. Hai migration mới bắt buộc, mới áp dụng DB thử; [hướng dẫn](docs/DEMO-DATA.md). Nhãn demo không ngăn chuyển khoản thật: cần môi trường demo tách biệt.

- 10.3: trang ADMIN tra cứu, lọc và xem đơn, vé, giao dịch; gửi lại email vé, hủy đơn chờ có xác nhận/lý do/nhật ký và xử lý đối soát. Trang người dùng bổ sung khóa/mở khóa và lịch sử. ADMIN hủy dùng abandon/tombstone để chống yêu cầu giữ đến muộn, từ chối khi khoản tiền vào chưa xử lý. Migration `2026-12-20-admin-operations.sql` bắt buộc trên DB Booking, mới chạy DB thử; xem DEPLOYMENT.md.

- 10.2: trạng thái theo giờ bắt đầu/kết thúc, lịch và tồn; ADMIN chỉnh sức chứa, thay lịch/địa điểm hoặc hủy với xác nhận, lý do và lịch sử. Event ghi hàng đợi bền vững, Booking nhận chống lặp và gửi email thử lại; gửi mặc định tắt. Sự kiện hủy vẫn công khai trạng thái, chặn giữ mới/QR, tiền sau hủy vào REVIEW. Hai migration mới bắt buộc, chỉ chạy trên DB thử; sự kiện cũ chưa có giờ kết thúc cần ADMIN bổ sung. Xem DEPLOYMENT.md.

- 10.1: form tạo sự kiện 5 bước, lưu nháp và xem trước, xuất bản có kiểm tra dữ liệu; ảnh lưu DB Event, nháp và ảnh chưa công khai chỉ ADMIN xem, nháp không giữ kho. Migration `2026-12-20-event-drafts.sql` bắt buộc; dữ liệu cũ được giữ trạng thái xuất bản. Không xóa sự kiện xuất bản để bảo toàn lịch sử.

- 9.4: hàng đợi email ghi cùng giao dịch phát vé, gửi lại khi SMTP lỗi; ADMIN yêu cầu gửi lại qua API hoặc nút trên trang đơn. Migration `2026-12-19-ticket-email.sql` bắt buộc, mặc định tắt gửi thư; xem DEPLOYMENT.md. SMTP có thể gửi trùng thư nếu mất tiến trình sau khi SMTP nhận, không phát trùng vé.

- 9.3: phát vé trong giao dịch xác nhận tiền, mỗi dòng/số thứ tự duy nhất, QR bí mật ngẫu nhiên; tải PNG/PDF qua API chủ đơn/ADMIN. Bộ phục hồi chỉ tạo vé thiếu cho đơn CONFIRMED có giao dịch MATCHED. Migration `2026-12-19-issued-tickets.sql` bắt buộc trước khi chạy Booking; xem DEPLOYMENT.md.
- 9.2: checkout lấy thông tin QR cho chủ đơn, cho sao chép, hiển thị hạn theo giờ server, thăm dò trạng thái và chuyển trang khi xác nhận. Có cảnh báo đối soát, hủy, tìm lại đơn từ API trong hồ sơ và header không cache. Cấp QR mặc định tắt bằng `EVENTPASS_CHECKOUT_ENABLED`; chỉ bật với cấu hình giả lập trước Sprint 12. Xem DEPLOYMENT.md và migration chỉ mục checkout.
- 9.1: chọn nhiều hạng vé, giới hạn theo sự kiện; mobile có nút cố định và bảng chọn; xác nhận tên, điện thoại, email đã xác minh và tổng trước khi giữ. Booking lưu liên hệ, lấy email từ User và kiểm tra giá/tồn phía server. Migration contact và thay đổi hợp đồng API được ghi trong DEPLOYMENT.md.
- 8.4: webhook được ghi `PENDING` bền vững trước khi xử lý; tác vụ định kỳ phục hồi cả yêu cầu ADMIN. Tiền đúng hạn báo chậm sau hết hạn được thử giữ lại bằng ID kho riêng, an toàn với lệnh trả kho cũ. Không tự mở đơn khách hủy; dữ liệu cũ thiếu nguyên nhân không suy đoán.
- API ADMIN xem, liên kết và duyệt khoản hợp lệ khi đủ tiền và kho hoặc ghi xử lý ngoài hệ thống; lưu người, lý do, thời điểm, kết quả. Hai migration Booking phải chạy theo [DEPLOYMENT.md](DEPLOYMENT.md). Không tự cộng gộp khoản thiếu.
- Commit 10.2 `78a5d1f`, 10.3 `6384700` và 10.4 `8f41b8e` đã gộp vào `main` bằng fast-forward; đối chiếu issue #3, #8 cùng Git để biết trạng thái đồng bộ mới nhất.

## 5. Kiểm thử và nghiệm thu

- 11.1: 83 test Booking không lỗi, 6 ca liên dịch vụ opt-in bỏ qua; sau thay đổi cuối kiểm thử báo cáo PostgreSQL/MockMvc và Feign với Event HTTP giả lập đều đạt, frontend lint/build đạt. Kiểm đơn ba vé/350.000, giao dịch lặp, quyền, bộ lọc, phân loại, tồn, CSV và tên chứa công thức. Chưa kiểm Event thật qua Eureka, toàn luồng Gateway, browser hay tiền thật. Container `eventpass-test-postgres` đã khởi động cho bài thử.
- 11.2: Event 20 test không lỗi, 1 bỏ qua sau sửa audit; migration thử chạy lặp. Frontend lint, typecheck, build và 5 test HTTP share-server đạt, kiểm HTML Vite build không chạy JS, metadata escape, ảnh, bản nháp, lỗi API. Kiểm phân quyền, ảnh/logo/favicon, phiên bản cũ, xác nhận, nhật ký và CRUD banner. Test `npm run test:share:live` chỉ đọc qua Gateway/Event/PostgreSQL preview đối chiếu title, tên thương hiệu, URL, HEAD của 6 sự kiện và 404 đạt; hướng dẫn trong DEPLOYMENT.md. Chưa kiểm Caddy/HTTPS, browser, mobile hay khôi phục.

- 10.4: Event 18 test PostgreSQL thử đạt, test seed và API chạy lại sau thay đổi cuối; kiểm nạp lại, giữ nguyên chỉnh sửa/tồn, rollback collision và nhãn chỉ đọc. Booking 81 test, 6 opt-in bỏ qua, không lỗi; API tạo đơn chụp nhãn từ Event giả lập. Migration chạy lặp, frontend lint/build đạt. Chưa thử Gateway, browser, SePay hay tiền thật; không coi nhãn là bằng chứng tiền giả.

- 10.3: 89 test Booking/PostgreSQL thử đạt gồm 5 lần hủy ADMIN cạnh tranh webhook, quyền, tìm/lọc/phân trang, nhật ký, lỗi kho thử lại và tombstone qua Event HTTP thật dùng adapter. User 13 test đạt; frontend lint/build và migration chạy lặp đạt. Lượt chạy song song đầu chạm giới hạn kết nối PostgreSQL; chạy lại tuần tự với pool thử 6 đạt. Chưa thử qua Gateway, browser, SMTP thật hay tiền thật.

- 10.2: 17 test Event/PostgreSQL, 14 test tồn chạy lại sau thay đổi cuối; Booking 69 test (3 opt-in bỏ qua), 15 test liên dịch vụ/email chạy riêng qua adapter HTTP tới Event thật và GreenMail. Kiểm phân quyền, đổi/hủy, trả kho, 5 lượt tranh hủy/giữ, chuyển sau hủy, nhận/ack lặp và SMTP lỗi thử lại. Frontend lint/build, migration chạy lặp đạt; chưa kiểm qua Gateway, browser, SMTP thật hay tiền thật.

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

1. Chuẩn bị môi trường xem giao diện và mời chủ dự án duyệt 11.2; sửa theo phản hồi, sau đó cập nhật #9/#3. Kiểm thử trình duyệt tại Sprint 12, kiểm metadata sau cấu hình Caddy/HTTPS, khôi phục thương hiệu ở 11.4.
2. Chuẩn bị dữ liệu, tài khoản dịch vụ và lịch khôi phục/kiểm thử thực tế cho Sprint 12; không tự dùng dịch vụ trả phí.

## 8. Trạng thái workspace và môi trường

- Trước checkpoint 11.2 đang ở `codex/sprint-11-report`, 11.1 là commit `46c0b3b`, đã push, chưa gộp `main`; kiểm tra Git và issue sau khi tiếp tục. Thay đổi có sẵn `frontend/package-lock.json` và `docs/SPEC-DRIVEN-DEVELOPMENT.md` cần được giữ nguyên.
- Bản sao preview database trong container dev được tạo ở phiên chạy localhost; dữ liệu gốc được giữ nguyên. Trạng thái các tiến trình localhost cần kiểm tra lại. Hai thay đổi có sẵn `frontend/package-lock.json` và `docs/SPEC-DRIVEN-DEVELOPMENT.md` không thuộc 11.1, bảo toàn khi commit.
- `eventpass-test-postgres` trên 127.0.0.1:55432 và `ticket-booking-postgres-dev` trên 5432 là môi trường phát triển. Maven cache từng dùng tại `booking-service/target/maven-cache`, có thể mất sau clean. Hai migration phân loại mới chỉ chạy trên DB thử; seed chỉ chạy trong schema thử cô lập, chưa nạp vào DB vận hành.
- 19/12 khoảng 13:02: đã bật preview tại `http://localhost:5173`, frontend/Gateway và bốn dịch vụ dùng các DB bản sao `eventpass_preview_*`, không dùng DB gốc. Migration thương hiệu đã áp dụng lên `eventpass_preview_event`; API thương hiệu và danh sách 6 sự kiện qua Gateway trả 200, CORS localhost 5173 đạt. QR checkout tắt; không nghiệm thu tiền thật. Các tiến trình có thể dừng sau phiên, cần kiểm tra lại; log và script tạm ở `booking-service/target/`. Cấu hình/ảnh thay đổi tại preview chỉ nằm trong bản sao, không chuyển tự động sang môi trường bàn giao.

## 9. Quyết định và tài liệu quan trọng

- Giữ vé **5 phút**, xác minh email trước đặt vé, ưu tiên SePay Free, một ban tổ chức nhiều sự kiện. Ngoài phạm vi: tích hợp quét vé ngoài và hoàn tiền sau phát vé.
- Tài liệu: [SRD](docs/SRD.md), [SDD](docs/SDD.md), [ma trận kiểm thử](docs/TEST-PLAN.md), [kế hoạch](plan.md), [triển khai](DEPLOYMENT.md), [GitHub #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3). `docs/SPEC-DRIVEN-DEVELOPMENT.md` hiện chỉ ở workspace.
