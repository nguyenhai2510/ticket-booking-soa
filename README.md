# EventPass

Hệ thống bán vé cho **một ban tổ chức quản lý nhiều sự kiện**, được xây dựng để người nhận bàn giao tự triển khai và vận hành. Mục tiêu bàn giao ngày 22/12/2026, một người phát triển, ưu tiên chi phí dịch vụ 0 đồng.

> **Tiến độ ngày 25/12/2026** · 26/29 SubSprint đạt ở giai đoạn kiểm thử: Sprint 6: 4/4 (chốt 6.4 bằng phương án mã QR thanh toán tĩnh VPBank 0 đồng), Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 4/4, Sprint 11: 4/4 và Sprint 12: 1/4. Giao diện 11.2 đã được người dùng duyệt; 11.3–11.4 đạt kiểm thử triển khai và phục hồi cục bộ, chờ kiểm tra hạ tầng công khai và lịch sao lưu thật. Xem [kế hoạch](plan.md) và [bảng GitHub](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3).
>
> Chưa mở thu tiền thật. SePay, đối soát và phát vé QR đã được kiểm thử giả lập; [Hành trình 12.1 trên Chrome](docs/TEST-PLAN.md#sprint-121) đạt hai lượt mô phỏng. SMTP thật và giao dịch thật còn chờ nghiệm thu. [Hồi quy 12.2](docs/TEST-PLAN.md#sprint-122) đã chạy trên Chrome desktop, mobile mô phỏng và Payment Simulator. Đã sửa biểu tượng khi mất Google Fonts. Còn kiểm tra Google Login và hộp thư ngoài. [Đo tải 12.3](docs/TEST-PLAN.md#sprint-123) với 100 người dùng và 5.000 vé đã được chủ dự án duyệt ở mức cục bộ.

## Bàn giao v1.0.0-rc.2

Bắt đầu từ [hồ sơ bàn giao](docs/BAN-GIAO.md) để kiểm tra gói nguồn, chạy thử và xem các điều kiện còn thiếu trước khi vận hành. Bản này bao gồm Payment Simulator, showcase 7 sự kiện và VietQR cục bộ để nghiệm thu (chưa mở thu tiền thật).

## Demo thanh toán không cần SePay

Để xem bảy sự kiện có thật với lịch đặt thử, chạy `node scripts/payment-demo/start.mjs --showcase` sau khi [chuẩn bị môi trường](docs/PAYMENT-SIMULATOR.md#khởi-chạy-lại). Xem [nguồn và giới hạn](docs/PAYMENT-SIMULATOR.md#trải-nghiệm-sự-kiện-có-thật).

Chế độ này hỗ trợ [VietQR VPBank theo đơn và xác nhận thủ công](docs/PAYMENT-SIMULATOR.md#qr-và-xác-nhận-thủ-công-trong-demo) khi có ảnh QR riêng trên máy. **QR này có thể chuyển tiền thật.** Chỉ xem thông tin rồi thoát ứng dụng ngân hàng. ADMIN xác nhận để phát vé thử.

[Hướng dẫn chạy Payment Simulator](docs/PAYMENT-SIMULATOR.md) trên Windows x64. Hai phiên khách và ADMIN có thể thử thanh toán, đối soát, phát vé và email cục bộ. Dữ liệu tạm được tách khỏi DB phát triển. Không dùng để thu tiền. Xem [cách chạy lại 12.1](docs/PAYMENT-SIMULATOR.md#chạy-lại-sprint-121) và [bằng chứng đối soát](docs/TEST-PLAN.md#sprint-121).

## Hành trình mục tiêu

```mermaid
flowchart LR
 A[Xuất bản sự kiện] --> B[Chọn vé]
 B --> C[Đăng nhập và xác minh email]
 C --> D[Giữ vé 5 phút]
 D --> E[Chuyển khoản QR]
 E --> F[SePay thông báo]
 F --> G[Phát QR cho từng vé]
 G --> H[Xem vé và báo cáo]
```

Giao dịch hợp lệ được xác nhận độc lập với trình duyệt. Các khoản chưa khớp được đưa vào đối soát. Phần mềm soát vé tại cửa và hoàn tiền sau phát vé nằm ngoài đợt bàn giao.

## Đã có và còn phải làm

| Đã triển khai hoặc kiểm thử | Còn thực hiện |
|---|---|
| Đăng ký, JWT, xác minh email và mật khẩu | Cấu hình SMTP và Google OAuth thực tế |
| Google Login với khóa và danh tính thử | Google tương tác tại Sprint 12 |
| Quản lý tài khoản, phân quyền, khóa và nhật ký | Nghiệm thu giao diện quản trị trên trình duyệt |
| Đơn, giữ vé 5 phút, tồn kho và SePay giả lập; đối soát có nhật ký | Nghiệm thu SePay và giao dịch thật tại Sprint 12 |
| Phát QR, tải vé PNG/PDF và hàng đợi email thử cục bộ | Cấu hình SMTP thật |
| Tạo sự kiện, vòng đời, điều chỉnh kho và thông báo thay đổi qua hàng đợi | Nghiệm thu thay đổi và email thật tại Sprint 12 |
| [Dữ liệu sự kiện demo có đánh dấu, nạp lại an toàn](docs/DEMO-DATA.md); báo cáo tách dataset | Nghiệm thu dữ liệu demo và báo cáo trên trình duyệt |
| Tra cứu đơn/vé/giao dịch, đối soát, dashboard và xuất CSV | Nghiệm thu vận hành và xuất CSV trên trình duyệt |
| Cấu hình thương hiệu, chính sách và banner lưu tập trung; HTML metadata sự kiện; người dùng đã duyệt giao diện | Kiểm tra metadata và HTTPS công khai, nghiệm thu hành trình trên trình duyệt |

Chủ tài khoản đã xác nhận SePay Free và liên kết VPBank. Cần làm rõ phí vượt hạn mức và hoàn tất cấu hình dịch vụ. Xem [kiểm tra kết nối](docs/EXTERNAL-SERVICES.md).

## Kiến trúc

```mermaid
flowchart LR
 UI[React · TypeScript · Vite] --> GW[Gateway · 8080]
 GW --> U[User · 8081]
 GW --> E[Event · 8082]
 GW --> B[Booking · 8083]
 B --> U
 B --> E
 U --> DU[(db_user)]
 E --> DE[(db_event)]
 B --> DB[(db_booking)]
 GW -. khám phá .-> R[Eureka · 8761]
 U -.-> R
 E -.-> R
 B -.-> R
```

Backend dùng Java 17, Spring Boot và PostgreSQL riêng cho mỗi dịch vụ. Frontend gọi Gateway. Các dịch vụ tìm nhau qua Eureka. Route Gateway dùng Java RouterFunction.

## Chạy cục bộ

Cần JDK 17, Node.js 22.13 trở lên và Docker Desktop. Từ thư mục gốc:

```powershell
docker compose -f docker-compose.db.yml up -d
```

Trong các terminal riêng, chạy Eureka trước, sau đó User, Event, Booking và Gateway. Tại mỗi thư mục backend:

```powershell
.\mvnw.cmd spring-boot:run
```

Trước khi chạy các dịch vụ, áp dụng các migration tương ứng cho từng cơ sở dữ liệu theo [hướng dẫn triển khai](DEPLOYMENT.md), đặc biệt khi nâng cấp dữ liệu hiện có. Đặt cùng `EVENTPASS_INVENTORY_KEY` có ít nhất 32 byte cho Event và Booking. Cấu hình SMTP thử để nhận thư. Admin ban đầu, JWT, SMTP và Google được mô tả trong [hướng dẫn triển khai](DEPLOYMENT.md). Không đưa bí mật vào Git.

Trong terminal khác:

```powershell
cd frontend
npm install
npm run dev
```

Cổng mặc định của frontend là 5173, Gateway 8080 và Eureka 8761.

## Kiểm thử và tài liệu

Chạy `.\mvnw.cmd test` trong module backend, với PostgreSQL thử khi cần. Frontend dùng `npm run lint`, `npm run typecheck`, `npm run build`, `npm run test:categories`, `npm run test:brand`, `npm run test:metadata`, `npm run test:banner`, `npm run test:share` và `npm run test:serve`. Kiểm tra sau triển khai bằng `node scripts/check-deployment.mjs https://tickets.example.org --wait` với tên miền thực tế. Kiểm tra migration cô lập bằng `./scripts/check-deployment-migrations.ps1` trên Windows với Docker. Sprint 6–11 kiểm thử API và tích hợp với dữ liệu thử. Kiểm thử trình duyệt, Google tương tác và giao dịch thật giá nhỏ thuộc Sprint 12.

| Tài liệu | Nội dung |
|---|---|
| [SRD](docs/SRD.md) | Yêu cầu R01–R13 và câu chuyện người dùng |
| [Thiết kế hệ thống](docs/SDD.md) | Kiến trúc, dữ liệu và hợp đồng |
| [Kế hoạch](plan.md) | Sprint, SubSprint và tiến độ |
| [Kiểm thử](docs/TEST-PLAN.md) | Ca kiểm thử và bằng chứng |
| [Triển khai](DEPLOYMENT.md), [Compose và migration](docs/DEPLOYMENT-11.3.md) | Cấu hình, HTTPS và vận hành |
| [Sao lưu và phục hồi](docs/BACKUP-RESTORE.md) | Lịch hằng ngày, giữ 7 bộ và diễn tập trên DB sạch |
| [API](docs/API.md) | Đường dẫn và quyền truy cập qua Gateway |
