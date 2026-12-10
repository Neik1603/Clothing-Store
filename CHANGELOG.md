# ClothingStore - bản cập nhật

## Lỗi đã sửa
- Trùng tài nguyên màu: xóa `res/values/Values Resource File.xml` (trùng `colors.xml`), khôi phục `black`/`white`.
- Thống kê: so sánh "kỳ trước" sai (hôm nay bị so với vài giờ cuối hôm qua). Nay so với hôm qua / 7 ngày trước / tháng trước / năm trước, cùng độ dài.
- Trang chủ: mốc "hôm nay" chỉ tính một lần, để app qua đêm là số liệu cũ. Nay tự tính lại.
- Thanh toán: chỉ bắt một loại lỗi, lỗi database làm app thoát. Nay bắt mọi lỗi và báo gọn.
- Thêm/sửa sản phẩm: bấm Lưu hai lần tạo trùng; thoát không lưu để lại file ảnh rác. Đã chặn và dọn.
- Mật khẩu: SHA-256 đơn giản -> PBKDF2 có muối riêng; tài khoản cũ tự nâng cấp khi đăng nhập.
- Khách hàng: chặn trùng số điện thoại, kiểm tra số hợp lệ.
- Trang chủ dùng chung hộp đăng xuất và tên hiển thị.
- `build.gradle.kts`: `buildFeatures` đặt đúng chỗ (trong `android { }`).
- Manifest: bàn phím không che ô nhập (Đăng nhập, Thêm/sửa sản phẩm).

## Chức năng mới
- Ảnh minh họa quần áo (7 kiểu) tự chọn theo loại/tên và tô theo màu sản phẩm.
- Nút "Thêm dữ liệu mẫu" khi kho trống (8 sản phẩm).
- Giảm giá (theo ₫ hoặc %) và hình thức thanh toán (Tiền mặt / Chuyển khoản / Thẻ); lợi nhuận đã trừ giảm giá.
- Lịch sử hóa đơn: lọc theo thời gian, tìm theo khách/mã, chi tiết, hủy hóa đơn hoàn kho.
- Form thêm/sửa sản phẩm mới: gợi ý loại/size/màu, xem trước ảnh minh họa, nút Bỏ ảnh.
- Khách hàng: nút Gọi điện.
- Database lên version 6 (có migration, không mất dữ liệu).

## Cập nhật lần 3
- Thanh điều hướng dưới có thêm tab **Trang chủ** (menu chính); Trang chủ là màn gốc nên nút Back luôn quay về menu chính. Đăng nhập xong vào thẳng Trang chủ.
- Trang chủ: chừa chỗ cho thanh trạng thái và camera đục lỗ (tiêu đề không còn bị đè).
- Khách hàng: giao diện mới dạng thẻ (ảnh đại diện chữ cái đầu, SĐT, địa chỉ, số đơn, tổng chi tiêu, nút gọi), thẻ tổng quan, lọc Tất cả / Đã mua / Chưa mua / Chi tiêu cao nhất, tìm không dấu. Hộp thoại thêm/sửa khách báo lỗi ngay tại ô nhập và không tự đóng khi nhập sai.
- Thêm sản phẩm: nút "Lưu và thêm sản phẩm khác" (giữ lại Loại để nhập liên tiếp) và nút "Tạo bản sao (size / màu khác)" khi đang sửa.
