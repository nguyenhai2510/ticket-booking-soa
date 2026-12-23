# HANDOFF — Bàn giao phiên làm việc

## 1. Thông tin bàn giao

- 24/12/2026 · Kết thúc phiên trên main. [Mốc mã và tài liệu 3df6fb0](https://github.com/nguyenhai2510/ticket-booking-soa/commit/3df6fb0e5134d843cb5ddee177630870975ef08e) gồm hồi quy, đo tải, biểu tượng cục bộ và bộ đóng gói. Chủ dự án đã duyệt 12.3 cục bộ. Tiến độ **25/29**, Sprint 12 đạt **1/4**. [12.4](docs/BAN-GIAO.md) chờ người nhận và chủ dự án nghiệm thu. Chưa mở thu tiền thật.
- Gói thử `releases/EventPass-v1.0.0-rc.1.zip` và tệp SHA-256 chỉ ở máy cục bộ. SHA-256 của gói đã thử là `cb0e45c30773a9cd63171ae669951c37ca751d468a753520377aaefa873a602f`. Gói được tạo trước khi cập nhật tài liệu cuối phiên và có ba thuộc tính devOptional cục bộ. Khi đóng gói lại dùng checksum mới. Chưa tạo Git tag hoặc GitHub Release.
- Khi tiếp quản, đối chiếu HEAD với origin/main và kiểm tra #3, #10 theo [plan.md](plan.md). Mốc trước khi đẩy là a05157c. #9 đã đóng theo giai đoạn. Giữ #3 và #10 mở đến khi đủ tiêu chí.

## 2. Cách bắt đầu phiên mới

1. Đọc file này và yêu cầu mới nhất; bước gợi ý không tự cho phép bắt đầu công việc mới.
2. Kiểm tra nhánh, commit, thay đổi cục bộ; đối chiếu [plan.md](plan.md), [bảng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3) và issue Sprint. Bảo toàn thay đổi không liên quan.
3. Khi kết thúc hoặc có điểm ngắt quan trọng, cập nhật snapshot này theo [session-handoff](.agents/skills/session-handoff/SKILL.md); không ghi bí mật.

## 3. Trạng thái dự án

- EventPass là dự án outsourcing cho một ban tổ chức nhiều sự kiện, mục tiêu 22/12/2026, một người phát triển, ưu tiên 0 đồng. Phạm vi từ mở bán đến nhận QR vé và báo cáo, bàn giao để người nhận tự triển khai.
- **25/29 SubSprint đạt theo giai đoạn:** Sprint 6: 3/4, Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 4/4, Sprint 11: 4/4, Sprint 12: 1/4. 6.4 còn cấu hình dịch vụ và làm rõ phí vượt SePay. API/tích hợp giả lập không đồng nghĩa nghiệm thu tiền thật hay hành trình trình duyệt.

## 4. Công việc đã thực hiện

- 12.4 · scripts/package-source.ps1 tạo ZIP kèm SHA-256 từ mã trong workspace theo danh sách tệp. Đã đối chiếu 372 tệp, loại .env, tài khoản, bản nháp riêng và đầu ra build. Dựng lại từ ZIP thử trong thư mục mới trên cùng máy, 5 JAR, frontend build/lint/typecheck, 15 test frontend, Chrome acceptance, regression-api và regression-ui đạt. ZIP cuối chỉ khác ba tệp tài liệu. Chưa chạy trên máy người nhận.

- 23/12 · Thêm [bộ hồi quy 12.2](docs/PAYMENT-SIMULATOR.md#hồi-quy-sprint-122) cho tài khoản, quyền, đối soát, vòng đời đơn và Chrome, kèm 11 ảnh trong docs/evidence/12.2.

- 22–23/12 · [Payment Simulator](docs/PAYMENT-SIMULATOR.md) theo yêu cầu chạy demo khi chưa đăng nhập SePay. ADMIN mô phỏng sáu kịch bản cho đơn DEMO, dùng chung xử lý giao dịch và phát vé. Profile payment-demo và cờ bật riêng, chặn cấu hình thanh toán thật. Có trình khởi chạy Windows x64 dùng PostgreSQL, SMTP và tài khoản tạm riêng, không phụ thuộc Docker.

- 21/12 · **11.4 đạt kiểm thử tích hợp cục bộ**. [Sao lưu và phục hồi](docs/BACKUP-RESTORE.md) gồm lịch systemd mẫu 02:00 giờ Việt Nam, dừng ghi, ba dump PostgreSQL và checksum. Diễn tập T14 cô lập giữ 7/8 bộ tăng tốc, phục hồi ba DB sạch, đối chiếu SQL và API qua Gateway đạt. Lịch thật chưa bật, chưa đo 7 ngày, chưa xác nhận mục tiêu 24 giờ trên VPS.

- **11.3 đạt cục bộ:** Compose có frontend Node phục vụ SPA/metadata, Gateway và các backend; tất cả cổng host bind loopback, Caddy host định tuyến. Có file cấu hình ví dụ, script migration fresh/upgrade, bảng nền cho DB trống, guard branding, tài liệu [triển khai](docs/DEPLOYMENT-11.3.md), [API](docs/API.md), hướng dẫn VPS, đối soát, chuyển giao, demo tunnel. `.env` cũ đang được Git theo dõi: không đưa bí mật vào đó; cấu hình thật dùng file bị bỏ qua và `--env-file` rõ ràng. Dependency frontend đã cập nhật trên lockfile, bảo toàn ba thay đổi có sẵn của người dùng trong workspace.
- **11.1 đạt API/tích hợp theo giai đoạn:** dashboard và CSV tách REAL/DEMO/ACCEPTANCE, lọc sự kiện/ngày, đếm một lần đơn CONFIRMED có tiền vào MATCHED, xếp hạng, tồn theo hạng, vé giữ và khoản chờ. Kho lấy từ API Event; khoản chưa liên kết hiển thị riêng toàn hệ thống. CSV tạo lại theo cùng bộ lọc; dữ liệu thay đổi giữa hai lượt có thể làm kết quả khác. Tồn và vé giữ là ảnh chụp hiện tại, không có giao dịch phân tán giữa Event và Booking. Xem `docs/SDD.md`.
- **11.2 đạt theo giai đoạn, người dùng đã duyệt giao diện:** Event có migration thương hiệu/banner; ADMIN xem trước, xác nhận, sửa theo phiên bản và tải ảnh; lưu nhật ký mỗi lần, trang công khai lấy cấu hình/chính sách/banner từ API. Bổ sung theme, favicon, logo, giảm chuyển động, menu quản trị mobile, policy và ảnh thay thế; các trang chuyển button, input, select, textarea sang component dùng chung. `frontend/share-server.mjs` trả HTML có metadata sự kiện cho bot không chạy JavaScript; cần cấu hình Node/Caddy trong `DEPLOYMENT.md`, chưa chạy trên môi trường triển khai. Migration `event-service/migrations/2026-12-21-branding.sql` mới chạy trên DB thử và bản sao preview; banner cũ localStorage không tự chuyển.
- Bổ sung bộ lọc đủ sáu danh mục đồng bộ biểu mẫu tạo sự kiện, hỗ trợ nhãn/dấu danh mục cũ và từ khóa; `npm run test:categories` có 2 test logic đạt, frontend lint/typecheck/build đạt. Chưa kiểm tương tác trên trình duyệt.
- Sửa màu thương hiệu sáng làm chữ khó đọc: giữ màu đã chọn cho nền nút, chọn chữ đen/trắng và dùng sắc chữ tối hơn cho nền sáng; trang ADMIN xem trước cả hai. `npm run test:brand` kiểm tương phản trên các màu mẫu; chưa thay cho kiểm tra giao diện thật.
- Metadata client dùng chung, tránh tiêu đề sự kiện bị thương hiệu ghi đè và xóa ảnh/URL cũ khi rời trang; chuyển ID sự kiện xóa dữ liệu cũ trước khi tải. `npm run test:metadata` có 2 test logic, lint/typecheck/build, 5 test share-server và test Gateway preview đạt; chưa kiểm chuyển trang trên trình duyệt.
- Quản trị banner dùng URL ảnh qua Gateway và ảnh thay thế, phân biệt lỗi tải với danh sách rỗng, có thử lại và chặn xóa lặp khi đang xử lý. Frontend lint/typecheck/build đạt; chưa kiểm trên trình duyệt.
- Biểu mẫu banner nhận thứ tự 0–10000 như API, có xác thực URL/tiêu đề; dialog chung có giới hạn chiều cao và cuộn trên màn hình nhỏ. `npm run test:banner` có 2 test xác thực đạt, lint/typecheck/build đạt; chưa kiểm mobile trên trình duyệt.
- [Hướng dẫn duyệt 11.2](docs/UI-REVIEW-11.2.md): preview có 6 sự kiện công khai và 1 tài khoản ADMIN chưa khóa khi kiểm tra; người dùng đã xác nhận duyệt giao diện.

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

- 23/12 · Đã sửa biểu tượng bằng Material Symbols cục bộ. Build, lint, typecheck, kiểm tra MIME và Chrome chặn kết nối ngoài đạt. [12.3](docs/TEST-PLAN.md#sprint-123) đạt 100/100 xem và giữ, p95 lần lượt 239,41 và 1.822,79 ms. 100 vé, tồn 4.900. T07 không bán vượt và không giữ dở đơn hai hạng.

- 12.2 · 133 test Maven đạt, không bỏ qua. Hai lượt API và UI trên DB mới đạt. Khởi động lại Booking giữ nguyên hạn, sau 5 phút trả kho, tiền muộn vào REVIEW. SMTP 451 rồi ADMIN gửi lại không phát thêm vé. Chrome xác minh và khôi phục qua thư cục bộ, từ chối JWT cũ. Chạy lại 12.1 đạt. Xem [phạm vi và lỗi mở](docs/TEST-PLAN.md#sprint-122).

- 12.1 · [Hai lượt mô phỏng](docs/TEST-PLAN.md#sprint-121) đạt từ tạo sự kiện qua API đến đặt vé trên Chrome, đóng trang, xác nhận khi khách vắng mặt, đăng nhập lại, tải PNG/PDF và đối chiếu CSV. Đã dừng phiên 14173 và PostgreSQL 55437. Phiên demo cũ 4173 vẫn trả HTTP 200. #3 và #10 còn mở, đã ghi kết quả mô phỏng.
- Simulator · Đạt 5/5 test chuyên biệt, lint/typecheck/build hai chế độ, đăng nhập qua Gateway, giữ vé bằng API, kiểm tra giao dịch trùng, tải PNG/PDF, SMTP cục bộ, hai phiên Chrome kiểm tra từ checkout tới trang thành công. Chi tiết trong docs/TEST-PLAN.md. Chưa nghiệm thu giao dịch thật hoặc toàn bộ Sprint 12.

- 11.4 · Docker nội bộ, PostgreSQL 15 nguồn/đích riêng và image ep113clean. Từ chối sai DB, client đang kết nối, khóa, bộ hỏng và đích có dữ liệu. Phục hồi đủ đơn, giao dịch, vé, kho, tài khoản, ảnh, banner và chính sách. Gửi lại ID giả qua Gateway giữ nguyên một giao dịch, một vé và tồn 99. Diễn tập khoảng 88 giây gồm cả 8 lần sao lưu và khởi động dịch vụ. Điều phối dừng/chạy lại chỉ thử với Docker giả. Đã dọn container và volume thử, không lưu bản sao vận hành.

- 21/12 · **11.3 đạt mức API/tích hợp cục bộ**. Dựng sáu image từ bản sao mã trong Git index kèm Dockerfile cố định digest, dùng cache Docker và cấu hình mẫu. Đã thử lại migration PostgreSQL 15 cô lập. Stack dùng DB thử có sẵn, cổng thử loopback và Caddy với CA nội bộ. Eureka báo bốn ứng dụng UP. Kiểm tra HTTPS với Origin, SPA, JavaScript, 401, thương hiệu, sự kiện, metadata và ảnh đạt sau khi Gateway cập nhật registry. Chưa kiểm máy VPS mới, chứng chỉ công khai, tunnel, dịch vụ thật hoặc trình duyệt. Chưa phát hành phiên bản 11.3.

- 11.3: Trên PostgreSQL thử rỗng, migration fresh/upgrade chạy, fresh từ chối schema không rỗng, upgrade từ chối đơn còn giữ và bảo toàn đơn; User 13 test, Event 20 test (1 bỏ qua), Booking 84 test (6 bỏ qua) đạt với Hibernate validate, test branding guard 3 ca và cấu hình env 1 ca đạt. Frontend container build, lint/typecheck, test logic và phục vụ SPA/metadata đạt; `npm audit` trên lockfile thử báo 0 cảnh báo. Stack Compose 6 container dùng DB thử, đăng ký/đăng nhập giả, API công khai/quyền, metadata, Caddy HTTP và HTTPS tự ký đạt. Caddyfile production/demo đã kiểm tra cấu hình; chưa xác minh VPS, DNS, chứng chỉ công khai, tunnel, SMTP/Google/SePay thật hoặc phục hồi.
- 11.1: 83 test Booking không lỗi, 6 ca liên dịch vụ opt-in bỏ qua; sau thay đổi cuối kiểm thử báo cáo PostgreSQL/MockMvc và Feign với Event HTTP giả lập đều đạt, frontend lint/build đạt. Kiểm đơn ba vé/350.000, giao dịch lặp, quyền, bộ lọc, phân loại, tồn, CSV và tên chứa công thức. Chưa kiểm Event thật qua Eureka, toàn luồng Gateway, browser hay tiền thật. Container `eventpass-test-postgres` đã khởi động cho bài thử.
- 11.2: Event 20 test không lỗi, 1 bỏ qua sau sửa audit; migration thử chạy lặp. Lần cuối frontend lint, typecheck, build, 8 test logic và 5 test HTTP share-server đạt, kiểm HTML Vite build không chạy JS, metadata escape, ảnh, bản nháp, lỗi API. Kiểm phân quyền, ảnh/logo/favicon, phiên bản cũ, xác nhận, nhật ký và CRUD banner. Test `npm run test:share:live` chỉ đọc qua Gateway/Event/PostgreSQL preview đối chiếu title, tên thương hiệu, URL, HEAD của 6 sự kiện và 404 đạt; hướng dẫn trong DEPLOYMENT.md. Người dùng đã duyệt giao diện; chưa nghiệm thu hành trình browser/mobile, Caddy/HTTPS hay khôi phục.

- 10.4: Event 18 test PostgreSQL thử đạt, test seed và API chạy lại sau thay đổi cuối; kiểm nạp lại, giữ nguyên chỉnh sửa/tồn, rollback collision và nhãn chỉ đọc. Booking 81 test, 6 opt-in bỏ qua, không lỗi; API tạo đơn chụp nhãn từ Event giả lập. Migration chạy lặp, frontend lint/build đạt. Chưa thử Gateway, browser, SePay hay tiền thật; không coi nhãn là bằng chứng tiền giả.

- 10.3: 89 test Booking/PostgreSQL thử đạt gồm 5 lần hủy ADMIN cạnh tranh webhook, quyền, tìm/lọc/phân trang, nhật ký, lỗi kho thử lại và tombstone qua Event HTTP thật dùng adapter. User 13 test đạt; frontend lint/build và migration chạy lặp đạt. Lượt chạy song song đầu chạm giới hạn kết nối PostgreSQL; chạy lại tuần tự với pool thử 6 đạt. Chưa thử qua Gateway, browser, SMTP thật hay tiền thật.

- 10.2: 17 test Event/PostgreSQL, 14 test tồn chạy lại sau thay đổi cuối; Booking 69 test (3 opt-in bỏ qua), 15 test liên dịch vụ/email chạy riêng qua adapter HTTP tới Event thật và GreenMail. Kiểm phân quyền, đổi/hủy, trả kho, 5 lượt tranh hủy/giữ, chuyển sau hủy, nhận/ack lặp và SMTP lỗi thử lại. Frontend lint/build, migration chạy lặp đạt; chưa kiểm qua Gateway, browser, SMTP thật hay tiền thật.

- 10.1: 8 test Event trên PostgreSQL thử, 11 test Booking gọi Event HTTP thật qua adapter thử và 1 test khởi động Gateway đạt; migration chạy lặp, frontend build/lint đạt. Chưa thử toàn luồng qua Gateway hoặc trình duyệt. Tiến trình Event thử đã dừng.

- 9.4: 64 test Booking (3 opt-in bỏ qua), thêm 2 test SMTP GreenMail và rollback chạy riêng; kiểm lỗi SMTP, thử lại, phân quyền ADMIN, webhook lặp và hai worker cạnh tranh. Migration chạy lặp trên DB thử; frontend build/lint đạt. Chưa thử Gateway, browser hay SMTP thật.

- 9.3: PostgreSQL thử 55432, 62 test Booking (3 test liên dịch vụ opt-in bỏ qua ở lượt tổng), chạy riêng 11 test Event HTTP giả lập qua adapter đạt. Test 3 PNG giải mã khác nhau, PDF chứa QR tương ứng, bảo vệ owner/ADMIN, replay, rollback/phục hồi, đúng hạn báo chậm và ADMIN duyệt. Migration thử schema mới/chạy lặp; frontend build/lint đạt. Chưa thử qua Gateway, browser, quét bằng phần mềm ngoài hay tiền thật; `tsc` riêng vẫn lỗi cũ.
- 9.2: 59 test Booking chạy, 3 test liên dịch vụ opt-in bỏ qua; MockMvc/PostgreSQL kiểm quyền QR, số tiền/nội dung, hạn giữ, trạng thái, hủy/hết hạn, danh sách chủ đơn và gate mặc định. Migration chỉ mục thử mới/chạy lặp, Compose config, frontend build/lint đạt. Chưa thử browser, quét QR, API 9.2 xuyên Gateway hoặc SePay/tiền thật. `tsc` riêng còn lỗi đã có ở các phần khác.
- 9.1: 55 test Booking chạy, 3 test liên dịch vụ opt-in bỏ qua; test MockMvc/PostgreSQL mới và migration thử trên schema mới chạy lặp đạt. Frontend build/lint đạt. Typecheck độc lập báo lỗi đã có ở cấu hình và các phần khác; chưa thử UI trên trình duyệt hoặc API 9.1 xuyên Gateway. Checkout và QR thanh toán vẫn ở 9.2.
- PostgreSQL thử 55432, Java 21, Maven 3.9.14: **62 test Booking, 7 Event** đạt. MockMvc kiểm các giao dịch, quyền ADMIN, đồng thời và nhật ký. Booking test gọi HTTP Event thật thông qua adapter kiểm thử: mất phản hồi sau Event commit, instance xử lý mới phục hồi, 5 lượt tranh vé cuối, 5 lượt hai khoản cùng đơn; 5 lượt ADMIN tranh duyệt. Migration kiểm trên schema thử mới, chạy lặp, rồi rollback.
- Ghi nhận ở lần thử Sprint 8 trước đây, chưa thử API mới qua Gateway hoặc restart tiến trình thật, Event được gọi qua adapter thử thay vì Feign/Eureka. Chưa thử SePay thật, quét QR, tiền thật, SMTP/Google tương tác hay trình duyệt. Sprint 12 dành cho các nghiệm thu đó. Không mở thu tiền thật trước khi hoàn thiện phát vé và nghiệm thu.

## 6. Công việc còn dở và rủi ro

- 6.4: SePay Free/VPBank đã được người dùng xác nhận liên kết, chưa rõ phí vượt; OAuth, SMTP ngoài và HTTPS công khai chưa nghiệm thu. Ảnh lưu trong Event DB đã thử phục hồi. Cần xác minh VPBank VA và trường subAccount trước khi thu tiền. Email vé mặc định tắt đến khi cấu hình SMTP. Không mở QR tiền thật trước nghiệm thu.
- Thời gian SePay không có múi giờ được diễn giải theo Asia/Ho_Chi_Minh ở độ chính xác giây; giây trùng hạn chuyển REVIEW. Cần xác minh với tài khoản nhà cung cấp thật ở Sprint 12.
- Chuyển sang sổ kho phải dừng ghi, đối soát các đơn cũ trước migration; không tạo chứng cứ giữ kho giả. Xem [quy trình](docs/INVENTORY-UPGRADE.md).

## 7. Bước tiếp theo đề xuất

1. Bên nhận kiểm tra checksum, dựng lại gói trên máy mới và thực hiện danh sách kiểm tra trong docs/BAN-GIAO.md. Còn Google tương tác, hộp thư ngoài và các ca chưa chạy lại của 12.2.
2. Khi chủ tài khoản sẵn sàng, hoàn tất 6.4, xác minh hình thức liên kết VPBank, cấu hình SePay, OAuth, SMTP và HTTPS. Dựng từ bản phát hành trên máy mới, thử khoản nhỏ do chủ tài khoản chọn và đối chiếu vé, email, CSV trước khi đóng 12.1.
3. Ghi quyết định nghiệm thu T18 của chủ dự án và phạm vi còn hoãn. Chưa đóng #3 khi chưa có duyệt bàn giao.

## 8. Trạng thái workspace và môi trường

- 00:19 ngày 24/12 · Demo thường tại http://127.0.0.1:4173/ trả HTTP 200. Trước đó xác minh hai vai trò đăng nhập được, 6 sự kiện DEMO và một sự kiện đang mở bán. Giữ phiên chạy để người dùng trải nghiệm. Kiểm tra lại trước khi dùng, không dừng nếu còn cần dữ liệu tạm. Xem [hướng dẫn](docs/PAYMENT-SIMULATOR.md). Các phiên nghiệm thu 14173 và DB thử 55432, 55437 đã dừng.
- Người dùng đã dừng yêu cầu thay giao diện bằng dữ liệu thật để kết thúc phiên. Chưa nhập dữ liệu sự kiện thật. Chỉ tiếp tục khi có yêu cầu mới và nguồn dữ liệu phù hợp.
- Giữ riêng bản nháp docs/SPEC-DRIVEN-DEVELOPMENT.md và ba thay đổi devOptional trong frontend/package-lock.json. Phần thêm material-symbols đã vào 3df6fb0. Đã xuất riêng frontend từ Git index, npm ci, build và typecheck đạt. Không đưa tài khoản tạm, tệp môi trường thật hay ZIP lên Git.

## 9. Quyết định và tài liệu quan trọng

- Giữ vé **5 phút**, xác minh email trước đặt vé, ưu tiên SePay Free, một ban tổ chức nhiều sự kiện. Ngoài phạm vi: tích hợp quét vé ngoài và hoàn tiền sau phát vé.
- Tài liệu: [SRD](docs/SRD.md), [SDD](docs/SDD.md), [ma trận kiểm thử](docs/TEST-PLAN.md), [kế hoạch](plan.md), [triển khai](DEPLOYMENT.md), [GitHub #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3). `docs/SPEC-DRIVEN-DEVELOPMENT.md` hiện chỉ ở workspace.
