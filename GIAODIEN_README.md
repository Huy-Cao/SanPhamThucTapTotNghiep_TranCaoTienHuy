# Giao diện — toàn bộ 4 vai trò

Android **Java + XML views** (không dùng Compose), Material 3, minSdk 24.

> **Tài liệu này nói về phần TRÌNH BÀY:** bảng màu, thang chữ, cách bố trí và cơ sở thiết kế. Phần nối dữ liệu và nghiệp vụ nằm ở `BACKEND_README.md`. Số liệu dưới đây là của **toàn bộ** giao diện ở trạng thái hiện tại, không còn là giai đoạn layout tĩnh ban đầu.

**Đã kiểm chứng:** 106 file layout, 65 icon vector, 9 menu; toàn bộ mã giao diện biên dịch sạch. Xem mục *Lưu ý khi build* bên dưới về phiên bản JDK.

| Chỉ số | Giá trị |
|---|---|
| Màn hình | 59/59 (100%) |
| Chức năng đã có giao diện | 72/74 — hai cái còn lại là tầng truy cập dữ liệu (CN-54) và máy chủ API (CN-74), đều không có màn hình |
| Layout tổng cộng | 106 (59 màn + 47 thành phần dùng lại) |
| Chữ trong giao diện | Toàn bộ tiếng Việt, không có chuỗi cứng trong layout |

## Lưu ý khi build

`JAVA_HOME` trên máy đang trỏ `D:\JDK-11` nhưng AGP 8.11 cần JDK 17+. Android Studio dùng JBR 21 kèm theo nó nên trong Studio không sao; chạy dòng lệnh thì thêm tham số chỉ đường tới đúng JBR đó. **Đã chạy lại và xác nhận:** `assembleDebug` cho BUILD SUCCESSFUL và sinh ra `app/build/outputs/apk/debug/app-debug.apk`.

```bash
./gradlew assembleDebug -Dorg.gradle.java.home="E:\Android Studio\jbr"
```

---

## Cơ sở thiết kế

Bốn nguồn được tham khảo trước khi thiết kế, và điều rút ra từ mỗi nguồn:

**[NHS digital service manual](https://service-manual.nhs.uk/design-system/styles/colour) — màu và cảnh báo trong giao diện y tế.** Nguyên tắc quan trọng nhất: *không bao giờ để màu là thứ duy nhất truyền đạt ý nghĩa*, vì người mù màu không phân biệt được. Trong app, mọi nhãn trạng thái đều có **icon + chữ + màu**, không chỉ màu. Mọi cặp chữ/nền đều đạt tối thiểu WCAG AA.

**[Material Design 3 — type scale](https://m3.material.io/styles/typography/type-scale-tokens) và [hướng dẫn typography cho Android](https://m3.material.io/blog/android-material-theme-type).** Mọi style chữ **kế thừa `TextAppearance.Material3.*`** chứ không tự chế cỡ chữ — thang cỡ, chiều cao dòng và giãn chữ do thư viện giữ đúng chuẩn. Phân cấp bằng `sans-serif-medium` thay vì bôi đậm mọi thứ.

**[Downloadable fonts trên Android](https://developer.android.com/develop/ui/views/text-and-emoji/downloadable-fonts).** Tài liệu khuyến nghị dùng font tải về, *nhưng* cách này cần Google Play services phiên bản 11 trở lên — máy ảo không có Play Store sẽ lặng lẽ rơi về font mặc định. Nên app dùng font hệ thống, vốn hỗ trợ đầy đủ dấu tiếng Việt và không phụ thuộc mạng. Nếu muốn font riêng, [Be Vietnam Pro](https://fonts.google.com/specimen/Be+Vietnam+Pro) là lựa chọn tốt (9 độ đậm, thiết kế riêng cho chữ có dấu tiếng Việt); thêm bằng Android Studio: chọn TextView → `fontFamily` → *More Fonts* → *Google Fonts*, Studio tự sinh file chứng chỉ cần thiết.

**Phần mềm điều phối chăm sóc tại nhà đang dùng thực tế** ([AxisCare](https://axiscare.com/features/scheduling/), [ShiftCare](https://shiftcare.com/us/scheduling-software)). Điểm học được: khi gán ca, phần mềm tốt **nêu rõ vì sao một người phù hợp hay không** — kỹ năng, trùng lịch, khoảng cách — chứ không đưa ra một danh sách trơ. Màn phân công của app làm đúng vậy.

---

## Bảng màu và chữ

| File | Nội dung |
|---|---|
| `values/colors.xml` + `values-night/colors.xml` | Cùng bộ tên, khác giá trị. Tông xanh ngọc (tin cậy) + xanh trời (thông tin) + nâu cam ấm (điểm nhấn, tránh cảm giác lạnh của giao diện bệnh viện). Có màu riêng cho từng `shifts.status`, `incidents.severity`, `care_records.condition_code`. |
| `values/styles.xml` | `Text.*` (8 cấp), `Card.*`, `Button.*`, `StatusPill`, `Input.Outlined`, `Input.Dropdown`, `TopBar`, `StickyHeader`. |
| `values/dimens.xml` | Thang 4dp. Bán kính cố ý nhiều mức chứ không bo 16dp cho mọi thứ: ô nhập và nút 12dp, thẻ 16dp, nhãn trạng thái bo hết cỡ. |
| `values/strings.xml` + `strings_screens.xml` | Toàn bộ chữ tiếng Việt, không có chuỗi cứng trong layout. |

Nhãn nhóm **không viết hoa toàn bộ** — tiếng Việt viết hoa hết làm dấu chồng lên nhau và khó đọc.

---

## Màn hình theo vai trò

**Caregiver — 15 màn riêng** — trang chủ, danh sách ca, chi tiết ca, sheet từ chối, checklist trong ca, ghi nhận tình trạng (có nút đọc ghi chú và nút đọc từ máy đo), báo sự cố, bàn giao, hồ sơ cá nhân, lịch rảnh, nộp đơn nghỉ, chợ ca trống, bảng công của mình, ghi nhận cho dùng thuốc.

**Điều phối viên — 28 màn riêng** — bảng điều khiển, lịch chăm sóc, người bệnh (danh sách/form/chi tiết), người liên hệ, đánh giá nhu cầu, yêu cầu dịch vụ (tạo/chi tiết), kế hoạch chăm sóc, tạo ca, phân công caregiver, sự cố (danh sách/chi tiết), duyệt đơn nghỉ, duyệt đơn xin ca, ưu tiên người chăm sóc, bảng công (danh sách/chi tiết), hoá đơn (danh sách/chi tiết), thuốc, mẫu ghi chú, hàng chờ đánh giá, việc cần chú ý, phân tích một hồ sơ, gợi ý phân công, dự báo nhân sự, rà soát vị trí chuyến thăm.

**Quản trị — 9 màn riêng** — nhân sự (danh sách/form/kỹ năng), chứng chỉ, loại dịch vụ, tài khoản (danh sách/form), nhật ký thao tác.

**Người nhà — 5 màn riêng** — trang chính, lịch chăm sóc, người đang chăm sóc, báo cáo sau ca, gửi đánh giá chất lượng ca.

**Dùng chung cho mọi vai trò — 4 màn** — đăng nhập, thông báo, đổi mật khẩu, sửa thông tin cá nhân.

Cộng các số trên ra nhiều hơn 58 vì **một số màn phục vụ hai vai trò**: danh sách đơn nghỉ và danh sách bảng công đều là một màn, người chăm sóc thấy phần của mình còn điều phối viên thấy phần cần duyệt. Làm một màn dùng hai đường vào thay vì nhân đôi màn, để về sau sửa quy tắc hiển thị chỉ phải sửa một chỗ.

Bảng ánh xạ đầy đủ chức năng ↔ màn hình ↔ bảng dữ liệu nằm trong `TaiLieu/Checklist_ChucNang.xlsx`.

---

## Giao diện bám theo ràng buộc dữ liệu

Không thiết kế UI rời rạc với database. Những chỗ cố ý:

- **Từ chối ca và từ chối yêu cầu bắt buộc có lý do** — `ChipGroup` đặt `selectionRequired="true"`, khớp `CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)`.
- **Sự cố chuyển sang đã xử lý bắt buộc điền kết quả** — khớp `CHECK` trên `incidents`, và màn hình nói rõ điều đó trước khi bấm.
- **Ghi nhận tình trạng**: tình trạng gắn nhãn "Bắt buộc", chỉ số sinh tồn gắn "Không bắt buộc" — đúng như `care_records` cho phép NULL các cột đó.
- **Phiếu bàn giao và báo cáo cho người nhà**: phần "đã xong / còn tồn" là **chỉ đọc**, đếm từ `shift_task_records`. Không lưu dữ liệu tính được.
- **Đơn giá**: form yêu cầu dịch vụ và màn phân công đều ghi rõ "đơn giá được chốt tại thời điểm này" — phản ánh cột snapshot `agreed_rate` / `agreed_hourly_rate`.
- **Đánh giá nhu cầu và kế hoạch chăm sóc**: khối nhắc nói rõ lưu lại sẽ sinh phiên bản mới chứ không đè bản cũ.
- **Ngừng sử dụng hồ sơ người bệnh**: nút nằm riêng cuối màn, kèm giải thích đây là xoá mềm.
- **Nhật ký thao tác**: màn hình cố ý không có nút sửa hay xoá.
- **`maxLength` các ô nhập** khớp `NVARCHAR` trong schema (255 / 500 / 1000).

---

## Thay đổi cơ sở dữ liệu

Màn báo cáo sự cố cho đính kèm ảnh nhưng schema gốc chưa có chỗ lưu. File `DB/04_migration_ui.sql` bổ sung, **chỉ thêm chứ không sửa hay xoá gì đang có**, và viết idempotent (chạy nhiều lần vẫn an toàn — đã kiểm chứng bằng cách chạy hai lần liên tiếp).

| Thay đổi | Lý do |
|---|---|
| Bảng mới `incident_attachments` | Một sự cố có nhiều ảnh, là quan hệ 1-N. Nhét nhiều đường dẫn vào một cột sẽ vi phạm 1NF. Bảng có đủ PK, 2 FK, NOT NULL, CHECK và UNIQUE như các bảng khác. |
| Cột `patients.photo_url` | Danh sách người bệnh và màn người nhà đều hiển thị ảnh. `users.avatar_url` không dùng được vì người bệnh không phải tài khoản đăng nhập. Cho phép NULL vì thiếu ảnh thì hồ sơ vẫn hợp lệ. |
| View `v_caregiver_skill_gap` | Màn phân công cần biết mỗi caregiver thiếu bao nhiêu kỹ năng của dịch vụ. Gom sẵn để ứng dụng không phải ghép nhiều truy vấn. |

Tổng số bảng: 32 → **33**.

---

## Việc còn lại khi viết code

Các chỗ `<include>` lặp lại chỉ là dữ liệu giả để xem bố cục. Khi viết code thì thay bằng `RecyclerView` + Adapter dựng từ file `item_*.xml` tương ứng — mỗi chỗ đã có comment ghi rõ.

Vì backend nằm trong app và nối thẳng SQL Server qua JDBC:

- **Mọi truy vấn phải chạy trên luồng nền.** Gọi trên luồng giao diện là `NetworkOnMainThreadException`, app văng ngay.
- Nghiệp vụ nhiều bước (phân công, check-in, kết thúc ca) phải bọc trong một transaction — cơ sở dữ liệu đã có sẵn `sp_assign_caregiver`, `sp_check_in`, `sp_check_out` làm đúng việc đó, gọi thẳng stored procedure là an toàn nhất.
- Chuỗi kết nối kèm mật khẩu nằm trong app nên chỉ phù hợp môi trường nội bộ hoặc để demo báo cáo.
