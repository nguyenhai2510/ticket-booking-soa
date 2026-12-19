# EventPass · SRD — Đặc tả yêu cầu hệ thống

Bản 1.0 · 16/12/2026 · Mục tiêu bàn giao 22/12/2026 · Một người phát triển

## Problem Statement — Bài toán

Một ban tổ chức cần tự mở bán cho nhiều sự kiện. Khách chuyển khoản bằng điện thoại, có thể đóng trang sau khi trả tiền và vẫn phải nhận đủ vé. Ban tổ chức cần biết còn bao nhiêu vé, tiền nào đã khớp, ai xử lý ngoại lệ và số liệu nào dùng để báo cáo. Người tiếp nhận phải tự dựng, vận hành và khôi phục hệ thống. Đây là dự án outsourcing để bàn giao, chưa có kế hoạch bán sản phẩm đại trà.

## Solution — Kết quả cần bàn giao

EventPass cung cấp website tiếng Việt cho khách và trang quản trị cho một ban tổ chức. Hành trình chuẩn đi từ xuất bản sự kiện, chọn vé, xác minh email, giữ kho, chuyển khoản QR, tự xác nhận, phát vé đến đối chiếu báo cáo. Khách hoàn thành hành trình khi truy cập được đủ QR vé trong tài khoản. Đội tại cửa có thể dùng phần mềm khác sau này.

| Thuật ngữ | Nghĩa sử dụng trong dự án |
|---|---|
| Khách truy cập / người mua | Người xem công khai / người đã đăng nhập. Xác minh email là điều kiện tạo đơn. |
| ADMIN / CUSTOMER | Quản trị viên của ban tổ chức / khách hàng. Mã hiện tại dùng USER cho khách. Nhân viên quản trị trong câu chuyện dưới đây dùng quyền ADMIN. |
| Hạng vé / vé | Nhóm giá và quyền lợi trong một sự kiện / một quyền tham dự có QR riêng. Chỗ ngồi tự do. |
| Đơn / dòng vé | Một lần mua cho một sự kiện / số lượng của một hạng ở đơn giá đã chốt. |
| Giữ vé | Tạm trừ khỏi số lượng có thể bán trong 5 phút sau khi giữ kho thành công. |
| QR thanh toán / QR vé | Thông tin chuyển tiền của một đơn / định danh của một vé đã phát. |
| Giao dịch / webhook | Khoản tiền được ghi nhận / thông báo máy chủ có thể đến trễ hoặc lặp lại. |
| Đối soát | Xác định quan hệ giữa dòng tiền, đơn và kho, lưu quyết định xử lý ngoại lệ. |

## User Stories — Nhu cầu người dùng

### Khám phá và tài khoản

1. Là khách truy cập, tôi muốn xem banner, sự kiện nổi bật, tìm và lọc sự kiện khi chưa đăng nhập để chọn nơi muốn đến.
2. Là khách truy cập, tôi muốn xem poster, địa điểm, bản đồ, lịch bán, hạng vé, giá, quyền lợi và điều khoản để biết mình mua gì.
3. Là người mua, tôi muốn đăng ký và đăng nhập bằng tên hoặc email để theo dõi đơn của mình.
4. Là người mua, tôi muốn đăng nhập Google với địa chỉ đã xác minh để dùng tài khoản sẵn có mà tránh tạo hồ sơ trùng.
5. Là người mua, tôi muốn đăng nhập và xem sự kiện trước khi xác minh để có thể hoàn tất xác minh lúc cần mua.
6. Là người mua, tôi muốn xem trạng thái email trong hồ sơ và yêu cầu gửi lại liên kết để xác minh đúng nơi nhận vé.
7. Là người mua, tôi muốn yêu cầu đặt lại mật khẩu bằng email để khôi phục quyền truy cập khi quên mật khẩu.
8. Là người mua, tôi muốn đổi mật khẩu bằng mật khẩu hiện tại và kết thúc các phiên cũ để bảo vệ tài khoản.
9. Là quản trị viên, tôi muốn khởi tạo tài khoản quản trị, phân quyền và khóa người dùng có ghi nhật ký để kiểm soát truy cập.

### Đặt vé và nhận tiền

10. Là người mua, tôi muốn chọn nhiều hạng vé tự do trong một đơn để mua cho cả nhóm.
11. Là người mua, tôi muốn kiểm tra họ tên, email, điện thoại, từng dòng vé và tổng VND trước khi xác nhận để tránh đặt sai.
12. Là người mua, tôi muốn biết giới hạn mua và lý do không thể mua để điều chỉnh số lượng khi vượt giới hạn hoặc hết vé.
13. Là người mua, tôi muốn quay lại đơn chờ đang có của cùng sự kiện để tránh giữ trùng kho.
14. Là người mua, tôi muốn thấy thời gian còn lại kể cả khi tải lại trang để chuyển tiền trong 5 phút giữ vé.
15. Là người mua, tôi muốn hủy đơn đang chờ để trả vé cho người khác.
16. Là người mua, tôi muốn quét QR riêng của đơn hoặc sao chép thông tin chuyển khoản để chuyển đúng tiền và nội dung.
17. Là người mua, tôi muốn được tự xác nhận khi tiền vào hợp lệ dù đã đóng trình duyệt để không cần gửi ảnh biên lai.
18. Là người mua, tôi muốn thấy kết quả thanh toán hoặc hướng dẫn khi cần đối soát để tránh chuyển tiền lặp lại.
19. Là nhân viên quản trị, tôi muốn xem giao dịch sai mã, sai tiền, chuyển nhiều lần hoặc báo chậm để giải quyết các khoản chưa khớp.
20. Là quản trị viên, tôi muốn ghi lý do, kết quả xử lý ngoài hệ thống và xem người thực hiện để truy lại quyết định đối soát.

### Vé và vận hành

21. Là người mua, tôi muốn nhận một QR khác nhau cho mỗi vé đã trả tiền để phân biệt vé của từng người.
22. Là người mua, tôi muốn xem và tải riêng từng vé PNG hoặc PDF sau khi đăng nhập lại để lưu vé trên điện thoại.
23. Là người mua, tôi muốn nhận thư có liên kết xem vé và vẫn truy cập vé khi thư lỗi để không phụ thuộc việc phát thư.
24. Là quản trị viên, tôi muốn tìm, lọc và xem chi tiết người dùng, đơn, giao dịch và vé để hỗ trợ đúng khách hàng.
25. Là quản trị viên, tôi muốn gửi lại thư vé hoặc hủy đơn đang chờ để xử lý yêu cầu mà không nhân đôi vé.
26. Là quản trị viên, tôi muốn tạo nhiều sự kiện theo biểu mẫu 5 bước, lưu nháp, xem trước và xuất bản để chuẩn bị nội dung trước giờ bán.
27. Là quản trị viên, tôi muốn cấu hình thời gian bán, hạng vé, giá, số lượng và giới hạn từng sự kiện để điều hành nhiều đợt bán.
28. Là quản trị viên, tôi muốn thấy trạng thái sự kiện và bị chặn khi giảm sức chứa dưới lượng đã giữ và phát để tránh bán vượt kho.
29. Là quản trị viên, tôi muốn xác nhận thay đổi ngày, địa điểm hay hủy sự kiện kèm lý do và thông báo email để giúp khách cập nhật kế hoạch và giữ lịch sử đơn.
30. Là quản trị viên, tôi muốn quản lý banner, nhận diện, liên hệ và chính sách tập trung để dùng thương hiệu của ban tổ chức trên mọi thiết bị.

### Báo cáo và bàn giao

31. Là ban tổ chức, tôi muốn lọc doanh thu, đơn, vé, tồn, khách hàng, xếp hạng và khoản chưa khớp theo thời gian và sự kiện để kiểm tra hoạt động bán vé.
32. Là ban tổ chức, tôi muốn tải CSV theo cùng bộ lọc để đối chiếu số liệu với dashboard và giao dịch.
33. Là người nhận bàn giao, tôi muốn nạp lại dữ liệu mẫu gồm poster và nhiều trạng thái để trình diễn mà không ảnh hưởng giao dịch thật.
34. Là người nhận bàn giao, tôi muốn tự dựng trên máy sạch, cấu hình dịch vụ, HTTPS và cập nhật phiên bản để vận hành độc lập.
35. Là người vận hành, tôi muốn sao lưu và phục hồi riêng dữ liệu cùng ảnh để khôi phục được đơn, vé và bằng chứng giao dịch.
36. Là chủ dự án, tôi muốn xem bằng chứng kiểm thử tải, hồi quy và một giao dịch thật giá nhỏ để quyết định có chấp nhận bản bàn giao hay không.

## Implementation Decisions — Quy tắc và tiêu chí chấp nhận

Các mã R là yêu cầu của bản bàn giao. Trạng thái thực hiện được theo dõi riêng. Các mốc thời hạn tài khoản bên dưới phản ánh cấu hình đã triển khai ở 7.2–7.3.

| Mã | Câu chuyện | Điều kiện đạt |
|---|---|---|
| R01 | 1–2 | Ai cũng xem được sự kiện công khai. Nháp chỉ hiện trong quản trị. Khách phân biệt được chưa mở, đang bán, hết và đóng bán. |
| R02 | 3–9 | Email duy nhất không phân biệt hoa thường. Phiên JWT mặc định 30 phút. Liên kết xác minh 24 giờ, đặt lại 30 phút, dùng một lần đúng mục đích, mỗi loại cách lần gửi trước ít nhất 60 giây. Đổi email phải xác minh lại. Đổi hoặc đặt lại mật khẩu thu hồi phiên cũ. Google phải có email đã xác minh và không tạo trùng. |
| R03 | 5–9, 22–25 | Máy chủ từ chối tài khoản khóa, phiên sai/hết hạn, hành vi vượt quyền và tạo đơn khi chưa xác minh. Chỉ chủ đơn hoặc ADMIN xem đơn, tải vé. Khách không tự xác nhận thanh toán hay ghi tồn. Thay đổi quyền và khóa tài khoản có nhật ký. |
| R04 | 10–15 | Một đơn chờ cho mỗi cặp khách và sự kiện. Tổng các hạng tối đa 10 vé theo mặc định, cấu hình theo sự kiện. Lượng nguyên dương, cùng sự kiện, còn bán và đủ kho. Tổng bằng tổng số lượng nhân đơn giá VND tại lúc đặt, không phụ phí. Tải lại không kéo dài 5 phút. |
| R05 | 13–15, 28 | Hủy, hết hạn, thử lại và khởi động lại chỉ hoàn kho một lần. Không âm kho, không giữ một phần đơn. 20 yêu cầu hợp lệ, mỗi yêu cầu một vé, tranh 10 vé cuối chỉ giữ được 10 vé khi không có hủy hoặc hết hạn. |
| R06 | 16–18 | QR theo đơn và thông tin sao chép khớp tài khoản, số tiền, nội dung. Chỉ thông báo đã xác thực, đúng tài khoản, chiều tiền vào, mã, tiền và thời điểm mới được tự xác nhận. Không phụ thuộc trình duyệt. |
| R07 | 18–20 | Tiền đúng hạn báo chậm sau khi trả kho phải thử giữ lại đủ. Không đủ kho, sai mã, sai tiền, chuyển thêm hoặc quá hạn phải đối soát. Thông báo lặp của cùng giao dịch không tăng doanh thu. ADMIN chỉ duyệt khi đủ tiền và kho, ghi lý do, người, thời điểm và kết quả. |
| R08 | 21–25 | Đơn 3 vé nhận đúng 3 QR khác nhau. Thử lại vẫn là 3 vé cũ. Hỗ trợ tải từng vé PNG/PDF, thư liên kết xem vé và gửi lại. Lỗi thư không làm mất vé. |
| R09 | 24–30 | Có tìm kiếm, bộ lọc và chi tiết vận hành. Sự kiện hỗ trợ nháp, sắp bán, đang bán, hết vé, đóng bán, hoàn tất, hủy. Không giảm kho dưới lượng đang giữ cộng đã phát. Thay đổi quan trọng cần xác nhận, lý do, thư thông báo và giữ nguyên lịch sử. |
| R10 | 31–33 | Doanh thu chỉ từ đơn thanh toán thành công, mỗi đơn một lần. Bộ lọc dashboard và CSV trả cùng tập dữ liệu. Tách khoản chưa khớp và dữ liệu demo. Nạp lại mẫu giữ nguyên dữ liệu thật. |
| R11 | 1–2, 10–18, 26–30 | Bốn mẫu desktop đã duyệt gồm trang chủ, chi tiết, thanh toán, dashboard. Nền sáng, ảnh sự kiện nổi bật. Component chung theo Tailwind CSS và shadcn/ui, có thể dùng Radix bên dưới. Mobile có nút đặt cố định và bảng chọn từ dưới lên. Hỗ trợ bàn phím, focus, giảm chuyển động, trạng thái tải/rỗng/lỗi, tiếng Việt và metadata chia sẻ. ADMIN xem trước và xác nhận lưu tên, logo/favicon tải lên, màu chủ đạo, liên hệ, mạng xã hội và chính sách văn bản thuần; áp dụng khi tải lại, lưu người sửa và thời điểm sửa. Thông tin liên hệ trống được ẩn; chính sách trống báo đang cập nhật. Banner lưu tập trung. |
| R12 | 34–36 | Dựng sạch từ mã nguồn gắn phiên bản và cấu hình mẫu. Có tài liệu API, HTTPS, nâng cấp, chuyển tài khoản dịch vụ và đối soát. Sao lưu DB, ảnh và cấu hình thương hiệu hằng ngày, giữ ít nhất 7 bản, thử phục hồi, mục tiêu mất tối đa khoảng 24 giờ dữ liệu. |
| R13 | 36 | Đo trên sự kiện 5.000 vé với 100 người đồng thời xem và đặt. Ghi môi trường, độ trễ, tỷ lệ lỗi và tính đúng của kho. Chưa chốt ngưỡng độ trễ. Chủ dự án xem bằng chứng để duyệt. |

## Testing Decisions — Nghiệm thu

- Sprint 6–11 chỉ kiểm thử API và tích hợp. Ưu tiên gọi HTTP qua Gateway, dùng PostgreSQL riêng và dữ liệu thử. Kiểm tra trạng thái, quyền, tồn, thư, vé và báo cáo quan sát được. Không phụ thuộc thứ tự gọi hàm nội bộ.
- Kế thừa MockMvc, kiểm thử JWT, tài khoản với PostgreSQL, SMTP GreenMail và kiểm thử quyền đặt vé. Bổ sung tích hợp liên dịch vụ thật cho kho và giả lập thông báo thanh toán tại đầu vào HTTP. Build và lint kiểm tra mã giao diện, chưa chứng minh hành trình người dùng.
- Sprint 12 mới kiểm thử trình duyệt desktop/mobile, Google tương tác và một giao dịch thật giá nhỏ do chủ tài khoản chọn. Kiểm thử tải, sai tiền, lặp và tranh vé luôn dùng dữ liệu thử. Ghi bằng chứng kèm phiên bản và môi trường.

## Out of Scope — Ngoài phạm vi 22/12

Không tích hợp hoặc nghiệm thu quét QR tại cửa, không có báo cáo lượt vào cửa, hoàn tiền sau phát vé, voucher, sơ đồ chọn ghế hay mô hình nhiều ban tổ chức độc lập. Không triển khai đồng thời nhiều cổng thanh toán. Việc ghi nhận xử lý bên ngoài không tự chuyển tiền.

## Further Notes — Ràng buộc và quyết định còn mở

- Ưu tiên chi phí dịch vụ 0 đồng, SePay Free và tài khoản cá nhân VPBank của chủ dự án. Cần xác minh điều kiện, hạn mức và khả năng kết nối thực tế. Có thể đề xuất đổi ngân hàng hoặc dịch vụ nếu có phí. Chưa cam kết miễn phí hay chọn nhà cung cấp thay thế.
- Hiện làm việc ở localhost. HTTPS công khai, SMTP thật, lưu ảnh, Google OAuth và tài khoản nhận tiền cần được kiểm tra trước nghiệm thu. Không đưa thông tin đăng nhập hoặc tài khoản ngân hàng vào tài liệu công khai.
- Dữ liệu cũ không bắt buộc chuyển sang bản demo. Việc làm mới chỉ áp dụng tập mẫu đã đánh dấu. Bảo toàn giao dịch thật và dành sự kiện riêng cho nghiệm thu.
- Email Google trùng tài khoản khác yêu cầu đăng nhập cũ, không tự liên kết. Cần chốt quy ước đúng tại giây hết hạn và nguồn thời gian giao dịch ở 8.3, định dạng QR tương thích bên ngoài khi có yêu cầu tích hợp.
