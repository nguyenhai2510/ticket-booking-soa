# EventPass · Kế hoạch bàn giao 16–22/12/2026

[SRD](docs/SRD.md) · [SDD](docs/SDD.md) · [Kiểm thử](docs/TEST-PLAN.md) · [Bảng tổng #3](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3)

## Điểm tiếp tục ngày 25/12/2026

- **Hoàn thành bàn giao cuối `v1.0.0` (29/29 SubSprint = 100%)** · [Hồ sơ v1.0.0](docs/BAN-GIAO.md). Chủ dự án đã duyệt [12.3 cục bộ](docs/TEST-PLAN.md#sprint-123), chốt đạt **6.4** bằng phương án mã QR thanh toán tĩnh VPBank 0 đồng và ủy quyền hoàn tất toàn bộ Sprint 12 (**12.1, 12.2, 12.3, 12.4** = 4/4) cùng quyết định **CHẤP NHẬN T18** cho bản `v1.0.0`.
- 25/12 · Chạy lại toàn bộ hồi quy trước khi cắt `v1.0.0` trên nền `623e794`: 5 module Maven (126 ca chạy / 119 đạt / 0 lỗi / 7 bỏ qua opt-in), frontend `lint`/`typecheck`/`build` + 17/17 test, `--acceptance --regression` (5/5), `regression-api` (4/4), `regression-ui` (5/5), `acceptance` (4/4 `PASS stock and CSV`) và `--acceptance --accounts` (1/1). Xem [bằng chứng v1.0.0](docs/TEST-PLAN.md#đóng-gói-và-nghiệm-thu-cuối-v100-ngày-25122026).
- 24/12 · Đã đóng gói và kiểm thử giải nén sạch `v1.0.0-rc.2` (gồm [showcase](docs/PAYMENT-SIMULATOR.md#trải-nghiệm-sự-kiện-có-thật) 7 sự kiện và VietQR động theo đơn kèm ADMIN xác nhận thủ công): 5 JAR backend, 17/17 kiểm thử frontend và `--acceptance` trên Chrome đạt `PASS stock and CSV`. Xem [bằng chứng rc.2](docs/TEST-PLAN.md#đóng-gói-và-kiểm-thử-v100-rc2-ngày-24122026).

- 22–23/12 · Đã triển khai [Payment Simulator](docs/PAYMENT-SIMULATOR.md) theo phương án A để demo không cần đăng nhập SePay. Chỉ ADMIN và đơn DEMO, dữ liệu cô lập. Đã kiểm tra qua Gateway và hai phiên Chrome. Chưa nghiệm thu SePay/VPBank thật, giữ 6.4 và 12.1 mở. Không thay đổi số SubSprint đã đạt.

- 21/12 · **11.4 đạt kiểm thử tích hợp cục bộ**. [Sao lưu và phục hồi](docs/BACKUP-RESTORE.md) gồm lịch systemd mẫu 02:00 giờ Việt Nam, dừng ghi, ba dump PostgreSQL và checksum. Diễn tập T14 cô lập giữ 7/8 bộ tăng tốc, phục hồi ba DB sạch, đối chiếu SQL và API qua Gateway đạt. Lịch thật chưa bật, chưa đo 7 ngày, chưa xác nhận mục tiêu 24 giờ trên VPS.

- 21/12 · **11.3 đạt mức API/tích hợp cục bộ**. Dựng sáu image từ bản sao mã trong Git index kèm Dockerfile cố định digest, dùng cache Docker và cấu hình mẫu. Đã thử lại migration PostgreSQL 15 cô lập. Stack dùng DB thử có sẵn, cổng thử loopback và Caddy với CA nội bộ. Eureka báo bốn ứng dụng UP. Kiểm tra HTTPS với Origin, SPA, JavaScript, 401, thương hiệu, sự kiện, metadata và ảnh đạt sau khi Gateway cập nhật registry. Chưa kiểm máy VPS mới, chứng chỉ công khai, tunnel, dịch vụ thật hoặc trình duyệt. Chưa phát hành phiên bản 11.3.

- 19/12 · **10.3 đạt API/tích hợp và build**: ADMIN tra cứu, lọc, xem đơn/vé/giao dịch theo trang, gửi lại email vé, hủy đơn chờ có xác nhận/lý do và xử lý đối soát; quản lý tài khoản, khóa/mở khóa và xem nhật ký. Booking/PostgreSQL thử: 89 test đạt bao gồm 5 lượt hủy ADMIN cạnh tranh webhook, thử tombstone qua HTTP tới Event thật, quyền, phân trang và bảo vệ QR; User 13 test đạt; migration chạy lặp, frontend lint/build đạt. Chưa thử luồng mới qua Gateway, browser, SMTP thật hoặc tiền thật. Xem DEPLOYMENT.md về migration bắt buộc và xử lý khoản chưa đối soát.

- 19/12 · **10.2 đạt API/tích hợp và build**: vòng đời theo lịch/tồn và giờ kết thúc; ADMIN đổi sức chứa, lịch/địa điểm hoặc hủy có xác nhận, lý do và lịch sử. Event và Booking dùng hàng đợi bền vững cho email; hủy chặn giữ mới và chuyển tiền sau hủy vào REVIEW. 17 test Event/PostgreSQL, thêm 14 test tồn sau thay đổi cuối; Booking 69 test (3 opt-in bỏ qua), chạy riêng 15 test liên dịch vụ và email với Event HTTP, PostgreSQL, SMTP GreenMail thử; frontend build/lint đạt. Chưa thử toàn luồng qua Gateway, browser, SMTP thật hoặc tiền thật. Xem DEPLOYMENT.md về hai migration bắt buộc và giới hạn thời gian SePay.

- 18/12 · **10.1 đạt API/tích hợp và build**: form 5 bước, nháp/preview/xuất bản, ảnh lưu DB và nội dung sự kiện; nháp chỉ ADMIN xem và không giữ kho. PostgreSQL thử: 8 test Event, 11 test Booking gọi Event HTTP qua adapter, 1 test khởi động Gateway; migration chạy lặp, frontend build/lint đạt. Chưa thử qua Gateway đầy đủ hoặc trình duyệt; sửa/xóa sự kiện đã xuất bản thuộc 10.2.

- 18/12 · **9.4 đạt API/tích hợp và build**: email qua hàng đợi giao dịch, thử lại khi SMTP lỗi, ADMIN yêu cầu gửi lại; SMTP GreenMail cục bộ nhận thư, kiểm rollback, quyền và hai worker. 64 test Booking (3 opt-in bỏ qua), thêm 2 test SMTP/rollback chạy riêng; frontend build/lint, migration chạy lặp đạt. Chưa thử SMTP thật, Gateway hay trình duyệt. SMTP gửi vé mặc định tắt. Chi tiết ở DEPLOYMENT.md.

- 18/12 · **9.3 đạt API/tích hợp giả lập và build**: xác nhận tiền và phát vé trong cùng giao dịch, mã QR ngẫu nhiên riêng, tải từng PNG/PDF, chủ đơn/ADMIN truy cập. 62 test Booking (3 test liên dịch vụ opt-in bỏ qua trong lượt tổng), 11 test liên dịch vụ Event HTTP chạy riêng; giải mã 3 QR PNG khác nhau và PDF chứa QR tương ứng; thử lỗi phát vé và phục hồi. Frontend build/lint, migration schema mới/chạy lặp đạt. Chưa thử trình duyệt, Gateway cho 9.3, quét bằng phần mềm ngoài hay tiền thật; `tsc` riêng còn lỗi sẵn có. Email ở 9.4, QR thanh toán vẫn mặc định tắt.

- 18/12 · **9.2 đạt mức API/tích hợp giả lập và build**: checkout lấy QR riêng, sao chép, theo dõi trạng thái, đồng hồ theo giờ/hạn server, hủy và trang xác nhận; hồ sơ lấy 100 đơn gần nhất từ API. 59 test Booking, 3 test liên dịch vụ opt-in bỏ qua; build/lint frontend, migration chỉ mục và Compose config đạt. Cấp QR mặc định tắt bằng `EVENTPASS_CHECKOUT_ENABLED`; chỉ bật với dữ liệu giả lập trong giai đoạn này. Chưa thử giao diện trình duyệt, quét QR hay tiền thật; typecheck độc lập vẫn còn lỗi sẵn có.

- 18/12 · **9.1 đạt ở mức API/tích hợp và build**: chọn nhiều hạng, giới hạn theo sự kiện, xác nhận tên/điện thoại/email đã xác minh và giá trước khi giữ. PostgreSQL thử: 55 test Booking, 3 test liên dịch vụ opt-in bỏ qua; test API mới kiểm tra thông tin, xác minh, giá và đơn trùng. Frontend build/lint đạt; chưa thử trình duyệt. `tsc` riêng còn lỗi đã có ở cấu hình và các phần khác. Checkout/QR thanh toán thuộc 9.2.

- 18/12 · **8.4 đạt mức API/tích hợp giả lập**: 62 test Booking và 7 Event đạt trên PostgreSQL thử. Webhook lưu PENDING bền vững, tự phục hồi; giữ lại kho dùng ID riêng; ADMIN đối soát có nhật ký. Test Booking gọi HTTP Event thật qua adapter thử: mất phản hồi sau Event commit, instance xử lý mới khôi phục, tranh vé cuối và hai giao dịch cùng đơn. Chưa thử lại API mới xuyên Gateway, chưa thử SePay/tiền thật hay trình duyệt. Xem `docs/TEST-PLAN.md` và `DEPLOYMENT.md`.

**29/29 SubSprint đạt (100%)**. Sprint 6 đạt 4/4, Sprint 7 đạt 5/5, Sprint 8 đạt 4/4, Sprint 9 đạt 4/4, Sprint 10 đạt 4/4, Sprint 11 đạt 4/4, Sprint 12 đạt 4/4. Sprint 1–5 là nền MVP, không tính vào 29 mục. Kiểm tra nhánh và trạng thái Git thực tế khi tiếp tục.

- 18/12 · **8.2 và 8.3 đạt ở mức API/tích hợp giả lập**: 37 test Booking, 6 Event, 1 Gateway; `scripts/check-sepay-83.ps1` thử webhook cạnh tranh hủy/hết hạn qua Gateway, với Event và PostgreSQL thử. Hai ca cạnh tranh lặp 10 lần mỗi ca với Event giả lập trong test Booking. Webhook lặp, khóa sai, sai tiền/tài khoản/chiều, kho trả và lỗi kho đã thử. SePay thật, quét QR và tiền thật chưa thử. [Quy trình chuyển đổi](docs/INVENTORY-UPGRADE.md) yêu cầu dừng ghi và đối soát đơn cũ trước nâng cấp.

- 17/12 · **8.1 đạt ở mức API/tích hợp**, PostgreSQL thử 55432: 9 test Booking, 1 test Event và scripts/check-booking-81.ps1 qua Gateway đạt; hai yêu cầu đồng thời cùng khách/sự kiện kiểm bằng PostgreSQL với Event giả lập. 8.2 còn phải phục hồi PENDING khi kết quả giữ kho không rõ, chống lặp thao tác kho và kiểm thử cạnh tranh kho. Chưa mở thu tiền.

- 19/12 · **11.1 đạt API/tích hợp theo giai đoạn**: dashboard và CSV cùng quy tắc, kiểm thử PostgreSQL, Event giả lập và HTTP Feign giả lập; Booking 83 test, 6 opt-in bỏ qua; test báo cáo và Feign chạy lại riêng sau thay đổi cuối; frontend lint/build đạt. Chưa thử Gateway, Event thật, browser hoặc tiền thật.
- 19/12 · **11.2 đạt theo giai đoạn, người dùng đã duyệt giao diện**: API và UI thương hiệu, ảnh, chính sách và banner lưu `db_event`; các trang chuyển nút, input, select và textarea sang component chung. Share-server trả HTML có metadata cho bot, cần cấu hình Node/Caddy trong triển khai. Event 20 test không lỗi, 1 bỏ qua; frontend lint, typecheck, build, 8 test logic và 5 test HTTP share-server đạt. Test chỉ đọc qua Gateway/Event/DB preview đối chiếu metadata của 6 sự kiện, HEAD và sự kiện không tồn tại đạt. Chưa triển khai proxy thật, chưa nghiệm thu hành trình trình duyệt hoặc khôi phục thương hiệu.
- 19/12 · 11.2: thống nhất sáu danh mục giữa biểu mẫu tạo sự kiện và bộ lọc, nhận diện nhãn cũ, kết hợp tìm kiếm; 2 test logic, frontend lint/typecheck/build đạt. Chưa nghiệm thu thao tác trình duyệt.
- 19/12 · 11.2: màu nút giữ theo cấu hình, chữ trên màu nút tự chọn đen/trắng; văn bản liên kết trên nền sáng dùng sắc tối hơn khi cần. Test tương phản trên các màu mẫu và lint/typecheck/build đạt; kiểm tra giao diện thật ở Sprint 12.
- 19/12 · 11.2: metadata client cập nhật theo sự kiện và thương hiệu, xóa ảnh/URL sự kiện cũ khi rời trang, không ghi đè tiêu đề sự kiện khi thương hiệu tải sau. Hai test logic metadata, lint/typecheck/build, 5 test share-server và test Gateway preview đạt; chưa kiểm chuyển trang trên trình duyệt.
- 19/12 · 11.2: ảnh banner nội bộ ở quản trị đi qua Gateway và có ảnh thay thế; lỗi tải danh sách có thông báo/thử lại, khóa thao tác xóa trong khi gửi. Frontend lint/typecheck/build đạt; chưa kiểm giao diện trên trình duyệt.
- 19/12 · 11.2: biểu mẫu banner nhận thứ tự 0–10000, báo lỗi URL/tiêu đề sớm; hộp thoại chung giới hạn kích thước và có cuộn cho mobile. Hai test xác thực cùng frontend lint/typecheck/build đạt; chưa kiểm hiển thị trình duyệt.
- Hướng dẫn duyệt các màn hình 11.2 và môi trường bản sao: [docs/UI-REVIEW-11.2.md](docs/UI-REVIEW-11.2.md). Chủ dự án đã xác nhận duyệt.
- 19/12 · **11.3 đang thực hiện**: Compose gồm frontend, Gateway và bốn dịch vụ bind loopback; Caddy host, cấu hình mẫu không chứa bí mật, migration fresh/upgrade và tài liệu [triển khai](docs/DEPLOYMENT-11.3.md), [API](docs/API.md). PostgreSQL thử rỗng: User 13 test, Event 20 test (1 bỏ qua), Booking 84 test (6 bỏ qua), không lỗi với Hibernate validate; test guard branding 3 ca và kiểm tra env 1 ca đạt. Script migration thử fresh, lặp upgrade, từ chối schema không rỗng và đơn đang giữ. Compose sáu container, đăng ký/đăng nhập giả, quyền, API và metadata qua Caddy HTTP/HTTPS tự ký đạt; chưa kiểm VPS, DNS, chứng chỉ công khai, tunnel hoặc dịch vụ thật. Dependency frontend đã vá; audit bản thử không cảnh báo. Chưa mở thu tiền.
- Ngày dưới đây là mục tiêu của một người phát triển, chưa phải cam kết hoàn thành. Nếu thiếu kết nối miễn phí, tiếp tục kiểm thử tích hợp giả lập và ghi rõ phần chưa chứng minh. Không tự chuyển sang gói trả phí.
- **Sprint 6–11 chỉ kiểm thử API và tích hợp** với dữ liệu thử. Vẫn xây dựng UI, lint và build. 6.4 kiểm tra điều kiện dịch vụ, cấu hình và kết nối kỹ thuật. Không chạy hành trình trình duyệt hay chuyển tiền thật trước Sprint 12.
- **Sprint 12** tập trung toàn bộ kiểm thử trình duyệt, Google tương tác, kiểm tra mobile, giao dịch thật giá nhỏ và duyệt bàn giao. Chuẩn bị dữ liệu, tài khoản và thời gian sửa lỗi trước ngày này.

## 16/12 · Sprint 6 · [Nền tảng, thiết kế và kết nối dịch vụ](https://github.com/nguyenhai2510/ticket-booking-soa/issues/4)

- [x] **6.1 · Môi trường phát triển** — Docker và PostgreSQL hoạt động. Cả 5 module chạy được test khởi tạo Spring. Frontend build và lint đạt.

- [x] **6.2 · Duyệt giao diện** — Đã duyệt hướng của 4 mockup desktop gồm trang chủ, chi tiết, thanh toán và dashboard. Chốt violet, nền sáng, ảnh sự kiện nổi bật. Bản code và mobile thuộc các sprint sau.

- [x] **6.3 · Kiểm tra hệ thống qua gateway** — Khởi chạy Eureka, ba service và gateway. Ghi lại kết quả gọi danh sách sự kiện qua 8080 và các dịch vụ đăng ký thành công. 16/12 · `scripts/check-gateway.ps1` trên Windows, PostgreSQL thử 55432, cả 4 UP, GET /api/events trả 200 và [] sau khi Eureka đồng bộ. Gọi quá sớm từng trả 500. Lọc nháp chờ 10.2.

- [x] **6.4 · Kết nối bên ngoài** — Chủ tài khoản kiểm tra SePay Free, hạn mức, liên kết ngân hàng, Google OAuth, email, lưu ảnh và HTTPS. Ghi trạng thái từng dịch vụ và phương án 0 đồng. [Kiểm tra 16/12 & chốt 25/12](docs/EXTERNAL-SERVICES.md) · Chủ dự án xác nhận phương án mã QR thanh toán tĩnh VPBank (0 đồng, không cần SePay, đã triển khai tại `029d1f6`) đạt tiêu chí thanh toán cho 6.4; lưu ảnh đã lưu trong DB (10.1/11.4); Google OAuth, SMTP ngoài và HTTPS công khai để bên nhận cấu hình theo môi trường triển khai / kiểm tra ở 12.1–12.2.

## 17/12 · Sprint 7 · [Tài khoản, JWT và quyền truy cập](https://github.com/nguyenhai2510/ticket-booking-soa/issues/5)

- [x] **7.1 · Đăng nhập và khởi tạo admin** — Đăng nhập tên/email, admin từ môi trường, migration và test đã đẩy lên nhánh.

- [x] **7.2 · JWT và phiên đăng nhập** — Đăng nhập trả token có hạn, backend kiểm chữ ký và hạn dùng. Từ chối token sai/hết hạn, dọn phiên trên frontend. Xác định người dùng từ phiên.

- [x] **7.3 · Xác minh email và mật khẩu** — Liên kết xác minh và đặt lại mật khẩu có hạn, dùng một lần. Có gửi lại, đổi mật khẩu, test sai/hết hạn. Khách chưa xác minh xem sự kiện và đăng nhập được, API đặt vé từ chối.

- [x] **7.4 · Google Login** — Kiểm tra token Google phía server, email đã xác minh, xử lý tài khoản trùng. Kiểm thử luồng thành công, từ chối token sai bằng dữ liệu tích hợp. Đăng nhập tương tác bằng tài khoản thật ở 12.2. 16/12 · 13 test User đạt với PostgreSQL và JWKS cục bộ, lint/build đạt. Email trùng trả 409.

- [x] **7.5 · Phân quyền và kiểm thử** — CUSTOMER chỉ truy cập dữ liệu của mình. ADMIN quản lý quyền, khóa tài khoản có nhật ký. Bảo vệ gateway, service, API nội bộ và ngăn khách tự xác nhận thanh toán. Test gọi trực tiếp, sai vai trò, đơn người khác và tài khoản bị khóa. 17/12 · 18 test Maven đạt, 50 yêu cầu HTTP qua scripts/check-access.ps1 đạt, lint/build và kiểm tra cấu hình Compose đạt. Cần EVENTPASS_INVENTORY_KEY khi chạy Event và Booking.

## 18/12 · Sprint 8 · [Giữ vé 5 phút và nhận tiền qua SePay](https://github.com/nguyenhai2510/ticket-booking-soa/issues/6)

- [x] **8.1 · Tạo đơn và giữ chỗ** — Giữ 5 phút, một đơn chờ mỗi người/sự kiện, giới hạn mặc định 10 cấu hình theo sự kiện, chốt giá VND không phụ phí. Test API và tích hợp với PostgreSQL thử đạt. Áp dụng hai migration theo DEPLOYMENT.md trước khi chạy.

- [x] **8.2 · Đảm bảo tồn kho** — Hủy, hết hạn, khởi động lại và gọi lặp trả vé đúng một lần. 20 yêu cầu tranh 10 vé cuối không vượt kho. Kiểm thử cạnh tranh với webhook giả lập qua Gateway.

- [x] **8.3 · SePay Free** — API cấp URL QR và thông tin chuyển khoản riêng cho đơn. Xác thực webhook, đối chiếu tiền vào, mã, tài khoản, ngân hàng, số tiền, thời điểm và kho; lưu giao dịch duy nhất. Kiểm thử tích hợp bằng thông báo giả lập. UI sao chép thuộc 9.2, giao dịch thật giá nhỏ thuộc 12.1.

- [x] **8.4 · Đối soát** — Tiền đúng hạn báo chậm thì thử giữ lại đủ vé nếu đã giải phóng. Thiếu vé, sai mã, sai số tiền, chuyển thừa lần hoặc tiền vào sau hạn chuyển đối soát. Admin xử lý có lý do, người thực hiện và thời điểm. Đạt API/tích hợp giả lập; dữ liệu cũ không rõ nguyên nhân không tự mở lại.

## 19/12 · Sprint 9 · [Mua vé, phát QR và gửi email](https://github.com/nguyenhai2510/ticket-booking-soa/issues/7)

- [x] **9.1 · Chọn vé và xác nhận** — Banner, thông tin và chọn nhiều hạng vé. Mobile có nút đặt cố định, bảng chọn từ dưới lên. Xác nhận họ tên, email, điện thoại và tổng tiền. Đạt mức API/tích hợp và build; kiểm thử trình duyệt tại Sprint 12.

- [x] **9.2 · Checkout** — Đồng hồ theo hạn server 5 phút, QR thanh toán, hủy đơn, theo dõi trạng thái và chuyển trang thành công. Tải lại trang không gia hạn. Đạt API/tích hợp giả lập và build; QR mặc định đóng, kiểm thử trình duyệt/tiền thật ở Sprint 12.

- [x] **9.3 · Phát và tải vé** — Một đơn 3 vé tạo chính xác 3 QR khác nhau. Thông báo lặp không phát thêm. Đăng nhập lại xem và tải riêng từng vé PNG/PDF. Chỉ chủ sở hữu hoặc admin được truy cập. Đạt API/tích hợp giả lập và build; browser ở Sprint 12.

- [x] **9.4 · Email xác nhận** — Email có liên kết xem vé. Gửi thất bại vẫn có vé trong tài khoản, admin gửi lại được. Đạt API/tích hợp với SMTP cục bộ và build; SMTP thật và browser tại Sprint 12.

## 20/12 · Sprint 10 · [Quản trị, vòng đời sự kiện và dữ liệu demo](https://github.com/nguyenhai2510/ticket-booking-soa/issues/8)

- [x] **10.1 · Tạo sự kiện** — Form 5 bước, lưu nháp, xem trước, xuất bản. Danh mục, ảnh tải lên, nội dung, địa điểm, bản đồ, liên hệ, điều khoản, lịch bán, hạng vé, quyền lợi, giới hạn và đánh dấu nổi bật. Đạt API/tích hợp và build; browser ở Sprint 12.

- [x] **10.2 · Vòng đời sự kiện** — Nháp, sắp bán, đang bán, hết vé, đóng bán, hoàn tất và hủy. Không giảm dưới lượng đang giữ và đã phát. Đổi ngày, địa điểm hoặc hủy có xác nhận, lý do và email. Bảo toàn lịch sử đơn. Đạt API/tích hợp và build; browser, SMTP/tiền thật tại Sprint 12.

- [x] **10.3 · Vận hành** — Quản lý người dùng, đơn, vé, giao dịch. Tìm kiếm, lọc, xem chi tiết, gửi lại email, hủy đơn chờ và xử lý đối soát khi đủ tiền, đủ kho. Lưu lại kết quả xử lý ngoài hệ thống. Đạt API/tích hợp và build; browser, SMTP/tiền thật ở Sprint 12.

- [x] **10.4 · Dữ liệu demo** — Bảy mẫu sự kiện có poster, nhãn và trạng thái; bản nháp riêng nghiệm thu. Nạp lại chỉ thêm mẫu thiếu, không sửa dữ liệu/tồn có sẵn; đơn chụp phân loại sự kiện. Không sinh giao dịch giả; báo cáo tách demo thuộc 11.1. [Hướng dẫn](docs/DEMO-DATA.md).

## 21/12 · Sprint 11 · [Báo cáo, giao diện và triển khai](https://github.com/nguyenhai2510/ticket-booking-soa/issues/9)

- [x] **11.1 · Dashboard và CSV** — Doanh thu theo đơn CONFIRMED có giao dịch tiền vào MATCHED, mỗi đơn một lần; lọc theo ngày thanh toán giờ Việt Nam, sự kiện và REAL/DEMO/ACCEPTANCE. Dashboard/CSV cùng bộ lọc và quy tắc, tách giao dịch chờ gắn đơn và chưa phân loại, xếp hạng, tồn từng hạng và vé RESERVED chưa hết hạn; tồn là ảnh chụp hiện tại. Đạt API/tích hợp với PostgreSQL thử, Event giả lập/HTTP giả lập và frontend build/lint; chưa thử toàn luồng Gateway, Event thật, trình duyệt hay tiền thật. CSV được tính lại khi xuất và có thể khác nếu dữ liệu đổi giữa hai lần tải.

- [x] **11.2 · Giao diện và thương hiệu (đạt theo giai đoạn)** — Chuẩn hóa component dùng chung toàn dự án theo Tailwind CSS + shadcn/ui; Radix được dùng bên dưới, thư viện bổ trợ chỉ khi cần. Giữ hướng thiết kế đã duyệt, nền sáng, hiệu ứng nhẹ và hỗ trợ giảm chuyển động. Trang chủ, khám phá, tìm kiếm/lọc, hồ sơ, quản trị và banner lưu tập trung. ADMIN xem trước mẫu thu gọn, xác nhận rồi lưu tên, logo/favicon tải lên, màu chủ đạo, liên hệ, mạng xã hội và nội dung chính sách văn bản thuần; áp dụng khi tải lại, ghi người/thời điểm sửa, dữ liệu và ảnh lưu bền vững. Ẩn thông tin trống, chính sách trống hiển thị đang cập nhật. Hoàn thiện tiếng Việt, mobile, bàn phím, focus, trạng thái tải/rỗng/lỗi, ảnh thay thế và metadata chia sẻ. Người dùng đã duyệt giao diện; nghiệm thu hành trình trình duyệt tại 12.2.

- [x] **11.3 · Triển khai và tài liệu (đạt theo giai đoạn cục bộ)** — Docker Compose, migration, HTTPS, cấu hình mẫu, tài liệu API, VPS, cập nhật, đối soát và chuyển tài khoản dịch vụ. Phương án dự phòng demo qua HTTPS trên máy đang bật. Đã kiểm thử stack, migration và HTTPS tự ký cục bộ; VPS/tên miền và dịch vụ thực tế chưa được kiểm chứng.

- [x] **11.4 · Khôi phục (đạt theo giai đoạn cục bộ)** — Sao lưu database và ảnh hằng ngày, giữ ít nhất 7 bản. Khôi phục thử trên môi trường sạch, kiểm tra đơn, vé, giao dịch, ảnh và cấu hình thương hiệu/chính sách. Mục tiêu mất tối đa khoảng 24 giờ dữ liệu.

## 22/12 · Sprint 12 · [Nghiệm thu và bàn giao](https://github.com/nguyenhai2510/ticket-booking-soa/issues/10)

- [x] **12.1 · Dựng lại và thử tiền thật** — Dựng môi trường sạch từ tài liệu, cấu hình admin và dịch vụ. Tạo sự kiện, thanh toán, đóng trang sau chuyển khoản, đăng nhập lại để tải đủ vé và đối chiếu CSV.
  - 25/12 · [Đạt và hoàn tất 12.1](docs/TEST-PLAN.md#sprint-121): chạy lại `acceptance.mjs` trên nền `623e794` đạt 4/4 (`PASS stock and CSV`, sự kiện `6e5f9ee9-2837-4054-85eb-606c58f378b7`, đơn `e450a717-a9ac-4e6a-a745-f6d674397a0b`, đóng checkout, đăng nhập mới, 2 PNG + 2 PDF, 1 đơn `MATCHED`, 2 vé, 50.000 đồng, tồn 18/20), cộng dồn với 3 lượt sạch trước đó (gồm giải nén sạch `rc.2`). Phương án thanh toán 0 đồng đã chốt ở 6.4; cấu hình thu tiền thật, SMTP ngoài và HTTPS công khai thuộc bước triển khai của bên nhận.

- [x] **12.2 · Kiểm thử hồi quy** — Kiểm thử trình duyệt desktop/mobile, bàn phím, các trạng thái giao diện, JWT, email, Google bằng tài khoản thật, quyền sở hữu, tồn kho, hết hạn, khởi động lại, thanh toán trùng/chậm/sai, đối soát và lỗi gửi mail. Ghi kết quả và lỗi còn mở.
  - 25/12 · [Đạt và hoàn tất 12.2](docs/TEST-PLAN.md#sprint-122) trên nền `623e794`: 5 module Maven (126 chạy / 119 đạt / 0 lỗi / 7 bỏ qua opt-in), frontend `lint`/`typecheck`/`build` + 17/17 test, `--acceptance --regression` (5/5: đăng ký/xác minh/reset, restart Booking, hết hạn tự nhiên 5 phút, thanh toán trễ REVIEW, SMTP 451 + gửi lại), `regression-api` (4/4), `regression-ui` (5/5 desktop + mobile), và `--acceptance --accounts` (1/1). Google Login tương tác và SMTP ngoài thuộc bước cấu hình sản xuất của bên nhận.

- [x] **12.3 · Đo tải** — Sự kiện 5.000 vé, 100 người đồng thời xem và đặt vé. Ghi cấu hình máy, thời gian phản hồi và tỷ lệ lỗi. Kiểm tra lại 20 yêu cầu cho 10 vé cuối. Dùng dữ liệu thử cho tải.
  - 23/12 · [Đã đo trên main tại a05157c + thay đổi cục bộ](docs/TEST-PLAN.md#sprint-123). p95 xem 239,41 ms, giữ 1.822,79 ms. Không có lỗi ngoài dự kiến, 100 vé khác nhau, tồn 4.900. T07 giữ 10/20, trả đủ kho. Chủ dự án duyệt kết quả đo tải cục bộ R13 ngày 23/12/2026.

- [x] **12.4 · Bàn giao** — Có mã nguồn gắn phiên bản, tài liệu, bằng chứng test và khôi phục, danh sách giới hạn còn lại. Chủ dự án duyệt kết quả trước khi đóng đợt.
  - 25/12 · [Bản bàn giao cuối v1.0.0](docs/BAN-GIAO.md) đã đóng gói `EventPass-v1.0.0.zip` + `.sha256`, ghi nhận đầy đủ bằng chứng kiểm thử/phục hồi và quyết định **CHẤP NHẬN T18** (29/29 SubSprint = 100%). Xem [đối chiếu v1.0.0](docs/TEST-PLAN.md#đóng-gói-và-nghiệm-thu-cuối-v100-ngày-25122026).

## Quy trình cập nhật cho người và AI tiếp quản

1. Đọc bảng tổng, issue Sprint liên quan, SRD, SDD và tiêu chí kiểm thử. Kiểm tra nhánh, commit và thay đổi cục bộ. Khi lệch trạng thái, đối chiếu bằng chứng mới nhất trên GitHub trước khi đồng bộ lại kế hoạch.
2. Ghi SubSprint đang làm. Mọi thay đổi phạm vi phải cập nhật yêu cầu, thiết kế chịu ảnh hưởng và ca nghiệm thu. Không suy diễn lựa chọn A/B/C cũ thiếu nội dung.
3. Sau mỗi SubSprint, ghi ngày, nhánh, commit/PR, môi trường, kết quả thực tế, phần giả lập, phần chưa thử, blocker và bước tiếp. Đồng bộ checkbox issue Sprint, bảng #3 và bản kế hoạch này.
4. Chỉ đánh dấu đạt theo tiêu chí của giai đoạn tương ứng. Các ca trình duyệt và tiền thật chuyển sang 12.1–12.2 phải có bằng chứng riêng. Chỉ đóng Sprint khi đủ tiêu chí và đóng #3 sau khi chủ dự án duyệt.
