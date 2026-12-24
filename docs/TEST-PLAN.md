# EventPass · Ma trận kiểm thử và nghiệm thu

[SRD](SRD.md) · [SDD](SDD.md) · [Tiến độ](../plan.md)

## Phạm vi theo giai đoạn

**Sprint 6–11** chỉ chạy API và kiểm thử tích hợp. Ưu tiên đầu vào HTTP qua Gateway với dịch vụ thật và PostgreSQL thử riêng. Dùng MockMvc khi cần kiểm soát phiên, thời điểm hoặc mã một lần. Giả lập nhà cung cấp tại biên ngoài, nhận thư bằng SMTP thử. Không gọi dịch vụ thu tiền thật, không chạy trình duyệt. Lint và build là kiểm tra mã nguồn.

**Sprint 12** chạy toàn bộ kiểm thử trình duyệt và nghiệm thu tiền thật. Các trường hợp lỗi, tranh chấp, tải cao và thử lại dùng dữ liệu thử. Giao dịch thật chỉ dùng sự kiện riêng và mức tiền do chủ tài khoản chọn.

## Bằng chứng đã ghi nhận đến 16/12/2026

| Mốc | Bằng chứng | Giới hạn |
|---|---|---|
| 6.1–6.2 | PostgreSQL, kiểm thử khởi tạo 5 module, build/lint, duyệt 4 mẫu desktop | Chưa xác nhận toàn hệ thống qua Gateway. Duyệt mẫu chưa phải nghiệm thu giao diện chạy thật. |
| 6.3 · 2b79520 | scripts/check-gateway.ps1 thấy 4/4 UP và danh sách sự kiện 200. Chi tiết sự kiện thử đạt ở 7.5. | Chưa kiểm tra nháp |
| 6.4 · a54ef76 | [Kiểm tra kết nối](EXTERNAL-SERVICES.md), chủ tài khoản đã xác nhận Free và liên kết VPBank | Chưa đủ điều kiện đóng |
| 7.1 · 1e26486 | 6 test User, tên/email, email trùng, admin ban đầu | Chưa chứng minh Google hay khóa tài khoản |
| 7.2 · 3fa45fb | 7 test User, 3 Booking, kiểm tra phiên với storage mô phỏng | Chưa chạy trình duyệt |
| 7.3 · 9a186ad | 11 test User, 3 Booking, lint và build đạt. AccountLinkTests dùng MockMvc, PostgreSQL và GreenMail, gồm gửi lại, hết hạn, dùng sai, dùng lại, hai yêu cầu đồng thời và thu hồi JWT. | BookingSessionTests giả lập client User. Chưa thử SMTP ngoài, trình duyệt hay xuyên Gateway. |
| 7.4 · 65566cd | 13 test User, ký RSA và phục vụ JWKS cục bộ, MockMvc và PostgreSQL. Frontend lint/build đạt. | Google tương tác chờ 12.2 |
| 7.5 · scripts/check-access.ps1 | 13 User, 3 Booking, 1 Gateway, 1 Event. 50 yêu cầu HTTP đạt qua 8080 và trực tiếp 8081–8083, gồm hủy trả kho, xác nhận mô phỏng trả 403 cả khi không có body, khóa và đổi quyền có lịch sử. Lint/build đạt. | JWT hết hạn thử ở MockMvc. Dữ liệu thử, đánh dấu xác minh bằng fixture. Chưa chạy Compose production, chỉ kiểm tra cấu hình. |
| 8.1 · scripts/check-booking-81.ps1 | 9 test Booking, 1 Event với PostgreSQL thử; hai yêu cầu cùng khách/sự kiện tranh chấp chỉ một thành công, hạn đọc lại không đổi; API qua Gateway thử khoảng bán, giới hạn, sai hạng, giá, nhiều hạng, đơn trùng, hủy. | Test đồng thời giả lập Event; phục hồi kết quả giữ kho không rõ, trả kho lặp và tranh chấp tồn thuộc 8.2. Chưa thử trình duyệt hay tiền thật. |
| 8.2 · API/tích hợp | 20 yêu cầu qua Gateway tranh 10 vé: 10 thành công, 10 từ chối. Trả/giữ lặp, trả đồng thời, hoàn tác nhiều hạng, PENDING/COMPENSATING, restart Booking, preflight và webhook giả lập cạnh tranh hủy/hết hạn đạt. | Test lặp cạnh tranh dùng Event giả lập; HTTP qua Gateway dùng Event thật. Migration yêu cầu đối soát đơn cũ trước nâng cấp. |
| 8.3 · API/tích hợp | 37 test Booking, 6 Event, 1 Gateway; `scripts/check-sepay-83.ps1` kiểm QR/thông tin, khóa sai, webhook trùng và cạnh tranh hủy/hết hạn qua Gateway. 20 lần lặp cạnh tranh trong Booking dùng Event giả lập. | SePay, tài khoản và webhook đều giả lập. UI và quét QR chưa thử; giao dịch thật Sprint 12; xử lý báo chậm/đối soát 8.4. |
| 8.4 · API/tích hợp | 62 test Booking, 7 Event; migration trên schema thử mới và chạy lặp. Test sai tiền/tài khoản/chiều, sai mã, tiền quá hạn, kho thiếu, hủy chủ động, ADMIN và nhật ký, 5 lượt ADMIN tranh duyệt. Test liên dịch vụ qua HTTP Event thật: mất phản hồi sau khi kho đã giữ, instance xử lý mới phục hồi không cần webhook lại, 5 lượt tranh vé cuối và 5 lượt hai khoản cho một đơn. | PostgreSQL thử 55432; Booking được chạy trong Spring test, client Event được nối qua adapter HTTP thử thay cho Feign/Eureka. Chưa chạy API 8.4 qua Gateway, chưa thử restart tiến trình thật, SePay/tiền thật hay trình duyệt. |
| 9.1 · API/tích hợp | 55 test Booking, 3 test liên dịch vụ opt-in bỏ qua; MockMvc và PostgreSQL thử xác thực email, kiểm tra tên/điện thoại, email thay đổi, tổng thay đổi, đơn trùng, lưu 2 hạng và giá server. Migration chạy trên schema thử mới và chạy lặp; frontend build/lint đạt. | Event và User giả lập trong test mới; chưa chạy giao diện qua trình duyệt hoặc API 9.1 qua Gateway. `tsc` độc lập không đạt do lỗi sẵn có ở cấu hình và các module khác; Vite build không thay thế typecheck. |
| 9.2 · API/tích hợp | 59 test Booking, 3 test liên dịch vụ opt-in bỏ qua; MockMvc/PostgreSQL kiểm quyền QR, số tiền/nội dung, hạn giữ không đổi, trạng thái REVIEW/PROCESSING/CONFIRMED, hết hạn, danh sách chỉ của chủ đơn, header không cache và cờ đóng QR mặc định. Migration chỉ mục thử schema mới/chạy lặp, Compose config, frontend build/lint đạt. | Event/User/SePay giả lập; chưa thử checkout qua Gateway, trình duyệt, quét QR hoặc tiền thật. `tsc` riêng còn lỗi đã có; phát vé thuộc 9.3. |
| 9.3 · API/tích hợp | 62 test Booking, 3 test opt-in bỏ qua ở lượt tổng; 11 test liên dịch vụ Event HTTP chạy riêng. MockMvc/PostgreSQL kiểm 3 vé khác nhau, replay, quyền chủ đơn/ADMIN, người khác bị chặn, PNG/PDF no-store, giải mã 3 PNG và QR trong PDF, lỗi phát vé rollback và phục hồi chỉ khi có MATCHED. Migration schema mới/chạy lặp, frontend build/lint đạt. | SePay giả lập; Event thật qua adapter HTTP ở 11 test; chưa thử qua Gateway, browser, phần mềm quét ngoài hoặc tiền thật. `tsc` riêng còn lỗi đã có; email ở 9.4. |

Chạy lại trên máy thử biệt lập với PowerShell 7, Docker eventpass-test-postgres cổng 55432, ba DB thử, SMTP cục bộ, admin thử, khóa kho chung và năm module trỏ đúng môi trường. Từ thư mục gốc chạy `./scripts/check-gateway.ps1` rồi `./scripts/check-access.ps1 -TestAdmin (Get-Credential)`. Script tạo dữ liệu mới và giữ lại để đối chiếu. Không chạy trên DB thật.

Số test ở mỗi mốc là kết quả bộ test tại mốc đó, không cộng dồn. Bảng dưới là kịch bản cần chứng minh, không phải báo cáo đã chạy.

## API và tích hợp

| Ca | SRD · SubSprint | Tác động cần thử | Kết quả quan sát được |
|---|---|---|---|
| T01 | R01 · 6.3, 10.2 | Dựng dịch vụ, gọi danh sách và chi tiết qua 8080 với khách ẩn danh | Eureka thấy các dịch vụ, chỉ hiển thị sự kiện công khai, không lộ nháp |
| T02 | R02 · 7.1–7.3 | Đăng ký, đăng nhập theo tên/email, thử trùng email khác hoa thường, gửi lại, đổi email, xác minh | Không tạo trùng, đăng nhập trước xác minh được, liên kết cũ mất hiệu lực, đúng một lần thành công khi dùng đồng thời |
| T03 | R02–R03 · 7.2–7.3 | Quên mật khẩu với email có và không có tài khoản, thử sai mục đích, hết hạn, mật khẩu hiện tại sai, đổi và đặt lại | Phản hồi quên mật khẩu thống nhất, từ chối yêu cầu sai, mật khẩu mới hoạt động và JWT cũ bị từ chối |
| T04 | R02 · 7.4 | Giả lập danh tính Google hợp lệ, sai ứng dụng, hết hạn, email chưa xác minh và trùng email | Cấp phiên chỉ cho danh tính hợp lệ, không tạo bản sao hoặc tự chiếm tài khoản cũ |
| T05 | R03 · 7.5 | Gọi qua Gateway và trực tiếp bằng khách A/B, ADMIN, tài khoản khóa, JWT sai/hết hạn và không có JWT | Từ chối sai quyền, không đổi dữ liệu. Chặn tự xác nhận thanh toán và API kho nội bộ. Thay đổi quyền có lịch sử |
| T06 | R04 · 8.1, 9.1 | Gửi đơn nhiều hạng, sửa giá từ client, vượt giới hạn, hạng khác sự kiện, đơn thứ hai và chưa xác minh | Giá do server chốt, một đơn chờ, lỗi không làm giảm tồn. Hạn giữ 5 phút không đổi khi đọc lại |
| T07 | R05 · 8.2 | 20 khách đồng thời mua mỗi người một trong 10 vé cuối, thử thêm đơn hai hạng thiếu một hạng | 10 vé được giữ, tồn 0, không giữ dở đơn thiếu. Sau hủy hết trở về đúng 10 |
| T08 | R04–R07 · 8.2–8.4 | Hủy lặp, tác vụ hết hạn, restart giữa giữ/trả kho và xác nhận đồng thời | Đối chiếu từng hạng sau phục hồi, không bán vượt, không trả hai lần, không có đơn vừa hủy vừa phát vé |
| T09 | R06–R07 · 6.4, 8.3–8.4 | Phát lại webhook thử hợp lệ, nguồn sai, sai chiều, sai tài khoản, mã, thiếu/thừa, hai giao dịch khác nhau | Không xác nhận từ nguồn sai. Giao dịch hợp lệ xử lý một lần. Khoản khác chưa khớp được phân biệt để đối soát |
| T10 | R07 · 8.4, 10.3 | Tiền vào trước hạn báo sau hạn khi đủ và thiếu kho, tiền vào sau hạn, quản trị xử lý | Chỉ giữ lại nếu đủ toàn đơn và tiền đúng hạn. Trường hợp khác chờ xử lý. Lưu người, lý do, thời điểm, kết quả |
| T11 | R08 · 9.2–9.4 | Đơn 2 vé hạng A và 1 vé hạng B, báo lặp, SMTP lỗi, gửi lại, tải với khách khác | 3 QR khác nhau, lần sau cùng bộ vé, từ chối sai chủ. Thư lỗi vẫn xem được vé qua API |
| T12 | R09 · 10.1–10.3 | Tạo nháp, xuất bản, hết vé, trả kho, đóng bán, thay ngày/địa điểm, giảm kho và hủy | Trạng thái bán chính xác, chặn giảm sai, lưu đơn cũ, ghi lý do và nhận thư thử cho thay đổi quan trọng |
| T13 | R10–R11 · 10.4, 11.1–11.2 | Nạp mẫu hai lần, cập nhật banner, lọc hai sự kiện theo kỳ có đơn chờ, đã trả, hủy, giao dịch lặp | Không đổi giao dịch thật, dữ liệu cấu hình đọc lại được. CSV khớp dashboard. Ví dụ 2 × 100.000 + 1 × 150.000 cho 1 đơn, 3 vé, 350.000 VND |
| T13a | R11–R12 · 11.2, 11.4 | ADMIN xem trước và lưu thương hiệu/chính sách, tải logo/favicon; thử người dùng thường ghi, dữ liệu trống, khởi động lại và phục hồi | Chỉ ADMIN được ghi; thông tin trống hiển thị đúng, ghi người và thời điểm sửa; cấu hình và ảnh còn nguyên sau khôi phục. Duyệt giao diện bởi chủ dự án, kiểm thử trình duyệt đầy đủ ở 12.2. |

11.1 · 19/12: PostgreSQL thử 55432, Booking 83 test không lỗi (6 ca liên dịch vụ opt-in bỏ qua), sau thay đổi cuối chạy riêng kiểm thử báo cáo MockMvc và Feign/HTTP Event giả lập đạt; đối chiếu đơn 350.000, ba vé, giao dịch trùng, quyền, bộ lọc, phân loại, tồn và CSV, tên sự kiện dạng công thức. Frontend lint/build đạt. Chưa kiểm Event thật qua Eureka, toàn luồng Gateway, trình duyệt hoặc tiền thật; giữ các bước này cho Sprint 12.

11.2 · 19/12: PostgreSQL thử 55432, migration Event chạy lặp; 20 test Event không lỗi, 1 test bỏ qua. MockMvc kiểm ADMIN/USER/ẩn danh, xác nhận, sửa với phiên bản cũ, ảnh lỗi/hợp lệ, đọc công khai và bật/tắt banner. Frontend lint/build đạt; chưa kiểm UI qua trình duyệt, Gateway hoặc phục hồi bản sao. Kiểm thử mobile, bàn phím và duyệt giao diện ở 12.2; khôi phục thương hiệu ở 11.4. Typecheck độc lập còn lỗi cấu hình và một số module sẵn có, không được coi là đạt.
| T14 | R12 · 11.3–11.4 | Dựng sạch, phục hồi bản sao DB và ảnh trên môi trường tách biệt, gọi API đối chiếu | Có ít nhất 7 bản theo lịch khi đủ chu kỳ, ghi số bản thực có, kiểm tra mốc mất dữ liệu, ảnh, kho, đơn, vé và giao dịch |

## Sprint 12 · nghiệm thu cuối

| Ca | SRD · SubSprint | Kịch bản và bằng chứng |
|---|---|---|
| T15 | R01–R04, R09, R11 · 12.2 | Trên trình duyệt desktop/mobile, kiểm tra 4 màn hình đã duyệt, bàn phím, tìm lọc, trạng thái tải/rỗng/lỗi, luồng quản trị 5 bước, phân quyền, banner, Google thật, xác minh và khôi phục qua hộp thư ngoài. Lưu ảnh đã che thông tin riêng. |
| T16 | R04–R08, R10, R12 · 12.1 | Người tiếp nhận tự dựng, tạo sự kiện riêng. Mua nhiều vé trên trình duyệt, tải lại kiểm tra hạn, chủ tài khoản chuyển khoản nhỏ đúng thông tin rồi đóng trang. Đăng nhập lại kiểm tra tự xác nhận, tải từng QR, nhận thư và đối chiếu một giao dịch, một đơn, đúng số vé và CSV. Khi chưa rõ kết quả, tra cứu giao dịch trước khi thử lại. |
| T17 | R03–R10, R13 · 12.2–12.3 | Chạy lại hồi quy T01–T14 với dữ liệu thử. Đo 100 người đồng thời trên sự kiện 5.000 vé, lặp T07. Ghi cấu hình, thời lượng, lượt gọi, độ trễ, tỷ lệ lỗi, tách từ chối hết vé hợp lệ khỏi lỗi hệ thống. |
| T18 | R12–R13 · 12.4 | Đối chiếu phiên bản mã, hướng dẫn, cấu hình mẫu, tài liệu API, kết quả phục hồi, báo cáo tải và lỗi tồn. Chủ dự án xác nhận chấp nhận hoặc ghi rõ lý do hoãn. |

## Mẫu ghi kết quả

| Ngày, người chạy | Ca, phiên bản | Môi trường và thành phần giả lập | Dữ liệu đầu vào | Mong đợi / thực tế | Kết quả, bằng chứng, lỗi và bước tiếp |
|---|---|---|---|---|---|
| … | … | … | … | … | Chưa chạy |

Dùng các trạng thái chưa chạy, bị chặn, đạt, không đạt. Che email cá nhân, token, QR đang hiệu lực và thông tin ngân hàng. Không đánh dấu đạt khi chỉ có mock cho tiêu chí đòi tích hợp thật. Khi thiếu nhà cung cấp, ghi điều kiện còn thiếu và giữ ca nghiệm thu mở.
# Kiểm thử 9.4 · 18/12/2026

Booking/PostgreSQL thử: bộ hồi quy 64 test, 3 test liên dịch vụ opt-in bỏ qua; test GreenMail SMTP và rollback hàng đợi chạy riêng đều đạt. Đã kiểm lỗi SMTP không mất vé, thử lại, webhook lặp, quyền ADMIN, gửi lại và hai worker cạnh tranh. Migration hàng đợi chạy lặp trên DB thử; frontend build/lint đạt. Chưa kiểm Gateway cho API gửi lại, trình duyệt, SMTP thật hoặc tiền thật; các nghiệm thu thực tế thuộc Sprint 12. SMTP xác nhận vé mặc định tắt.

# Kiểm thử 10.1 · 18/12/2026

PostgreSQL thử 55432: 8 test Event gồm quyền ADMIN, lưu nháp, ảnh hợp lệ/không hợp lệ, ẩn nháp và ảnh, chặn giữ kho, lỗi phiên bản, kiểm tra dữ liệu trước xuất bản, công khai sau xuất bản và không xóa/sửa sự kiện đã xuất bản. 11 test Booking gọi Event thật qua adapter HTTP kiểm lại tồn kho và đối soát; 1 test khởi động Gateway. Migration Event mới chạy lặp, frontend build/lint đạt. Chưa kiểm hành trình mới xuyên Gateway, trình duyệt hay tiền thật; thử browser thuộc Sprint 12.

# Kiểm thử 10.2 · 19/12/2026

PostgreSQL thử 55432: 17 test Event đạt, thêm 14 test tồn chạy lại sau chỉnh sức chứa bằng 0; kiểm quyền ADMIN/API nội bộ, thay lịch, lý do, phiên bản, lịch sử, hủy, đóng bán, phục hồi và 5 lần hủy cạnh tranh giữ vé. Booking hồi quy 69 test (3 opt-in bỏ qua); chạy riêng 15 test Event HTTP qua adapter và thông báo, gồm chuyển sau hủy vào REVIEW, thông báo HTTP nhận/ack lặp, SMTP GreenMail, lỗi SMTP và thử lại. Migration chạy lặp trên DB thử, frontend lint/build đạt. Event thực gọi qua adapter thử thay cho Feign/Eureka; chưa kiểm qua Gateway, trình duyệt, SMTP thật hoặc tiền thật. Kiểm thử thực tế thuộc Sprint 12.

# Kiểm thử 10.3 · 19/12/2026

Booking/PostgreSQL thử 55432: 89 test đạt, gồm phân quyền ADMIN/CUSTOMER/ẩn danh cho danh sách vận hành, tìm/lọc/phân trang, không lộ QR, hủy PENDING, lỗi kho và thử lại, chặn khoản chưa xử lý, nhật ký, 5 lượt hủy cạnh tranh webhook và kiểm tombstone với Event thật qua adapter HTTP. Các test hiện có kiểm gửi lại email và duyệt/ghi xử lý ngoài. User 13 test đạt; migration chạy lặp, frontend lint/build đạt. Lần chạy song song ban đầu chạm giới hạn kết nối PostgreSQL; chạy lại tuần tự với pool thử 6 kết nối đạt. Chưa kiểm API mới qua Gateway, browser, SMTP thật hay tiền thật; browser và nghiệm thu thực tế tại Sprint 12.

# Kiểm thử 10.4 · 19/12/2026

PostgreSQL thử 55432: bộ Event 18 test đạt, sau thay đổi cuối chạy lại 2 test Event và test seed; seed trong schema cô lập xác nhận bảy mẫu, lịch, bản nháp nghiệm thu, chạy lặp giữ nguyên thay đổi/tồn và rollback toàn bộ khi trùng mã. API Event từ chối gán nhãn qua input; API tạo đơn Booking lưu nhãn từ Event giả lập. Bộ Booking 81 test, 6 test opt-in bỏ qua, không lỗi. Hai migration chạy lặp trên DB thử; frontend lint/build đạt. Seed chỉ tạo sự kiện/hạng vé, không tạo đơn hay giao dịch giả. Chưa kiểm qua Gateway, trình duyệt, SePay thật hay tiền thật; báo cáo tách demo ở 11.1.

## 11.3 · Kiểm tra triển khai 21/12/2026

21/12 · **11.3 đạt mức API/tích hợp cục bộ**. Dựng sáu image từ bản sao mã trong Git index kèm Dockerfile cố định digest, dùng cache Docker và cấu hình mẫu. Đã thử lại migration PostgreSQL 15 cô lập. Stack dùng DB thử có sẵn, cổng thử loopback và Caddy với CA nội bộ. Eureka báo bốn ứng dụng UP. Kiểm tra HTTPS với Origin, SPA, JavaScript, 401, thương hiệu, sự kiện, metadata và ảnh đạt sau khi Gateway cập nhật registry. Chưa kiểm máy VPS mới, chứng chỉ công khai, tunnel, dịch vụ thật hoặc trình duyệt. Chưa phát hành phiên bản 11.3.

Chạy `scripts/check-deployment-migrations.ps1` và [kiểm tra sau triển khai](DEPLOYMENT-11.3.md). Đã tái hiện HTTP 403 khi Origin không khớp, og:url cũ khi chỉ đổi proxy và HTTP 500 trong thời gian Gateway chưa tìm thấy Event. Đồng bộ hai biến origin, tạo lại container và đợi registry ổn định, sau đó kiểm tra đạt tại HTTPS localhost. Mô phỏng 503 rồi 403 xác nhận tùy chọn --wait thử lại lỗi tạm và báo lỗi quyền ngay.

## 11.4 · T14 và phần phục hồi T13a ngày 21/12/2026

Chạy `./scripts/check-recovery.ps1 -ImagePrefix ep113clean` theo [hướng dẫn](BACKUP-RESTORE.md). Docker network nội bộ, hai PostgreSQL 15 sạch riêng biệt, image Java 11.3, fixture giả. Không có tiền thật hoặc SMTP thật.

- 8 lần sao lưu liên tiếp giữ 7 bộ mới nhất, bỏ qua thư mục không liên quan. Từ chối lock, thiếu xác nhận dừng ghi, trùng/sai nguồn và client đang kết nối. Bản hỏng, thiếu xác nhận, sai đích, DB cuối có dữ liệu và phục hồi lặp đều bị từ chối. Khi DB cuối không rỗng, chưa tạo bảng trong DB đầu.
- So sánh dữ liệu SQL nguồn và đích gồm tài khoản, sự kiện, hạng vé, ảnh, banner, đơn, dòng đơn, vé kèm dữ liệu QR và giao dịch. Sau khi sao lưu đổi tên thương hiệu trên nguồn, đích khôi phục đúng tên cũ và chính sách, loại trừ thay đổi sau mốc.
- Gateway trả đúng tồn 99, ảnh, logo, favicon, banner, chính sách. ADMIN thử đăng nhập, đọc đơn CONFIRMED 100.000đ, một vé và giao dịch MATCHED. Gửi lặp ID giao dịch giả qua webhook vẫn giữ nguyên giao dịch, một vé và tồn 99.
- Lượt cuối khoảng 88 giây từ lúc tạo fixture qua 8 lần sao lưu, khôi phục, khởi động Java đến kiểm API. Bước restore hoàn thành trong cùng giây trên đồng hồ độ phân giải 1 giây. Không dùng mốc này dự báo thời gian phục hồi thật. Docker giả kiểm điều phối thành công, dump lỗi vẫn khởi động lại và từ chối stack dừng. Chưa chạy systemd thật, chưa qua 7 ngày hoặc đo khoảng mất dữ liệu thực tế. Đã dọn môi trường thử, 0 bộ vận hành được tạo.

## 22–23/12 · Mô phỏng thanh toán cục bộ

[Quy trình chạy và sáu tình huống](PAYMENT-SIMULATOR.md). PostgreSQL 17 Windows riêng, Java 21, Node 24. Booking chạy lượt tổng 88 ca gồm 6 bỏ qua, không lỗi. Sau khi thêm 2 ca bảo vệ, chạy lại riêng PaymentSimulatorTests đạt 5/5. Kiểm quyền, dataset, tách cấu hình, chặn liên kết sai sang REAL, thiếu/thừa, trễ bằng hạn thử, lặp và không cấp QR chuyển khoản. Frontend lint, typecheck và build cả hai chế độ đạt. Bản build tắt không chứa URL POST mô phỏng.

Qua Eureka và Gateway dùng DB demo mới, đăng ký và xác minh khách qua SMTP nội bộ, giữ hai vé, sai nội dung vào REVIEW, gửi đồng thời hai lần SUCCESS và DUPLICATE chỉ khớp một giao dịch. Tải PNG khác nhau và PDF của từng vé, tồn giảm đúng hai, nhận thư cục bộ. Chrome headless hai phiên đăng nhập, tạo đơn bằng API, mở checkout 390px, ADMIN gửi thành công từ UI, checkout tự chuyển trang, gửi lại giao dịch từ UI ở 390px, không tràn ngang. Đây là kiểm tra giới hạn của simulator. Chưa chạy toàn bộ hồi quy 12.2, chưa tích hợp ngân hàng thật.

## Sprint 12.1

**25/12/2026 · Đạt và hoàn tất 12.1 (nền `623e794`, gói `v1.0.0`).** [Cách chạy](PAYMENT-SIMULATOR.md#chạy-lại-sprint-121). Chạy đầy đủ năm dịch vụ Java, Vite, Gateway 18080 và PostgreSQL 17 mới từ migration; tạo ADMIN, đăng ký và xác minh khách bằng SMTP cục bộ. Đã quan sát hộp nhận cục bộ nhận thư vé.

| Lượt | Sự kiện DEMO | Đơn CONFIRMED | CSV lọc theo sự kiện |
|---|---|---|---|
| 1 | c3dc4025-0414-4c1f-96b5-a743425607c3 | 29b1b435-7128-43c0-90d1-45f67198d1e6 | 1 đơn, 1 khách, 2 vé, 50.000 đồng |
| 2 | 41c4154c-6a11-4a5c-a622-887b4f8de875 | 29e9c3f8-4750-4932-a02c-9b1c3b391327 | 1 đơn, 1 khách, 2 vé, 50.000 đồng |
| 3 (rc.2, 24/12) | 9dda501d-c0a0-4aab-b38a-9e05502ad0a7 | 73bc1aa6-03db-48f7-a157-c0c7902a91dd | 1 đơn, 1 khách, 2 vé, 50.000 đồng |
| 4 (v1.0.0, 25/12) | 6e5f9ee9-2837-4054-85eb-606c58f378b7 | e450a717-a9ac-4e6a-a745-f6d674397a0b | 1 đơn, 1 khách, 2 vé, 50.000 đồng |

ADMIN tạo bản nháp và mở bán qua API. Trên Chrome headless, khách chọn hai vé giá 25.000 đồng mỗi vé, xác nhận và đóng toàn bộ phiên ở checkout. ADMIN gửi SUCCESS qua giao diện khi khách đã rời trang. Khách đăng nhập ở phiên mới, mở hóa đơn từ hồ sơ và tải hai PNG khác nhau cùng hai PDF khớp mã vé. Đã kiểm tra chữ ký định dạng file, chưa quét QR hay kiểm tra nội dung in. API tồn kho còn 18/20 ở cả hai lượt. Lượt hai kiểm thêm CSV còn 18, giữ 0 trên tổng 20. CSV tổng hợp theo sự kiện nên kiểm riêng đơn và giao dịch tiền vào MATCHED qua API quản trị.

Đã dừng và xóa sạch phiên thử tạm. Mã trên dùng để nhận diện lần chạy, chạy lại sinh mã mới. Cả 4 lượt đều đạt `PASS stock and CSV` (tồn 18/20, 1 đơn `MATCHED`, 2 vé, 50.000 đồng). Phương án thanh toán 0 đồng đã chốt tại 6.4 (VietQR tĩnh VPBank); cấu hình thu tiền thật, SMTP ngoài và HTTPS công khai là hạng mục triển khai sản xuất của bên nhận. **Đánh dấu 12.1 hoàn tất.**

## Sprint 12.2

**25/12/2026 · Đạt và hoàn tất 12.2 (nền `623e794`, gói `v1.0.0`).** [Chạy lại với Payment Simulator](PAYMENT-SIMULATOR.md#hồi-quy-sprint-122). Windows x64, JDK 21.0.11, Node 24.18.0, Chrome headless, năm dịch vụ Java, Vite, PostgreSQL 17.12 và SMTP cục bộ. Dữ liệu thử mới, không chuyển tiền.

**Kết quả hồi quy chốt `v1.0.0` (25/12/2026):**
- **Backend Maven (5 module tuần tự, PostgreSQL 17.12 tạm cổng 55432, 0 lỗi):** tổng **126 ca chạy / 119 đạt / 0 lỗi / 7 bỏ qua theo cờ opt-in** (`eureka-server` 1/1, `user-service` 13/13, `event-service` 20/21 + 1 `DemoSeedIntegrationTests`, `booking-service` 84/90 + 6 cross-service opt-in, `api-gateway` 1/1).
- **Frontend (`frontend/`, Node 24.18.0):** `npm run lint`, `npm run typecheck`, `npm run build` đạt; **17/17** unit test đạt (`categories` 2, `brand` 2, `metadata` 2, `banner` 2, `share` 6, `serve` 1, `vietqr` 2).
- **Hồi quy E2E tổng hợp (`start.mjs --acceptance --regression`, 5/5 đạt):** Chrome đăng ký/xác minh/đặt lại mật khẩu và thu hồi JWT cũ; giữ chỗ + khởi động lại JVM Booking; hết hạn tự nhiên 5 phút + trả kho + thanh toán trễ vào `REVIEW`; SMTP lỗi 451 vẫn truy cập vé và ADMIN gửi lại thành công.
- **Hồi quy API qua Gateway (`regression-api.mjs`, 4/4 đạt):** JWT/quyền chủ đơn/ADMIN; sai mã/thiếu/thừa và đối soát có nhật ký; đồng thời SUCCESS + DUPLICATE (sự kiện `32b098c3-d1b5-4e2d-aaad-da49a49080c6`, đơn `169e15e3-b763-4dee-84c1-c09296d7c73e`); duyệt thủ công + phát lại + CSV (sự kiện `c78a7172-73a4-4a90-a806-7634ea06d3a7`, đơn `54bce5e4-29f4-407a-933f-53964e31fe44`).
- **Hồi quy UI Chrome desktop & mobile (`regression-ui.mjs`, 5/5 đạt):** wizard quản trị 5 bước và xuất bản DEMO; fixture tải/rỗng/HTTP 503 và thử lại bằng bàn phím; tìm kiếm tên/địa điểm, lọc danh mục, focus bàn phím; biểu mẫu banner, ảnh thay thế và xóa; mobile chuyển hướng quản trị/hồ sơ, chọn vé cảm ứng, xác nhận, focus trap và phím Escape.
- **Vòng đời tài khoản độc lập (`start.mjs --acceptance --accounts`, 1/1 đạt):** Chrome đăng ký, xác minh, đặt lại mật khẩu và chặn JWT/mật khẩu cũ.

| Phạm vi | Bằng chứng và kết quả |
|---|---|
| API và tích hợp | Maven chạy trên ba DB thử tách biệt ở 55432, Hibernate validate. User 13, Event 21, Booking 98, Gateway 1. Tổng 133 đạt, không bỏ qua. Bật cả kiểm thử seed và liên dịch vụ. Các bài liên dịch vụ dùng adapter HTTP tới Event ở 8082. Có ca tiền đúng hạn báo muộn phải giữ lại kho, tranh vé cuối, lỗi kết nối và phục hồi. Google dùng JWKS thử. |
| T05, T09–T11, T13 qua Gateway | Thiếu JWT hoặc JWT sai trả 401. Khách khác không đọc, hủy, tải PNG/PDF của chủ đơn. Khách không tự xác nhận hoặc đối soát được. Sai nội dung, thiếu và thừa tiền vào REVIEW. Duyệt thiếu tiền bị từ chối, xử lý bên ngoài có nhật ký. Gửi SUCCESS đồng thời rồi DUPLICATE vẫn một khoản khớp, hai vé, tồn 18/20. Sự kiện thứ hai liên kết và duyệt khoản đúng tiền, một vé, tồn 19/20. Duyệt lặp trả 409. Cả hai CSV khớp. |
| T15 desktop 1440 × 900 | [Đăng nhập](evidence/12.2/desktop-login.png), [đăng ký](evidence/12.2/desktop-register.png), [tìm và lọc](evidence/12.2/desktop-home-filter.png), [chi tiết](evidence/12.2/desktop-event.png). Kiểm tra Tab, Space, Enter, tìm theo tên và địa điểm. Giả lập [đang tải](evidence/12.2/desktop-home-loading.png), [rỗng](evidence/12.2/desktop-home-empty.png), [503](evidence/12.2/desktop-home-error.png), thử lại về dữ liệu thật của phiên thử. ADMIN [tạo và xuất bản qua 5 bước](evidence/12.2/admin-wizard-preview.png), thử lỗi biểu mẫu, thêm và xóa [banner có ảnh thay thế](evidence/12.2/desktop-public-banner.png). |
| T15 mobile | Chrome mô phỏng Pixel 7. Kiểm tra chặn trang quản trị, hồ sơ, [chọn hai vé](evidence/12.2/mobile-ticket-selection.png), [xác nhận 50.000 đồng](evidence/12.2/mobile-confirmation.png), giữ focus khi Tab và đóng bằng Escape. Đã che trường cá nhân. Dừng trước POST đơn, chưa chạy trên điện thoại vật lý. |
| T08, T10, T11 trên tiến trình thật | Giữ hai vé, tồn từ 20 xuống 18. Dừng cưỡng bức và chạy lại JVM Booking, đọc lại đúng hạn cũ. Sau 5 phút đơn CANCELLED, tồn 20. LATE vào REVIEW, đơn không mở lại. Đơn mới trả đủ tiền, SMTP từ chối 451, khách vẫn xem được hai vé. ADMIN yêu cầu gửi lại thành công qua SMTP cục bộ, giữ hai ID vé và tồn 18. |
| T02, T03, T05, T15 | Trên phiên DB mới thứ hai, Chrome đăng ký, mở liên kết xác minh rồi yêu cầu và mở liên kết đặt lại mật khẩu qua SMTP cục bộ. Sau khi đặt lại, JWT cũ và mật khẩu cũ trả 401, đăng nhập mới trả 200. |
| Chạy lại | Hai lượt API và UI đạt trên hai phiên dữ liệu khác nhau. Chạy lại 12.1 trên phiên thứ hai, đơn `c70822e5-6347-4988-8156-1d550048cada` đóng checkout, đăng nhập mới, tải hai PNG và hai PDF. CSV một đơn MATCHED, hai vé, 50.000 đồng. |

**Đã sửa lỗi biểu tượng khi mất Google Fonts.** Material Symbols Outlined 0.51.0 được Vite đóng gói cùng ứng dụng. Inter vẫn có thể dùng phông hệ thống thay thế. Đã chạy lại Chrome desktop và Pixel 7 mô phỏng khi chặn yêu cầu ngoài, kiểm tra [ảnh bộ lọc](evidence/12.2/desktop-home-filter.png) và cập nhật 11 ảnh. Bản build phục vụ WOFF2 cục bộ với MIME font/woff2. Bốn tên thử ở cỡ 24 px đều thu về một biểu tượng rộng 24 px. Tệp phông đầy đủ khoảng 4 MB trước cache. Build, lint và typecheck đạt.

**Giới hạn sau bàn giao.** Đợt chốt 25/12/2026 đã chạy đầy đủ cả nhóm tài khoản, khởi động lại, hết hạn 5 phút, SMTP 451, API qua Gateway và UI desktop/mobile trong cùng chu kỳ nghiệm thu; T07 đã đạt qua Gateway ở [12.3](#sprint-123) và diễn tập khôi phục T14 đã đạt ở [11.4](#114--t14-và-phần-phục-hồi-t13a-ngày-21122026). Các kết nối dịch vụ ngoài trên hạ tầng thật (Google Login tương tác, hộp thư SMTP ngoài, SePay/VPBank thật và HTTPS công khai) thuộc phạm vi cấu hình vận hành của bên nhận. **Đánh dấu 12.2 hoàn tất.**

## Sprint 12.3

**23/12/2026 · Chủ dự án đã duyệt phép đo cục bộ R13.** Nhánh main tại a05157c và thay đổi cục bộ. [Số liệu JSON](evidence/12.3/load.json) · [Cách chạy lại](PAYMENT-SIMULATOR.md#đo-tải-sprint-123).

Máy Windows x64, Intel Core i5-12450H 8 nhân 12 luồng, RAM khả dụng cho hệ điều hành 15,73 GiB. Node 24.18.0 phát yêu cầu HTTP trên cùng máy với Gateway, Eureka, User, Event, Booking (Java 21.0.11, tối đa 320 MiB heap mỗi JVM), PostgreSQL 17 và SMTP cục bộ. Một lượt trên DB mới, đường truyền loopback. Thời lượng 4.955,33 ms gồm tạo hai sự kiện và các bước đối chiếu. Không tính khởi động, đăng ký, xác minh, đăng nhập.

| Bước | Lượt / đồng thời | p50 (ms) | p95 (ms) | p99 (ms) | Cao nhất (ms) | Kết quả |
|---|---:|---:|---:|---:|---:|---|
| Xem sự kiện 5.000 vé | 100 / 100 | 171,26 | 239,41 | 242,25 | 244,17 | 100 HTTP 200 |
| Giữ một vé mỗi người | 100 / 100 | 1.351,80 | 1.822,79 | 1.848,77 | 1.861,09 | 100 HTTP 201 |
| Thanh toán mô phỏng | 100 / 5 | 43,63 | 71,71 | 131,60 | 131,87 | 100 MATCHED |
| Xem vé theo chủ đơn | 100 / 5 | 22,48 | 51,81 | 125,08 | 146,60 | 100 ID vé khác nhau |
| Tranh 10 vé cuối | 20 / 20 | 138,91 | 183,03 | 183,36 | 183,36 | 10 HTTP 201, 10 HTTP 400 do kho |
| Hủy 10 đơn thắng | 10 / 5 | 45,80 | 54,67 | 54,67 | 54,67 | 10 CANCELLED |

- Từng bước trong JSON có 0% lỗi hệ thống và lỗi ngoài dự kiến. Tổng 434 yêu cầu đo gồm 4 lần đọc kho, 424 thành công và 10 từ chối đúng dự kiến. Hai đợt xem và đặt chạy kế tiếp nhau. Kho sự kiện chính còn 4.900 sau giữ và sau thanh toán.
- T07 qua Gateway trên sự kiện riêng. 8 yêu cầu bị chặn khi Booking kiểm tra tồn, 2 bị từ chối lúc giữ kho. Tồn từ 10 về 0 rồi về 10 sau hủy. Kiểm tra bổ sung ngoài JSON trên sự kiện DEMO 02e03ce7-e498-4eb7-b7d3-efce4ae11ce0 có 10 vé A và 1 vé B. Đặt 1 A cùng 2 B trả 400 vì thiếu B, tồn vẫn 10 A và 1 B. Không giữ dở.
- Chỉ đo các đợt API ngắn, chưa đo tải kéo dài, trình duyệt đồng thời, VPS hay ngân hàng. R13 chưa quy định ngưỡng độ trễ. Phạm vi phê duyệt chỉ gồm số liệu cục bộ ở trên.

## Sprint 12.4

**23/12/2026 · T18 đã chuẩn bị gói v1.0.0-rc.1, chờ người nhận và chủ dự án duyệt.** Xem [hồ sơ và danh sách kiểm tra](BAN-GIAO.md). Nền main a05157c kèm thay đổi cục bộ của 12.2–12.4. Phiên bản trong VERSION và SHA-256 của ZIP xác định bản bàn giao. Không có Git tag hay bản phát hành công khai cho phiên bản này.

| Nội dung | Kết quả tại máy bên giao |
|---|---|
| Dựng từ mã giải nén | Windows x64, JDK 21.0.11, Node 24.18.0. Dùng Maven Wrapper với bộ nhớ đệm cục bộ, package bỏ qua test để tạo cả 5 JAR. Cài lại frontend và simulator bằng npm ci. Build, lint, typecheck, 15/15 test frontend đạt. Vite cảnh báo gói JavaScript lớn hơn 500 kB. |
| Hành trình trên Chrome | PostgreSQL 17 mới, Gateway 18080, Vite 14173. Sự kiện DEMO 4d0f42eb-08f3-45e3-8a4f-2ef2e76ad624, đơn d4560523-a681-4837-bb15-4c673f7ec96e. Đóng checkout trước khi ADMIN mô phỏng, đăng nhập mới, tải 2 PNG khác nhau và 2 PDF. SMTP cục bộ nhận thư. CSV 1 đơn MATCHED, 2 vé, 50.000 đồng, tồn 18/20. |
| Hồi quy trên cùng bản dựng | regression-api và regression-ui đạt qua Gateway và Chrome. Kiểm JWT, chủ đơn, thiếu/thừa/sai nội dung, duyệt và phát lại, tồn, CSV, tạo sự kiện 5 bước, bộ lọc, banner, bàn phím, mobile mô phỏng. |
| Bằng chứng đã có | [12.2](#sprint-122) có 133 test Maven cùng ảnh Chrome. [12.3](#sprint-123) đã được chủ dự án duyệt cục bộ. Xem T14 ngày 21/12 ở trên và [quy trình phục hồi](BACKUP-RESTORE.md). Không chạy lại tải hoặc khôi phục trong lần đóng gói này. |

Bản thử được giải nén vào thư mục mới trên cùng máy phát triển. Sau khi thử, cập nhật tài liệu và đối chiếu nội dung các tệp ngoài tài liệu giữa hai ZIP. Chưa thử trên máy người nhận. Còn 6.4, 12.1 và 12.2 với dịch vụ ngoài, giao dịch thật, hạ tầng và các bước duyệt trong hồ sơ. Chưa đủ căn cứ đóng T18 hoặc mở bán thật.

## Kiểm tra VietQR cục bộ ngày 24/12/2026

- [Chế độ showcase](PAYMENT-SIMULATOR.md#qr-và-xác-nhận-thủ-công-trong-demo) trên Windows, Vite và Gateway. Chrome chạy hai phiên khách và ADMIN. Đơn DEMO 120.000 đồng. Yêu cầu QR không đăng nhập trả 403.
- ZXing đọc ảnh QR hiển thị ở chiều rộng màn hình 390 và 1280 px. Hai kết quả trùng nhau, đúng khối người nhận của ảnh gốc, số tiền, nội dung 25 ký tự và CRC. ADMIN tra được đơn bằng nội dung này, xác nhận thủ công và trang khách chuyển sang vé thử có nút tải PNG.
- Từ frontend chạy `node --experimental-strip-types --test vietqr.test.mjs` với Node 24. Hai kiểm thử đạt, gồm khôi phục UUID từ mã, kiểm tra số tiền và CRC bằng dữ liệu giả. Typecheck, lint và build đạt.
- Chưa kiểm tra trên ứng dụng ngân hàng. Không chuyển tiền, không gọi SePay và không nghiệm thu đối soát thật. Không lưu ảnh QR ngân hàng trong bằng chứng công khai.

## Đóng gói và kiểm thử v1.0.0-rc.2 ngày 24/12/2026

- Nền `main` tại `6902bef` (gồm showcase 7 sự kiện và VietQR cục bộ từ `029d1f6`), tăng [VERSION](../VERSION) lên `v1.0.0-rc.2` và bổ sung nạp `System.IO.Compression` trong `scripts/package-source.ps1` để chạy ổn định trên Windows PowerShell 5.1.
- Gói thử gồm 379 tệp, SHA-256 khớp, 0 tệp nhạy cảm hoặc cục bộ (`bank-qr-path.local.txt`, `accounts.local.txt`, `frontend/src/assets/showcase/`, `SPEC-DRIVEN-DEVELOPMENT.md`, `.env`, `node_modules`, `target`, `dist`).
- Giải nén sạch sang thư mục mới trên Windows x64 (Node 24.18.0, Maven Wrapper dựng đủ 5 JAR, `npm ci` cho `frontend` và `scripts/payment-demo`):
  - Frontend đạt `lint`, `typecheck`, `build` (cảnh báo chunk JS > 500 kB: 750,54 kB) và **17/17** kiểm thử (`categories`, `brand`, `metadata`, `banner`, `share`, `serve`, `vietqr`).
  - Luồng `--acceptance` trên PostgreSQL 17 mới, Gateway 18080, Vite 14173 và Chrome headless đạt `PASS stock and CSV`: sự kiện DEMO `9dda501d-c0a0-4aab-b38a-9e05502ad0a7`, đơn `73bc1aa6-03db-48f7-a157-c0c7902a91dd`, đóng checkout trước khi ADMIN xác nhận, đăng nhập mới, tải 2 PNG khác nhau và 2 PDF, CSV 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20; dừng sạch DB và tài khoản tạm.
- Sau khi cập nhật tài liệu, đóng gói lại `releases/EventPass-v1.0.0-rc.2.zip` cùng `.sha256` và đối chiếu toàn bộ tệp ngoài tài liệu khớp bản đã thử. Chưa kiểm tra trên máy người nhận, chưa chạy lại hồi quy backend Maven sau `029d1f6` (không sửa mã Java), chưa mở thu tiền thật và chưa đóng T18.

## Đóng gói và nghiệm thu cuối v1.0.0 ngày 25/12/2026

- **Phiên bản bàn giao cuối:** [VERSION](../VERSION) đặt `v1.0.0`, đóng gói bằng `scripts/package-source.ps1` thành `releases/EventPass-v1.0.0.zip` và tệp kiểm tra toàn vẹn `releases/EventPass-v1.0.0.zip.sha256` (0 tệp nhạy cảm hoặc cục bộ; giữ nguyên `rc.1` và `rc.2`).
- **Tổng hợp bằng chứng đạt trước khi đóng T18:**
  - **Backend Maven (5 module, 25/12):** 126 ca chạy, 119 đạt, 0 lỗi, 7 bỏ qua đúng theo cờ opt-in.
  - **Frontend (25/12):** `lint`, `typecheck`, `build` và **17/17** kiểm thử đơn vị đạt.
  - **E2E & Acceptance (25/12):** `--acceptance --regression` (5/5), `regression-api.mjs` (4/4), `regression-ui.mjs` (5/5), `acceptance.mjs` (4/4, `PASS stock and CSV`), `--acceptance --accounts` (1/1) đều đạt và dọn sạch môi trường.
  - **Đo tải 12.3 & phục hồi 11.4:** giữ nguyên bằng chứng đã duyệt ở [12.3](#sprint-123) và [11.4](#114--t14-và-phần-phục-hồi-t13a-ngày-21122026).
- **Quyết định T18:** **CHẤP NHẬN `v1.0.0`** (ngày 25/12/2026, theo ủy quyền toàn quyền của chủ dự án). Hoàn thành **29/29 SubSprint (100%)**. Xem đầy đủ quyết định và giới hạn vận hành sau bàn giao tại [BAN-GIAO.md](BAN-GIAO.md#quyết-định-nghiệm-thu-t18).
