# EventPass · SDD — Thiết kế hệ thống

Bản 1.1 · 17/12/2026 · Sau 7.5 trên nhánh codex/sprint-7-auth. Đọc cùng [SRD](SRD.md), [kế hoạch](../plan.md) và [ma trận kiểm thử](TEST-PLAN.md).

## 1. Ranh giới hệ thống

Sơ đồ mô tả kiến trúc đích. SePay thật và báo cáo đầy đủ còn thuộc các Sprint tiếp theo. Mọi mũi tên hướng vào Gateway từ bên ngoài đều cần HTTPS khi triển khai công khai.

```mermaid
flowchart LR
    Web["React · khách và quản trị"] --> GW["API Gateway · 8080"]
    Pay["SePay · dự kiến"] -->|webhook| GW
    GW --> U["User · 8081"]
    GW --> E["Event · 8082"]
    GW --> B["Booking · 8083"]
    B -->|phiên và chủ đơn| U
    B -->|giá và kho| E
    U --> DU[(db_user)]
    E --> DE[(db_event)]
    B --> DB[(db_booking)]
    U --> G["Google · JWKS"]
    U --> M["SMTP"]
    B --> M
    E --> I["Kho ảnh · dự kiến"]
    GW -.-> D["Eureka · 8761"]
    U -.-> D
    E -.-> D
    B -.-> D
```

Java 17, Spring Boot, React, TypeScript, Vite và PostgreSQL. Gateway dùng Java RouterFunction. Dịch vụ tìm nhau qua Eureka và client cân bằng tải theo tên, hiện có OpenFeign trong Booking. Mỗi dịch vụ sở hữu giao dịch và migration riêng. Tham chiếu UUID giữa dịch vụ chỉ mang ý nghĩa logic. Báo cáo kết hợp dữ liệu qua API, không nối trực tiếp các DB.

| Thành phần | Đã có ở mốc đối chiếu | Phần cần hoàn thiện |
|---|---|---|
| Web · 5173 khi phát triển | Trang khách, quản trị MVP, biểu mẫu tài khoản | Áp dụng 4 mẫu đã duyệt, dữ liệu máy chủ, mobile, thương hiệu, vé và báo cáo |
| Gateway và Eureka | Ba nhóm route qua 8080, kiểm phiên và quyền qua User, khám phá dịch vụ | Xác minh HTTPS khi triển khai |
| User | Đăng ký, đăng nhập, admin ban đầu, BCrypt, JWT, xác minh và mật khẩu qua SMTP, Google, quản lý khóa và quyền có nhật ký | UI quản trị ở 10.3 |
| Event | CRUD sự kiện, hạng vé, giữ/trả kho, kiểm soát phiên bản | Lịch bán, xuất bản, ghi nhận giữ/trả lặp, quản lý ảnh và thay đổi quan trọng |
| Booking | Saga, đơn và dòng vé, hạn 5 phút, sổ thanh toán giả lập, đối soát, phát QR vé và phục hồi | Kiểm tra kết nối thu tiền thật, email và số liệu |
| Vận hành | Compose, khởi tạo DB, hướng dẫn triển khai ban đầu | Dựng sạch, xác minh HTTPS, thử phục hồi, đo tải và bàn giao |

## 2. Biên API và phân quyền · R01–R03

| Hợp đồng hiện có | Trách nhiệm và quy tắc đích |
|---|---|
| POST /api/users/register, /login, /google, /verify-email, /forgot-password, /reset-password dưới cùng tiền tố users | Công khai. Đăng ký trả 201. Đăng nhập trả token và expiresAt. Quên mật khẩu trả cùng kết quả cho email tồn tại và không tồn tại. Mã sai, hết hạn, sai mục đích hoặc đã dùng trả 400. |
| GET /api/users/me, POST /api/users/resend-verification và /api/users/change-password | Lấy danh tính từ Bearer JWT. Đổi mật khẩu cần mật khẩu hiện tại. Phản hồi hồ sơ có emailVerified. |
| /api/users và /api/users/{id} | Quản trị người dùng dành cho ADMIN. PUT nhận locked và role (USER hoặc ADMIN). Không tự khóa hay đổi quyền bản thân. Thay đổi thu hồi phiên và ghi nhật ký trong cùng giao dịch. GET /api/users/{id}/access-history dành cho ADMIN. |
| GET /api/events và /api/events/{id} | Danh mục công khai cần lọc nháp. Tạo, sửa, gỡ và xem nháp giới hạn ADMIN. |
| POST /api/bookings, GET /api/bookings/{id}, POST /api/bookings/{id}/cancel | Kiểm tra chủ đơn. Tạo đơn yêu cầu họ tên, điện thoại, đối chiếu userId và email đã xác minh với phiên; email trong đơn lấy từ User. `expectedTotal` nếu có phải khớp giá server trước khi giữ kho. Thành công trả 201. Thiếu phiên trả 401, sai chủ hoặc chưa xác minh trả 403. Hủy chỉ khi còn chờ. |
| POST /api/inventory/reserve và /api/inventory/release | Nội bộ giữa Booking và Event. Không có route công khai cho inventory. Event kiểm tra X-Inventory-Key riêng cho Booking, thiếu khóa thì từ chối. |
| POST /api/bookings/{id}/confirm-payment | Đường mô phỏng MVP. Gateway và Booking trả 403 từ 7.5. Không sử dụng làm bằng chứng trả tiền. |

Webhook, thông tin QR, vé và API đối soát được mô tả tại mục 4 và DEPLOYMENT.md. `GET /api/bookings/mine` trả tối đa 100 đơn gần nhất của người dùng; chi tiết trả thời gian server và trạng thái thanh toán rút gọn. Các API gửi lại, báo cáo và CSV vẫn là **hợp đồng dự kiến**. Không để client quyết định vai trò, tiền, giá, số vé đã phát hoặc kết quả thanh toán.

### Phiên và liên kết tài khoản

User kiểm tra chữ ký, hạn JWT và phiên bản phiên trong DB, đọc quyền hiện hành. Role USER hiện tương ứng CUSTOMER trong nghiệp vụ. Không coi giá trị trên trình duyệt là quyền. JWT mặc định 30 phút. Đăng xuất hiện xóa phiên trình duyệt. Đổi email hoặc thay mật khẩu tăng phiên bản để vô hiệu JWT cũ. JWT trước migration V2 cần đăng nhập lại.

Liên kết bí mật sinh từ 32 byte ngẫu nhiên, DB lưu SHA-256 và hạn riêng từng mục đích. Thư gửi bất đồng bộ sau commit. Trang nhận mã trong fragment, người dùng xác nhận bằng POST. Khóa ghi và xóa mã khi thành công để hai yêu cầu đồng thời chỉ một được chấp nhận. Thay email xóa liên kết cũ, đặt lại trạng thái chưa xác minh. Lỗi SMTP cho phép yêu cầu gửi lại sau giới hạn 60 giây.

7.4 · POST /api/users/google nhận credential. Kiểm chữ ký RS256 bằng JWKS, issuer, audience, exp, email_verified và sub. Chỉ nhận lại tài khoản cùng sub và email. Email trùng tài khoản khác trả 409, không tự gộp. Gmail và Workspace được xác minh trực tiếp, email ngoài cần thêm liên kết EventPass trước khi mua. Dùng cùng JWT với mật khẩu.

## 3. Đơn và kho · R04–R05

```mermaid
stateDiagram-v2
    [*] --> PENDING : lưu đơn và giá
    PENDING --> RESERVED : giữ đủ kho
    PENDING --> FAILED : không giữ được
    RESERVED --> CONFIRMED : xác nhận
    RESERVED --> COMPENSATING : hủy hoặc quá hạn
    COMPENSATING --> CANCELLED : trả kho thành công
```

Đây là các trạng thái đơn đang dùng. Hết hạn hiện dẫn tới CANCELLED, cần lưu nguyên nhân để phân biệt với hủy chủ động. Việc đã thu tiền, đang đối soát và đã gửi thư là các sự kiện riêng. Tránh suy ra trạng thái ngân hàng từ trạng thái trình duyệt.

1. Khi người mua xác nhận, Booking kiểm tra phiên với User và đọc sự kiện từ Event. Gộp số lượng theo hạng, kiểm tra thời gian mở bán, giới hạn tổng và một đơn chờ mỗi khách mỗi sự kiện. Kiểm tra đồng thời ở DB để hai lần nhấn không tạo hai lượt giữ.
2. Ghi PENDING và từng dòng giá tại lúc mua. Event giữ đủ mọi hạng trong một giao dịch cục bộ. Chốt reservedUntil bằng giờ máy chủ cộng 5 phút khi giữ thành công. Checkout đọc lại hạn cũ sau khi tải lại.
3. Mỗi hạng thỏa **tổng sức chứa = còn bán + đang giữ + đã phát** khi hoàn tất xử lý. Khi chuyển từ giữ sang bán không trừ kho lần thứ hai. Không giảm sức chứa dưới tổng giữ và đã phát.
4. Hủy, hết hạn và xác nhận tranh cùng một đơn. Đề xuất cập nhật có điều kiện theo trạng thái và ghi nhận thao tác kho duy nhất theo đơn, lượt giữ và loại thao tác. Một lượt giữ lại hợp lệ sau báo chậm có định danh mới.
5. Saga hiện có thể gặp lỗi sau khi Event giữ kho mà Booking chưa ghi RESERVED. Sprint 8 cần đối chiếu kết quả theo định danh thao tác, phục hồi đơn dở sau restart, thử lại bù trừ có kiểm soát. Không cộng kho khi chưa có bằng chứng đã giữ. Không giả định timeout đồng nghĩa giữ thất bại.

## 4. Nhận tiền, đối soát và phát vé · R06–R08

18/12 · 8.3–9.3: `GET /api/bookings/{id}/payment-info` yêu cầu quyền chủ đơn hoặc ADMIN. Webhook xác thực API Key, lưu giao dịch duy nhất ở trạng thái PENDING trước khi xử lý và phục hồi định kỳ. Khoản đúng hạn báo chậm sau hết hạn được giữ lại toàn đơn bằng mã giữ riêng xác định theo booking; lệnh trả kho của lượt cũ không ảnh hưởng lượt mới. Sai tài khoản, chiều, mã, tiền, thời gian hoặc thiếu kho chuyển REVIEW. ADMIN có thể liên kết và duyệt khoản đã kiểm chứng khi đủ tiền và kho, hoặc ghi kết quả xử lý ngoài hệ thống; có nhật ký. Không tự mở lại đơn khách đã hủy. Khi xử lý lỗi kết nối, webhook có thể trả 503 dù PENDING đã lưu; hệ thống tự thử lại. Chưa kết nối tiền thật.

```mermaid
sequenceDiagram
    participant C as Khách qua Gateway
    participant B as Booking
    participant E as Event
    participant P as Nhà cung cấp qua Gateway
    C->>B: Xác nhận mua
    B->>E: Giữ đủ các hạng
    E-->>B: Kết quả giữ
    B-->>C: Đơn, hạn, số tiền và QR chuyển khoản
    P->>B: Thông báo giao dịch
    B->>B: Xác thực, chống trùng, đối chiếu
    alt Khớp và còn giữ đủ
        B->>B: Xác nhận, phát đúng số vé, lên lịch gửi thư
    else Tiền đúng hạn, kho đã trả do báo chậm
        B->>E: Thử giữ lại toàn bộ
        E-->>B: Đủ hoặc thiếu
        B->>B: Phát khi đủ, đối soát khi thiếu
    else Giao dịch có sai lệch
        B->>B: Ghi nhận chờ đối soát
    end
    C->>B: Xem đơn sau khi đăng nhập lại
    B-->>C: Trạng thái và vé được phép xem
```

| Tín hiệu | Hành vi bắt buộc |
|---|---|
| Không xác thực được nguồn | Từ chối, không thay đổi đơn, kho hay vé. Không ghi bí mật vào log. |
| Cùng mã giao dịch nhà cung cấp gửi lại | Trả kết quả xử lý đã ghi, không cộng doanh thu hay phát lại. |
| Giao dịch mới đúng tài khoản, chiều vào, mã, tiền và hạn | Chỉ xác nhận khi đã bảo đảm đủ kho. Dùng thời điểm tiền vào đã được xác thực để phân biệt báo chậm. |
| Báo chậm, tiền đúng hạn và đơn hết hạn | Thử giữ lại đủ toàn đơn. Nếu thất bại chuyển đối soát. Không tự mở lại đơn khách chủ động hủy. |
| Sai mã, thiếu/thừa tiền, quá hạn, thiếu dữ liệu đáng tin, hai khoản riêng cho một đơn | Ghi riêng khoản cần kiểm tra, không tự cộng gộp hoặc phát thêm vé. |
| ADMIN xử lý | Kiểm tra đủ tiền và kho trước khi duyệt. Lưu bằng chứng tham chiếu, lý do, người, thời điểm và kết quả ngoài hệ thống. |

Booking xác nhận đơn, tạo từng vé duy nhất và ghi hàng đợi email trong cùng giao dịch; QR chứa bí mật ngẫu nhiên, không nhúng dữ liệu cá nhân. `GET /api/bookings/{id}/tickets` liệt kê vé; đường dẫn `/{ticketId}/qr.png` và `/{ticketId}/ticket.pdf` tải từng vé, chỉ chủ đơn hoặc ADMIN, không cache. Tác vụ phục hồi chỉ tạo vé thiếu cho đơn đã xác nhận có giao dịch MATCHED. Thư gửi bất đồng bộ, liên kết tới trang vé yêu cầu đăng nhập; lỗi SMTP thử lại không mất vé. `POST /api/bookings/{id}/ticket-email/resend` yêu cầu ADMIN và xếp hàng gửi lại. SMTP có thể gửi thư trùng nếu mất kết nối tại thời điểm xác nhận, nhưng không tạo vé trùng. Chưa có hợp đồng quét tại cửa.

## 5. Dữ liệu và quản trị · R09–R11

- 10.3: màn hình ADMIN tra cứu và lọc người dùng, đơn, vé và giao dịch; Booking phân trang, không trả bí mật QR trong danh sách. Chi tiết cho phép gửi lại email, xem nhật ký và hủy PENDING/RESERVED có xác nhận và lý do. Hủy khóa đơn, từ chối nếu có tiền vào chưa xử lý và gọi abandon kho chống lặp/tombstone; thao tác và lý do lưu cùng giao dịch Booking. Cạnh tranh webhook dùng khóa đơn: không đồng thời xác nhận và hủy. Đối soát sử dụng API hiện có, duyệt hoặc ghi xử lý ngoài kèm nhật ký. Các dịch vụ xác thực quyền ADMIN độc lập Gateway; xem DEPLOYMENT.md về migration.

| Chủ sở hữu | Dữ liệu đang có | Thiết kế bổ sung dự kiến |
|---|---|---|
| User | users, email_verified, session_version, hash và hạn liên kết, google_subject, locked, access_audit | Màn hình quản trị |
| Event | events, ticket_categories, giá, tổng, còn lại, phiên bản | Lịch mở/đóng, giới hạn, quyền lợi, ảnh, dấu demo, thao tác tồn, lịch sử thay đổi |
| Booking | bookings, booking_items, userId, eventId, giá chốt, reservedUntil | Thông tin liên hệ khi mua, tham chiếu thanh toán, giao dịch, xử lý đối soát, vé, hàng đợi thư và dấu demo |

Đây là mô hình logic. [DBML MVP](schema.dbml) và [Saga Sprint 3](sprint3-saga.md) mô tả nền ban đầu, chưa bao gồm toàn bộ thay đổi. Khi dựng DB đối chiếu migration và entity của từng dịch vụ.

- Gợi ý nhóm 5 bước quản trị gồm thông tin và poster, địa điểm và liên hệ, lịch và điều khoản, hạng vé và giới hạn, xem trước và xuất bản. Lưu nháp giữa các bước. Chặn mua khi nháp, sắp bán, hết vé, đóng bán, hoàn tất hay hủy. Nếu kho được trả trong kỳ bán, cập nhật khả năng bán.
- API quản trị `/api/events/admin` yêu cầu ADMIN kể cả GET. Nháp được lưu qua `/drafts`, cập nhật có kiểm tra phiên bản, chỉ xuất bản sau khi đủ dữ liệu; GET công khai và giữ kho không nhận nháp. Ảnh tải lên được chuyển sang PNG và lưu trong DB Event, chỉ phục vụ công khai khi được gắn sự kiện đã xuất bản hoặc hủy. 10.2 tính trạng thái từ lịch, giờ kết thúc, tồn và hủy; ADMIN chỉnh sức chứa trên khóa dòng tồn, đổi lịch/địa điểm hoặc hủy kèm phiên bản, xác nhận và lý do. Không xóa sự kiện xuất bản.
- Khi đổi ngày, địa điểm hoặc hủy, Event ghi lịch sử và hàng đợi trong một giao dịch; Booking lấy qua API nội bộ có khóa, ghi nhận chống lặp cùng hàng đợi email trước khi xác nhận. Email thử lại khi lỗi, có thể gửi trùng sau sự cố SMTP. Đơn PENDING, RESERVED, CONFIRMED có email được chọn tại thời điểm Booking tiếp nhận; giữ lịch sử đơn và giao dịch. Sự kiện hủy chặn giữ mới, cấp QR thanh toán và chuyển tiền sau hủy vào REVIEW; thời điểm trùng giây hủy cũng REVIEW. Xem migration và giới hạn ở DEPLOYMENT.md.
- Báo cáo ADMIN `GET /api/bookings/admin/reports` và `/csv` dùng cùng bộ lọc dataset, eventId, from/to (ngày Việt Nam, bao gồm ngày cuối). Mỗi đơn CONFIRMED có tiền vào MATCHED đóng góp một lần theo thời gian giao dịch MATCHED đầu tiên; số đơn tạo dùng booking_time, vé phát đếm theo đơn đã thanh toán trong kỳ. Xếp hạng doanh thu theo sự kiện. Giao dịch PENDING/PENDING_ADMIN/REVIEW gắn đơn tách khỏi khoản chưa liên kết và không tính doanh thu; khoản chưa liên kết hiển thị toàn hệ thống trong kỳ, không suy đoán dataset/sự kiện. Event cung cấp tồn qua API ADMIN với token chuyển tiếp; tồn và RESERVED chưa hết hạn là ảnh chụp hiện tại, có thể lệch tạm khi đồng bộ. CSV tạo lại khi yêu cầu nên không bảo đảm cùng ảnh chụp nếu dữ liệu thay đổi giữa hai lần gọi; công thức trong văn bản CSV được vô hiệu hóa. Booking dùng transaction đọc nhất quán riêng, không có snapshot nguyên tử giữa Booking và Event.
- 11.2: Event lưu cấu hình thương hiệu, ảnh PNG và banner trong `db_event` qua migration `2026-12-21-branding.sql`. API công khai `GET /api/events/branding`, `/images/{logo|favicon}`, `/banners`; API ADMIN đọc/lưu cấu hình multipart tại `/api/events/admin/branding`, quản lý banner tại `/banners`. Event xác thực ADMIN độc lập Gateway; cập nhật cấu hình yêu cầu xác nhận và phiên bản hiện tại, lưu người/thời điểm, từ chối ảnh sai hoặc quá lớn. Text chính sách được hiển thị dạng văn bản; liên hệ trống được ẩn. Banner cũ trong localStorage không tự chuyển. Cấu hình và ảnh phải được phục hồi cùng dữ liệu ở 11.4. Tailwind + component shadcn/ui, Radix bên dưới, giao diện sáng và giảm chuyển động. `frontend/share-server.mjs` dựng HTML metadata từ API công khai cho bot không chạy JavaScript; cần thiết lập proxy và public origin theo `DEPLOYMENT.md`. Trang chủ và biểu mẫu sự kiện dùng chung danh sách danh mục, đồng thời đọc được nhãn cũ.
- Trình duyệt lấy hồ sơ, đơn, vé, banner và báo cáo từ máy chủ. Các trang cần trạng thái chờ, trống, thất bại và cách thử lại. Checkout hiển thị số tiền, hạn, nội dung chuyển khoản, QR, hủy và trạng thái. Khi chưa xác minh, hướng khách về hồ sơ để gửi lại liên kết.

## 6. Triển khai và phục hồi · R12–R13

- Khởi động PostgreSQL, Eureka, User/Event/Booking rồi Gateway và Web. Kiểm tra đăng ký dịch vụ, truy vấn sự kiện qua Gateway và mở trực tiếp liên kết email. Chỉ công khai giao diện và API cần thiết qua HTTPS. Rà soát cổng Compose, CORS, API nội bộ và quyền quản trị trước khi mở mạng.
- 11.3: Compose gồm frontend Node phục vụ SPA và metadata, Gateway, Eureka, User, Event, Booking; các cổng host bind loopback và Caddy host định tuyến HTTPS. PostgreSQL bên ngoài gồm ba database. `scripts/migrate-deployment.sh` phân biệt database rỗng và nâng cấp, chặn khi còn đơn đang xử lý; schema ứng dụng được Hibernate kiểm tra với `validate`, không tự cập nhật. Hướng dẫn và giới hạn tại [DEPLOYMENT-11.3.md](DEPLOYMENT-11.3.md); API tại [API.md](API.md). Chưa coi chứng chỉ tự ký cục bộ là bằng chứng HTTPS công khai.
- Cấu hình riêng từng môi trường cho DB, khóa JWT, admin ban đầu, URL web, SMTP, Google, kho ảnh và webhook. Xem [hướng dẫn triển khai hiện có](../DEPLOYMENT.md). Không ghi token, OTP, mật khẩu hay dữ liệu ngân hàng vào issue, mã nguồn và bằng chứng test.
- Tách môi trường thử và thật. Kiểm tra gói miễn phí trước khi kết nối. Demo HTTPS tạm thời cần máy chủ đang chạy. Không coi đường hầm demo là bằng chứng VPS vận hành ổn định.
- Sao lưu cùng mốc ba DB và ảnh hằng ngày, giữ ít nhất bảy bản. Khi phục hồi, dừng ghi, dựng sạch, phục hồi đúng bộ, đối chiếu giao dịch, kho, đơn, QR và ảnh trước khi bật lại xử lý. Kiểm tra thông báo lặp sau phục hồi. Ghi mốc dữ liệu mất và thời gian phục hồi đo được.
- Bản phát hành cần phiên bản, migration, cấu hình mẫu không có bí mật, hướng dẫn cập nhật/quay lui, API, chuyển quyền dịch vụ và bằng chứng theo [kế hoạch kiểm thử](TEST-PLAN.md).

### 11.4 · Mốc dữ liệu và khôi phục

[Quy trình 11.4](BACKUP-RESTORE.md) yêu cầu dừng toàn bộ writer trong cửa sổ bảo trì, kiểm tra client trước và sau khi dump. Ba DB độc lập không có snapshot phân tán. Lịch systemd mẫu dừng Gateway rồi các dịch vụ ghi và thử chạy lại kể cả khi dump lỗi. Bộ UTC chứa ba archive và SHA256SUMS, công bố bằng đổi tên trong cùng filesystem, giữ 7 bộ mới nhất đã kiểm tra. Chỉ phục hồi vào ba đích sạch riêng, từng DB một transaction. Sau đó đối chiếu dữ liệu và các giao dịch trong khoảng thời gian chưa được sao lưu.
