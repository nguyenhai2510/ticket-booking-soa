# Sao lưu và khôi phục EventPass (11.4)

## Phạm vi và điều kiện

Mục tiêu mất tối đa khoảng 24 giờ dữ liệu khi mỗi ngày có một lần sao lưu thành công. Lịch mẫu chạy 02:00 giờ Việt Nam. Đây là cửa sổ bảo trì có gián đoạn API. Chọn giờ ngoài đợt bán và thông báo trước. Không cài lịch nếu còn tiến trình ghi khác, nhiều stack, webhook không thể gửi lại hoặc chưa có cách đối soát tiền phát sinh lúc ngừng phục vụ.

Bộ sao lưu nằm trong thư mục riêng dạng `YYYYMMDDTHHMMSSZ` (UTC lúc bắt đầu dump) gồm `user.dump`, `event.dump`, `booking.dump` và `SHA256SUMS`. Event chứa ảnh tải lên, logo, favicon, banner và chính sách. Ảnh ngoài qua URL chỉ có liên kết. Giữ riêng bản phát hành có tài nguyên tĩnh, cấu hình, khóa, vai trò và quyền PostgreSQL. Dump chứa thông tin cá nhân và bí mật QR. Dùng ổ được mã hóa, quyền riêng tư và bản sao ngoài máy có kiểm soát truy cập. Không đưa vào Git. Checksum phát hiện hỏng dữ liệu, không chứng minh nguồn gốc. Chỉ phục hồi bộ tin cậy.

## Chuẩn bị trên Linux

1. Theo [triển khai 11.3](DEPLOYMENT-11.3.md) với PostgreSQL 15. Chuẩn bị `.env.production.local`, `.env.migration.local` và `.pgpass.migration` (quyền 600). Ba DSN phải trỏ đúng các DB mà Compose đang dùng, có đủ bảng 11.3 và quyền đọc toàn bộ dữ liệu. Dùng `PGPASSFILE=/run/pgpass`. Không đặt mật khẩu trong DSN. Kiểm tra TLS theo môi trường.
2. Cần Docker Compose v2, systemd và flock. Dùng cùng đường dẫn, tên project, Docker context và môi trường với lần chạy production. Ví dụ dùng `/opt/eventpass` thuộc quyền quản trị, không cho tài khoản không tin cậy sửa mã chạy bởi systemd. Thay đường dẫn trong unit nếu khác. Tải trước image và chuẩn bị thư mục riêng. Đảm bảo ổ lưu được gắn và đủ dung lượng cho ít nhất 8 bộ.
3. Xác nhận không còn client khác, kể cả scheduler, công cụ quản trị và dịch vụ ngoài. Script dừng Gateway trước ba dịch vụ ghi. PostgreSQL kiểm tra kết nối trước và sau dump. Ba pg_dump chạy lần lượt, không có transaction chung. Cần giữ trạng thái dừng ghi suốt quá trình. Không triển khai bản mới trong cửa sổ này.

```sh
cd /opt/eventpass
docker pull postgres:15-alpine
sudo install -d -m 700 /var/backups/eventpass
sudo install -m 644 deployment/eventpass-backup.service deployment/eventpass-backup.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemd-analyze verify eventpass-backup.service eventpass-backup.timer
# Chỉ thực hiện trong cửa sổ bảo trì đã duyệt
sudo systemctl start eventpass-backup.service
sudo journalctl -u eventpass-backup.service -n 30
node scripts/check-deployment.mjs https://tickets.example.org --wait
```

Xác nhận API đã hoạt động, có bộ mới và phục hồi thử đạt trước khi bật lịch. Thay domain bằng origin thật. Khi đủ điều kiện:

```sh
sudo systemctl enable --now eventpass-backup.timer
systemctl list-timers eventpass-backup.timer
```

- Script từ chối khi thiếu dịch vụ đang chạy. Khi dump lỗi, trap cố khởi động lại các dịch vụ đã yêu cầu dừng. Nếu máy mất điện hoặc tiến trình bị kill, kiểm tra thủ công `docker compose --env-file .env.production.local -f docker-compose.prod.yml ps -a`. Xác nhận không còn job, xử lý nguyên nhân trước khi start lại dịch vụ. Không xóa khóa `.eventpass-backup.lock` hay thư mục tạm khi chưa đối chiếu tiến trình và dữ liệu.
- Chỉ công bố bộ sau khi đọc được cả ba archive. Xoay vòng giữ 7 bộ hợp lệ mới nhất theo tên UTC, bỏ qua bộ lỗi và thư mục lạ. Chạy thủ công nhiều lần trong ngày có thể thu hẹp số ngày lưu. Thư mục dành riêng cho một hệ thống. Theo dõi dung lượng, báo lỗi job và cảnh báo khi mốc thành công cuối cách hiện tại quá 24 giờ. Timer không tự chạy bù ngoài giờ bảo trì. Nếu bỏ lỡ, bố trí cửa sổ bù ngay và ghi nhận khoảng trống.
- Kiểm tra nhật ký và bản sao ngoài máy mỗi ngày. Tắt lịch bằng `sudo systemctl disable --now eventpass-backup.timer` trước khi bảo trì dài hoặc chuyển phiên bản. Lệnh này không hủy job đã chạy.

## Phục hồi trên máy cô lập

Dùng PostgreSQL 15 sạch không có ứng dụng kết nối. Tạo ba database trống từ template0 tên chính xác `restore_user`, `restore_event`, `restore_booking`. Chưa chạy migration hoặc mở ứng dụng. Tạo file riêng bên ngoài repository, quyền 600, ví dụ `/run/eventpass/restore.env`:

```dotenv
EVENTPASS_RESTORE_USER_DSN=postgresql://operator@127.0.0.1:5432/restore_user
EVENTPASS_RESTORE_EVENT_DSN=postgresql://operator@127.0.0.1:5432/restore_event
EVENTPASS_RESTORE_BOOKING_DSN=postgresql://operator@127.0.0.1:5432/restore_booking
PGPASSFILE=/run/pgpass
```

Dùng tài khoản chỉ có quyền trên đích thử. Tạo file pgpass riêng cho đích. Tạm ngừng xoay vòng hoặc dùng bản sao độc lập. Đảm bảo có đủ dung lượng tạm để sao chép cả bộ. Kiểm tra nguồn gốc, phiên bản và mốc UTC trước khi chọn.

```sh
cd /opt/eventpass
SET=20261220T190000Z  # thay bằng tên bộ đã kiểm tra
docker run --rm --network host --env-file /run/eventpass/restore.env \
  -e EVENTPASS_RESTORE_CONFIRM=isolated \
  --mount "type=bind,src=$PWD/scripts/restore.sh,dst=/restore.sh,readonly" \
  --mount "type=bind,src=/run/eventpass/pgpass,dst=/run/pgpass,readonly" \
  --mount "type=bind,src=/var/backups/eventpass/$SET,dst=/sets/$SET,readonly" \
  postgres:15-alpine sh /restore.sh "/sets/$SET"
```

Script kiểm tra checksum, định dạng và cả ba đích trước khi ghi. Mỗi DB phục hồi trong transaction riêng, bỏ owner và ACL gốc. Nếu có lỗi, giữ nguyên bộ nguồn, cách ly cả ba đích kể cả DB đã thành công, khắc phục nguyên nhân rồi thử trên bộ đích sạch mới. Không tự ghi đè DB vận hành.

1. Đối chiếu role và cấp quyền ứng dụng theo môi trường. Trước khi bật scheduler, kiểm tra đơn chờ, kho giữ, hàng đợi thư và webhook còn treo. Môi trường thử phải chặn mạng ngoài, dùng thông tin thử, tắt checkout, email, OAuth và webhook thật.
2. Dùng bản phát hành tương ứng với ba URL JDBC của DB vừa phục hồi. Đối chiếu tài khoản, đơn, QR, giao dịch, kho, byte ảnh, banner, logo và chính sách bằng SQL và API qua Gateway. Kiểm tra thông báo lặp bằng dữ liệu giả. Không ghi QR hoặc thông tin ngân hàng vào biên bản.
3. Ghi mốc bộ sao lưu, thời điểm sự cố, chênh lệch, thời gian khôi phục đến khi API đạt và các giao dịch ngoài mốc. Đối chiếu sổ ngân hàng/nhà cung cấp, yêu cầu gửi lại thông báo thiếu theo quy trình và rà soát email có thể trùng. Chỉ chuyển lưu lượng khi người vận hành duyệt và hệ thống cũ đã dừng ghi.

## Chạy lại diễn tập T14 trên Windows

Từ thư mục gốc, Docker Desktop chạy Linux containers. Dùng image đã build từ mã cần kiểm tra. Script tạo mạng nội bộ tên ngẫu nhiên, hai PostgreSQL không publish cổng, dữ liệu giả, rồi dọn các container và volume thử. Không dùng DB hay file env vận hành.

```powershell
docker compose -p ep114 --env-file .env.production.example -f docker-compose.prod.yml build
./scripts/check-recovery.ps1 -ImagePrefix ep114
# Hoặc chỉ kiểm tra DB
./scripts/check-recovery.ps1 -DatabaseOnly
# Kiểm tra điều phối bằng Docker giả trong container dùng một lần
docker run --rm --network none -v "${PWD}/scripts:/workspace/scripts:ro" -w /workspace postgres:15-alpine sh scripts/tests/daily-backup.sh
```

Tám lần chạy tăng tốc chỉ chứng minh logic xoay vòng. Không suy ra đã vận hành đủ bảy ngày, có bản sao ngoài máy, hay đã đạt mục tiêu 24 giờ trên hạ tầng thực tế.
