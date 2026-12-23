# Trình diễn thanh toán không dùng ngân hàng

Chỉ dùng dữ liệu giả trên máy cá nhân. Bản trình diễn Windows x64 dùng PostgreSQL 17 riêng, hai tài khoản tạm và hộp nhận SMTP cục bộ. Không đăng nhập SePay, không mở tunnel, không chuyển tiền. QR tải về sau xác nhận là QR của vé thử.

## Trình diễn trong hai cửa sổ

1. Khi terminal báo `Demo ready`, mở `scripts/payment-demo/accounts.local.txt` trên máy này. Mỗi dòng gồm tên đăng nhập và mật khẩu sinh cho phiên. Không chụp màn hình file này hay thêm nó vào Git.
2. Trong cửa sổ thường, đăng nhập **simbuyer** tại [EventPass](http://127.0.0.1:4173/login). Chọn [sự kiện Demo đang bán](http://127.0.0.1:4173/events/10400000-0000-4000-8000-000000000003), chọn vé, điền thông tin thử và đặt. Giữ trang checkout mở. Đơn giữ vé 5 phút.
3. Trong cửa sổ riêng tư hoặc hồ sơ trình duyệt khác, đăng nhập **simadmin** tại [Mô phỏng thanh toán](http://127.0.0.1:4173/admin/payment-simulator). Hai tab thường dùng chung phiên đăng nhập. Nếu đã mở trang trước khi đặt, bấm **Tải lại đơn**.
4. Chọn đúng đơn theo mã, thời gian và số tiền. Có thể đi từ trang vận hành qua nút **Mô phỏng**. Chọn **Đúng số tiền** rồi **Gửi mô phỏng**. Chờ checkout cập nhật sau khoảng 5 giây. Mở vé và tải PNG/PDF. Nếu đã đóng checkout, đăng nhập lại và vào hồ sơ để xem đơn.
5. Trên cùng đơn, chọn **Gửi trùng giao dịch**. Mã giao dịch không đổi và không phát thêm vé. Trong báo cáo chọn bộ dữ liệu DEMO. Email vé chỉ đi tới hộp nhận trong tiến trình Node, terminal báo `Demo ticket email received locally`.

## Sáu kịch bản

| Lựa chọn | Điều kiện và kết quả mong đợi |
|---|---|
| Đúng số tiền | Đơn đang giữ, thanh toán khớp, chuyển CONFIRMED và phát vé |
| Thiếu tiền | Chuyển một nửa số tiền, REVIEW do AMOUNT_MISMATCH |
| Thừa tiền | Thêm 1 đồng, REVIEW do AMOUNT_MISMATCH |
| Sai nội dung | REVIEW do INVALID_REFERENCE, giao dịch chưa gắn đơn. Xem trong mục giao dịch, checkout vẫn chờ |
| Gửi trùng giao dịch | Chạy sau Đúng số tiền, xử lý lại cùng mã giao dịch |
| Thanh toán quá hạn | Đợi hết hạn thực tế rồi gửi, REVIEW do OUTSIDE_RESERVATION. Không tự mở lại đơn khách đã hủy |

Dùng đơn riêng cho từng tình huống nếu cần trình diễn kết quả độc lập. Mỗi cặp đơn và kịch bản có mã ổn định, bấm lại không tạo khoản mới. Nếu đã có khoản cần đối soát, một giao dịch đúng sau đó không tự xóa khoản đó. Không chọn kịch bản nào để thử hết hạn tự nhiên.

## Khởi chạy lại

Cần Windows x64, JDK 17 hoặc 21 và Node 22.13+. Chạy PowerShell từ gốc repository. Lần đầu hoặc sau khi thay đổi mã Java:

```powershell
foreach ($module in 'eureka-server','user-service','event-service','booking-service','api-gateway') {
    Push-Location $module
    try {
        .\mvnw.cmd package -DskipTests
        if ($LASTEXITCODE) { throw "Build failed for $module" }
    } finally { Pop-Location }
}
npm --prefix frontend ci
npm --prefix scripts/payment-demo ci --ignore-scripts
```

Khởi chạy khi đã có JAR và dependencies:

```powershell
node scripts/payment-demo/start.mjs
```

Đợi Eureka và Gateway sẵn sàng. Chỉ dùng `127.0.0.1`, không đổi thành localhost. Cần cổng trống 4173, 8080–8083, 8761, 1025 và 55438. Tài khoản khách được đăng ký qua Gateway và xác minh bằng liên kết từ SMTP thử. Không sửa bảng người dùng để bỏ qua xác minh. Mỗi lần chạy tạo DB mới từ migration và seed. Không trỏ ứng dụng thật vào môi trường này.

Dừng bằng Ctrl+C trong terminal chạy Node hoặc lệnh sau ở thư mục gốc nếu đang chạy nền:

```powershell
New-Item -ItemType File scripts/payment-demo/stop.local
```

Dừng bình thường sẽ xóa dữ liệu thử và file mật khẩu tạm. Nếu khởi động lỗi, kiểm tra thư mục log trong TEMP được in ở đầu và đảm bảo các cổng trống trước khi chạy lại. Không chia sẻ log chứa dữ liệu nhạy cảm.

## Kiểm tra tự động

`node scripts/payment-demo/check.mjs` tạo một đơn hai vé trong phiên demo đang chạy. Script kiểm quyền, webhook, sai nội dung, hai lệnh đồng thời, gửi trùng, số vé, tồn kho, PNG và PDF. Lệnh này tạo dữ liệu hiển thị trong báo cáo DEMO.

## Giới hạn môi trường

Booking chỉ nhận mô phỏng với profile `payment-demo` và `EVENTPASS_SIMULATOR_ENABLED=true`. Các biến SePay phải trống, checkout ngân hàng phải tắt. Frontend hiển thị công cụ khi `VITE_PAYMENT_SIMULATOR=true`. Bản production không cấu hình các cờ demo. Giữ database demo tách biệt. Mã giao dịch âm dành cho giả lập, mã dương dành cho SePay. Không dùng kết quả này thay cho nghiệm thu ngân hàng, đồng bộ VA, SMTP ngoài hay HTTPS ở Sprint 6.4 và 12.1.

## Chạy lại Sprint 12.1

Cài Chrome trên Windows và thực hiện phần chuẩn bị ở mục Khởi chạy lại, gồm cả gói phát triển playwright-core. Nếu đã chạy demo thường, có thể giữ nguyên phiên đó. Mở PowerShell tại gốc dự án và chạy lệnh sau.

~~~powershell
node scripts/payment-demo/start.mjs --acceptance
~~~

Chờ thông báo **Demo ready** trên cổng 14173. Ở cửa sổ PowerShell thứ hai, cũng từ gốc dự án, chạy từng lượt bằng lệnh sau.

~~~powershell
node scripts/payment-demo/acceptance.mjs
~~~

Mỗi lượt tạo một sự kiện và một đơn mới. Thành công khi xuất hiện **PASS stock and CSV** và mã thoát bằng 0. Xem [kết quả 12.1](TEST-PLAN.md#sprint-121) để đối chiếu. Nếu muốn kiểm tra thủ công trước khi dừng, mở http://127.0.0.1:14173/login với tài khoản tạm trong scripts/payment-demo/acceptance.accounts.local.txt. Chọn báo cáo DEMO và lọc đúng sự kiện. Không gửi file tài khoản hoặc QR cho người khác.

Dừng riêng môi trường nghiệm thu bằng lệnh sau. Dữ liệu tạm và tài khoản của phiên này sẽ bị xóa.

~~~powershell
New-Item -ItemType File scripts/payment-demo/acceptance.stop.local
~~~

Các cổng cần trống gồm 14173, 18080–18083, 18761, 11025 và 55437. Trình khởi chạy đặt mặc định DEMO cho sự kiện tạo mới trong cơ sở dữ liệu tạm của cả hai chế độ từ lần khởi động tiếp theo. Mặc định của migration triển khai vẫn là REAL.

## Hồi quy Sprint 12.2

### Chạy tự động trên Windows x64

Dùng bản sao riêng của nhánh kiểm thử vì `npm ci` thay thế các gói đã cài. Cần Git, Chrome, JDK 17 hoặc 21, Node.js 22.13+ và các cổng nghiệm thu còn trống. Trong PowerShell tại thư mục gốc của bản sao, chạy `node scripts/payment-demo/regression.mjs`. Lệnh đóng gói năm dịch vụ (bỏ qua unit test), cài phụ thuộc và chạy hai bộ kiểm thử tuần tự. Khi đã có đủ JAR và phụ thuộc, dùng `node scripts/payment-demo/start.mjs --run-tests` để chạy lại. Chế độ này luôn dùng phiên nghiệm thu riêng và tự dừng khi xong. Giới hạn mỗi bộ là 12 phút. Mã thoát khác 0 nghĩa là chưa đạt. Không chia sẻ tệp tài khoản hoặc log thô.

### Chạy thủ công từng bước

Khởi động phiên mới bằng `node scripts/payment-demo/start.mjs --acceptance` như trên. Phiên này tạo thêm một khách thử đã xác minh để kiểm tra quyền sở hữu. Chờ **Demo ready**, sau đó chạy lần lượt từ thư mục gốc. Hai lệnh dùng chung khách mua và mỗi lần chỉ được giữ một đơn.

~~~powershell
node scripts/payment-demo/acceptance.mjs --regression
if ($LASTEXITCODE) { throw "Browser regression failed" }
node scripts/payment-demo/check.mjs --acceptance
if ($LASTEXITCODE) { throw "Gateway regression failed" }
~~~

- Chrome mô phỏng cảm ứng 390 × 844 trên trang sự kiện và nhập liên hệ. Trên desktop, khách mua hai vé, đóng checkout, đăng nhập lại sau thanh toán và mở chi tiết bằng Tab, Enter. Kiểm tra tệp vé, tồn kho và CSV.
- Gateway tạo sự kiện DEMO khác có 20 vé. Kiểm tra JWT, khách khác không thể đọc hoặc hủy đơn, gửi sai nội dung, gửi đúng đồng thời và gửi trùng. Đơn thứ hai nhận khoản thiếu và thừa, sau đó chờ hết hạn thật khoảng 5 phút (giới hạn chờ 7 phút). Giao dịch trễ phải vào REVIEW, tồn cuối là 18 và đơn hết hạn có 0 vé.
- Ghi lại mã thoát, thời điểm và các dòng PASS, tránh lưu dữ liệu đăng nhập hoặc vé. Dừng phiên nghiệm thu theo hướng dẫn 12.1. Các lệnh này chưa bao phủ toàn bộ T15, khởi động lại, lỗi mail và dịch vụ ngoài.
