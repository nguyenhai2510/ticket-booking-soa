# Triển khai EventPass: VPS và demo cô lập

Tài liệu dành cho người tiếp nhận mã nguồn. Các lệnh dưới đây cho Linux, Docker Compose v2 và PostgreSQL 15 tương thích; domain, máy chủ, database, SMTP, Google và SePay là tài khoản do chủ dự án cung cấp. Chưa khẳng định có VPS/domain miễn phí hay dịch vụ thực tế đã sẵn sàng. Chạy kiểm thử và sao lưu trước khi cập nhật; không đặt bí mật trong Git.

## 1. Chuẩn bị cấu hình

Trên máy sạch, cài Git, Docker Engine với Compose v2 và Caddy. Dùng bản phát hành đã được duyệt có đủ `deployment/`, `scripts/` và `docker-compose.prod.yml`. Ghi lại mã commit trước khi triển khai. Từ bản clone mới, chạy các lệnh sau với `EVENTPASS_RELEASE` là tag hoặc SHA do bên bàn giao cung cấp.

```sh
git switch --detach "${EVENTPASS_RELEASE:?Set approved release}"
git rev-parse HEAD
umask 077
cp -n .env.production.example .env.production.local
```

Dockerfile cố định phiên bản image nền theo digest. Khi cập nhật Maven, JRE hoặc Node, kiểm tra nguồn image, cập nhật digest ở mọi stage tương ứng và dựng thử lại. Máy chưa có cache cần truy cập Docker Hub, Maven Central và npm. Nếu registry trả HTTP 429, kiểm tra hạn mức, đăng nhập bằng tài khoản được phép hoặc đợi hạn mức được cấp lại trước khi dừng hệ thống cũ.

1. Chuẩn bị ba database PostgreSQL riêng (`db_user`, `db_event`, `db_booking`), tài khoản DB có quyền migration và sau đó quyền vận hành phù hợp. Compose production dùng DB ngoài, **không tự tạo DB hoặc backup**. Bảo vệ kết nối DB, xác minh TLS và CA theo nhà cung cấp. Với VPS: cấu hình DNS và firewall cho HTTPS; chỉ công khai 80/443, không công khai DB, Eureka hay cổng nội bộ.
2. Sao chép `.env.production.example` thành `.env.production.local`, phân quyền đọc cho người vận hành, thay placeholder bằng thông tin thật. Đây là file bị Git bỏ qua. Repository cũ đã theo dõi `.env`; `.gitignore` không bảo vệ file đã theo dõi, vì vậy **không ghi bí mật vào `.env` đó**. Luôn dùng `--env-file .env.production.local`; kiểm tra lịch sử/quyền truy cập và xử lý bất kỳ bí mật từng lộ theo quy trình của chủ tài khoản.
3. `EVENTPASS_WEB_URL` và `APP_CORS_ALLOWED_ORIGINS` là origin HTTPS chính xác, không có đường dẫn. JWT và inventory key là hai giá trị ngẫu nhiên riêng biệt; tạo tại máy chủ, ví dụ `openssl rand -base64 32` và `openssl rand -hex 32`, rồi lưu trực tiếp vào kho bí mật an toàn. `EVENTPASS_GOOGLE_CLIENT_ID` là client ID công khai và được nhúng vào frontend lúc build; khi thay phải build frontend lại. Không đưa client secret vào frontend.
4. Nếu cần tạo ADMIN đầu tiên, điền đủ ba biến ADMIN cho lần khởi động đầu, xác nhận tài khoản đã tạo và chuyển sang cơ chế quản lý bí mật của bên nhận; sau đó bỏ ba giá trị bootstrap và tạo lại container User. Không đặt sẵn tài khoản thật trong mã nguồn. Cấu hình SMTP, địa chỉ gửi và Google theo [phụ thuộc dịch vụ](EXTERNAL-SERVICES.md). Mặc định `EVENTPASS_CHECKOUT_ENABLED=false`, `EVENTPASS_TICKET_MAIL_ENABLED=false`; không bật tiền thật trước nghiệm thu Sprint 12.
5. Chạy `docker compose --env-file .env.production.local -f docker-compose.prod.yml config --quiet` để kiểm tra cấu hình mà không in bí mật. Compose chỉ bind các cổng host về loopback; Caddy host là điểm nhận công khai. Các cổng 4173, 8080 và 8761/8081–8083 phải trống trên host hoặc được điều chỉnh có kiểm soát.

## 2. Migration database

`scripts/migrate-deployment.sh` dùng `psql`; chế độ `fresh` chỉ chấp nhận ba schema rỗng, tạo bảng nền và chạy toàn bộ migration theo thứ tự. `upgrade` **không tạo bảng nền**; chỉ dùng với schema Event/Booking hiện có tương thích, sau khi dừng mọi dịch vụ ghi, sao lưu và đối soát đơn đang xử lý. Script chạy preflight và dừng nếu còn đơn `PENDING`, `RESERVED` hoặc `COMPENSATING`. Với schema cũ hơn chưa tương thích hoặc loại ID cũ, không chạy các script `reset-database.sql` hay `booking-service/migrate-schema.sql` vì có lệnh xóa dữ liệu; cần lập kế hoạch chuyển đổi riêng. Xem [INVENTORY-UPGRADE.md](INVENTORY-UPGRADE.md).

Các database độc lập không thể được cập nhật trong một transaction chung: mỗi file chạy trong transaction riêng. Nếu bất kỳ bước nào lỗi, **không khởi động dịch vụ**, giữ bản sao lưu, xác định file lỗi và đối soát trước khi chạy lại; không tự xóa dữ liệu hoặc sổ kho. Migration dùng kết nối tới cùng schema mà ứng dụng dùng. Không truyền mật khẩu trong DSN; dùng file `.pgpass` riêng. Ví dụ `.env.migration.local` (bị Git bỏ qua), thay host/user/db và bật TLS theo nhà cung cấp:

```dotenv
EVENTPASS_USER_DSN=postgresql://dbuser@db.example.org:5432/db_user?sslmode=require
EVENTPASS_EVENT_DSN=postgresql://dbuser@db.example.org:5432/db_event?sslmode=require
EVENTPASS_BOOKING_DSN=postgresql://dbuser@db.example.org:5432/db_booking?sslmode=require
PGPASSFILE=/run/pgpass
```

Tạo `.pgpass.migration` trên host theo định dạng [PostgreSQL password file](https://www.postgresql.org/docs/current/libpq-pgpass.html), đặt quyền `chmod 600 .pgpass.migration`. File có thể chứa nhiều dòng cho các host/user khác nhau. Khi đã xác nhận chính xác database và bản sao lưu, tại thư mục gốc:

```sh
# Linux Docker; dùng upgrade thay fresh khi nâng cấp schema tương thích.
docker run --rm --network host --env-file .env.migration.local \
  --mount "type=bind,source=$(pwd),target=/workspace,readonly" \
  --mount "type=bind,source=$(pwd)/.pgpass.migration,target=/run/pgpass,readonly" \
  postgres:15-alpine sh /workspace/scripts/migrate-deployment.sh fresh
```

Trường hợp dùng CA riêng cho DB, mount CA chỉ đọc và cấu hình DSN phù hợp. User Service vẫn chạy các SQL V1–V4 lúc khởi động; các file có thể chạy lại nhưng migration cần quyền phù hợp. Compose dùng Hibernate `validate`, không tự sửa schema. Sau khởi tạo tài khoản/vận hành, nên giảm quyền DB theo nhu cầu; kiểm tra quyền khởi động User trên bản sao trước khi áp dụng.

## 3. Khởi động và HTTPS

```sh
docker compose --env-file .env.production.local -f docker-compose.prod.yml up -d --build
docker compose --env-file .env.production.local -f docker-compose.prod.yml ps
```

Đợi Eureka và các dịch vụ đăng ký; có thể mất thời gian để Gateway cập nhật registry. Kiểm tra chỉ đọc tại host: `curl --fail http://127.0.0.1:8080/api/events`, `curl --fail http://127.0.0.1:8080/api/events/branding`, `curl --fail http://127.0.0.1:4173/`. Một HTTP 200 từ Compose không chứng minh email, thanh toán hay toàn bộ hành trình đã hoạt động.

Cài Caddy theo [hướng dẫn chính thức](https://caddyserver.com/docs/install), xem và điều chỉnh [Caddyfile mẫu](../deployment/Caddyfile) trước khi đưa vào cấu hình host; không ghi đè cấu hình site khác. Đặt `EVENTPASS_DOMAIN` cho dịch vụ Caddy theo cơ chế môi trường của hệ điều hành, ví dụ systemd override; validate với cùng biến rồi reload. Caddy tự xin/gia hạn HTTPS khi DNS, quyền ghi và cổng thỏa [điều kiện cấp chứng chỉ](https://caddyserver.com/docs/automatic-https). Proxy `/api/*` tới 8080, các trang và metadata `/events/{id}` tới frontend 4173. Sau khi cấu hình, kiểm `https://<domain>/api/events`, trang sự kiện và metadata/ảnh bằng HTTP client; xác thực chứng chỉ và hành trình thật ở Sprint 12. Không đưa 8080 hoặc 4173 ra Internet trực tiếp.

### Kiểm tra sau triển khai

Từ máy có Node.js 22.13+ và mã nguồn cùng phiên bản, dùng origin thực tế, không thêm dấu gạch chéo cuối. Có thể chạy từ máy khác để kiểm tra đường truy cập công khai.

```sh
node scripts/check-deployment.mjs https://tickets.example.org --wait
```

Lệnh chỉ đọc, không yêu cầu đăng nhập. Nó xác thực TLS, kiểm tra trang chủ, JavaScript, liên kết email, trang quản trị, các API kèm header `Origin`, phản hồi 401 khi thiếu phiên và metadata sự kiện công khai đầu tiên. Nếu chưa có sự kiện, kết quả `SKIP` yêu cầu kiểm tra lại sau khi xuất bản trên môi trường thử. Với CA thử riêng, chỉ định `NODE_EXTRA_CA_CERTS` trỏ tới chứng chỉ CA công khai của môi trường đó. Không tắt xác minh TLS.

- `--wait` cho phép thử lại HTTP 500/502/503/504 sau mỗi 5 giây trong khoảng 2 phút đầu. Bỏ cờ này để báo lỗi ngay. Nếu vẫn lỗi, kiểm tra PostgreSQL, Eureka rồi Gateway. Xác nhận User, Event, Booking và Gateway đều UP tại `http://127.0.0.1:8761/` trên máy chủ. Gateway có thể tự trả 401 ngay cả khi dịch vụ phía sau chưa sẵn sàng. Không mở bán nếu vẫn lỗi.
- Nếu API trả 403 khi có `Origin` hoặc `og:url` sai, kiểm tra cả giao thức, tên miền và cổng trong hai biến origin. Chạy lại `docker compose --env-file .env.production.local -f docker-compose.prod.yml up -d` để áp dụng biến mới. Chỉ restart container sẽ giữ cấu hình cũ.
- Lưu mã phiên bản, ngày giờ, môi trường và kết quả PASS/SKIP/FAIL. Kiểm tra này không chạy JavaScript trong trình duyệt hay thực hiện thanh toán.

## 4. Cập nhật và quay lui

1. Xác định phiên bản/commit và các biến môi trường, bảo đảm có bản sao lưu ba database và ảnh (ảnh hiện lưu trong Event DB). Dừng bán, dừng mọi writer/scheduler rồi đối soát đơn đang xử lý theo quy trình. Không chạy phiên bản cũ và mới đồng thời.
2. Đọc release notes/migration; chạy `upgrade` nếu phù hợp. Build image từ mã đã kiểm tra rồi khởi động Compose với cùng env file. Kiểm các API chỉ đọc, nhật ký dịch vụ và luồng demo trước khi mở lại. Không công bố dữ liệu nháp hay thông tin ngân hàng trong log.
3. Nếu nâng cấp thất bại, giữ hệ thống dừng và xác định tương thích schema trước khi quay lại image cũ. Không mặc định code cũ chạy được với schema mới; phục hồi DB chỉ theo kế hoạch đã kiểm thử và xác nhận của người vận hành. Xem [sao lưu, khôi phục và diễn tập 11.4](BACKUP-RESTORE.md). Các DB cũ thiếu bảng 11.3 cần dùng quy trình sao lưu tương thích trước khi nâng cấp.

## 5. Vận hành và chuyển giao

- ADMIN dùng màn hình Đơn và giao dịch hoặc API đối soát. Kiểm khoản `PENDING`/`REVIEW`, ngân hàng, tài khoản, số tiền, nội dung và lịch sử trước khi duyệt; nếu xử lý ngoài hệ thống phải ghi lý do. Không tự gộp khoản thiếu hoặc tự hoàn tiền sau phát vé. Webhook đã cấu hình có thể vẫn nhận thông báo kể cả khi checkout tắt.
- Bàn giao quyền quản trị VPS/DNS, DB, SMTP, Google OAuth và SePay cho bên nhận bằng kênh an toàn; bên nhận kiểm tra quyền sở hữu, MFA, giới hạn phí, webhook, chứng chỉ, người nhận cảnh báo và thay/thu hồi thông tin cũ theo quy trình nhà cung cấp. Không gửi mật khẩu/token trong Git hay issue. Với SePay Free, chủ tài khoản đã xác nhận liên kết nhưng phí vượt mức còn cần làm rõ.
- Chỉ bật gửi email, QR thanh toán và webhook thực sau khi cấu hình, thử các tình huống lỗi và được nghiệm thu. Các thử nghiệm tiền thật, Google tương tác và browser thuộc Sprint 12.

## 6. Phương án demo HTTPS tạm

Trong thư mục triển khai demo riêng, chuẩn bị `.env.demo.local` từ mẫu trỏ tới ba DB thử đã migration, SMTP thử và để trống cả ba biến SePay. Đảm bảo không có stack khác dùng cùng cổng. Chạy hai lệnh đầu trên máy demo, giữ Caddy chạy và mở terminal thứ hai cho lệnh cuối khi đã sẵn sàng công khai demo.

```sh
docker compose -p eventpass-demo --env-file .env.demo.local -f docker-compose.prod.yml up -d --build
caddy run --config deployment/Caddyfile.demo --adapter caddyfile
cloudflared tunnel --url http://127.0.0.1:5080
```

Sau khi thay hai biến origin theo URL được cấp, chạy lại lệnh Compose ở trên rồi kiểm tra bằng `node scripts/check-deployment.mjs https://<tên-miền-tạm>`. Kết thúc bằng Ctrl+C cho tunnel trước, sau đó Caddy và `docker compose -p eventpass-demo --env-file .env.demo.local -f docker-compose.prod.yml stop`.

Dùng máy đang bật, dữ liệu và tài khoản demo **tách biệt**; checkout và email vé để tắt. Chạy Compose cho môi trường demo riêng, rồi chạy Caddy với [Caddyfile.demo](../deployment/Caddyfile.demo) để ghép frontend và `/api` tại `http://127.0.0.1:5080`. Theo [Cloudflare Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/), `cloudflared tunnel --url http://127.0.0.1:5080` tạo URL HTTPS tạm, đổi mỗi lần chạy và hết hiệu lực khi tiến trình dừng; đây là giải pháp thử, không phải hosting production. URL công khai cho bất kỳ ai có link: chỉ dùng dữ liệu demo và xác thực/quyền thích hợp.

Sau khi có origin tạm, cập nhật `EVENTPASS_WEB_URL` và `APP_CORS_ALLOWED_ORIGINS` trong file cấu hình demo riêng, tạo lại các container liên quan và kiểm tra lại đường dẫn/cấu hình. URL tạm có thể yêu cầu cập nhật OAuth, SMTP, metadata và webhook; không kết nối SePay thật vào demo. Kiểm thử DNS, tunnel và HTTPS thực tế chưa được chứng minh chỉ bằng tài liệu này.
