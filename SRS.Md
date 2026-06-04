[ Sáng tạo ] Xây dựng hệ thống uỷ quyền và thu hồi phiên làm việc


BÀI TẬP SÁNG TẠO - XÂY DỰNG HỆ THỐNG ỦY QUYỀN VÀ THU HỒI PHIÊN LÀM VIỆC (TOKEN-BASED AUTHENTICATION)
Mục tiêu học tập: Ứng dụng trọn vẹn kiến thức cấu hình Access Token, Refresh Token và Revoke Token trong Spring Security để giải quyết bài toán bảo mật thực tế.



1. Bối cảnh & Nghiệp vụ
   Bạn là một Backend Developer tại công ty công nghệ RikkeiSoft. Công ty đang xây dựng một hệ thống Quản lý Nhân sự (HR Portal) nội bộ. Để đảm bảo an toàn thông tin, hệ thống yêu cầu nhân viên phải đăng nhập để truy cập dữ liệu lương và hợp đồng. Tuy nhiên, thay vì dùng Session Cookie truyền thống gây tốn bộ nhớ server, Giám đốc Công nghệ (CTO) yêu cầu chuyển đổi hoàn toàn sang cơ chế Token-based Authentication.



2. Vấn đề hiện tại (Nỗi đau của khách hàng)
   Hệ thống cũ đang gặp hai vấn đề nghiêm trọng:

Trải nghiệm người dùng kém: Nhân viên phàn nàn vì liên tục bị văng khỏi hệ thống sau 15 phút không thao tác, buộc họ phải gõ lại tài khoản/mật khẩu nhiều lần trong ngày.
Rủi ro bảo mật: Khi một nhân viên nghỉ việc hoặc bị sa thải đột xuất, tài khoản của họ bị vô hiệu hóa trên hệ thống quản lý, nhưng phiên làm việc hiện tại của họ trên trình duyệt vẫn còn hiệu lực. Họ vẫn có thể tải xuống các tài liệu bảo mật.


3. Yêu cầu hệ thống (Đích đến - WHAT & WHY)
   Hệ thống mới của bạn phải giải quyết được 2 vấn đề trên thông qua cơ chế Token:

Trải nghiệm mượt mà nhưng an toàn: Sử dụng cặp Access Token (tuổi thọ rất ngắn, ví dụ: 5-15 phút) để truy cập tài nguyên, và Refresh Token (tuổi thọ dài, ví dụ: 7 ngày) để hệ thống tự động cấp lại Access Token mới mà không bắt nhân viên đăng nhập lại.
Cơ chế "Nút bấm hoảng loạn" (Panic Button): Cung cấp một tính năng/API cho phép Quản trị viên (Admin) hoặc chính nhân viên thao tác Thu hồi (Revoke) toàn bộ quyền truy cập ngay lập tức. Khi bị thu hồi, Refresh Token cũ sẽ trở nên vô dụng, cắt đứt hoàn toàn khả năng lấy Access Token mới.


4. Bẫy dữ liệu & Kịch bản ngoại lệ (Edge Cases)
   Hệ thống của bạn không được phép "crash" mà phải trả về mã lỗi HTTP và thông báo thân thiện trong các trường hợp sau:

Kịch bản 1: Client cố tình dùng một Access Token đã hết hạn để gọi API lấy dữ liệu nhân sự.
Kịch bản 2: Hacker lấy cắp được một Refresh Token, nhưng Token này đã bị Admin đưa vào danh sách đen (Revoked) trước đó. Hacker dùng nó để xin cấp Access Token mới.
Kịch bản 3: Client gửi một Token không đúng định dạng hoặc bị chỉnh sửa chữ ký.


5. Yêu cầu nộp bài
   Theo đúng nguyên tắc "Tư duy đi trước, Code bước theo sau", bạn cần nộp 2 phần:

Phần 1 - Thiết kế Kiến trúc (Bắt buộc):
Vẽ sơ đồ luồng dữ liệu (Data flow / Sequence Diagram) cho 3 kịch bản: (1) Đăng nhập cấp cặp Token, (2) Dùng Refresh Token đổi Access Token mới, và (3) Tiến trình Revoke Token.
Trình bày rõ chiến lược lưu trữ trạng thái "Revoke" của bạn (Lưu ở đâu? Làm sao để kiểm tra nhanh nhất?).
Phần 2 - Triển khai mã nguồn (Source Code):
Dự án Spring Boot hoàn chỉnh, có phân chia cấu trúc rõ ràng.
Cấu hình đầy đủ Spring Security xử lý chuỗi Filter cho Token.
Xử lý mượt mà toàn bộ các "Bẫy dữ liệu" đã nêu trên