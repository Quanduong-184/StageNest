# Kết quả kiểm thử StageNest

Ngày kiểm tra: **28/11/2026**, giờ Việt Nam. Thực hiện bởi **Codex (OpenAI)** trên mã nguồn và Samsung Galaxy A30.

## 1. Thông tin project

```text
Đề tài 1: StageNest - Sơ đồ chỗ ngồi Concert/Sân vận động
Repository: https://github.com/Quanduong-184/StageNest
Video demo: https://github.com/Quanduong-184/StageNest/raw/refs/heads/main/demo/video_demo.mp4
README: https://github.com/Quanduong-184/StageNest/blob/main/README.md
```

Repo ở chế độ **Public**. Các đường dẫn repo, README và video truy cập được khi không đăng nhập.

## 2. Môi trường và lệnh kiểm tra

| Thành phần | Môi trường |
|---|---|
| Thiết bị thực | Samsung Galaxy A30, model SM-A305F |
| Hệ điều hành | Android 11, API 30 |
| Màn hình | 1080 × 2340, density 420 dpi |
| Ứng dụng | `com.cntn.concertseatmap`, bản debug 1.0 |
| Build | Gradle Wrapper của project, Android SDK 36, Gradle daemon JDK 25 |

Bộ lựa chọn kiểm tra gồm `SVIPB-E-5`, `SVIPB-E-6`, `FZA-I-3`, `FZA-I-4`, tổng cộng **4 vé**, **13.000.000 đ**.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain
```

Kết quả: **BUILD SUCCESSFUL**, **41 test / 6 lớp test, 0 lỗi, 0 thất bại, 0 bỏ qua**. Unit test còn được chạy lại với `--rerun-tasks` để kiểm tra thực thi thay vì chỉ dựa vào kết quả cache. Sau khi sửa giao diện, đã chạy lại build/test/lint.

Lint có **23 cảnh báo, không có lỗi**: phiên bản SDK/thư viện, cấu trúc layout, biểu tượng launcher đơn sắc, KTX và khả năng tiếp cận Canvas. Phạm vi kiểm tra hiệu năng gồm thao tác trên Samsung và cấu trúc đường vẽ; chưa đo FPS định lượng.

## 3. Đối chiếu yêu cầu và kết quả

| Yêu cầu | Cách kiểm tra | Kết quả |
|---|---|---|
| Một Canvas, tách dữ liệu khỏi lớp vẽ | Đọc `SeatMapView.onDraw`, `Venue`, `SeatMapState`; mở hai cấp bản đồ | Cùng một `SeatMapView` vẽ tổng quan hoặc khu đang mở; không tạo một View cho từng ghế |
| Quy mô đối tượng | `everySeatPlanHas150To250Positions` kiểm tra cả 13 khu | Mỗi khu 168–234 vị trí; SVIP B 185 ghế, FANZONE A 192 vị trí đứng |
| Ít nhất 3 trạng thái | Quan sát Canvas, mở chú thích và thử chạm | Có còn trống, đang chọn, đã bán, bị khóa; dùng màu, hình, viền và biểu tượng |
| Pan và giới hạn biên | Thử kéo bản đồ trên Samsung; `ViewportTest` kiểm tra giới hạn | Bản đồ di chuyển; công thức kẹp biên có kiểm thử tự động |
| Pinch-to-Zoom | Gửi chuỗi `MotionEvent` gồm hai pointer kiểu ngón tay qua Android InputManager | Canvas thay đổi tỷ lệ theo cử chỉ; không thay bằng việc bấm nút `+`/`−` |
| Hit-testing sau biến đổi | Thử chọn/bỏ chọn `SVIPB-E-6` sau pinch; unit test kết hợp pan và zoom, hình dạng và dung sai biên | Số vé đổi 4 → 3 → 4, tổng tiền đổi 13 → 9 → 13 triệu đồng; hit-testing kết hợp có unit test |
| Ghế không khả dụng | Chạm `SVIPB-C-2` đã bán và `SVIPB-G-8` bị khóa | Hiện đúng trạng thái; số vé vẫn là 4, tổng tiền không đổi |
| Lọc/tìm kiếm và không có kết quả | Lọc VIP; tìm `ZZZNOTFOUND`; xóa điều kiện | Hiện bộ lọc, thông báo rỗng; giữ lựa chọn; xóa lọc trả đầy đủ dữ liệu |
| Reset View | Thay đổi camera rồi reset khi đang lọc VIP | Camera về góc mặc định; không xóa lựa chọn hoặc bộ lọc |
| Bottom Sheet | Mở/thu, cuộn danh sách, định vị và xóa từng vé | Thông tin và tổng tiền cập nhật; Canvas và Sheet dùng cùng state |
| Xoay dọc/ngang | Xoay khi có 4 vé và bộ lọc VIP | Giữ khu, lựa chọn và tổng tiền; cụm nút bản đồ được sửa để hiển thị đầy đủ ở chế độ ngang |
| Hiệu năng | Đọc đường vẽ và chạy các thao tác trên máy thật | Tái sử dụng đối tượng đồ họa, cache hình học/hit-test, culling ở cấp khu; không có phép đo FPS định lượng |
| README và nhật ký AI | Đối chiếu các mục tài liệu với yêu cầu 5.4–5.5 của đề | Có mô tả, cách chạy, kiến trúc, dữ liệu, tọa độ, hit-testing, state, hiệu năng, video và nhật ký AI |
| Git và nội dung repo | Xem lịch sử và các đường dẫn được Git theo dõi | Có commit theo nội dung, giữ lịch sử gốc; không đưa local.properties, cache, APK hay build output lên repo |
| Video | Kiểm tra thời lượng và các phân đoạn trong video | 143,73 giây; xem [mốc nội dung](../demo/README.md) |

Canvas cấp khu có **168–234 vị trí**, nằm trong khoảng 150–250 của bảng chấm điểm. Canvas tổng quan hiển thị **13 khu** để điều hướng. Toàn bộ dữ liệu sân gồm **2.551 vị trí**.

## 4. Các lỗi phát hiện và xử lý trong lần rà soát

1. **Reset View bị cắt khi xoay ngang và đang lọc:** cột 3 nút cao hơn vùng bản đồ còn trống. Tài nguyên chế độ ngang đã bố trí ba nút cùng một hàng; cấu hình dọc giữ dạng cột.
2. **Ô tìm kiếm chưa đóng khi xóa lọc:** `clearFilters()` đã cập nhật `searchOpen` trước khi phát state, đồng bộ trạng thái ô tìm kiếm với bộ lọc.

TalkBack chưa hỗ trợ từng vị trí trên Canvas. Đặt vé sử dụng dữ liệu mô phỏng trong phiên, không có API thanh toán hoặc cơ sở dữ liệu.

## 5. Ảnh kiểm tra trên Samsung

Ảnh chụp trên Samsung Galaxy A30, đã cắt thanh trạng thái và thanh điều hướng hệ thống.

- [Dọc: 4 vé, bộ lọc VIP và khu SVIP B](verification/samsung-portrait.png).
- [Ngang sau bản sửa: ba nút bản đồ hiển thị đầy đủ; 4 vé và bộ lọc được giữ](verification/samsung-landscape.png).
- [Tìm kiếm không có kết quả, vẫn giữ 4 vé và tổng tiền](verification/samsung-empty-search.png).
- [Danh sách 4 vé trong Bottom Sheet, có thể cuộn và xóa từng vé](verification/samsung-selected-list.png).

Video minh họa được ghi trước lần sửa bố trí nút ngang; ảnh và kết quả kiểm tra trong tài liệu này thể hiện bản sửa hiện tại.
