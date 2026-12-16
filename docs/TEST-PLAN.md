# EventPass · Ma trận kiểm thử và nghiệm thu

[SRD](SRD.md) · [SDD](SDD.md) · [Tiến độ](../plan.md)

## Phạm vi theo giai đoạn

**Sprint 6–11** chỉ chạy API và kiểm thử tích hợp. Ưu tiên đầu vào HTTP qua Gateway với dịch vụ thật và PostgreSQL thử riêng. Dùng MockMvc khi cần kiểm soát phiên, thời điểm hoặc mã một lần. Giả lập nhà cung cấp tại biên ngoài, nhận thư bằng SMTP thử. Không gọi dịch vụ thu tiền thật, không chạy trình duyệt. Lint và build là kiểm tra mã nguồn.

**Sprint 12** chạy toàn bộ kiểm thử trình duyệt và nghiệm thu tiền thật. Các trường hợp lỗi, tranh chấp, tải cao và thử lại dùng dữ liệu thử. Giao dịch thật chỉ dùng sự kiện riêng và mức tiền do chủ tài khoản chọn.

## Bằng chứng đã ghi nhận đến 16/12/2026

| Mốc | Bằng chứng | Giới hạn |
|---|---|---|
| 6.1–6.2 | PostgreSQL, kiểm thử khởi tạo 5 module, build/lint, duyệt 4 mẫu desktop | Chưa xác nhận toàn hệ thống qua Gateway. Duyệt mẫu chưa phải nghiệm thu giao diện chạy thật. |
| 7.1 · 1e26486 | 6 test User, tên/email, email trùng, admin ban đầu | Chưa chứng minh Google hay khóa tài khoản |
| 7.2 · 3fa45fb | 7 test User, 3 Booking, kiểm tra phiên với storage mô phỏng | Chưa chạy trình duyệt |
| 7.3 · 9a186ad | 11 test User, 3 Booking, lint và build đạt. AccountLinkTests dùng MockMvc, PostgreSQL và GreenMail, gồm gửi lại, hết hạn, dùng sai, dùng lại, hai yêu cầu đồng thời và thu hồi JWT. | BookingSessionTests giả lập client User. Chưa thử SMTP ngoài, trình duyệt hay xuyên Gateway. |

Số test ở mỗi mốc là kết quả bộ test tại mốc đó, không cộng dồn. Bảng dưới là kịch bản cần chứng minh, không phải báo cáo đã chạy.

## API và tích hợp

| Ca | SRD · SubSprint | Tác động cần thử | Kết quả quan sát được |
|---|---|---|---|
| T01 | R01 · 6.3, 10.2 | Dựng dịch vụ, gọi danh sách và chi tiết qua 8080 với khách ẩn danh | Eureka thấy các dịch vụ, chỉ hiển thị sự kiện công khai, không lộ nháp |
| T02 | R02 · 7.1–7.3 | Đăng ký, đăng nhập theo tên/email, thử trùng email khác hoa thường, gửi lại, đổi email, xác minh | Không tạo trùng, đăng nhập trước xác minh được, liên kết cũ mất hiệu lực, đúng một lần thành công khi dùng đồng thời |
| T03 | R02–R03 · 7.2–7.3 | Quên mật khẩu với email có và không có tài khoản, thử sai mục đích, hết hạn, mật khẩu hiện tại sai, đổi và đặt lại | Phản hồi quên mật khẩu thống nhất, từ chối yêu cầu sai, mật khẩu mới hoạt động và JWT cũ bị từ chối |
| T04 | R02 · 7.4 | Giả lập danh tính Google hợp lệ, sai ứng dụng, hết hạn, email chưa xác minh và trùng email | Cấp phiên chỉ cho danh tính hợp lệ, không tạo bản sao hoặc tự chiếm tài khoản cũ |
| T05 | R03 · 7.5 | Gọi qua Gateway và trực tiếp bằng khách A/B, ADMIN, tài khoản khóa, JWT sai/hết hạn và không có JWT | Từ chối sai quyền, không đổi dữ liệu. Chặn tự xác nhận thanh toán và API kho nội bộ. Thay đổi quyền có lịch sử |
| T06 | R04 · 8.1, 9.1 | Gửi đơn nhiều hạng, sửa giá từ client, vượt giới hạn, hạng khác sự kiện, đơn thứ hai và chưa xác minh | Giá do server chốt, một đơn chờ, lỗi không làm giảm tồn. Hạn giữ 5 phút không đổi khi đọc lại |
| T07 | R05 · 8.2 | 20 khách đồng thời mua mỗi người một trong 10 vé cuối, thử thêm đơn hai hạng thiếu một hạng | 10 vé được giữ, tồn 0, không giữ dở đơn thiếu. Sau hủy hết trở về đúng 10 |
| T08 | R04–R07 · 8.2–8.4 | Hủy lặp, tác vụ hết hạn, restart giữa giữ/trả kho và xác nhận đồng thời | Đối chiếu từng hạng sau phục hồi, không bán vượt, không trả hai lần, không có đơn vừa hủy vừa phát vé |
| T09 | R06–R07 · 6.4, 8.3–8.4 | Phát lại webhook thử hợp lệ, nguồn sai, sai chiều, sai tài khoản, mã, thiếu/thừa, hai giao dịch khác nhau | Không xác nhận từ nguồn sai. Giao dịch hợp lệ xử lý một lần. Khoản khác chưa khớp được phân biệt để đối soát |
| T10 | R07 · 8.4, 10.3 | Tiền vào trước hạn báo sau hạn khi đủ và thiếu kho, tiền vào sau hạn, quản trị xử lý | Chỉ giữ lại nếu đủ toàn đơn và tiền đúng hạn. Trường hợp khác chờ xử lý. Lưu người, lý do, thời điểm, kết quả |
| T11 | R08 · 9.2–9.4 | Đơn 2 vé hạng A và 1 vé hạng B, báo lặp, SMTP lỗi, gửi lại, tải với khách khác | 3 QR khác nhau, lần sau cùng bộ vé, từ chối sai chủ. Thư lỗi vẫn xem được vé qua API |
| T12 | R09 · 10.1–10.3 | Tạo nháp, xuất bản, hết vé, trả kho, đóng bán, thay ngày/địa điểm, giảm kho và hủy | Trạng thái bán chính xác, chặn giảm sai, lưu đơn cũ, ghi lý do và nhận thư thử cho thay đổi quan trọng |
| T13 | R10–R11 · 10.4, 11.1–11.2 | Nạp mẫu hai lần, cập nhật banner, lọc hai sự kiện theo kỳ có đơn chờ, đã trả, hủy, giao dịch lặp | Không đổi giao dịch thật, dữ liệu cấu hình đọc lại được. CSV khớp dashboard. Ví dụ 2 × 100.000 + 1 × 150.000 cho 1 đơn, 3 vé, 350.000 VND |
| T14 | R12 · 11.3–11.4 | Dựng sạch, phục hồi bản sao DB và ảnh trên môi trường tách biệt, gọi API đối chiếu | Có ít nhất 7 bản theo lịch khi đủ chu kỳ, ghi số bản thực có, kiểm tra mốc mất dữ liệu, ảnh, kho, đơn, vé và giao dịch |

## Sprint 12 · nghiệm thu cuối

| Ca | SRD · SubSprint | Kịch bản và bằng chứng |
|---|---|---|
| T15 | R01–R04, R09, R11 · 12.2 | Trên trình duyệt desktop/mobile, kiểm tra 4 màn hình đã duyệt, bàn phím, tìm lọc, trạng thái tải/rỗng/lỗi, luồng quản trị 5 bước, phân quyền, banner, Google thật, xác minh và khôi phục qua hộp thư ngoài. Lưu ảnh đã che thông tin riêng. |
| T16 | R04–R08, R10, R12 · 12.1 | Người tiếp nhận tự dựng, tạo sự kiện riêng. Mua nhiều vé trên trình duyệt, tải lại kiểm tra hạn, chủ tài khoản chuyển khoản nhỏ đúng thông tin rồi đóng trang. Đăng nhập lại kiểm tra tự xác nhận, tải từng QR, nhận thư và đối chiếu một giao dịch, một đơn, đúng số vé và CSV. Khi chưa rõ kết quả, tra cứu giao dịch trước khi thử lại. |
| T17 | R03–R10, R13 · 12.2–12.3 | Chạy lại hồi quy T01–T14 với dữ liệu thử. Đo 100 người đồng thời trên sự kiện 5.000 vé, lặp T07. Ghi cấu hình, thời lượng, lượt gọi, độ trễ, tỷ lệ lỗi, tách từ chối hết vé hợp lệ khỏi lỗi hệ thống. |
| T18 | R12–R13 · 12.4 | Đối chiếu phiên bản mã, hướng dẫn, cấu hình mẫu, tài liệu API, kết quả phục hồi, báo cáo tải và lỗi tồn. Chủ dự án xác nhận chấp nhận hoặc ghi rõ lý do hoãn. |

## Mẫu ghi kết quả

| Ngày, người chạy | Ca, phiên bản | Môi trường và thành phần giả lập | Dữ liệu đầu vào | Mong đợi / thực tế | Kết quả, bằng chứng, lỗi và bước tiếp |
|---|---|---|---|---|---|
| … | … | … | … | … | Chưa chạy |

Dùng các trạng thái chưa chạy, bị chặn, đạt, không đạt. Che email cá nhân, token, QR đang hiệu lực và thông tin ngân hàng. Không đánh dấu đạt khi chỉ có mock cho tiêu chí đòi tích hợp thật. Khi thiếu nhà cung cấp, ghi điều kiện còn thiếu và giữ ca nghiệm thu mở.
