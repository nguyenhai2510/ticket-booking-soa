# Chuyển sang sổ kho 8.2

Chỉ thực hiện khi hai phiên bản dịch vụ mới đã qua kiểm thử và có cửa sổ bảo trì. Không chạy lẫn phiên bản cũ và mới: phiên bản cũ không ghi sổ kho. Dừng gateway nhận đơn, tác vụ định kỳ và mọi bản Booking/Event; giữ nguyên dữ liệu để đối chiếu và sao lưu cả `db_booking` lẫn `db_event` cùng thời điểm.

1. Trên `db_booking`, liệt kê các đơn `PENDING`, `RESERVED`, `COMPENSATING` theo sự kiện và dòng vé; đối chiếu trạng thái giữ và tồn thực tế bằng chứng từ vận hành. Xử lý từng trường hợp qua phiên bản cũ hoặc quy trình đối soát được phê duyệt. Không tự đánh dấu thất bại hoặc cộng tồn khi chưa có bằng chứng giữ; không xóa dữ liệu thật.
2. Chạy `booking-service/migrations/2026-12-18-inventory-preflight.sql` trên `db_booking` với `ON_ERROR_STOP=1`. Script chỉ kiểm tra và dừng khi còn bất kỳ đơn thuộc ba trạng thái trên; nó không sửa dữ liệu. Không vượt qua bước này bằng cách tạo dòng sổ kho giả.
3. Sau khi preflight thành công, chạy `event-service/migrations/2026-12-18-inventory-ledger.sql` trên `db_event`. Bật Event phiên bản mới rồi Booking phiên bản mới, kiểm tra trạng thái sẵn sàng, dịch vụ nội bộ và một sự kiện thử riêng trước khi mở gateway. Không mở thu tiền khi tích hợp thanh toán chưa được nghiệm thu.
4. Nếu phải quay lui, dừng ghi cả hai dịch vụ và đối soát mọi giao dịch phát sinh sau nâng cấp. Khôi phục đồng bộ cả hai bản sao lưu chỉ khi đã xử lý dữ liệu mới; tuyệt đối không xóa sổ kho hoặc khôi phục riêng một DB đang hoạt động.

Sổ kho mới không thể chứng minh các lượt giữ do phiên bản cũ tạo ra. Với dữ liệu demo được phép làm mới, dựng DB thử sạch và tạo lại dữ liệu mẫu theo quy trình demo; không dùng cách này với dữ liệu thật. Kiểm thử chuyển đổi và tranh chấp với thanh toán SePay còn phải được chứng minh trước khi đóng 8.2.
