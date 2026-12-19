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

