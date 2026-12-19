# EventPass

Hệ thống bán vé cho **một ban tổ chức quản lý nhiều sự kiện**, được xây dựng để người nhận bàn giao tự triển khai và vận hành. Mục tiêu bàn giao ngày 22/12/2026, một người phát triển, ưu tiên chi phí dịch vụ 0 đồng.

> **Tiến độ ngày 19/12/2026** · 22/29 SubSprint đạt ở giai đoạn kiểm thử: Sprint 6: 3/4, Sprint 7: 5/5, Sprint 8: 4/4, Sprint 9: 4/4, Sprint 10: 4/4 và Sprint 11: 2/4. Giao diện 11.2 đã được người dùng duyệt; Sprint 6 còn cấu hình kết nối bên ngoài. Xem [kế hoạch](plan.md) và [bảng GitHub](https://github.com/nguyenhai2510/ticket-booking-soa/issues/3).
>
> Chưa mở thu tiền thật. SePay, đối soát và phát vé QR đã được kiểm thử giả lập; SMTP thật, hành trình trên trình duyệt và giao dịch thật chờ Sprint 12. Dashboard và CSV đã kiểm thử API/tích hợp; nghiệm thu giao diện còn ở Sprint 12.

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
| Cấu hình thương hiệu, chính sách và banner lưu tập trung; HTML metadata sự kiện; người dùng đã duyệt giao diện | Cấu hình Node/Caddy cho metadata và kiểm tra HTTPS, nghiệm thu hành trình trên trình duyệt |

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

Chạy `.\mvnw.cmd test` trong module backend, với PostgreSQL thử khi cần. Frontend dùng `npm run lint`, `npm run typecheck`, `npm run build`, `npm run test:categories`, `npm run test:brand`, `npm run test:metadata`, `npm run test:banner` và `npm run test:share`. Sprint 6–11 kiểm thử API và tích hợp với dữ liệu thử. Kiểm thử trình duyệt, Google tương tác và giao dịch thật giá nhỏ thuộc Sprint 12.

| Tài liệu | Nội dung |
|---|---|
| [SRD](docs/SRD.md) | Yêu cầu R01–R13 và câu chuyện người dùng |
| [Thiết kế hệ thống](docs/SDD.md) | Kiến trúc, dữ liệu và hợp đồng |
| [Kế hoạch](plan.md) | Sprint, SubSprint và tiến độ |
| [Kiểm thử](docs/TEST-PLAN.md) | Ca kiểm thử và bằng chứng |
| [Triển khai](DEPLOYMENT.md) | Cấu hình và vận hành |
