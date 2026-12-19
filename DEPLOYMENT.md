# 🚀 HƯỚNG DẪN DEPLOY DỰ ÁN EVENTPASS LÊN PRODUCTION

### Thương hiệu và banner · 11.2

Trước khi sử dụng chức năng thương hiệu, chạy `event-service/migrations/2026-12-21-branding.sql` trên `db_event`; migration tạo cấu hình mặc định và bảng banner, có thể chạy lại. Sao lưu `db_event` bao gồm cấu hình, banner và ảnh logo/favicon lưu trong database. Ảnh tải lên tối đa 5 MB mỗi ảnh, hai ảnh cùng yêu cầu tối đa 11 MB; hệ thống xác thực nội dung ảnh và lưu PNG. ADMIN có thể sửa tại `/admin/branding`; người xem tải lại để nhận cấu hình mới. Thay đổi banner lưu phía máy chủ, không chuyển tự động banner cũ trong localStorage của từng trình duyệt. Metadata sự kiện cho trình thu thập không chạy JavaScript cần chạy share-server và cấu hình proxy như dưới đây.

### Metadata khi chia sẻ sự kiện

Chạy Node.js 22.13+ trên máy frontend. Sau khi build, chép `frontend/share-server.mjs` tới `/var/www/share-server.mjs` và `frontend/dist/` tới `/var/www/frontend/`. Tạo service systemd dưới đây, thay domain bằng origin HTTPS thật (không có đường dẫn), dùng người dùng ít quyền có thể đọc hai đường dẫn đó:

```ini
[Unit]
Description=EventPass event sharing HTML
After=network.target

[Service]
User=www-data
Environment=EVENTPASS_PUBLIC_ORIGIN=https://eventpass.io.vn
Environment=EVENTPASS_GATEWAY_ORIGIN=http://127.0.0.1:8080
Environment=EVENTPASS_INDEX_HTML=/var/www/frontend/index.html
Environment=EVENTPASS_SHARE_PORT=4174
ExecStart=/usr/bin/node /var/www/share-server.mjs
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Lưu tại `/etc/systemd/system/eventpass-share.service`, chạy `sudo systemctl daemon-reload` và `sudo systemctl enable --now eventpass-share`. Share-server chỉ nghe localhost; mỗi yêu cầu `/events/<UUID>` lấy dữ liệu công khai qua Gateway và trả HTML SPA với metadata đã escape. Nó trả 404 cho bản nháp/không tồn tại, 503 nếu không truy cập được API. Không dựa vào header Host để tạo URL. Cần restart service sau mỗi lần cập nhật `dist/index.html` hoặc script, vì template được đọc lúc khởi động. Ảnh cần URL HTTPS công khai; Vite dev server và static hosting không có proxy này chỉ cung cấp metadata mặc định cho bot. Kiểm tra `curl -s https://<domain>/events/<UUID>`, URL ảnh và công cụ xem trước của nền tảng chia sẻ sau khi cấu hình HTTPS ở Sprint 12.

Để kiểm thử tích hợp chỉ đọc qua Gateway của **môi trường thử có sự kiện công khai**, chạy `npm run build` trong `frontend`, sau đó trên PowerShell:

```powershell
$env:EVENTPASS_TEST_GATEWAY='http://127.0.0.1:8080'
$env:EVENTPASS_TEST_PUBLIC_ORIGIN='http://localhost:5173'
npm run test:share:live
```

Kiểm thử này tạo share-server tạm và đối chiếu title, tên thương hiệu, URL và HEAD của từng sự kiện trả từ API; nó không kiểm proxy Caddy hay mạng xã hội thật.

### Thông tin liên hệ khi đặt vé · 9.1

Trước khi chạy Booking Service phiên bản 9.1, chạy
`booking-service/migrations/2026-12-19-booking-contact.sql` trên `db_booking`.
Các đơn cũ giữ thông tin liên hệ rỗng. API tạo đơn mới yêu cầu `contactName` và
`contactPhone`; email được lấy từ tài khoản đã xác minh. Các client cũ cần cập
nhật trước khi nâng cấp. Trường `expectedTotal` cho phép từ chối nếu giá thay đổi
trước lúc xác nhận; giá và tồn vẫn do server kiểm tra.

### Phát vé QR · 9.3

Trước khi khởi động Booking Service phiên bản 9.3, chạy
`booking-service/migrations/2026-12-19-issued-tickets.sql` trên `db_booking`.
Ứng dụng từ chối khởi động nếu thiếu migration. Mỗi vé có một mã bí mật riêng;
chỉ chủ đơn hoặc ADMIN được tải PNG/PDF. Không ghi QR hoặc giá trị bên trong vào
log, tài liệu hay hệ thống bên thứ ba. Đơn cũ đã xác nhận chỉ được phục hồi vé
nếu có giao dịch `MATCHED`; đơn cũ không đủ bằng chứng phải được đối soát thủ công.
Chưa tích hợp hay nghiệm thu phần mềm quét vé bên ngoài. Thư gửi liên kết vé thuộc 9.4;
cấp QR thanh toán vẫn mặc định tắt cho tới khi đủ điều kiện nghiệm thu Sprint 12.

### Migration sổ kho 8.2

Migration sổ kho không thể tự xác minh các đơn đã giữ trước khi có sổ. Trước khi chạy phiên bản 8.2 trở đi trên bất kỳ dữ liệu hiện hữu nào phải dừng bán và đối soát từng đơn `PENDING`, `RESERVED`, `COMPENSATING` với tồn thực tế; không tự tạo chứng cứ giữ kho hoặc coi đơn cũ là đã trả. Chỉ áp dụng sau khi hoàn tất quy trình chuyển đổi.

Xem [quy trình chuyển đổi sổ kho](docs/INVENTORY-UPGRADE.md) và preflight kiểm tra không còn đơn đang xử lý trước khi chạy migration Event. Không dùng phiên bản cũ và mới đồng thời.

### SePay · đang kiểm thử giả lập

`EVENTPASS_CHECKOUT_ENABLED` mặc định là `false`: Booking từ chối cấp thông tin
QR để không mở thu tiền khi chưa hoàn thành phát vé và nghiệm thu. Chỉ đặt `true`
trong môi trường thử với tài khoản và webhook giả lập; đối với tiền thật, chỉ bật
sau khi đủ điều kiện và chủ dự án nghiệm thu ở Sprint 12. QR đang xử lý hoặc cần
đối soát không được cấp lại. Cấu hình này không tự tắt webhook đã cấu hình.
Trước khi chạy 9.2, chạy `booking-service/migrations/2026-12-19-checkout-status-index.sql`
trên `db_booking` để hỗ trợ tra cứu trạng thái và danh sách đơn. `GET /api/bookings/mine`
trả tối đa 100 đơn gần nhất của tài khoản đã đăng nhập; các phản hồi đơn và QR
không được cache.

SubSprint 8.4: trước khi chạy mã có cột nguyên nhân hủy, chạy
`booking-service/migrations/2026-12-18-cancellation-reason.sql` trên `db_booking`.
Các đơn hủy trước migration giữ nguyên nguyên nhân `NULL`; không suy đoán đây là
đơn hết hạn hay khách chủ động hủy. API xử lý đối soát ngoài hệ thống cần chạy thêm
`booking-service/migrations/2026-12-18-reconciliation.sql` trên `db_booking`.
Webhook được lưu bền vững trước khi gọi kho; tác vụ định kỳ xử lý lại giao dịch
`PENDING` và yêu cầu ADMIN `PENDING_ADMIN` sau lỗi hoặc khởi động lại. Khoản còn
`REVIEW` cần người vận hành xử lý; không xóa chúng hoặc sổ kho thủ công. Chưa mở
thu tiền thật khi chưa hoàn tất phát vé và nghiệm thu Sprint 12.

ADMIN dùng `GET /api/bookings/reconciliation` để xem giao dịch chờ; dùng
`POST /api/bookings/reconciliation/{providerId}/approve` với JSON `reason` và
`bookingId` tùy chọn để liên kết khoản sai mã với đơn đã kiểm chứng. Hệ thống chỉ
duyệt khoản tiền vào đúng tài khoản/ngân hàng, đủ tiền và đủ kho; không tự mở lại
đơn khách chủ động hủy. Kết quả trả về `MATCHED`, `REVIEW` hoặc đang chờ xử lý;
HTTP lỗi khi gọi kho có thể để lại yêu cầu đang chờ và hệ thống sẽ thử lại.
`POST /api/bookings/reconciliation/{providerId}/resolve-externally` ghi kết quả
ngoài hệ thống bằng `reason`; `GET .../{providerId}/actions` xem lịch sử ADMIN.
Các API yêu cầu phiên ADMIN. Không tự cộng nhiều khoản thiếu vào một đơn; xử lý
ngoài hệ thống và ghi lý do trong trường hợp này.

Chạy `booking-service/migrations/2026-12-18-sepay-transactions.sql` trên `db_booking`. Cấu hình riêng `EVENTPASS_SEPAY_API_KEY`, `EVENTPASS_SEPAY_ACCOUNT`, `EVENTPASS_SEPAY_BANK`; để trống sẽ từ chối webhook. Tạo webhook SePay định dạng JSON, dùng API Key, HTTPS và đường dẫn `/api/webhooks/sepay`, bật retry khi HTTP ngoài 2xx. Hệ thống trả 201 khi đã ghi nhận; khoản sai hoặc đến khi kho không còn giữ được lưu REVIEW để đối soát. Chưa mở nhận tiền thật cho tới khi hoàn thành phát vé, đối soát, cấu hình và nghiệm thu Sprint 12. Thời gian giao dịch SePay không có múi giờ được diễn giải theo Asia/Ho_Chi_Minh và so sánh ở độ chính xác giây; giây trùng hạn giữ được chuyển đối soát.

### Migration đặt vé 8.1

Trước khi bật phiên bản có thay đổi 8.1, sao lưu cơ sở dữ liệu; chạy `event-service/migrations/2026-12-17-ticket-limit.sql` trên `db_event` và `booking-service/migrations/2026-12-17-active-booking.sql` trên `db_booking` bằng tài khoản có quyền thay đổi schema. Nếu chỉ mục báo trùng đơn đang xử lý, đối soát từng đơn và kho trước khi chạy lại; không tự xóa đơn. Booking từ chối khởi động khi thiếu chỉ mục. Với database mới, tạo schema trước rồi chạy hai migration. Sự kiện cũ chưa có khoảng mở bán sẽ không nhận đơn đến khi quản trị cấu hình `salesStartAt` và `salesEndAt` (ISO-8601 có múi giờ, bắt đầu trước kết thúc).

Tài liệu này hướng dẫn chi tiết từng bước để triển khai và cập nhật hệ thống **EventPass (Ticket Booking SOA)** trên môi trường thực tế (Production) sử dụng Tên miền riêng và chứng chỉ bảo mật SSL (HTTPS).

## 🗺️ Sơ đồ Luồng Hoạt Động trên Production

```mermaid
flowchart TD
    Client[Browser / Người dùng] -- HTTPS (Cổng 443) --> Caddy[Caddy Reverse Proxy & Web Server]
    
    Caddy -- Serve Static Files --> Frontend[React Frontend\n/var/www/frontend]
    Caddy -- Forward /api/* --> Gateway[api-gateway\nPort 8080]
    
    Gateway -- Route using Eureka --> UserSvc[user-service\nPort 8081]
    Gateway -- Route using Eureka --> EventSvc[event-service\nPort 8082]
    Gateway -- Route using Eureka --> BookingSvc[booking-service\nPort 8083]
    
    UserSvc -- Read/Write --> NeonUser[(Neon DB: db_user)]
    EventSvc -- Read/Write --> NeonEvent[(Neon DB: db_event)]
    BookingSvc -- Read/Write --> NeonBooking[(Neon DB: db_booking)]
    
    UserSvc & EventSvc & BookingSvc & Gateway <--> Eureka[eureka-server\nPort 8761]
```

---

## 🛠️ CÁC BƯỚC THIẾT LẬP HẠ TẦNG BAN ĐẦU

### Bước 1: Trỏ DNS Tên miền
Truy cập trình quản trị DNS của tên miền (ví dụ Tenten) và cấu hình 2 bản ghi loại A:

| Loại | Tên (Host) | Giá trị (Value) | Giải thích |
| :--- | :--- | :--- | :--- |
| **A** | `@` | `103.166.185.111` | Trỏ tên miền chính (`eventpass.io.vn`) về VPS |
| **A** | `api` | `103.166.185.111` | Trỏ tên miền phụ (`api.eventpass.io.vn`) về VPS |

---

### Bước 2: Cấu hình Môi trường trên VPS (Ubuntu 22.04 LTS)
SSH vào VPS: `ssh root@103.166.185.111` và cài đặt các công cụ:
```bash
# 1. Cập nhật hệ thống
sudo apt update && sudo apt upgrade -y

# 2. Cài đặt Docker & Docker Compose
sudo apt install docker.io docker-compose -y

# 3. Cài đặt Caddy (Tự động cấp SSL/HTTPS miễn phí)
sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list
sudo apt update && sudo apt install caddy -y
```

---

### Bước 3: Cấu hình Caddy làm Web Server & Proxy
1. Mở file cấu hình Caddy: `nano /etc/caddy/Caddyfile`
2. Dán nội dung sau vào và lưu lại:
   ```caddy
   eventpass.io.vn {
       # 1. Chuyển tiếp API về Gateway
       handle /api/* {
           reverse_proxy localhost:8080
       }

       # HTML sự kiện chứa metadata server-side; asset vẫn do file_server phục vụ.
       handle /events/* {
           reverse_proxy 127.0.0.1:4174
       }

       # 2. Phục vụ file tĩnh Frontend
       handle {
           root * /var/www/frontend
           file_server
           try_files {path} /index.html
       }
   }
   ```
3. Restart Caddy để tự động kích hoạt HTTPS:
   ```bash
   sudo systemctl restart caddy
   ```

---

## 🔄 HƯỚNG DẪN CẬP NHẬT CODE MỚI & REDEPLOY (QUAN TRỌNG)

Khi bạn thực hiện thay đổi code ở local và muốn cập nhật lên VPS, hãy làm theo các bước dưới đây:

### 1. Cập nhật Frontend (React + Vite)
Mỗi khi có thay đổi code giao diện ở thư mục `frontend`:

* **Bước 1: Biên dịch code ở máy local (Windows)**
  Mở CMD/PowerShell tại thư mục `frontend` của dự án và chạy:
  ```powershell
  # Đảm bảo file .env.production chứa dòng: VITE_API_BASE_URL=/
  npm run build
  ```
  Lệnh này sẽ tạo ra thư mục `frontend/dist` mới.

* **Bước 2: Upload file tĩnh lên VPS**
  Chạy lệnh sau tại thư mục `frontend` của máy local để đồng bộ file lên VPS qua SCP:
  ```powershell
  # Xóa các file cũ trên VPS và tải file mới lên
  ssh root@103.166.185.111 "rm -rf /var/www/frontend/*"
  scp -r dist/* root@103.166.185.111:/var/www/frontend/
  ```

* **Bước 3: Phân quyền thư mục trên VPS**
  ```powershell
  ssh root@103.166.185.111 "chmod -R 755 /var/www/frontend"
  ```
  *Giao diện mới sẽ hiển thị ngay lập tức khi người dùng F5 lại trang.*

---

### 2. Cập nhật Backend (Spring Boot Microservices)
Mỗi khi có thay đổi logic Java ở các service backend:

* **Bước 1: Nén mã nguồn backend tại local (Windows)**
  Mở CMD/PowerShell tại thư mục gốc của dự án và chạy lệnh:
  ```powershell
  # Nén các thư mục backend (bỏ qua frontend và git)
  tar -czf backend.tar.gz eureka-server api-gateway user-service event-service booking-service docker-compose.prod.yml
  ```

* **Bước 2: Upload file nén lên VPS**
  Chạy lệnh tại local:
  ```powershell
  scp backend.tar.gz root@103.166.185.111:/app/
  ```

* **Bước 3: Giải nén mã nguồn trên VPS**
  Chạy lệnh tại local:
  ```powershell
  ssh root@103.166.185.111 "tar -xzf /app/backend.tar.gz -C /app; rm /app/backend.tar.gz"
  ```

* **Bước 4: Rebuild và khởi động lại các Container**
  Chạy lệnh tại local để yêu cầu Docker trên VPS build lại mã nguồn Java mới và chạy:
  ```powershell
  ssh root@103.166.185.111 "cd /app; docker-compose -f docker-compose.prod.yml up -d --build"
  ```
  *Docker sẽ tự động phát hiện code Java thay đổi, chạy Maven đóng gói lại thành file .jar mới và khởi chạy lại các container tương ứng.*

---

## 🔒 AN TOÀN & BẢO MẬT TRÊN PRODUCTION

1. **Hibernate DDL-Auto:**
   Đảm bảo cấu hình DDL-auto trong file `.env` trên VPS luôn để là `validate` hoặc `none` để tránh việc Hibernate tự động cấu trúc lại bảng gây mất mát dữ liệu:
   ```ini
   SPRING_JPA_HIBERNATE_DDL_AUTO=validate
   ```
2. **Quản lý tường lửa (UFW):**
   Chỉ mở các cổng cần thiết ra bên ngoài:
   ```bash
   sudo ufw status
   # Đảm bảo chỉ cho phép: 22 (SSH), 80 (HTTP), 443 (HTTPS), và 8761 (Eureka Dashboard - nếu cần demo)
   ```

## Phiên đăng nhập EventPass

Cấu hình `EVENTPASS_JWT_SECRET` bằng chuỗi Base64 của ít nhất 32 byte ngẫu nhiên trên máy chủ, ví dụ tạo bằng `openssl rand -base64 32`. Giữ khóa trong kho bí mật của môi trường triển khai. Docker Compose production yêu cầu khóa này. Khi chạy user-service trực tiếp mà thiếu khóa, ứng dụng dùng khóa ngẫu nhiên theo tiến trình và mọi phiên hết hiệu lực sau khởi động lại.

Phiên mặc định kéo dài 30 phút. Đăng nhập qua `POST /api/users/login` nhận `token` và `expiresAt`. Gửi `Authorization: Bearer <token>` đến gateway. `GET /api/users/me` trả về chủ phiên. Đăng xuất xóa phiên trên trình duyệt. Đổi email, đổi hoặc đặt lại mật khẩu thu hồi mọi phiên cũ.

## Thư tài khoản EventPass

Khi chạy user-service trên máy, mặc định ứng dụng gửi đến SMTP localhost cổng 1025. Để thử với hộp thư cục bộ, chạy `docker run --rm -d --name eventpass-mailpit -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit` và mở http://localhost:8025. Frontend mặc định ở http://localhost:5173.

Với Compose production, đặt `EVENTPASS_WEB_URL` là địa chỉ HTTPS công khai của frontend, `EVENTPASS_MAIL_FROM` là địa chỉ gửi đã được nhà cung cấp chấp nhận. Cấu hình `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD` bằng biến môi trường riêng. Mặc định `SMTP_PORT=587`, `SMTP_AUTH=true`, `SMTP_TLS=true` yêu cầu STARTTLS. Cấu hình web server trả về index.html khi mở trực tiếp /verify-email và /reset-password. Kiểm tra cả hai thư với hộp thư thử trước khi bàn giao.

Migration V2 đặt email hiện có về trạng thái chưa xác minh khi thêm cột lần đầu. JWT trước V2 yêu cầu đăng nhập lại. Khách có thể xem sự kiện và yêu cầu gửi lại từ hồ sơ trước khi đặt vé. Liên kết xác minh có hạn 24 giờ, đặt lại mật khẩu 30 phút. Mỗi loại dùng một lần, cách nhau ít nhất 60 giây giữa hai lần gửi. Thư được gửi sau khi lưu dữ liệu. Nếu thấy `Account email delivery failed` trong log user-service, kiểm tra SMTP rồi yêu cầu gửi lại.

## Thư xác nhận vé (9.4)

Trước khi khởi động Booking, chạy `booking-service/migrations/2026-12-19-ticket-email.sql` trên database Booking sau migration vé. Thử và sao lưu theo quy trình triển khai; migration này chưa được áp dụng tự động. Cấu hình các biến SMTP, `EVENTPASS_MAIL_FROM` và `EVENTPASS_WEB_URL` cho Booking như User. `EVENTPASS_TICKET_MAIL_ENABLED=false` là mặc định; chỉ đặt `true` khi SMTP và địa chỉ web đã sẵn sàng. Web server cần trả `index.html` cho `/bookings/{id}/success`.

Hàng đợi ghi cùng giao dịch với xác nhận và phát vé, thử lại sau 5 phút khi SMTP lỗi. ADMIN mở trang xác nhận của đơn theo mã đơn và dùng nút gửi lại, hoặc gọi `POST /api/bookings/{id}/ticket-email/resend` với phiên ADMIN. Thông báo đã xếp hàng không có nghĩa là thư đã đến hộp thư. Các đơn xác nhận trước khi bổ sung hàng đợi không tự gửi bù; ADMIN có thể yêu cầu gửi lại nếu đơn có email và vé. Email chỉ chứa liên kết yêu cầu đăng nhập, không chứa QR.

SMTP không hỗ trợ cam kết giao đúng một lần: nếu SMTP nhận thư nhưng tiến trình dừng trước khi lưu trạng thái, thư có thể được gửi lại; vé không được phát thêm. Theo dõi hàng `PENDING`, `attempts`, `next_attempt_at` và log không chứa địa chỉ để xử lý lỗi SMTP.

## Sự kiện nháp và ảnh (10.1)

Trước khi khởi động Event Service, sao lưu database Event và chạy `event-service/migrations/2026-12-20-event-drafts.sql` sau migration sổ kho. Migration giữ các sự kiện đã có ở trạng thái xuất bản để tương thích; cần kiểm tra dữ liệu cũ trước khi công khai. Sự kiện mới bắt đầu ở trạng thái nháp. Chỉ ADMIN xem, sửa và xuất bản nháp; xem hướng dẫn 10.2 bên dưới để thay đổi sự kiện đã xuất bản.

Ảnh tải lên tối đa 5 MB và 16 triệu pixel, được giải mã rồi ghi lại thành PNG trong bảng `event_images` của database Event. Sao lưu database này bao gồm ảnh; ảnh của bản nháp chỉ xem qua API ADMIN, ảnh gắn sự kiện xuất bản được công khai. File ảnh đã tải nhưng không gắn sự kiện có thể còn lưu trong database; chưa có tác vụ dọn tự động, cần kiểm tra tham chiếu trước khi dọn thủ công. Không đưa thông tin nhạy cảm vào poster. Reverse proxy phải cho phép upload tương ứng và route `/api/events/**` đến Gateway.

## Vòng đời và thông báo sự kiện (10.2)

Sao lưu cả hai database, dừng phiên bản cũ, rồi chạy `event-service/migrations/2026-12-20-event-lifecycle.sql` trên `db_event` và `booking-service/migrations/2026-12-20-event-change-email.sql` trên `db_booking` trước khi khởi động mã mới. Cả hai dịch vụ kiểm tra schema khi khởi động. Migration không suy đoán giờ kết thúc các sự kiện cũ: ADMIN cần cập nhật giờ kết thúc và lịch phù hợp. Giờ sự kiện được hiểu theo `Asia/Ho_Chi_Minh`; sự kiện mới phải có giờ kết thúc sau giờ bắt đầu, và hạn bán không sau giờ bắt đầu.

ADMIN điều chỉnh sức chứa từng hạng (không thấp hơn số đã giữ/phát), thay lịch/địa điểm hoặc hủy với xác nhận và lý do. Thay đổi và bản ghi chờ thông báo được ghi cùng giao dịch Event; Booking lấy qua API nội bộ bằng `EVENTPASS_INVENTORY_KEY` và ghi hàng đợi email riêng trước khi xác nhận. Giữ cả hai dịch vụ hoạt động, kiểm tra `event_changes.delivered_at`, `event_change_email_outbox.state`, `attempts` và `next_attempt_at`. `delivered_at` chỉ xác nhận Booking đã tiếp nhận, không chứng minh thư đã đến hộp thư. Hàng đợi email dùng SMTP của Booking và `EVENTPASS_TICKET_MAIL_ENABLED`; mặc định tắt gửi, vẫn nhận và lưu yêu cầu. SMTP có thể gửi trùng khi mất tiến trình sau khi nhận thư; không tự xóa hàng chờ. Chỉ các đơn PENDING, RESERVED, CONFIRMED có email tại thời điểm tiếp nhận được đưa vào hàng đợi.

Sự kiện hủy vẫn xem được để khách biết trạng thái; không cấp QR thanh toán mới hay nhận giữ mới. Đơn và vé cũ được giữ. Tiền chuyển sau hủy, hoặc có giây giao dịch trùng giây hủy, vào REVIEW; tiền trước hủy còn giữ kho có thể xác nhận khi webhook đến muộn. Không tự hoàn tiền. Đồng bộ đồng hồ các máy; thời gian giao dịch SePay chỉ chính xác tới giây và cần xác minh khi nghiệm thu thật. Không bật thu tiền thật trước Sprint 12.

## Vận hành và đối soát (10.3)

Trước khi khởi động Booking phiên bản này, sao lưu `db_booking` rồi chạy `booking-service/migrations/2026-12-20-admin-operations.sql` sau các migration Booking trước đó, bao gồm `2026-12-18-sepay-transactions.sql` và `2026-12-18-reconciliation.sql`; dịch vụ kiểm tra schema khi khởi động kể cả khi chưa bật SePay. Trang `/admin/operations` dành cho ADMIN, tra cứu đơn, vé và giao dịch theo từ khóa/sự kiện/trạng thái với phân trang; chi tiết đơn gồm các dòng, vé và nhật ký hủy. Mã bí mật trong QR không xuất hiện ở danh sách vận hành. Quản lý người dùng có khóa/mở khóa và nhật ký quyền.

ADMIN chỉ hủy đơn PENDING/RESERVED sau xác nhận và lý do. Nếu tồn tại khoản tiền vào chưa đối soát, phải xử lý khoản đó trước khi hủy; nếu tiền đến cạnh tranh với lệnh hủy, chỉ một phía thắng và khoản không thể tự khớp vào REVIEW. Booking dùng thao tác kho chống lặp/tombstone khi hủy PENDING, nên yêu cầu giữ tới muộn không được tạo giữ mới. Sau lỗi kết nối, kiểm tra trạng thái đơn và kho trước khi thử lại; ghi nhận sự cố đối soát nếu có tiền vào. Các thao tác hủy ADMIN được lưu tại `booking_admin_actions`, đối soát ở `reconciliation_actions`. Gửi lại thư vé chỉ đưa yêu cầu vào hàng đợi, không phát thêm vé; trạng thái gửi còn phụ thuộc SMTP. Không tự hoàn tiền sau phát vé.

Để tạo admin đầu tiên, đặt đủ `EVENTPASS_ADMIN_USERNAME`, `EVENTPASS_ADMIN_EMAIL` và `EVENTPASS_ADMIN_PASSWORD`. Bỏ cả ba sau lần khởi tạo. Khi nâng cấp, kiểm tra email trùng nhau sau khi chuyển về chữ thường trước khi chạy migration V1. Rà soát và đổi mật khẩu các tài khoản quản trị cũ.

## Google Login (7.4)

Tạo OAuth Web client với origin chính xác của frontend (local http://localhost:5173). Đặt cùng ID công khai vào EVENTPASS_GOOGLE_CLIENT_ID của User Service và VITE_GOOGLE_CLIENT_ID khi build frontend. Không cần client secret. Thiếu ID thì nút ẩn và API chưa cấu hình trả 503. Cho phép User truy cập HTTPS tới www.googleapis.com. Không thay JWKS bằng nguồn thử khi triển khai. Xem [kiểm tra Google](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token) và [phụ thuộc](docs/EXTERNAL-SERVICES.md).

## Phân quyền và API kho (7.5)

Đặt cùng EVENTPASS_INVENTORY_KEY cho Booking và Event kể cả khi chạy Maven cục bộ. Tạo một lần bằng `openssl rand -hex 32` và lưu vào kho bí mật của môi trường. Không ghi vào .env đang được Git theo dõi. Thiếu khóa hoặc khóa ngắn hơn 32 byte khiến Event từ chối mọi yêu cầu giữ/trả. Khởi động lại cả hai dịch vụ khi đổi khóa. Chỉ truyền header nội bộ trên mạng riêng được bảo vệ. Không đưa khóa vào frontend, không dùng chung với JWT.

Compose production chỉ publish Eureka và ba service trên loopback. Gateway 8080 cần được đặt sau HTTPS và giới hạn truy cập tại firewall. Cấu hình EVENTPASS_GOOGLE_CLIENT_ID tùy chọn. Không mở thu tiền trước khi kiểm chứng webhook. Xem [ma trận kiểm thử](docs/TEST-PLAN.md) để chạy lại kịch bản phân quyền.
# Dữ liệu demo (SubSprint 10.4)

Trước khi chạy phiên bản có phân loại dữ liệu, áp dụng `event-service/migrations/2026-12-20-demo-dataset.sql` cho DB Event và `booking-service/migrations/2026-12-20-demo-dataset.sql` cho DB Booking, sau các migration trước đó. Triển khai Event trước Booking để Booking nhận phân loại. Hai migration mặc định dữ liệu cũ là `REAL`, không nạp mẫu. Xem [hướng dẫn nạp và giới hạn](docs/DEMO-DATA.md); chỉ dùng môi trường tách biệt cho thanh toán giả lập.
