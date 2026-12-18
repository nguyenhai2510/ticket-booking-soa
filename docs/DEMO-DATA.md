# Dữ liệu demo và sự kiện nghiệm thu

Chỉ nạp theo yêu cầu, không tự chạy khi khởi động. Bộ mẫu tạo bảy sự kiện `DEMO` (nháp, sắp bán, đang bán, hết vé, đóng bán, hoàn tất, hủy) và một bản nháp riêng `ACCEPTANCE` để quản trị viên hoàn thiện cho nghiệm thu thật. Poster mẫu nằm trong frontend. Trạng thái tính theo thời gian thực nên có thể thay đổi khi lịch trôi qua. Mẫu hết vé đặt sức chứa bằng 0, không giả lập giao dịch hay lượt giữ.

Chạy sau toàn bộ migration đã liệt kê trong DEPLOYMENT.md, bao gồm migration `2026-12-20-demo-dataset.sql` của cả Event và Booking. Từ thư mục gốc trên Windows, thay tên container bằng container PostgreSQL của môi trường muốn nạp:

```powershell
Get-Content event-service/demo/seed.sql -Raw | docker exec -i eventpass-test-postgres psql -v ON_ERROR_STOP=1 -U postgres -d db_event
```

Xác nhận đúng máy chủ, container và database trước khi chạy. Không cần nạp lên môi trường thật để nghiệm thu mã. Lệnh không tạo người dùng, đơn hàng, vé hoặc giao dịch giả; muốn trình diễn chúng, tạo bằng luồng ứng dụng và webhook giả lập trong môi trường tách biệt. Không kết nối ngân hàng thật vào môi trường demo: nhãn `DEMO` không vô hiệu hóa chức năng chuyển khoản hoặc phát vé.

Lệnh chạy trong một giao dịch, khóa các lần nạp đồng thời, thêm mẫu còn thiếu; các dòng đã tồn tại được giữ nguyên kể cả lịch, giá, tồn và sửa đổi của quản trị viên. Không xóa hay đặt lại đơn/giao dịch; dữ liệu mới không tự làm mới lịch. Nếu trùng mã cố định với dữ liệu khác, toàn bộ lần nạp thất bại và cần kiểm tra thủ công; không xóa dữ liệu thật để xử lý. Không có chức năng xóa/làm mới cưỡng bức.

Sự kiện cũ mặc định `REAL`. Trường `dataset` trên sự kiện chỉ đọc qua API; đơn mới chụp `REAL`, `DEMO` hoặc `ACCEPTANCE` từ Event khi tạo. Vé và giao dịch đã liên kết truy theo đơn; khoản chưa liên kết chưa có phân loại, phải tiếp tục đối soát. Phân loại không chứng minh tiền là thật hay giả. Sprint 11 phải lọc demo khỏi doanh thu thật và xử lý riêng khoản chưa liên kết; báo cáo hiện chưa hoàn thiện. Môi trường có dữ liệu cũ tự tạo giả nhưng chưa đánh dấu cần được đối chiếu thủ công trước khi tính báo cáo.

Đối với bản nháp nghiệm thu, thay đầy đủ tên, địa điểm, ảnh, liên hệ, điều khoản, giá và lịch trước khi xuất bản; xác minh cấu hình thanh toán và chỉ chạy chuyển khoản thật trong Sprint 12. Không đặt thông tin ngân hàng trong bộ mẫu.
