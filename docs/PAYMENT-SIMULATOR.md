# Trình diễn thanh toán không cần SePay

Dùng đơn hàng thử trên máy cá nhân. Mặc định QR chỉ chứa văn bản. Nếu cấu hình ảnh VPBank riêng trong chế độ showcase, QR có thể chuyển tiền thật. Bản trình diễn Windows x64 dùng PostgreSQL 17 riêng, hai tài khoản tạm và hộp nhận SMTP cục bộ. Không đăng nhập SePay, không mở tunnel, không chuyển tiền. QR tải về sau xác nhận là QR của vé thử.

## Trải nghiệm sự kiện có thật

Sau bước [chuẩn bị](#khởi-chạy-lại), chạy `node scripts/payment-demo/start.mjs --showcase` từ gốc dự án thay cho lệnh demo thường. Hai chế độ dùng chung cổng 4173 nên chỉ chạy một phiên. Khi thấy **Demo ready**, mở [trang chủ](http://127.0.0.1:4173/) và dùng hai vai trò như hướng dẫn dưới đây. Chọn sự kiện bất kỳ từ trang chủ thay cho liên kết mẫu của chế độ thường.

Dữ liệu tham khảo từ [Vietnam Tourism](https://vietnam.travel/event/). Xem lịch công bố, địa điểm và liên kết nguồn từng sự kiện trong [danh mục](../frontend/src/lib/showcase.json). Đây là ảnh chụp thông tin tại thời điểm chuẩn bị, gồm cả chương trình đã qua. Không phản ánh tình trạng mở bán. Một số lễ hội có thể miễn phí ngoài đời. Ngày trải nghiệm, hai hạng vé, quyền lợi, giá, số chỗ và giao dịch chỉ dùng để thử. Vé không có giá trị vào cửa.

Chế độ này chỉ dùng Vite cục bộ và DB tạm. Ảnh từ trang nguồn được lưu đệm tại `frontend/src/assets/showcase/`, bỏ qua khi lưu Git. Lần đầu cần mạng để tải ảnh. Nếu không tải được, dùng ảnh thay thế. Kiểm tra quyền sử dụng trước khi công bố lại hình ảnh. Chế độ `--acceptance` giữ bộ sự kiện thử riêng.

## Trình diễn trong hai cửa sổ

1. Khi terminal báo `Demo ready`, mở `scripts/payment-demo/accounts.local.txt` trên máy này. Mỗi dòng gồm tên đăng nhập và mật khẩu sinh cho phiên. Không chụp màn hình file này hay thêm nó vào Git.
2. Trong cửa sổ thường, đăng nhập **simbuyer** tại [EventPass](http://127.0.0.1:4173/login). Chọn [sự kiện Demo đang bán](http://127.0.0.1:4173/events/10400000-0000-4000-8000-000000000003), chọn vé, điền thông tin thử và đặt. Giữ trang checkout mở. Đơn giữ vé 5 phút.
3. Trong cửa sổ riêng tư hoặc hồ sơ trình duyệt khác, đăng nhập **simadmin** tại [Mô phỏng thanh toán](http://127.0.0.1:4173/admin/payment-simulator). Hai tab thường dùng chung phiên đăng nhập. Nếu đã mở trang trước khi đặt, bấm **Tải lại đơn**.
4. Chọn đúng đơn theo mã, thời gian và số tiền. Có thể đi từ trang vận hành qua nút **Mô phỏng**. Chọn **Đúng số tiền** rồi **Gửi mô phỏng**. Chờ checkout cập nhật sau khoảng 5 giây. Mở vé và tải PNG/PDF. Nếu đã đóng checkout, đăng nhập lại và vào hồ sơ để xem đơn.
5. Trên cùng đơn, chọn **Gửi trùng giao dịch**. Mã giao dịch không đổi và không phát thêm vé. Trong báo cáo chọn bộ dữ liệu DEMO. Email vé chỉ đi tới hộp nhận trong tiến trình Node, terminal báo `Demo ticket email received locally`.

## QR và xác nhận thủ công trong demo

Trong phiên `--showcase` cục bộ, đặt đường dẫn tuyệt đối tới ảnh JPEG VietQR tĩnh chuyển khoản VPBank trong `scripts/payment-demo/bank-qr-path.local.txt`. Không đưa ảnh hoặc đường dẫn cá nhân vào Git. Máy chủ Vite kiểm tra quyền xem đơn qua Gateway, đọc thông tin người nhận từ ảnh và tạo VietQR với số tiền của đơn và nội dung 25 ký tự (UUID viết ở hệ cơ số 36). Không gọi SePay. Nếu ảnh sai định dạng, hệ thống dừng tạo mã. Bỏ tệp cấu hình rồi tải lại để dùng QR mô phỏng.

**VietQR có thể chuyển tiền thật.** Khi demo, chỉ quét để kiểm tra người nhận, số tiền và nội dung rồi thoát ứng dụng ngân hàng. Không xác nhận chuyển tiền. Ảnh chụp QR có thể vẫn dùng được sau khi đơn hết hạn. Không chia sẻ ảnh QR. Hệ thống không kiểm tra biến động số dư.

Khi không dùng ảnh ngân hàng, khách giữ vé, mở checkout và chọn **Sao chép mã** hoặc dùng camera đọc QR mô phỏng. QR là văn bản gồm cảnh báo DEMO, mã EP và số tiền thử. QR không chứa thông tin tài khoản hay lệnh VietQR. Việc quét không làm thay đổi trạng thái đơn.

Trong cửa sổ riêng tư, ADMIN vào [Mô phỏng thanh toán](http://127.0.0.1:4173/admin/payment-simulator), dán nội dung chuyển khoản 25 ký tự, mã EP hoặc toàn bộ văn bản QR mô phỏng, chọn **Tra cứu**. So khớp mã và số tiền với đơn, đánh dấu đã đối chiếu rồi chọn **Xác nhận thanh toán mô phỏng**. Hệ thống dùng kịch bản SUCCESS hiện có và chỉ nhận đơn DEMO đủ điều kiện. Không dùng quy trình này để xác nhận tiền thật. Trang khách tự cập nhật và hiển thị vé thử.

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

Dùng cùng điều kiện như [12.1](#chạy-lại-sprint-121). Dừng phiên nghiệm thu cũ trước khi chạy. Không cần dừng demo thường. Từ thư mục gốc, chạy trong cửa sổ thứ nhất và để mở.

~~~powershell
node scripts/payment-demo/start.mjs --acceptance --regression
~~~

Trình khởi chạy đăng ký hai khách đã xác minh và một ADMIN trên DB tạm. Chrome dùng tài khoản riêng để xác minh và đặt lại mật khẩu qua thư cục bộ. Sau đó chương trình tạo đơn, khởi động lại riêng Booking, chờ hết hạn 5 phút theo giờ máy chủ, thử tiền muộn rồi từ chối thư vé bằng mã SMTP 451 và thử gửi lại. Để chỉ chạy phần tài khoản trên phiên mới, thay `--regression` bằng `--accounts`.

Chờ **Demo ready**. Từ cửa sổ thứ hai, chạy từng lệnh và kiểm tra mã thoát 0 của từng lệnh. Hai bài đầu cũng có thể chạy song song từ hai cửa sổ riêng sau dòng **PASS restart**. Khi đó chờ **Demo ready** trước bài 12.1 để tránh dùng cùng khách đang giữ đơn.

~~~powershell
node scripts/payment-demo/regression-api.mjs
node scripts/payment-demo/regression-ui.mjs
node scripts/payment-demo/acceptance.mjs
~~~

- API dùng khách thứ hai, kiểm quyền chéo, tiền sai, thiếu, thừa, lặp, duyệt thủ công, lịch sử, vé, tồn và CSV. Dữ liệu mới được tạo cho mỗi lượt.
- UI dùng Chrome desktop và mô phỏng Pixel 7. Chỉ cho phép kết nối đến giao diện và API cục bộ. Trang chủ dùng phản hồi giả cho tải, rỗng và HTTP 503, sau đó thử lại với Gateway thật. Mobile dừng trước khi gửi đơn. Ảnh lưu trong thư mục tạm được in khi chạy. Kiểm tra ảnh trước khi chia sẻ.
- Mỗi lần chạy có thêm dữ liệu DEMO. Không sửa đơn, gửi thư hay thao tác với tài khoản thử trong lúc kiểm tra. Lỗi làm bài kiểm tra dừng. Khi cần chạy lại toàn bộ, dừng phiên và khởi động phiên mới.

Dừng từ thư mục gốc sau khi hoàn tất để xóa DB và tài khoản tạm.

~~~powershell
New-Item -ItemType File scripts/payment-demo/acceptance.stop.local
~~~

Xem [kết quả và giới hạn](TEST-PLAN.md#sprint-122).

## Đo tải Sprint 12.3

Chuẩn bị như [12.1](#chạy-lại-sprint-121). Dừng phiên nghiệm thu trước nếu còn chạy. Từ gốc dự án, dùng PowerShell trên Windows x64.

~~~powershell
node scripts/payment-demo/start.mjs --acceptance --load
~~~

Chờ dòng JSON chứa tên bài đo và các trường `scenarios`, `failures`, `passed`. Chỉ coi lượt đo đạt khi `passed` bằng `true`. Lỗi thiết lập có thể xảy ra trước khi có JSON. Khi đã thấy **Demo ready**, dừng từ cửa sổ thứ hai bằng lệnh sau.

~~~powershell
New-Item -ItemType File scripts/payment-demo/acceptance.stop.local
~~~

Mỗi lượt dùng cụm DB tạm mới. Trình chạy tạo và xác minh 100 USER riêng qua SMTP cục bộ theo nhóm 5, đăng nhập trước khi đo. Không ghi thông tin đăng nhập của nhóm tải ra đĩa. Dùng Gateway loopback 18080, tài khoản và sự kiện DEMO. Không chạy chung với bài hồi quy, không thao tác thủ công trong lúc đo.

1. Mở bán 5.000 vé cùng hạng. Gửi đồng thời 100 GET chi tiết, đợi tất cả phản hồi rồi gửi đồng thời 100 POST giữ, mỗi người một vé. Đối chiếu 100 đơn khác nhau và tồn 4.900.
2. Gửi SUCCESS qua Payment Simulator, kiểm tra từng chủ đơn có một vé, đủ 100 mã vé khác nhau và tồn vẫn 4.900. Hai bước kiểm chứng này giới hạn 5 yêu cầu đồng thời.
3. Tạo sự kiện riêng có 10 vé. Gửi 20 yêu cầu giữ đồng thời, đòi hỏi đúng 10 đơn và 10 từ chối do kho, tồn 0. Hủy các đơn thắng và kiểm tra tồn trở về 10.

Thời gian tính từ lúc gọi fetch tới khi đọc hết phản hồi, giới hạn 20 giây mỗi yêu cầu, không tự thử lại. Phân vị tính theo thứ hạng làm tròn lên trên toàn bộ phản hồi từng bước. Chỉ tách lỗi 400 liên quan kho ở bài tranh vé, kiểm tra thêm số đơn và tồn. Lỗi mạng, hết thời gian và 5xx là lỗi hệ thống. Mã khác ngoài dự kiến hoặc nội dung sai cũng tính vào tỷ lệ lỗi. Tổng thời lượng gồm tạo sự kiện và đối chiếu, loại trừ khởi động và chuẩn bị người dùng. Xem [kết quả](TEST-PLAN.md#sprint-123).
