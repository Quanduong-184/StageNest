# Cinema Seat Map — Sơ đồ phòng chiếu rạp phim tương tác

Bài thi giữa kỳ học phần **Phát triển phần mềm cho thiết bị di động** — chủ đề *Interactive Spatial Map*, **đề tài 2: Sơ đồ phòng chiếu rạp phim**.

> **Video minh họa:** _(dán đường dẫn video 1–5 phút vào đây)_
> **Repository:** _(dán đường dẫn GitHub vào đây)_

---

## 1. Mô tả đề tài

Ứng dụng Android hiển thị sơ đồ một phòng chiếu (Phòng chiếu 03, suất 19:30) được **tự vẽ trên một Canvas duy nhất**. Người dùng có thể kéo, phóng to/thu nhỏ, chạm vào ghế để chọn/bỏ chọn hoặc xem thông tin, lọc/tìm ghế và đặt vé mô phỏng.

| Thành phần | Nội dung |
|---|---|
| Số đối tượng | **198 ghế** trên một Canvas (trong khoảng 150–250 của thang điểm) |
| Phân khu | Ghế thường (hàng A–E, 90 ghế) · Ghế VIP (hàng F–J, 90 ghế) · Ghế đôi Sweetbox (hàng K–L, 18 ghế) |
| Bố cục | Màn hình cong + vùng sáng chiếu, 3 dãy ghế (trái 4 · giữa 10 · phải 4) cách nhau bởi **2 lối đi dọc**, **lối đi ngang phía sau**, **EXIT** và 2 **LỐI VÀO**, nhãn hàng (A–L) ở hai bên, nhãn khu kèm giá vé |
| Trạng thái ghế | **Trống** (màu theo loại ghế) · **Đang chọn** (xanh lá + viền trắng + dấu ✓) · **Đã đặt** (xám đậm + dấu ✕) · **Bị khóa/bảo trì** (gần trong suốt + viền đứt + ổ khóa) |
| Trạng thái phụ | **Đang xem** (vòng xanh dương, nhấp nháy khi định vị) · **Ngoài bộ lọc** (làm mờ) |
| Dữ liệu | Mock data sinh tất định (seed cố định), không cần API/CSDL |

Các trạng thái được phân biệt bằng **màu + hình dạng + biểu tượng + độ trong suốt**, nên vẫn đọc được với người khó phân biệt màu.

### Chức năng

- **Pan** một ngón (có quán tính/fling) với giới hạn biên; **Pinch-to-Zoom** quanh tâm hai ngón, giới hạn tỷ lệ 0.8×–6× so với mức "vừa màn hình"; nút **+ / −**.
- **Tap/hit-testing** chính xác sau mọi phép pan/zoom, có dung sai khi chạm sát mép ghế.
- **Chọn/bỏ chọn** ghế trống (tối đa 8 ghế/lần đặt); chạm ghế đã đặt/bị khóa chỉ hiện thông tin + Snackbar giải thích.
- **Bảng chú thích** (nút ⓘ) giải thích đủ 10 ký hiệu, vẽ bằng **cùng một lớp vẽ** với bản đồ nên luôn khớp.
- **Bộ lọc** theo loại ghế (Tất cả/Thường/VIP/Ghế đôi) + "Chỉ ghế trống" + **tìm kiếm** theo mã (`E7`), hàng (`F`) hoặc số ghế (`12`). Thanh trạng thái hiển thị điều kiện đang áp dụng, số ghế khớp, nút **Xóa lọc**; không có kết quả → thông báo rõ ràng trên thanh lọc và giữa bản đồ.
- **Reset View** có animation; chỉ đặt lại góc nhìn, **không** xóa bộ lọc hay ghế đang chọn.
- **Expandable Bottom Sheet**: thu gọn (ghế đang xem + số ghế đã chọn + tổng tiền + nút Đặt vé), mở rộng (chi tiết ghế, nút Chọn/Bỏ chọn, Định vị, danh sách ghế đã chọn có nút ✕, tổng cộng). Nội dung cuộn được và không bao giờ che hết bản đồ.
- **Đặt vé (mô phỏng)**: ghế đã chọn chuyển sang "Đã đặt".
- **Xoay màn hình**: giữ nguyên ghế đã chọn, ghế đang xem, bộ lọc, chú thích, **cả vị trí và mức zoom của camera**. Bố cục dọc/ngang đều dùng được.

## 2. Hướng dẫn chạy

**Yêu cầu:** Android Studio (bản có AGP 9.x), JDK 17+ (dùng JBR đi kèm Android Studio), Android SDK 36. Thiết bị/emulator Android 8.0 (API 26) trở lên.

```bash
# Mở thư mục dự án bằng Android Studio → Sync Gradle → Run 'app'
# hoặc dòng lệnh:
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
./gradlew installDebug           # cài lên thiết bị/emulator đang kết nối
./gradlew testDebugUnitTest      # chạy 32 unit test
```

APK debug: `app/build/outputs/apk/debug/app-debug.apk`.

Trên emulator có thể pinch-zoom bằng cách giữ **Ctrl** và kéo chuột.

## 3. Kiến trúc mã nguồn

```
app/src/main/java/com/cntn/cinemaseatmap/
├── MainActivity.kt                  # Nối View ↔ ViewModel, render UI state
├── data/                            # TẦNG DỮ LIỆU (thuần Kotlin, không phụ thuộc Android)
│   ├── model/WorldRect.kt           #   hình chữ nhật trong tọa độ world
│   ├── model/Seat.kt                #   Seat, SeatType (giá), SeatStatus, SeatBlock
│   ├── model/CinemaHall.kt          #   toàn bộ sơ đồ: ghế, khu, lối đi, nhãn, màn hình
│   ├── MockCinemaHallFactory.kt     #   sinh 198 ghế + bố cục (seed cố định)
│   └── CinemaRepository.kt          #   nguồn dữ liệu duy nhất (tạo 1 lần/process)
├── state/                           # TẦNG TRẠNG THÁI (thuần Kotlin, unit test được)
│   ├── SeatMapState.kt              #   trạng thái người dùng (immutable) + enum hiển thị
│   ├── SeatFilter.kt                #   điều kiện lọc/tìm kiếm
│   └── SeatBookingEngine.kt         #   mọi quy tắc chuyển trạng thái (chọn, bỏ, lọc, đặt)
└── ui/
    ├── CinemaViewModel.kt           # giữ SeatMapState, lưu SavedStateHandle, phát UiState
    ├── CinemaUiState.kt             # dữ liệu dẫn xuất cho Canvas + bộ lọc + Bottom Sheet
    ├── Labels.kt                    # enum → chuỗi hiển thị, định dạng tiền
    ├── map/                         # TẦNG VẼ
    │   ├── SeatMapView.kt           #   Custom View duy nhất: gesture, camera, onDraw
    │   ├── SeatMapRenderer.kt       #   vẽ sơ đồ trong tọa độ world (Paint/Path dùng lại)
    │   ├── SeatGlyphPainter.kt      #   vẽ 1 ghế theo trạng thái (dùng chung cho chú thích)
    │   ├── SeatRenderSnapshot.kt    #   mảng trạng thái hiển thị đã tính sẵn
    │   ├── Viewport.kt              #   camera + công thức Screen ↔ World (thuần Kotlin)
    │   └── SeatHitTester.kt         #   hit-testing bằng lưới bucket (thuần Kotlin)
    ├── legend/LegendSwatchView.kt   # mẫu ký hiệu trong bảng chú thích / danh sách
    └── sheet/SelectedSeatAdapter.kt # danh sách ghế đã chọn (ListAdapter + DiffUtil)
```

**Luồng dữ liệu một chiều (UDF):**

```
 Chạm Canvas / bấm Bottom Sheet / đổi bộ lọc
        │  (intent)
        ▼
 CinemaViewModel ──► SeatBookingEngine (quy tắc thuần) ──► SeatMapState mới
        │                                                   │ lưu SavedStateHandle
        ▼                                                   ▼
 StateFlow<CinemaUiState> ──► MainActivity.render() ──► SeatMapView.render(snapshot)
                                                    ├─► thanh lọc / chú thích
                                                    └─► Bottom Sheet + RecyclerView
```

`SeatMapView` **không lưu trạng thái ghế**: nó chỉ nhận snapshot để vẽ và báo sự kiện chạm qua `Listener`. Vì Canvas, bộ lọc và Bottom Sheet cùng render từ **một** `CinemaUiState`, chúng không thể lệch nhau (đồng bộ hai chiều).

## 4. Cách tổ chức dữ liệu

- **Dữ liệu tĩnh** (`CinemaHall`): danh sách `Seat` (id `"E7"`, hàng, số, loại, trạng thái gốc, dãy, khu, `bounds` trong tọa độ world), các `Zone`, lối đi, lối ra/vào, nhãn. Bất biến, tạo một lần trong `CinemaRepository` và dùng chung.
- **Trạng thái người dùng** (`SeatMapState`, bất biến):
  - `selectedIds: List<String>`: ghế đang chọn theo thứ tự chọn, không trùng lặp;
  - `focusedId`: ghế đang xem chi tiết (có thể là ghế đã đặt/bị khóa);
  - `filter: SeatFilter`; `userBookedIds`: ghế đặt trong phiên; `legendVisible`.
- **"Đang chọn" không phải là dữ liệu của ghế**: trạng thái hiển thị được tính `displayState = BOOKED/LOCKED` theo dữ liệu, ngược lại `SELECTED` nếu id có trong `selectedIds`, còn lại `AVAILABLE`. Do đó **bỏ chọn tự trả ghế về đúng trạng thái trước** và không chạm vào ghế khác.
- **Snapshot vẽ** (`SeatRenderSnapshot`): `Array<SeatDisplayState>`, `BooleanArray dimmed`, `focusedIndex`, đánh chỉ số theo `hall.seats` → `onDraw` không phải tra cứu Map/Set.

## 5. Công thức chuyển đổi tọa độ

Camera gồm tỷ lệ `s` và độ dịch `(tx, ty)` (`Viewport.kt`):

```
Screen = World · s + t                 World = (Screen − t) / s
sx = wx · s + tx                       wx = (sx − tx) / s
sy = wy · s + ty                       wy = (sy − ty) / s
```

Canvas được vẽ với **đúng phép biến đổi đó** (`canvas.translate(tx, ty); canvas.scale(s, s)`), nên vẽ và hit-testing luôn khớp nhau.

**Zoom quanh tâm hai ngón** `(fx, fy)` — giữ nguyên điểm world nằm dưới ngón tay:

```
s' = clamp(s · factor, minScale, maxScale)
tx' = fx − (fx − tx) · (s' / s)
ty' = fy − (fy − ty) · (s' / s)
```

Khi di chuyển hai ngón cùng lúc, độ dịch của tâm cũng được cộng vào (pan bằng hai ngón).

**Giới hạn tỷ lệ:** `fit` = tỷ lệ để cả sơ đồ vừa vùng hiển thị (trừ phần Bottom Sheet thu gọn); `minScale = 0.8·fit`, `maxScale = 6·fit`.

**Giới hạn pan** (liên tục theo `s`, không giật khi zoom): trên mỗi trục, phải luôn thấy ít nhất

```
minVisible = min(viewSize − padding, contentSize · s · 0.5)
→ contentStart · s + t ≤ viewSize − minVisible
→ contentEnd   · s + t ≥ minVisible
```

Khi phóng to, quy tắc thành "mép sơ đồ không vào trong quá `padding`"; khi thu nhỏ, luôn thấy ít nhất một nửa sơ đồ → không thể kéo sơ đồ ra khỏi màn hình.

**Giữ camera khi xoay:** lưu điểm world ở tâm vùng nhìn + `zoom / fit`; sau khi xoay tính lại `fit` mới rồi đặt lại camera quanh đúng điểm đó.

## 6. Phương pháp hit-testing

1. Đổi điểm chạm sang world: `wx = (sx − tx)/s`, `wy = (sy − ty)/s` với camera **hiện tại**.
2. Dung sai ngón tay 10dp được đổi sang đơn vị world: `tol = min(10dp / s, 10)` (giới hạn 10 vì khe giữa hai ghế chỉ 6 đơn vị).
3. `SeatHitTester` chia ghế vào **lưới bucket** 80×80 (dựng một lần) và chỉ xét các bucket quanh điểm chạm:
   - ghế **chứa** điểm chạm → trúng ngay;
   - nếu không, chọn ghế **gần nhất** có khoảng cách tới hình chữ nhật ≤ `tol` (chạm sát mép/khe giữa ghế);
   - còn lại → chạm vào vùng trống (lối đi, nhãn) → bỏ "đang xem".
4. Tap được nhận ở `onSingleTapUp` (không chờ double-tap) và bị bỏ qua nếu cử chỉ có pinch, nên không chọn nhầm khi zoom.

Đã kiểm chứng bằng unit test `SeatHitTesterTest.hitTestIsCorrectAfterPanAndZoom` (zoom 3.2× + pan rồi chạm sát góc ghế H12) và chạy thử trên emulator (chạm khe sát mép ghế G10 sau khi zoom/pan → chọn đúng G10).

## 7. Quản lý trạng thái

- **Một nguồn sự thật:** `SeatMapState` trong `CinemaViewModel`; mọi thay đổi đi qua `commit()` → lưu `SavedStateHandle` → phát `CinemaUiState` mới.
- **Quy tắc nhất quán với bộ lọc:**
  - ghế không khớp bộ lọc bị **làm mờ** (không ẩn) để vẫn thấy cấu trúc phòng;
  - **không chọn mới** ghế đang bị lọc ra (Snackbar giải thích), nhưng **ghế đã chọn vẫn được giữ**, vẫn bỏ chọn được trên Canvas hoặc Bottom Sheet, và được gắn nhãn "Ngoài bộ lọc" trong danh sách;
  - ghế đã chọn bị lọc ra vẫn mờ nhẹ hơn ghế thường (50% so với 16%) để người dùng nhận ra.
- **Xoay màn hình:** Activity được tạo lại; ViewModel sống sót nên trạng thái giữ nguyên; `SavedStateHandle` còn giữ được cả khi hệ thống kill process; camera lưu ở `SeatMapView.onSaveInstanceState`; trạng thái mở/thu Bottom Sheet do `BottomSheetBehavior` tự lưu. Danh sách luôn dựng lại từ state nên không có mục trùng hoặc lỗi thời.
- **Dọc/ngang:** chế độ ngang gộp tiêu đề + bộ lọc thành một hàng (`values-land/integers.xml`), Bottom Sheet giới hạn bề rộng 560dp và căn giữa; chế độ dọc giới hạn chiều cao sheet để còn thấy ≥ 35% bản đồ.

## 8. Tối ưu hiệu năng

- **Một Custom View duy nhất** vẽ cả 198 ghế; không tạo View/Button cho từng ghế.
- **Không cấp phát trong `onDraw()`**: mọi `Paint`, `Path`, `RectF`, `DashPathEffect`, `LinearGradient` được tạo trong constructor hoặc `setHall()`; hình học `WorldRect → RectF`, nhãn số ghế, baseline chữ được tính sẵn một lần.
- **Culling:** chỉ vẽ ghế giao với vùng world đang hiển thị (`RectF.intersects`, không cấp phát).
- **Level of detail:** số ghế chỉ vẽ khi một ghế ≥ 20dp trên màn hình.
- **Chỉ vẽ lại khi cần:** `render()` chỉ `invalidate()` khi snapshot là đối tượng mới; pan/zoom/animation mới gọi vẽ lại; trạng thái hiển thị tính sẵn ngoài `onDraw`.
- Hit-testing dùng lưới bucket thay vì duyệt toàn bộ; danh sách dùng `ListAdapter` + `DiffUtil`.
- Animation camera dùng `ValueAnimator` (scale nội suy hình học, tâm nội suy tuyến tính, điểm đích được kẹp biên trước nên không giật ở cuối); fling dùng `OverScroller`.
- Root layout không vẽ nền trùng với window background (tránh overdraw).

## 9. Kiểm thử

32 unit test JVM (`./gradlew testDebugUnitTest`):

| Lớp test | Nội dung |
|---|---|
| `MockCinemaHallFactoryTest` | 198 ghế (150–250), id duy nhất, không chồng lấn, không nằm trên lối đi, đủ loại/trạng thái, sinh tất định |
| `SeatFilterTest` | tìm theo hàng/mã/số, truy vấn sai, kết hợp điều kiện |
| `SeatBookingEngineTest` | chọn → bỏ chọn trả đúng trạng thái, không ảnh hưởng ghế khác, chặn ghế đã đặt/khóa/bị lọc, giữ lựa chọn khi đổi bộ lọc, không trùng + giới hạn 8 ghế, đặt vé |
| `ViewportTest` | round-trip tọa độ, fit, zoom giữ tâm ngón tay, giới hạn zoom, giới hạn pan |
| `SeatHitTesterTest` | tâm/góc mọi ghế, dung sai sát mép, khe giữa ghế, lối đi, **hit-test sau pan + zoom** |

Ngoài ra đã chạy thử trên emulator (API 37, 1080×2400, 420 dpi): chọn/bỏ chọn, zoom + pan + chạm sát mép, bộ lọc, tìm kiếm không có kết quả, mở rộng sheet, xóa/định vị từ sheet, đặt vé, chú thích, Reset View, xoay dọc ↔ ngang.

## 10. Kịch bản video minh họa (gợi ý, 2–4 phút)

1. Mở app, giới thiệu sơ đồ: màn hình, 3 khu, lối đi, nhãn, mở **chú thích**.
2. **Pan** một ngón (kéo mạnh về một phía để thấy giới hạn biên), **pinch-zoom** quanh một ghế ở góc.
3. Sau khi zoom/pan: **chạm chọn** vài ghế, chạm lại để **bỏ chọn**, chạm ghế đã đặt/bị khóa.
4. **Bộ lọc** VIP + "Chỉ ghế trống" → ghế đã chọn bên ngoài vẫn giữ; tìm `E7`, `F`, `Z9` (không có kết quả) → **Xóa lọc**.
5. Kéo **Bottom Sheet** lên: chi tiết ghế, danh sách; bấm ✕ một ghế (Canvas cập nhật), bấm một mục để **định vị**.
6. **Reset View** → bộ lọc/ghế chọn vẫn giữ.
7. **Xoay màn hình** dọc ↔ ngang → mọi trạng thái giữ nguyên.
8. **Đặt vé** → ghế chuyển sang "Đã đặt".

---

## 11. Nhật ký sử dụng AI Agent

**AI Agent sử dụng:** Claude Code (mô hình Claude Opus 5.5 của Anthropic), chạy trong VS Code.

### 11.1. Nhiệm vụ giao cho Agent

| # | Nhiệm vụ | Phần mã được sinh/chỉnh sửa |
|---|---|---|
| 1 | Đọc đề thi (PDF), phân tích yêu cầu và thang điểm, đề xuất kiến trúc tách Data / State / Render | Cấu trúc thư mục, mục 3 README |
| 2 | Khởi tạo project Gradle (AGP 9, Kotlin, View + Material 3) | `build.gradle.kts`, `libs.versions.toml`, manifest, theme |
| 3 | Sinh dữ liệu giả lập phòng chiếu 198 ghế | `MockCinemaHallFactory`, model |
| 4 | Viết logic trạng thái thuần và bộ lọc | `SeatBookingEngine`, `SeatFilter`, `SeatMapState` |
| 5 | Viết camera/chuyển đổi tọa độ, hit-testing | `Viewport`, `SeatHitTester` |
| 6 | Viết Custom View, renderer, gesture, animation | `SeatMapView`, `SeatMapRenderer`, `SeatGlyphPainter` |
| 7 | ViewModel + SavedStateHandle, Activity, layout, Bottom Sheet, chú thích | `CinemaViewModel`, `MainActivity`, `res/` |
| 8 | Viết unit test, chạy build/test/lint, chạy trên emulator và chụp màn hình kiểm tra | `app/src/test/...` |
| 9 | Viết README | `README.md` |

### 11.2. Lỗi / hạn chế trong kết quả của Agent và cách đã xử lý

1. **Pinch-zoom bị trôi khỏi tâm ngón tay.** Phiên bản đầu của `Viewport.clampTranslation()` buộc sơ đồ nằm trọn trong màn hình khi sơ đồ nhỏ hơn khung nhìn → khi zoom gần mép, điểm dưới ngón tay bị đẩy đi. Phát hiện nhờ unit test `zoomKeepsWorldPointUnderFingersFixed` thất bại. Sửa bằng công thức giới hạn liên tục `minVisible = min(view − padding, content·s·0.5)` và thêm test `zoomedOutMapKeepsAtLeastHalfVisible`.
2. **Lỗi biên dịch Kotlin:** dùng tham số constructor `context` bên trong hàm thành viên của `SeatGlyphPainter`/`SeatMapRenderer`. Sửa thành `private val context`.
3. **Bottom Sheet che toàn bộ bản đồ ở chế độ ngang** (giới hạn 60% chiều cao không đủ vì thanh tiêu đề + bộ lọc đã chiếm phần trên). Phát hiện khi chụp màn hình emulator sau khi xoay. Sửa: chế độ ngang giới hạn bề rộng sheet 560dp và gộp tiêu đề + bộ lọc thành một hàng; chế độ dọc giới hạn chiều cao để còn ≥ 35% bản đồ.
4. **Ký hiệu "Lối đi" trong chú thích gần như không thấy** (màu lối đi trùng nền thẻ). Thêm viền cho mẫu ký hiệu.
5. **Lint:** cảnh báo overdraw ở root layout → bỏ nền trùng với window background. Các cảnh báo còn lại (phiên bản thư viện mới hơn, gợi ý dùng hàm KTX) không ảnh hưởng chức năng.
6. **Hạn chế còn lại:** chưa có hỗ trợ TalkBack cho từng ghế (cần `ExploreByTouchHelper`); dữ liệu chỉ một suất chiếu; trạng thái đặt vé chỉ tồn tại trong phiên (không có CSDL — đúng phạm vi đề).

### 11.3. Sinh viên kiểm tra và điều chỉnh

> _Phần này sinh viên tự ghi: đã đọc hiểu những phần nào, đã thử lại những kịch bản nào trên máy thật/emulator, đã chỉnh sửa gì so với mã do Agent sinh ra và lý do._

- [ ] Đã đọc và giải thích được `Viewport` (công thức tọa độ, zoom quanh tiêu điểm, giới hạn pan).
- [ ] Đã đọc và giải thích được `SeatHitTester` và luồng `SeatMapView.handleTap`.
- [ ] Đã đọc luồng `MainActivity → CinemaViewModel → SeatBookingEngine → render`.
- [ ] Đã tự chạy `./gradlew testDebugUnitTest` và thử pinch-zoom trên thiết bị thật.
- Ghi chú điều chỉnh của sinh viên: …
