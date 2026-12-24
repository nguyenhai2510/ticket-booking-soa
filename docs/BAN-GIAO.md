# Bàn giao EventPass v1.0.0-rc.2 · T18

> Cập nhật 24/12/2026 · Gói `v1.0.0-rc.2` đã bao gồm [showcase 7 sự kiện và VietQR VPBank cục bộ](PAYMENT-SIMULATOR.md#trải-nghiệm-sự-kiện-có-thật) cùng xác nhận thủ công cho đơn DEMO. Ảnh QR, cấu hình ngân hàng cục bộ và ảnh đệm showcase không nằm trong gói.

## Phạm vi bàn giao

**Bản dùng để nghiệm thu Payment Simulator.** Chủ dự án đã duyệt kết quả đo tải cục bộ 12.3 và chốt đạt 6.4 bằng phương án QR thanh toán tĩnh VPBank (0 đồng). Tiến độ là 26/29 SubSprint. Bàn giao cuối còn chờ duyệt. Chưa mở thu tiền thật.

Đặt `EventPass-v1.0.0-rc.2.zip` và `EventPass-v1.0.0-rc.2.zip.sha256` trong cùng thư mục. Mở PowerShell tại đó và chạy các lệnh sau. Chọn thư mục đích mới để tránh dùng lại bản dựng cũ.

~~~powershell
$name = 'EventPass-v1.0.0-rc.2'
$expected = ((Get-Content "$name.zip.sha256" -Raw).Trim() -split '\s+')[0]
if ((Get-FileHash "$name.zip" -Algorithm SHA256).Hash -ne $expected) { throw 'Sai SHA-256' }
if (Test-Path $name) { throw 'Thư mục đích đã tồn tại' }
Expand-Archive -LiteralPath "$name.zip" -DestinationPath .
Set-Location $name
if ((Get-Content VERSION -Raw).Trim() -ne 'v1.0.0-rc.2') { throw 'Sai phiên bản' }
~~~

SHA-256 giúp phát hiện thay đổi nội dung. Xác minh nguồn gửi riêng. [VERSION](../VERSION) xác định phiên bản của gói. Gói không chứa lịch sử Git, JAR, node_modules, cấu hình thật hoặc tài khoản. Cần truy cập kho phụ thuộc hoặc có sẵn bộ nhớ đệm khi dựng. Nếu dùng hướng dẫn triển khai từ ZIP, bỏ qua thao tác Git và bắt đầu từ thư mục đã giải nén.

## Tạo gói từ kho mã

Trên Windows, từ thư mục gốc của bản Git đã kiểm tra, chạy `./scripts/package-source.ps1` trong PowerShell. Lệnh đọc nội dung tại thư mục làm việc và tạo ZIP cùng tệp SHA-256 trong `releases/`. Kiểm tra thay đổi cục bộ trước khi đóng gói. Để tránh ghi đè, dùng `-OutputDirectory` trỏ tới thư mục mới nếu đã có gói cùng tên. ZIP và checksum không được Git theo dõi. Dùng checksum đi cùng đúng gói vì nội dung tài liệu và lockfile có thể khác giữa các lượt đóng gói.

## Chạy thử trên Windows x64

1. Cài JDK 17 hoặc 21, Node.js 22.13 trở lên và Chrome. Từ thư mục đã giải nén, chạy khối lệnh dựng năm JAR và cài hai nhóm phụ thuộc trong [Khởi chạy lại](PAYMENT-SIMULATOR.md#khởi-chạy-lại).
2. Thay lệnh khởi động demo thường bằng `node scripts/payment-demo/start.mjs --acceptance`. Chờ **Demo ready** trên cổng 14173.
3. Mở PowerShell thứ hai tại cùng thư mục. Chạy `node scripts/payment-demo/acceptance.mjs` và kiểm tra **PASS stock and CSV**, 1 đơn, 2 vé, 50.000 đồng. Nếu cần, chạy tiếp [hồi quy](PAYMENT-SIMULATOR.md#hồi-quy-sprint-122) và [đo tải](PAYMENT-SIMULATOR.md#đo-tải-sprint-123) theo hướng dẫn từng phiên.
4. Dùng `New-Item -ItemType File scripts/payment-demo/acceptance.stop.local` để dừng phiên trước khi khởi động cấu hình khác. Dữ liệu và tài khoản tạm sẽ bị xóa.

## Tài liệu và cách chạy

- [README](../README.md) là điểm bắt đầu. Xem [kiểm tra gói T18](TEST-PLAN.md#sprint-124), [số liệu tải](evidence/12.3/load.json) và [bằng chứng phục hồi](TEST-PLAN.md#114--t14-và-phần-phục-hồi-t13a-ngày-21122026). [Kế hoạch kiểm thử](TEST-PLAN.md), [API qua Gateway](API.md) và [Payment Simulator](PAYMENT-SIMULATOR.md) mô tả hợp đồng, vận hành demo và cách chạy lại các kiểm tra liên quan.
- Với demo thanh toán, chạy Payment Simulator trên Windows x64 với PostgreSQL thử và SMTP cục bộ theo hướng dẫn. Chế độ này chỉ xử lý đơn DEMO, cần ADMIN. Không dùng SePay, tunnel hoặc tiền thật. Giữ các database demo tách khỏi dữ liệu sản xuất.
- Với triển khai, làm theo [DEPLOYMENT-11.3](DEPLOYMENT-11.3.md), tạo cấu hình riêng từ [.env.production.example](../.env.production.example), kiểm tra cấu hình Compose không in bí mật rồi thực hiện migration và kiểm tra sau khởi động. Mẫu chỉ chứa placeholder. Không dùng `.env` cũ đang được Git theo dõi để lưu thông tin thật.
- Các endpoint công khai đi qua Gateway. API nội bộ kho không được đưa ra Gateway. Tài liệu API tóm tắt đường dẫn/quyền, còn DTO và kiểm tra thực tế trong đúng phiên bản mã là căn cứ khi tích hợp.

## Bằng chứng và giới hạn đã biết

- 12.3 đã đo 100 lượt xem sự kiện và 100 lượt giữ vé trên máy Windows cục bộ, với PostgreSQL 17 và các dịch vụ cùng máy. P95 lần lượt 239,41 ms và 1.822,79 ms. 100 lượt thanh toán giả lập khớp. Khi 20 người tranh 10 vé cuối, 10 người giữ được vé và 10 người nhận thông báo hết vé. Đây là phép đo ngắn trên máy cục bộ. Chưa đo trên VPS hoặc thử tải kéo dài. Chưa có ngưỡng p95 R13 đã được chốt.
- [Diễn tập phục hồi 11.4](BACKUP-RESTORE.md) đã phục hồi ba database thử sạch, đối chiếu SQL và API qua Gateway. Cần xác minh lịch sao lưu thật, mục tiêu mất tối đa 24 giờ dữ liệu và quyền truy cập bản sao ngoài máy. Lịch mẫu dừng ghi trong cửa sổ bảo trì.
- Payment Simulator và các test/tải dùng dữ liệu giả. Chưa nghiệm thu ngân hàng/SePay thật, Google Login tương tác, SMTP ngoài, HTTPS công khai trên VPS, điện thoại vật lý, hoặc quét QR với phần mềm ngoài. Phí vượt mức SePay Free còn cần làm rõ trước khi cấu hình.

## Tiếp nhận, triển khai và quay lui

1. Bên nhận kiểm tra ZIP và SHA-256, đọc đúng [VERSION](../VERSION), giải nén vào thư mục mới và xác định commit/tag tương ứng nếu có. Chạy build, lint/typecheck và các kiểm tra theo [TEST-PLAN](TEST-PLAN.md) trong môi trường cô lập. Lưu lại kết quả, phiên bản công cụ, thời gian và lỗi. Kết quả cục bộ của bên bàn giao không thay thế xác nhận trên máy nhận.
2. Bên nhận tự quản lý VPS/DNS, PostgreSQL, SMTP, OAuth, chứng chỉ, webhook và cảnh báo. Xem [hướng dẫn kết nối](EXTERNAL-SERVICES.md) và [triển khai](../DEPLOYMENT.md). Chuyển quyền quản trị qua kênh an toàn, xác minh quyền sở hữu và xác thực đa yếu tố, sau đó thay hoặc thu hồi thông tin cũ theo quy trình nhà cung cấp. Không đặt mật khẩu, token, QR hoặc thông tin ngân hàng vào repository, issue hay biên bản.
3. Trước khi cập nhật, sao lưu và xác nhận khả năng đọc bản sao. Dừng bán, tác vụ ghi và tác vụ định kỳ. Đối soát đơn đang xử lý. Chọn quy trình `fresh`/`upgrade` phù hợp. Không chạy mã cũ và mới đồng thời. Dùng [hướng dẫn triển khai](DEPLOYMENT-11.3.md) và [backup/restore](BACKUP-RESTORE.md). Giữ `EVENTPASS_CHECKOUT_ENABLED=false` và `EVENTPASS_TICKET_MAIL_ENABLED=false` cho tới khi cấu hình, thử lỗi và được nghiệm thu.
4. Sau khi cập nhật, kiểm tra trạng thái dịch vụ, API đọc qua Gateway, origin/HTTPS, đăng nhập, tạo sự kiện/đặt vé DEMO, email thử và đối soát theo đúng phạm vi môi trường. Chỉ mở lại bán khi người vận hành xác nhận dữ liệu và dịch vụ ổn định.
5. Nếu cập nhật lỗi, giữ hệ thống dừng ghi. Chỉ quay về image/mã cũ sau khi xác minh tương thích schema. Không mặc định migration có thể đảo ngược. Phục hồi ba DB theo kế hoạch đã thử trên môi trường cô lập và đối chiếu các giao dịch phát sinh ngoài mốc sao lưu trước khi chuyển lưu lượng.

## Danh sách kiểm tra trước khi nghiệm thu

- [ ] Bên nhận xác nhận đúng phiên bản và checksum của gói.
- [ ] Build, cấu hình, migration, API qua Gateway và luồng demo đạt trên môi trường tiếp nhận. Đính kèm kết quả, không kèm dữ liệu nhạy cảm.
- [ ] Bên nhận chứng minh quy trình sao lưu/phục hồi phù hợp môi trường và thống nhất cửa sổ bảo trì, người chịu trách nhiệm đối soát.
- [ ] Các hạng mục ngoài phạm vi mô phỏng (SePay/tiền thật, SMTP ngoài, Google, HTTPS/VPS và thử nghiệm browser/QR cần thiết) được hoàn tất hoặc ghi rõ là còn mở.
- [ ] Chủ dự án ghi quyết định **chấp nhận** hoặc **hoãn** T18, ngày và lý do. Cho tới khi quyết định này được ghi nhận, bàn giao chưa phải nghiệm thu cuối và không được bật thu tiền thật.
