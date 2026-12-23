# Duyệt giao diện SubSprint 11.2

Trang xem trước: [http://localhost:5173](http://localhost:5173). Môi trường này chạy trên máy phát triển và dùng các cơ sở dữ liệu bản sao `eventpass_preview_*`. Tại thời điểm chuẩn bị có sáu sự kiện công khai và một tài khoản ADMIN chưa khóa. Đăng nhập bằng tài khoản ADMIN đã có trong dữ liệu bản sao; mật khẩu được giữ như khi bản sao được tạo. Không ghi mật khẩu vào tài liệu hoặc phản hồi.

Các thay đổi thương hiệu, banner và dữ liệu thử chỉ lưu trong bản sao preview, không tự chuyển sang môi trường bàn giao. Tính năng cấp QR thanh toán được tắt trong preview. Nếu các địa chỉ bên dưới không mở được, tiến trình cục bộ có thể đã dừng. Để dựng phiên thử riêng, xem [Payment Simulator](PAYMENT-SIMULATOR.md).

## Các màn hình cần duyệt

1. [Trang chủ và khám phá](http://localhost:5173/): tên/logo, banner nếu có, khối sự kiện nổi bật, tìm theo tên/địa điểm, sáu danh mục và trạng thái khi không có kết quả.
2. Chọn một sự kiện từ trang chủ: poster hoặc ảnh thay thế, thông tin, giá và cách bố trí nút chọn vé.
3. [Đăng nhập](http://localhost:5173/login), [đăng ký](http://localhost:5173/register) và hồ sơ sau đăng nhập: nhãn, thông báo, khoảng cách và sự nhất quán giao diện.
4. Đăng nhập ADMIN rồi mở [báo cáo](http://localhost:5173/admin/dashboard), [sự kiện](http://localhost:5173/admin/events), [banner](http://localhost:5173/admin/sliders), [người dùng](http://localhost:5173/admin/users) và [đơn/giao dịch](http://localhost:5173/admin/operations): bố cục, bảng, bộ lọc, hộp thoại và các trạng thái trống.
5. [Thương hiệu](http://localhost:5173/admin/branding): xem trước tên, logo/favicon, màu, liên hệ, mạng xã hội và chính sách; thay đổi thử chỉ áp dụng trong bản sao. Lưu có bước xác nhận; tải lại trang để thấy cấu hình mới.
6. [Chính sách bảo mật](http://localhost:5173/privacy) và [điều khoản dịch vụ](http://localhost:5173/terms): nội dung văn bản hoặc thông báo đang cập nhật khi chưa có nội dung.

Với mỗi màn hình, có thể phản hồi tên trang, vị trí và nội dung muốn chỉnh; ảnh chụp hoặc mô tả đều hữu ích. Việc duyệt hướng thiết kế này không thay cho kiểm thử hành trình trên trình duyệt, thiết bị di động, dịch vụ thật và giao dịch thật đã để ở Sprint 12.
