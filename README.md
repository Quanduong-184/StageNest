# StageNest — Sơ đồ chỗ ngồi Concert / Sân vận động

Bài thi giữa kỳ học phần **Phát triển phần mềm cho thiết bị di động**, chủ đề *Interactive Spatial Map*, **đề tài 1: Sơ đồ chỗ ngồi Concert/Sân vận động**.

> **Video minh họa:** [Xem/tải video 2 phút 24 giây](https://github.com/Quanduong-184/StageNest/raw/refs/heads/main/demo/video_demo.mp4) · [Các mốc nội dung](demo/README.md)
> **Repository:** [Quanduong-184/StageNest](https://github.com/Quanduong-184/StageNest)
> **Kiểm tra trước khi nộp:** [Kết quả build, kiểm thử và kiểm tra trên Samsung](docs/kiem-tra-nop-bai.md)

---

## 1. Mô tả đề tài

Ứng dụng Android bán vé (mô phỏng) cho đêm nhạc **"Đêm nhạc Ánh Sao 2026"** tại **Sân vận động CNTN**. Toàn bộ sơ đồ được **tự vẽ trên một Canvas duy nhất** (`SeatMapView`). Canvas có 2 cấp hiển thị, giống các app bán vé concert thực tế:

| Cấp | Nội dung trên Canvas | Thao tác |
|---|---|---|
| **1. Toàn sân** | Sân vận động hình bầu dục 2 tầng: sân khấu (LED, runway, B-stage), sân đứng, khán đài, hành lang, cổng. **13 khu bán vé** tô màu theo hạng, mỗi khu ghi tên và "còn N", có huy hiệu số vé đang chọn; khu hết vé chuyển sang màu xám. | Chạm vào khu để mở sơ đồ chỗ của khu đó |
| **2. Sơ đồ khu** | Chỉ vẽ các vị trí của **một khu**, từ **168 đến 234 vị trí**: ghế ngồi xếp theo hàng cong ôm về phía sân khấu, có lối đi giữa; vị trí đứng xếp thành lưới đánh số; nhãn hàng A, B, C… ở hai bên; pill "SÂN KHẤU" chỉ hướng. | Chạm để chọn hoặc bỏ chọn vị trí, xem thông tin |

**Quy mô Canvas:** phần yêu cầu chức năng của đề ghi 50–250 đối tượng, còn bảng chấm điểm ghi 150–250. Ứng dụng dùng mốc 150–250 cho cấp ghế: mỗi khu có 168–234 vị trí, được kiểm tra bởi `everySeatPlanHas150To250Positions`. Tổng số vị trí toàn sân không phải số đối tượng cùng được vẽ: cấp ghế chỉ vẽ khu đang mở; cấp toàn sân gồm 13 khu để điều hướng. Khi kiểm tra bài, mở **SVIP B** để xem Canvas có **185 ghế**, hoặc **FANZONE A** để xem **192 vị trí đứng**.

**Phân khu theo đề (Standing / VIP / Standard) và 7 hạng giá:**

| Khu (đề) | Hạng vé | Giá | Khu trên sơ đồ | Số vị trí |
|---|---|---|---|---|
| Standing | Fanzone | 2.500.000 đ | FANZONE A, B (sát runway) | 192 × 2 |
| Standing | GA 1 | 1.800.000 đ | GA 1A, 1B | 196 × 2 |
| Standing | GA 2 | 1.200.000 đ | GA 2A, 2B | 168 × 2 |
| VIP | SVIP | 4.000.000 đ | SVIP A, B (2 bên gần sân khấu) | 185 × 2 |
| VIP | VIP | 2.200.000 đ | VIP A, B | 234 × 2 |
| Standard | CAT 1 | 900.000 đ | CAT 1 (đối diện sân khấu) | 205 |
| Standard | CAT 2 | 600.000 đ | CAT 2A, 2B (tầng 2) | 198 × 2 |

**4 trạng thái vị trí** được phân biệt bằng màu, hình, biểu tượng và độ trong suốt:

- **Còn trống:** tô màu của hạng vé. Ghế ngồi là chấm tròn, vị trí đứng là ô vuông bo góc.
- **Đang chọn:** nền trắng, dấu ✓ tối và vòng màu thương hiệu (cam đỏ).
- **Đã bán:** xám đậm, có dấu ✕ khi phóng to.
- **Bị khóa** (an ninh, máy quay, khu dành riêng): rỗng, viền nét đứt, biểu tượng ổ khóa.
- **Trạng thái phụ:** *Đang xem* (vòng cam, nhấp nháy khi định vị) và *Ngoài bộ lọc* (làm mờ).

### Chức năng

- **Pan** một ngón (có quán tính) với giới hạn biên; **pinch-to-zoom** quanh tâm hai ngón, giới hạn 0.8×–6× so với mức vừa màn hình; nút **+ / −**. Áp dụng cho cả 2 cấp.
- **Hit-testing** chính xác sau khi pan/zoom: đa giác cong của khu ở cấp 1; hình tròn/vuông của từng vị trí ở cấp 2, có dung sai khi chạm sát mép.
- **Chọn/bỏ chọn** tối đa 6 vé mỗi đơn, chọn được ở nhiều khu khác nhau. Chạm vị trí đã bán/bị khóa chỉ hiện thông tin kèm Snackbar giải thích.
- **Dải chú thích luôn hiển thị** (trạng thái + 7 hạng giá), đặt ngoài vùng bản đồ nên không che ghế. Nút ⓘ mở **chú thích đầy đủ** (trạng thái, hạng giá, sân khấu, cổng, hành lang, khu hết vé, khu không bán). Mẫu ký hiệu được vẽ bằng cùng lớp vẽ với bản đồ.
- **Bộ lọc** theo khu Standing / VIP / Standard và "Còn trống"; **tìm kiếm** theo tên khu (`SVIP`, `GA`, `CAT1`, `fanzone`), theo hàng (`VIPB-C`) hoặc mã vị trí (`SVIPB-C-12`, `FZA-B-7`).
  - Ở cấp toàn sân: khu không khớp bị làm mờ, khu khớp tìm kiếm được viền nổi bật.
  - Ở cấp khu: các vị trí không khớp bị làm mờ.
  - Thanh trạng thái lọc ghi rõ điều kiện, số vị trí khớp và có nút **Xóa lọc**. Nếu không có kết quả, thông báo hiện ở cả thanh lọc và giữa bản đồ.
- **Reset View** có animation, đưa về góc nhìn mặc định của cấp hiện tại; **không** xóa bộ lọc, vé đã chọn hay đóng khu.
- **Bottom Sheet thanh toán**:
  - Thu gọn: dòng ngữ cảnh (vị trí đang xem / khu đang mở / các vé đã chọn), tạm tính hoặc giá/vé, nút **Thanh toán (n)**.
  - Mở rộng: thẻ chi tiết vị trí (trạng thái, giá, mã; nút Chọn/Bỏ chọn, Định vị), danh sách vé có nút ✕ và **tóm tắt đơn hàng theo hạng vé**.
  - Không bao giờ che hết bản đồ: dọc tối đa 62% và chừa ≥ 35% bản đồ; ngang rộng tối đa 560dp, căn giữa.
- **Định vị xuyên cấp:** bấm một vé trong danh sách thì app mở đúng khu, thu gọn Sheet và bay camera tới vị trí đó.
- **Nút Back hệ thống / nút "←"** đóng khu và quay về toàn sân.
- **Xoay màn hình:** giữ nguyên khu đang mở, vé đã chọn, vị trí đang xem, bộ lọc, ô tìm kiếm và vị trí/mức zoom của camera (lưu theo từng cấp). Ở chế độ ngang, tiêu đề và bộ lọc gộp thành một hàng.

## 2. Hướng dẫn chạy

**Yêu cầu:** Android Studio có AGP 9.x, JDK 25 cho Gradle daemon (theo `gradle/gradle-daemon-jvm.properties`; mã ứng dụng nhắm Java 17), Android SDK 36; thiết bị hoặc emulator Android 8.0 (API 26) trở lên.

```bash
# Mở thư mục dự án bằng Android Studio → Sync Gradle → Run 'app'
# hoặc dòng lệnh:
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
./gradlew installDebug           # cài lên thiết bị/emulator đang kết nối
./gradlew testDebugUnitTest      # chạy 41 unit test
```

Trên emulator có thể pinch-zoom bằng cách giữ **Ctrl** và kéo chuột.

## 3. Kiến trúc mã nguồn

```
app/src/main/java/com/cntn/concertseatmap/
├── MainActivity.kt                    # Nối View ↔ ViewModel, render UI state, back handling
├── data/                              # TẦNG DỮ LIỆU (thuần Kotlin, không phụ thuộc Android)
│   ├── model/WorldRect.kt             #   hình chữ nhật trong tọa độ world
│   ├── model/StadiumTrack.kt          #   hình học bầu dục sân vận động (tham số p)
│   ├── model/Seat.kt                  #   Seat, Tier (giá), Category, SeatStatus, SeatShape
│   ├── model/Section.kt               #   khu: hình trên toàn sân + sơ đồ chỗ riêng; Geometry (ray casting)
│   ├── model/Venue.kt                 #   toàn bộ địa điểm: sân khấu, khu, cổng, tra cứu vị trí
│   ├── MockVenueFactory.kt            #   sinh 13 khu × 168–234 vị trí (seed cố định)
│   └── VenueRepository.kt             #   nguồn dữ liệu duy nhất (tạo 1 lần/process)
├── state/                             # TẦNG TRẠNG THÁI (thuần Kotlin, unit test được)
│   ├── SeatMapState.kt                #   trạng thái người dùng (immutable) + enum hiển thị
│   ├── SeatFilter.kt                  #   điều kiện lọc/tìm kiếm
│   └── SeatBookingEngine.kt           #   mọi quy tắc: chọn, bỏ, lọc, mở khu, thống kê, tóm tắt giá
└── ui/
    ├── ConcertViewModel.kt            # giữ SeatMapState, lưu SavedStateHandle, phát UiState
    ├── ConcertUiState.kt              # dữ liệu dẫn xuất cho Canvas + bộ lọc + Bottom Sheet
    ├── Labels.kt                      # enum → chuỗi hiển thị, định dạng tiền
    ├── map/                           # TẦNG VẼ
    │   ├── SeatMapView.kt             #   Custom View duy nhất: 2 cấp, gesture, camera, onDraw
    │   ├── OverviewRenderer.kt        #   cấp 1: sân vận động + 13 khu
    │   ├── SectionRenderer.kt         #   cấp 2: sơ đồ chỗ của 1 khu
    │   ├── SeatGlyphPainter.kt        #   vẽ 1 vị trí theo trạng thái (dùng chung với chú thích)
    │   ├── SeatRenderSnapshot.kt      #   snapshot tính sẵn cho 2 cấp
    │   ├── Viewport.kt                #   camera + công thức Screen ↔ World (thuần Kotlin)
    │   └── SeatHitTester.kt           #   hit-testing vị trí bằng lưới bucket (thuần Kotlin)
    ├── legend/LegendSwatchView.kt     # mẫu ký hiệu chú thích
    └── sheet/SelectedSeatAdapter.kt   # danh sách vé (ListAdapter + DiffUtil)
```

**Luồng dữ liệu một chiều:**

```
 Chạm khu / chạm vị trí / bấm Bottom Sheet / đổi bộ lọc
        │  (intent)
        ▼
 ConcertViewModel ──► SeatBookingEngine (quy tắc thuần) ──► SeatMapState mới
        │                                                    │ lưu SavedStateHandle
        ▼                                                    ▼
 StateFlow<ConcertUiState> ──► MainActivity.render() ──► SeatMapView.render(MapSnapshot)
                                                     ├─► thanh lọc, tiêu đề khu
                                                     └─► Bottom Sheet + danh sách + tóm tắt
```

`SeatMapView` **không giữ trạng thái nghiệp vụ**: nó vẽ snapshot nhận được và báo sự kiện chạm qua `Listener`. Khu nào đang mở cũng là state của ViewModel (`openSectionCode`). Canvas, bộ lọc và Bottom Sheet cùng render từ **một** `ConcertUiState`, nên đồng bộ hai chiều.

### Hệ thống thiết kế

- **Màu:** nền tối trung tính để các hạng vé nổi bật. **Một** màu thương hiệu (cam đỏ `#FF5A36`) dành riêng cho hành động: nút thanh toán, chip đang chọn, vòng "đang chọn/đang xem". 7 hạng vé dùng 7 sắc độ tách biệt, không trùng với màu thương hiệu hay màu trắng của "đang chọn".
- **Chữ:** **Be Vietnam Pro** (font mã nguồn mở thiết kế cho tiếng Việt, giấy phép OFL trong `licenses/`) theo thang Material 3.
- **Kích thước:** lưới 8dp, lề màn hình 16dp, vùng chạm 48dp, header sự kiện 64dp, chip 36dp, dải chú thích 40dp, thanh thanh toán 104dp, nút CTA 52dp bo góc 14dp, Bottom Sheet bo góc 28dp.

## 4. Cách tổ chức dữ liệu

- **`Venue`** (bất biến) gồm hình học toàn sân (`StadiumTrack`, sân khấu, cổng, khu không bán) và **13 `Section`**.
- **`Section`** có hai biểu diễn:
  - Cho cấp 1: `overviewShape` (dải cong `Band(r1, r2, p0, p1)` hoặc ô `Pen(rect)`) và `hitPolygon`.
  - Cho cấp 2: `seats`, `rowLabels`, `stageMarker`, `bounds`, nằm trong **hệ tọa độ world riêng của khu**.
- **`Seat`**: `id` dạng `KHU-HÀNG-SỐ` (ví dụ `SVIPB-C-12`), hạng vé, trạng thái gốc, hình dạng (`DOT`/`TILE`), tâm `(cx, cy)` và kích thước.
- **`StadiumTrack`**: vị trí quanh khán đài được mô tả bằng tham số `p ∈ [0, 5)` theo chiều kim đồng hồ: 0–1 là cung trên phải, 1–2 là cạnh phải, 2–3 là cung dưới, 3–4 là cạnh trái, 4–5 là cung trên trái. Cùng một `p` ở các bán kính khác nhau nằm trên cùng một pháp tuyến, nên dải khu, đường chữ cong và đa giác chạm luôn khớp nhau.
- **Trạng thái người dùng** (`SeatMapState`, bất biến):
  - `selectedIds`: theo thứ tự chọn, không trùng.
  - `focusedId`, `filter`, `userBookedIds` (vé đã đặt trong phiên).
  - `openSectionCode`: null nghĩa là đang ở cấp toàn sân.
- **"Đang chọn" không phải dữ liệu của ghế**: `displayState` lấy BOOKED/LOCKED từ dữ liệu, ngược lại là SELECTED nếu id nằm trong `selectedIds`, còn lại là AVAILABLE. Nhờ vậy bỏ chọn luôn trả ghế về đúng trạng thái trước và không ảnh hưởng ghế khác.
- **Snapshot vẽ** (`MapSnapshot`):
  - `OverviewSnapshot`: thống kê từng khu (tổng, còn, đang chọn, khớp lọc), mảng dimmed/highlighted.
  - `SectionSnapshot`: mảng trạng thái của các vị trí trong khu đang mở.

## 5. Công thức chuyển đổi tọa độ

Camera gồm tỷ lệ `s` và độ dịch `(tx, ty)` (`Viewport.kt`). Mỗi cấp có world riêng (toàn sân hoặc khu), cùng một công thức:

```
Screen = World · s + t                 World = (Screen − t) / s
sx = wx · s + tx                       wx = (sx − tx) / s
sy = wy · s + ty                       wy = (sy − ty) / s
```

Canvas được vẽ bằng **đúng phép biến đổi đó** (`canvas.translate(tx, ty); canvas.scale(s, s)`), nên hình vẽ và hit-testing không bao giờ lệch nhau.

**Zoom quanh tâm hai ngón** `(fx, fy)`, giữ nguyên điểm world nằm dưới ngón tay:

```
s'  = clamp(s · factor, minScale, maxScale)
tx' = fx − (fx − tx) · (s' / s)
ty' = fy − (fy − ty) · (s' / s)
```

**Vùng nhìn khả dụng:** trừ phần Bottom Sheet thu gọn ở dưới (`insetBottom`), và ở cấp khu trừ thêm thẻ tiêu đề khu ở trên (`insetTop`).

- `fit` là tỷ lệ để toàn bộ nội dung vừa vùng này; `minScale = 0.8·fit`, `maxScale = 6·fit`.
- Cấp toàn sân căn sơ đồ sát đỉnh (sân khấu ở trên); cấp khu căn giữa.

**Giới hạn pan** (liên tục theo `s`, không giật khi zoom). Trên mỗi trục, với vùng nhìn `[start, start + size]`:

```
minVisible = min(size − padding, contentSize · s · 0.5)
contentStart · s + t ≤ start + size − minVisible
contentEnd   · s + t ≥ start + minVisible
```

Khi phóng to, quy tắc này trở thành "mép nội dung không vào trong quá `padding`". Khi thu nhỏ, luôn thấy ít nhất một nửa sơ đồ, nên không thể kéo sơ đồ ra khỏi màn hình.

**Giữ camera khi xoay:** lưu khóa cấp (`overview` hoặc mã khu), điểm world ở tâm vùng nhìn và tỷ lệ `zoom / fit`. Sau khi xoay, `fit` được tính lại và camera đặt lại đúng điểm đó, chỉ khi cùng cấp.

## 6. Phương pháp hit-testing

1. Đổi điểm chạm sang world bằng camera **hiện tại**: `wx = (sx − tx)/s`, `wy = (sy − ty)/s`.
2. **Cấp toàn sân:** kiểm tra điểm nằm trong đa giác của khu nào bằng **ray casting chẵn–lẻ** (`Geometry.polygonContains`). Dải khán đài là đa giác lõm, gồm cung ngoài và cung trong ngược chiều. Chạm sân khấu, hành lang hay sân trống thì không trúng khu nào.
3. **Cấp khu:** `SeatHitTester` chia vị trí vào **lưới bucket** 64×64 (dựng một lần cho mỗi khu) và chỉ xét các bucket quanh điểm chạm. Khoảng cách được tính theo **hình thật** của vị trí:
   - Ghế tròn: `max(0, |P − C| − r)`.
   - Ô đứng vuông: khoảng cách tới hình chữ nhật.
   - Điểm nằm trong hình → trúng ngay. Nếu không, chọn vị trí **gần nhất** có khoảng cách ≤ `tol = min(10dp / s, 10)` (chạm sát mép hoặc khe giữa ghế). Lối đi và pill sân khấu không trúng vị trí nào.
4. Tap nhận ở `onSingleTapUp` (không chờ double-tap) và bị bỏ qua nếu cử chỉ có pinch.

Đã kiểm chứng bằng unit test, gồm `hitTestIsCorrectAfterPanAndZoom` (cấp khu) và `overviewTapAfterPanAndZoomFindsSection` (cấp toàn sân), và trên emulator.

## 7. Quản lý trạng thái

- **Một nguồn sự thật:** `SeatMapState` trong `ConcertViewModel`. Mọi thay đổi đi qua `commit()`: lưu `SavedStateHandle` rồi phát `ConcertUiState` mới.
- **Lọc và chọn nhất quán:**
  - Vị trí không khớp bị **làm mờ** (không ẩn) để vẫn thấy cấu trúc.
  - **Không chọn mới** vị trí bị lọc ra (có Snackbar giải thích).
  - Vé đã chọn vẫn giữ, vẫn bỏ chọn được, và được gắn nhãn "Ngoài bộ lọc" trong danh sách.
- **Xoay màn hình:** ViewModel sống sót; `SavedStateHandle` giữ cả khi process bị hệ thống đóng. Camera theo cấp được lưu trong `SeatMapView.onSaveInstanceState`; trạng thái mở/thu của Bottom Sheet do `BottomSheetBehavior` tự lưu. Danh sách luôn dựng lại từ state, nên không có mục trùng hoặc lỗi thời.

## 8. Tối ưu hiệu năng

- **Một Custom View duy nhất**; ở cấp ghế chỉ vẽ ≤ 250 vị trí của khu đang mở, không vẽ cả 2.550.
- **Không cấp phát trong `onDraw()`:**
  - Mọi `Paint`, `Path`, `Shader`, `RectF` và đường chữ cong được dựng một lần (`setVenue`/`setSection`).
  - Chuỗi "còn N" được dựng khi state đổi (`setSnapshot`), không dựng lúc vẽ.
  - Offset baseline của chữ được cache theo paint.
  - Tọa độ vị trí được chép sang mảng phẳng `FloatArray`.
- **Culling:** bỏ qua vị trí nằm ngoài vùng world đang hiển thị.
- **Level of detail:** dưới 9dp chỉ vẽ màu, từ 9dp thêm biểu tượng ✕/ổ khóa, từ 18dp thêm số ghế.
- **Chỉ vẽ lại khi cần:** `render()` chỉ `invalidate()` khi snapshot là đối tượng mới. Dữ liệu `Venue` sinh một lần cho mỗi process.
- Hit-testing dùng lưới bucket, mỗi khu một bộ, cache lại. Danh sách dùng `ListAdapter` + `DiffUtil`.
- Animation camera dùng `ValueAnimator` (điểm đích được kẹp biên trước nên không giật ở cuối); fling dùng `OverScroller`.

## 9. Kiểm thử

41 unit test JVM (`./gradlew testDebugUnitTest`):

| Lớp test | Nội dung |
|---|---|
| `StadiumTrackTest` | đường bầu dục liên tục ở các điểm nối, điểm mốc đúng, khoảng cách đều khi xếp ghế |
| `MockVenueFactoryTest` | **mỗi khu 150–250 vị trí**, id duy nhất toàn sân, không chồng lấn, nằm trong bounds, hàng đánh chữ từ sân khấu, hình dạng khớp loại khu, chạm đúng khu trên toàn sân, dữ liệu tất định |
| `SeatFilterTest` | lọc theo khu, tìm theo tên khu / hàng / mã, truy vấn sai, kết hợp điều kiện |
| `SeatBookingEngineTest` | chọn → bỏ chọn trả đúng trạng thái, không ảnh hưởng ghế khác, chặn đã bán/khóa/bị lọc, giữ lựa chọn khi đổi lọc, giới hạn 6 vé, tóm tắt giá theo hạng, đặt vé |
| `ViewportTest` | round-trip tọa độ, fit căn đỉnh, inset trên/căn giữa, zoom giữ tâm ngón tay, giới hạn zoom và pan |
| `SeatHitTesterTest` | tâm mọi vị trí của 13 khu, hình tròn ≠ hộp, dung sai sát mép, khe giữa ô, lối đi, **hit-test sau pan + zoom** ở cả 2 cấp |

Kiểm tra ngày **28/11/2026** trên **Samsung Galaxy A30 (SM-A305F), Android 11**, màn hình 1080 × 2340: mở khu, pan/pinch hai điểm chạm, chọn/bỏ chọn, chặn ghế đã bán/bị khóa, lọc/tìm kiếm và xóa lọc, Bottom Sheet, xoay dọc ↔ ngang. Xem [kết quả và phạm vi kiểm tra](docs/kiem-tra-nop-bai.md).

## 10. Video minh họa

Video đã có thời lượng **2 phút 24 giây**. Xem [bảng mốc thời gian và đối chiếu yêu cầu](demo/README.md) để tìm nhanh các phân đoạn. Trình tự trình bày:

1. Giới thiệu toàn sân: sân khấu, các khu theo hạng và giá (dải chú thích, nút ⓘ).
2. **Pan/pinch-zoom** ở toàn sân, chạm khu **SVIP B** → sơ đồ chỗ của khu.
3. Zoom vào một góc, **chọn/bỏ chọn** vài ghế, chạm ghế đã bán hoặc bị khóa.
4. Nút **←** (hoặc Back) về toàn sân: thấy huy hiệu số vé trên khu; mở thêm **FANZONE B** và chọn vị trí đứng.
5. **Bộ lọc** VIP + "Còn trống"; tìm `GA`, `SVIPB-C`, `ZZ` (không có kết quả) → **Xóa lọc**.
6. Kéo **Bottom Sheet** lên: chi tiết, danh sách, tóm tắt theo hạng; bấm ✕ một vé; bấm một vé để **định vị** (tự mở khu).
7. **Reset View**, rồi **xoay màn hình** → mọi trạng thái giữ nguyên.
8. **Thanh toán** → vé chuyển sang "Đã bán".

---

## 11. Nhật ký sử dụng AI Agent

**AI Agent sử dụng:**

- **Claude Code (Anthropic):** hỗ trợ phát triển ứng dụng theo nhật ký ban đầu ở mục 11.1.
- **Codex (OpenAI), ngày 28/11/2026:** hỗ trợ tổ chức và đưa mã nguồn lên GitHub, đối chiếu yêu cầu đề, chạy kiểm thử, kiểm tra app trên Samsung, sửa lỗi hiển thị ngang và hoàn thiện tài liệu nộp bài.

### 11.1. Nhiệm vụ giao cho Agent (theo trình tự)

| # | Nhiệm vụ | Phần mã được sinh/chỉnh sửa |
|---|---|---|
| 1 | Đọc đề (PDF), phân tích yêu cầu và thang điểm, đề xuất kiến trúc Data / State / Render | cấu trúc thư mục, mục 3 |
| 2 | Khởi tạo project Gradle (AGP 9, Kotlin, View + Material 3); bản đầu làm đề tài 2 (rạp phim) | cấu hình Gradle, Viewport, SeatHitTester, ViewModel |
| 3 | Theo yêu cầu, **chuyển sang đề tài 1 (Concert)** và làm lại giao diện chuyên nghiệp hơn: hệ màu, font Be Vietnam Pro, kích thước chuẩn app bán vé | `res/values/*`, layout, `MainActivity` |
| 4 | Thiết kế sơ đồ sân vận động theo phong cách sơ đồ concert thực tế (ảnh tham khảo do sinh viên cung cấp; không sao chép tên/logo sự kiện) | `StadiumTrack`, `MockVenueFactory`, `OverviewRenderer` |
| 5 | Theo yêu cầu, chuyển sang **bản đồ 2 cấp** (bấm khu mới hiện ghế) để mô phỏng nhiều ghế hơn mà vẫn giữ 150–250 đối tượng mỗi Canvas | `Section`, `SectionRenderer`, `SeatMapView`, engine, ViewModel |
| 6 | Viết unit test, chạy build/test/lint, chạy trên emulator và đối chiếu ảnh chụp màn hình | `app/src/test/...` |
| 7 | Viết README | `README.md` |
| 8 | Tổ chức repo StageNest, đưa project và video lên GitHub, giữ lại lịch sử gốc | cấu hình Git/GitHub, đường dẫn trong `README.md` |
| 9 | Đọc lại đề, kiểm tra build/test/lint, rà nội dung video và thử các luồng trên Samsung Galaxy A30 | kết quả kiểm tra tại `docs/kiem-tra-nop-bai.md`, hướng dẫn xem video tại `demo/README.md` |
| 10 | Sửa cụm nút bản đồ bị cắt khi xoay ngang; đồng bộ việc đóng ô tìm kiếm khi xóa lọc | `activity_main.xml`, tài nguyên `values`/`values-land`, `MainActivity.clearFilters()` |

### 11.2. Lỗi và hạn chế của kết quả do Agent sinh ra, cách đã xử lý

1. **Pinch-zoom bị trôi khỏi tâm ngón tay:** quy tắc kẹp biên ban đầu buộc sơ đồ nằm trọn màn hình. Unit test `zoomKeepsWorldPointUnderFingersFixed` phát hiện lỗi; sửa bằng công thức giới hạn liên tục `minVisible`.
2. **Sân khấu, runway và LED không hiện:** Paint dùng shader được khởi tạo với màu alpha = 0, mà alpha của paint áp lên cả shader. Phát hiện qua ảnh chụp emulator; sửa bằng màu nền đục.
3. **Chữ chạy theo đường cong bị lệch về cuối dải và bị cắt:** `drawTextOnPath` với paint căn giữa không đặt chữ ở giữa như dự tính. Sửa bằng paint căn trái và offset `(độ dài đường − độ rộng chữ)/2`.
4. **Thẻ tiêu đề khu che pill "Sân khấu" và hàng A:** thêm `insetTop` cho Viewport (chỉ áp dụng ở cấp khu) kèm unit test.
5. **Ở chế độ ngang, Bottom Sheet che gần hết bản đồ, và tràn hết bề rộng sau khi xoay:** giới hạn bề rộng 560dp, đặt `maxWidth` trước lượt layout đầu tiên, gộp tiêu đề và bộ lọc thành một hàng.
6. **Cổng vào đè lên ghế CAT 2:** dời cổng chính vào khe lối lên giữa hai khu.
7. **Cấp phát trong `onDraw`:** `paint.fontMetrics` tạo object mới mỗi lần gọi; đã cache offset theo paint.
8. **Lỗi biên dịch:** dùng tham số constructor `context` trong hàm thành viên.
9. **Nút Reset View bị cắt trên Samsung ở chế độ ngang khi đang lọc:** kiểm tra trên máy thật cho thấy cụm nút dọc không đủ chiều cao. Đổi cụm nút sang hàng ngang bằng tài nguyên `values-land`; chế độ dọc vẫn dùng cột nút.
10. **Ô tìm kiếm còn mở sau khi xóa lọc:** `clearFilters()` từng phát state trước khi cập nhật `searchOpen`. Đặt `searchOpen = false` trước khi phát state để lần render xóa lọc cũng đóng ô tìm kiếm.
11. **Hạn chế còn lại:**
   - Ở chế độ ngang, sơ đồ toàn sân khá nhỏ vì chiều cao màn hình hạn chế (vẫn zoom được).
   - Chưa hỗ trợ TalkBack cho từng vị trí (cần `ExploreByTouchHelper`).
   - Đặt vé chỉ tồn tại trong phiên, không có cơ sở dữ liệu (đúng phạm vi đề).

### 11.3. Kiểm chứng và điều chỉnh mã nguồn

Các kết quả dưới đây được Codex thực hiện và đối chiếu với mã nguồn trong phiên hỗ trợ ngày 28/11/2026. Đây là bằng chứng kiểm tra kỹ thuật; sinh viên cần tự đọc và giải thích mã nguồn khi nộp hoặc bảo vệ bài.

| Phần mã | Cách kiểm chứng | Kết quả và điều chỉnh |
|---|---|---|
| `Viewport` | Unit test phép đổi tọa độ hai chiều, tâm zoom, giới hạn pan/zoom và inset; thử pan/pinch trên Samsung | Dùng cùng phép biến đổi cho vẽ và nhận chạm; kiểm tra cụ thể trong `ViewportTest` |
| `SeatHitTester`, `Geometry`, `SeatMapView.handleTap` | Test hình tròn/ô vuông, dung sai biên, lối đi và hit-testing sau pan/zoom; thử chọn/bỏ chọn sau pinch trên máy thật | Đổi Screen về World trước khi hit-test; ghế đã bán/bị khóa không được thêm vào lựa chọn |
| `ConcertViewModel` và `SeatBookingEngine` | Test chọn/bỏ chọn, giới hạn 6 vé, lọc, tổng tiền; đối chiếu Canvas với Bottom Sheet | Một `SeatMapState` là nguồn trạng thái chung; thao tác trên Sheet đi qua cùng engine như Canvas |
| Cấu hình dọc/ngang | Thử trên Samsung Galaxy A30, Android 11 | Phát hiện và sửa cụm nút bản đồ bị cắt ở chế độ ngang; kiểm tra giữ lựa chọn, khu đang mở và bộ lọc khi xoay |
| `MainActivity.clearFilters()` | Tìm chuỗi không có kết quả rồi xóa điều kiện lọc | Đưa việc cập nhật `searchOpen` lên trước khi phát state để tránh render với trạng thái hiển thị cũ |
| Khả năng chạy và tài liệu | Chạy Gradle, kiểm tra video và đường dẫn nộp bài | Kết quả, phạm vi kiểm tra và các bước nộp ở [biên bản kiểm tra](docs/kiem-tra-nop-bai.md) |
