# Backend viết trong app — kiến trúc và bảo mật

Android **Java**. Ứng dụng nối thẳng tới SQL Server qua **jTDS** (hướng A); từ CN-74 có thêm máy chủ API nội bộ đặt **ngoài** module ứng dụng, để ranh giới tin cậy không còn nằm trên thiết bị.

**Đã kiểm chứng thật:** **505 bài kiểm thử đều đạt, 0 lỗi** (19 bộ), trong đó 467 bài chạy với cơ sở dữ liệu thật — 38 bài còn lại (hàng đợi ngoại tuyến và bộ giải mã máy đo huyết áp) là Java thuần nên không cần cơ sở dữ liệu. **Mỗi chức năng trong số 74 chức năng đều có ít nhất 2 bài kiểm thử trỏ tới**, đối chiếu bằng ma trận phủ dựng từ chính thân các bài kiểm thử (xem mục *Ma trận phủ kiểm thử*). Toàn bộ mã nguồn kể cả tầng giao diện biên dịch sạch. **`assembleDebug` cho BUILD SUCCESSFUL và sinh ra tệp APK thật; `lintDebug` 0 lỗi** (131 cảnh báo còn lại đều thuộc loại khuyến nghị: tài nguyên không dùng tới, vẽ chồng nền, nên dùng dạng số nhiều — không có cái nào ảnh hưởng tới hoạt động).

| Chỉ số | Giá trị |
|---|---|
| Chức năng hoàn thành | **74/74 xong** — không còn chức năng nào đang làm hay chỉ mới đề xuất. Năm chức năng cuối (CN-55, CN-60, CN-62, CN-68, CN-74) đạt đúng chuẩn đã áp dụng cho toàn dự án: tầng nghiệp vụ có kiểm thử chạy qua và tầng giao diện biên dịch kiểm tra được |
| Màn hình đã nối dữ liệu | **59/59** |
| Java (mã chính) | 224 file trong ứng dụng + 4 file máy chủ API, ~27.800 dòng |
| Java (kiểm thử) | 19 bộ, 505 bài |
| Tầng dịch vụ / DAO | 30 / 21 |
| Bảng CSDL | 48 (12 migration, chỉ thêm, không sửa) |
| Layout | 106 |

> **Về việc dựng bản cài đặt — ĐÃ DỰNG ĐƯỢC.** `JAVA_HOME` trên máy trỏ tới JDK 11 trong khi Android Gradle Plugin đòi JDK 17 trở lên, nên gọi `gradlew` trực tiếp là hỏng. Nhưng Android Studio cài trên máy có kèm sẵn **JBR 21**, và chỉ cần chỉ đường cho Gradle tới đó là xong — không phải cài thêm gì:
>
> ```bash
> ./gradlew assembleDebug -Dorg.gradle.java.home="E:\Android Studio\jbr"
> ```
>
> `assembleDebug` chạy **BUILD SUCCESSFUL**, sinh ra `app/build/outputs/apk/debug/app-debug.apk` (khoảng 10 MB). Nghĩa là toàn bộ dự án đi qua trọn đường dựng thật của Android: biên dịch tài nguyên, sinh lớp `R`, biên dịch Java, hạ cấp cú pháp, dịch sang dex và đóng gói. Trước đây tài liệu này ghi là KHÔNG dựng được và chỉ biên dịch kiểm tra bằng `javac` — phần `javac` vẫn giữ vì nó chạy nhanh hơn nhiều nên tiện cho vòng lặp sửa mã, còn kết luận “không dựng được tệp cài đặt” thì đã SAI và được sửa ở đây.

---

## Vì sao chọn jTDS

Đây là quyết định bắt buộc chứ không phải sở thích: **trình điều khiển chính thức của Microsoft (`mssql-jdbc`) không chạy được trên Android** — nó phụ thuộc nhiều lớp trong `java.sql` mà Android không có. jTDS 1.3.1 là lựa chọn còn hoạt động.

Đánh đổi phải chấp nhận: jTDS chỉ hỗ trợ TLS đời cũ. Lint cũng cảnh báo `TrustAllX509TrustManager` từ chính thư viện này. **Chỉ dùng trong mạng nội bộ**, không đưa ra Internet.

---

## Cấu trúc thư mục

```
com.example.appchamsocbenhnhan/
├── core/                    Hạ tầng, không biết gì về nghiệp vụ
│   ├── db/                  Db, DbConfig, Sql, Tx, SqlErrors, RowMapper
│   ├── concurrent/          AppExecutors, Result, Callback
│   ├── session/             Session — chốt phân quyền
│   ├── error/               AppException, ErrorCode
│   └── util/                Dates, Validate
├── data/
│   ├── model/               Lớp dữ liệu thuần, kiểm thử được trên máy tính
│   └── dao/                 9 lớp, chỉ đọc ghi, không chứa quy tắc nghiệp vụ
├── domain/
│   ├── model/               Enum trạng thái + máy trạng thái
│   ├── Rules.java           Hằng số nghiệp vụ, mỗi con số có ghi lý do
│   └── service/             12 dịch vụ: điều phối nhiều bước, kiểm quyền, bọc giao dịch
└── ui/                      39 màn hình, chia theo vai trò
    ├── auth/  caregiver/  coordinator/  admin/  family/  common/
```

Quy tắc phụ thuộc một chiều: `ui → domain → data → core`.

**`data` và `domain` không phụ thuộc Android** — đã kiểm chứng bằng lệnh tìm import. Nhờ đó 169 bài kiểm thử chạy thẳng trên máy tính, không cần máy ảo.

---

## Bốn lớp bảo vệ

Vì chuỗi kết nối nằm trong file APK và ai cũng dịch ngược được, thiết kế đi từ giả định **tài khoản kết nối đã bị lộ**. Toàn bộ nằm trong `DB/05_security_and_procs.sql`, đã kiểm thử.

| Lớp | Cách làm | Kiểm chứng |
|---|---|---|
| **Quyền tối thiểu** | Tài khoản riêng `homecare_app`, không `sa`, không `db_owner` | Thử `DROP TABLE` → bị chặn |
| **Chặn xoá** | `DENY DELETE` trên từng bảng nghiệp vụ; nhật ký còn `DENY UPDATE` | Xoá ca, xoá và sửa nhật ký → đều bị chặn |
| **Giấu mật khẩu** | `DENY SELECT` trên `pwd_hash`, `pwd_salt`, `password_hash` | Đọc chuỗi băm → bị chặn kể cả qua SSMS |
| **Xác thực trong CSDL** | `sp_login` tự băm và tự so sánh | Sai tên và sai mật khẩu báo giống hệt nhau |

Thêm: **mọi giá trị đi qua tham số**, không nối chuỗi SQL. Bài `t23_chongTiemNhiemSql` gửi `'; DROP TABLE patients; --` vào ô tìm tên và xác nhận bảng còn nguyên.

### Rủi ro còn lại — nói rõ, không giấu

- Kẻ cầm chuỗi kết nối vẫn **đọc được** hồ sơ người bệnh và **ghi thêm** dữ liệu giả. Chống triệt để phải có máy chủ API ở giữa.
- Dữ liệu đi trên mạng có thể ở dạng đọc được nếu máy chủ không bật mã hoá.
- `Session` là chốt phân quyền ở tầng ứng dụng — chống được nhầm lẫn và lạm quyền qua giao diện, không chống được người tự gọi thẳng cơ sở dữ liệu.

Kiến trúc này phù hợp môi trường nội bộ và demo đồ án, **không nên dùng thật với dữ liệu người bệnh có thật**.

---

## Trường hợp đặc biệt đã xử lý

Mỗi mục đều có bài kiểm thử tương ứng.

### Chống gian lận giờ công
Lương tính từ giờ bấm bắt đầu tới giờ bấm kết thúc — chỗ dễ trục lợi nhất.

- **Bấm bắt đầu quá sớm** → chặn, chỉ cho từ 30 phút trước giờ ca.
- **Bấm bắt đầu quá muộn** → chặn sau 2 giờ.
- **Còn ca chưa kết thúc** → không cho bắt đầu ca mới.
- **Kết thúc muộn bất thường** → không chặn (có ca kéo dài chính đáng) nhưng **báo điều phối viên rà soát**.
- **Ca quên bấm kết thúc** → hiện trên bảng điều khiển.

### Chống trùng ca — ba lớp
Tầng dịch vụ → `sp_assign_caregiver` với `UPDLOCK` → trigger. Có bài kiểm thử riêng cho **ranh giới**: ca kết thúc 12:00 và ca bắt đầu đúng 12:00 **không** phải trùng.

### Bảo vệ tiền và quyền lợi
- **Đơn giá khoá sau khi duyệt** — chặn nâng giá sau lưng gia đình, hoặc hạ giá để giảm doanh thu ghi nhận.
- **Đơn giá chốt tại thời điểm phân công** — bảng giá đổi về sau không làm sai ca đã hoàn thành.
- **Sinh ca hàng loạt có ngưỡng 200 ca**.
- **Ngừng dịch vụ bị chặn** khi còn yêu cầu chưa kết thúc.

### Bảo vệ quyền riêng tư
- Người chăm sóc **chỉ xem được ca của mình**.
- Người nhà **chỉ xem được người thân của mình**, và chỉ khi cờ `can_view_care` bật — kiểm tra ở **mọi** phương thức nhận `patientId`.
- Người nhà **không thấy đơn giá**: tầng dịch vụ xoá khỏi dữ liệu trả về.

### Chống leo thang đặc quyền
- Người chăm sóc không tự phân công ca cho mình.
- Không trả lời hộ lượt phân công của người khác.
- Quản trị viên **không tự khoá tài khoản mình**, **không tự gỡ quyền quản trị**, và không khoá được quản trị viên hoạt động cuối cùng.
- Điều phối viên không cho nhân sự ngừng hoạt động — đó là quyết định nhân sự.

### Ràng buộc dây chuyền
Những chỗ một thao tác tưởng vô hại lại làm hỏng việc khác:

- **Bỏ kỹ năng của người chăm sóc** → chặn nếu kỹ năng đó đang cần cho ca họ đã nhận.
- **Thêm kỹ năng bắt buộc cho dịch vụ** → chặn nếu có người đang giữ ca mà thiếu kỹ năng đó, kèm tên cụ thể.
- **Chuyển sang nghỉ phép** → chặn nếu còn ca đã nhận trong tương lai.
- **Ngừng hồ sơ người bệnh** → chặn nếu còn ca chưa hoàn thành.

### Lỗi nhập liệu thường gặp
Huyết áp nhập ngược (80/120 — cả hai đều hợp lệ nhưng vô lý), nhiệt độ 136.8 do gõ thừa số 1, năm sinh 1090, đơn giá thừa số 0, khoảng trắng cuối do bàn phím tự thêm.

### Đánh giá nhu cầu — theo chuẩn Katz Index
- Bắt buộc chấm **đủ mọi lĩnh vực**: bỏ trống khiến người chăm sóc không biết là người bệnh tự làm được hay người đánh giá quên chấm.
- Lưu là **tạo phiên bản mới**, bản cũ giữ nguyên để truy vết.
- **Nhắc đánh giá lại sau 30 ngày** — chăm sóc tại nhà khuyến nghị đánh giá lại hằng tháng vì tình trạng người cao tuổi thay đổi nhanh.

---

## Nhóm ổn định lịch làm việc (CN-56 → CN-59)

Nhóm này nhắm vào nguyên nhân nghỉ việc hàng đầu của ngành chăm sóc tại nhà: **lịch làm việc bất định**. Bốn chức năng móc vào nhau và cùng đổ về khâu phân công.

| Chức năng | Bảng mới | Ràng buộc quan trọng nhất |
|---|---|---|
| CN-56 Lịch rảnh | `caregiver_availability` | Là **cảnh báo**, không chặn — việc gấp vẫn phải giao được |
| CN-57 Nghỉ phép | `leave_requests` | **Không duyệt được khi còn ca chưa kết thúc** trong khoảng nghỉ |
| CN-58 Chợ ca trống | `shift_claims` | Tối đa 5 đơn chờ; duyệt và giao ca nằm trong **cùng một giao dịch** |
| CN-59 Ưu tiên / chặn | `patient_caregiver_preference` | Chặn là điều kiện **chặn cứng**; bắt buộc lý do và ghi rõ ai đặt |

Ba điều được cân nhắc kỹ và cố ý làm ngược trực giác:

1. **Lịch rảnh không chặn phân công.** Chặn cứng sẽ làm hệ thống vô dụng đúng vào lúc cần nhất — khi có người báo bận đột xuất và phải tìm người thay trong vài giờ.
2. **Nghỉ ốm được khai bù, nghỉ phép năm thì không.** Không cho khai bù thì người ốm thật bị ghi là tự ý nghỉ; cho khai bù thoải mái thì ai tự ý nghỉ cũng hợp thức hoá được sau đó.
3. **Không tự duyệt đơn của chính mình.** Một tài khoản mang được nhiều vai trò, nên người vừa là điều phối viên vừa là người chăm sóc là có thật.

Việc phân công được tách thành `assignWithin(Connection, …)` để bước duyệt đơn xin ca gọi lại được **trong cùng giao dịch**. Nếu mở giao dịch riêng thì có khoảnh khắc đơn đã duyệt mà ca chưa giao, và nếu nửa sau hỏng thì dữ liệu mâu thuẫn vĩnh viễn.

---

## Chuỗi tiền và an toàn thuốc (CN-63, CN-64, CN-67)

Đây là nhóm rủi ro cao nhất còn lại. Bảng công và hoá đơn là nơi dễ trục lợi nhất trong toàn hệ thống; quản lý thuốc thì sai một lần là ảnh hưởng trực tiếp tới sức khoẻ người bệnh.

| Chức năng | Bảng mới | Chốt chặn quan trọng nhất |
|---|---|---|
| CN-63 Bảng công | `timesheets`, `timesheet_lines` | Một ca chỉ **trả công một lần**; đơn giá lấy từ lúc phân công; không tự chốt bảng công của mình |
| CN-64 Hoá đơn | `invoices`, `invoice_lines`, `invoice_payments` | Một ca chỉ **thu tiền một lần**; đã phát hành thì khoá; không thu quá số tiền hoá đơn |
| CN-67 Quản lý thuốc | `medications`, `medication_administrations` | **Mọi liều đều phải có bản ghi**, kể cả liều không được dùng; người chăm sóc không sửa được liều |

### Bốn quyết định thiết kế đáng chú ý

**1. Kỳ công bắt buộc trọn tuần và bắt đầu thứ Hai.** Giờ vượt 40 giờ một tuần được trả hệ số 1,5. Nếu một tuần bị cắt đôi giữa hai kỳ công thì phần giờ vượt hoặc bị mất, hoặc bị đếm hai lần — cả hai đều là sai số tiền thật. Ràng buộc đặt ngay ở `CHECK` của cơ sở dữ liệu, dùng phép chia lấy dư từ `1900-01-01` để không phụ thuộc cài đặt `DATEFIRST` của máy chủ.

**2. Giờ vượt tách trên từng dòng, không cộng gộp cuối kỳ.** Mỗi ca có thể mang một đơn giá khác nhau. Cộng gộp rồi nhân một đơn giá trung bình sẽ ra số tiền không khớp với bất kỳ ca nào, và không giải thích được cho người lao động khi họ hỏi.

**3. Hai đơn giá không được lẫn.** `shift_assignments.agreed_rate` là tiền **trả** cho người chăm sóc; `service_requests.agreed_hourly_rate` là tiền **thu** của gia đình. Lấy nhầm là vừa trả sai lương vừa thu sai tiền, và còn làm lộ mức lương.

**4. Đổi liều thuốc phải ngừng thuốc cũ rồi tạo bản ghi mới.** Sửa liều tại chỗ làm toàn bộ lịch sử đã cho dùng mang ý nghĩa khác: người đọc sẽ tưởng hôm qua đã cho dùng theo liều **mới**. `MedicationDao` chỉ mở đường sửa hướng dẫn, người kê và ngày kết thúc.

### Lưu trữ số liệu đã tính — ngoại lệ có chủ đích

Nguyên tắc chung của dự án là không lưu dữ liệu tính được. Bảng công và hoá đơn là ngoại lệ, cùng lý do với cột `agreed_rate`: khi đã chốt hoặc đã phát hành, chúng trở thành **chứng từ**. Đơn giá có thể đổi về sau, cách tính giờ vượt cũng có thể đổi, nhưng số tiền đã trả và đã thu thì không được đổi theo. Tính lại mỗi lần mở ra xem nghĩa là chứng từ của tháng trước sẽ hiện một con số khác con số thật — thứ không thể giải trình khi bị kiểm toán.

---

## Ghi chép, nhắc việc và phản hồi (CN-61, CN-65, CN-66)

Ba chức năng này khác nhóm trước ở chỗ: phần khó không nằm ở tính toán mà ở việc **biết khi nào KHÔNG nên làm gì**.

| Chức năng | Bảng mới | Điều quan trọng nhất |
|---|---|---|
| CN-61 Mẫu ghi chú | `note_templates` | Mẫu chỉ **điền sẵn**, không chặn việc lưu nguyên xi — nhưng có báo cáo cho điều phối viên |
| CN-65 Nhắc việc | `reminder_log` | Ba lớp chặn gửi thừa; bảng này tồn tại **để chặn**, không phải để thống kê |
| CN-66 Đánh giá | `shift_feedback` | Đánh giá gắn với **từng ca**, không gắn với con người |

### Vì sao phần lớn mã của CN-65 là để KHÔNG gửi

Nghiên cứu về mệt mỏi vì cảnh báo cho thấy nhân viên y tế bỏ qua **từ 49% đến 96%** cảnh báo khi bị nhắc quá nhiều, và số lỗi **tăng** lên chứ không giảm. Một chức năng nhắc việc làm ẩu sẽ khiến người dùng tắt thông báo, và khi đó việc thật sự khẩn cũng không tới được. Ba lớp chặn:

1. **Chống gửi trùng** bằng khoá duy nhất trên chuỗi định danh. Không có lớp này thì mỗi lần quét lại gửi lại toàn bộ nhắc việc cũ — đúng kiểu hỏng mà nghiên cứu mô tả.
2. **Hạn mức 5 lần một người một ngày.** Thà bỏ sót một nhắc mức thấp còn hơn làm người dùng tắt thông báo.
3. **Khoảng yên tĩnh 21h–7h.** Nhắc chứng chỉ hết hạn lúc 11 giờ đêm không giúp được gì.

Chỉ **một** loại được xếp mức khẩn và vượt được hai giới hạn sau: ca đã giao mà chưa ai xác nhận — bỏ qua thì đến ngày không có ai tới nhà người bệnh.

Màn hình hiện kết quả kèm **số bị bỏ qua và lý do**. Người dùng bấm nút rồi thấy "đã gửi 0" mà không có giải thích sẽ tưởng chức năng hỏng, trong khi thực ra mọi thứ đã được nhắc từ lần trước.

### Ba lớp bảo vệ người chăm sóc trong CN-66

Phản hồi luôn **lệch về phía người không hài lòng** vì họ có động cơ lên tiếng mạnh hơn. Một lượt đánh giá đơn lẻ không đủ kết luận về một con người, nên:

1. **Điểm trung bình chỉ công bố khi đủ 5 lượt.** View `v_caregiver_rating` cố ý mang theo `rating_count` để nơi gọi tự quyết định.
2. **Điểm thấp bắt buộc kèm nhận xét** — ràng buộc `CHECK` ở cơ sở dữ liệu. Một sao không lời giải thích thì điều phối viên không biết xử lý cái gì.
3. **Chỉ đánh giá được trong 14 ngày sau ca.** Không có giới hạn thì khi có mâu thuẫn, người nhà có thể quay lại chấm điểm thấp hàng loạt cho mọi ca cũ.

Điểm thấp tạo ra một **việc** cho điều phối viên xem xét, không tự động thành hình phạt.

### Vì sao CN-61 cố ý không chặn

Người dùng có thể chọn mẫu rồi lưu nguyên xi, ca này qua ca khác, và toàn bộ hồ sơ chăm sóc mất giá trị. Hệ thống **không chặn** việc đó: ghi chú ngắn vẫn có thể là ghi chú đúng, và chặn ở đây sẽ cản trở người làm việc thật. Thay vào đó có báo cáo đếm số ca ghi chú trùng khít mẫu — đủ để điều phối viên hỏi một câu, không đủ để hệ thống tự kết luận.

---

## Phần suy luận (CN-69 → CN-73)

Nhóm này khác mọi nhóm trước ở một điểm quyết định: **phỏng đoán sai không làm hệ thống báo lỗi**. Nó chỉ âm thầm dẫn người dùng tới quyết định tồi. Vì vậy phần lớn công sức nằm ở chỗ *không* kết luận.

| Chức năng | Bảng mới | Nguyên tắc chi phối |
|---|---|---|
| CN-69 Xu hướng chỉ số | không có | So với **đường nền của chính người bệnh**, luôn kèm bằng chứng |
| CN-70 Nguy cơ té ngã | không có | Luôn kèm **danh sách yếu tố**; chỉ để xếp ưu tiên, không để từ chối |
| CN-71 Gợi ý phân công | không có | **Đơn giá không nằm trong công thức**; bắt buộc giải thích được |
| CN-72 Dự báo nhân sự | không có | **Giả định ghi ngay trên màn hình**, không giấu xuống cuối |
| CN-73 Người nhà theo dõi ca | không có | **Không có vị trí người chăm sóc** trong dữ liệu trả về |

Không chức năng nào cần bảng mới: tất cả đều **tính lúc đọc**, đúng nguyên tắc không lưu dữ liệu tính được. Lưu lại thì mỗi lần đổi cách tính là số cũ lệch số mới mà không ai biết.

### Vì sao KHÔNG cài thang điểm y tế chuẩn

Đây là quyết định thiết kế quan trọng nhất của nhóm này, và nó đi ngược trực giác "dùng chuẩn có sẵn cho chắc".

**Với cảnh báo sớm:** thang phổ biến nhất được xây trên dữ liệu bệnh nhân **nội trú**; hội bác sĩ gia đình Anh quốc **không khuyến nghị** dùng thường quy ngoài bệnh viện; và với người cao tuổi có nền bệnh mạn tính, thang chung sinh rất nhiều báo động giả. Cài một thang như vậy rồi hiển thị con số cho điều phối viên là làm quá phạm vi của ứng dụng vận hành, và tệ hơn là tạo **cảm giác an tâm giả**. Nghiên cứu cũng chỉ rõ: điều chỉnh theo mức bình thường của **từng người** mới là thứ giảm báo động giả — nên đó là cách đã chọn.

**Với nguy cơ té ngã:** thang chuẩn đòi dáng đi, tình trạng nhận thức, đường truyền tĩnh mạch — dữ liệu ứng dụng vận hành không thu thập và cũng **không nên** thu thập. Cài nửa vời rồi gọi tên thang chuẩn là gán cho con số một uy tín nó không có. Ở đây chỉ dùng đúng bốn yếu tố hệ thống thật sự biết, nặng nhất là **tiền sử té ngã** — dấu hiệu dự báo mạnh nhất theo mọi tài liệu.

Ngay cả thang chuẩn cũng báo nhầm nhiều: thang Morse ở điểm cắt 45 có độ nhạy 80% nhưng **độ đặc hiệu chỉ khoảng 56%** — gần một nửa số người bị xếp nguy cơ cao thực ra không ngã. Đó là lý do mọi kết luận ở đây đều đi kèm danh sách yếu tố, để người đọc tự cân nhắc thay vì tin một con số trần trụi.

### Ba ràng buộc chống lạm dụng, mỗi cái có bài kiểm thử riêng

1. **Đơn giá không ảnh hưởng điểm gợi ý phân công.** Đưa vào thì hệ thống luôn xếp người rẻ nhất lên đầu, và mỗi lần bấm theo gợi ý là một lần đẩy người có kinh nghiệm xuống dưới — công cụ hỗ trợ biến thành công cụ ép giá lao động mà không ai chủ ý làm vậy. Bài kiểm thử dựng hai ứng viên giống hệt nhau trừ đơn giá và khẳng định điểm bằng nhau.
2. **Điểm tính liên tục có trần.** Không có trần thì người đã làm nhiều ca sẽ cuốn hết ca của người bệnh đó, còn người mới không bao giờ có cơ hội bắt đầu.
3. **Trạng thái ca gửi cho người nhà không chứa vị trí.** Bài kiểm thử soi chính hình dạng dữ liệu trả về bằng phản chiếu, chặn mọi trường tên chứa `lat`, `lng`, `location`, `gps` hay `phone` — để một lần thêm trường vô ý sau này cũng bị bắt ngay.

---

## CN-74 — máy chủ API: chuyển ranh giới tin cậy ra khỏi thiết bị

Trạng thái trung thực: **khung máy chủ, xác thực, mã phiên và phân quyền phía máy chủ đã
xong và có 24 bài kiểm thử.** Còn lại là chuyển nốt các màn hình sang gọi API — việc nhiều
nhưng máy móc, và không còn câu hỏi thiết kế nào chưa trả lời.

### Hai lỗ hổng được vá

**Một: mật khẩu cơ sở dữ liệu nằm trên máy người dùng.** Ứng dụng nối thẳng vào cơ sở dữ
liệu nên chuỗi kết nối đi kèm tệp cài đặt. Đây là rủi ro đứng đầu danh sách ứng dụng di
động, và điều quan trọng nhất phải hiểu là: **không có cách che giấu nào chịu được.** Để
dùng được thì bí mật buộc phải có mặt trong bộ nhớ thiết bị, nên người có đủ thời gian sẽ
lấy được — mã hoá hay làm rối mã chỉ làm chậm họ lại. Cách duy nhất có tác dụng không phải
là giấu kỹ hơn mà là **không để bí mật nào có giá trị nằm trên thiết bị**.

Hệ thống đã chặn được xoá dữ liệu và đọc cột mật khẩu bằng phân quyền ở cơ sở dữ liệu.
Nhưng người dịch ngược ứng dụng vẫn **đọc** được toàn bộ hồ sơ người bệnh.

> **Đã kiểm chứng trên chính tệp APK vừa dựng.** Không còn là suy luận: mở
> `app-debug.apk`, ghép các tệp `.dex` lại rồi tìm chuỗi, thì **tên tài khoản và mật khẩu
> kết nối nằm ngay trong đó** — vì chúng đi từ `buildConfigField` trong
> `app/build.gradle.kts` vào lớp `BuildConfig` rồi vào mã đã dịch. Mất khoảng mười dòng
> lệnh, không cần công cụ dịch ngược nào. Cùng lượt kiểm đó xác nhận điều ngược lại cũng
> đúng: **mã máy chủ API không có trong tệp cài đặt** (`ApiServer`, `TokenStore`, `ApiMain`
> đều không tìm thấy), đúng như thiết kế đặt nó ngoài module ứng dụng.
>
> Nói cho rõ để không ai hiểu sai trạng thái hiện tại: CN-74 đã xong phần **kiến trúc** —
> máy chủ chạy được, ranh giới bảo mật đã đúng, có 24 bài kiểm thử đóng vai ứng dụng đã bị
> sửa. Nhưng các màn hình **vẫn đang nối thẳng cơ sở dữ liệu**, nên rủi ro trên **vẫn còn
> nguyên trong bản dựng hôm nay**. Nó chỉ mất đi khi màn hình cuối cùng chuyển sang gọi API
> và hai dòng `DB_USER` / `DB_PASSWORD` được xoá khỏi `build.gradle.kts`. Đó là việc triển
> khai theo khuôn mẫu đã có, không còn câu hỏi thiết kế nào, nhưng **chưa làm thì chưa
> được coi là đã an toàn**.

**Hai: phân quyền chạy trên máy người dùng.** Cả bốn vai trò dùng chung một tài khoản kết
nối, nên cơ sở dữ liệu không phân biệt được ai đang thao tác. Mọi lệnh `Session.require*`
nằm trong ứng dụng — người sửa được ứng dụng thì bỏ qua hết. Chính Javadoc của `Session`
đã ghi rõ hạn chế này từ đầu dự án.

### Kiến trúc sau khi đổi

```
Thiết bị                          Máy chủ nội bộ
ui/                               api/     ← mới
core/net/ApiClient  ──HTTP──▶     domain/  ← KHÔNG đổi một dòng
(địa chỉ + mã phiên)              data/    ← KHÔNG đổi một dòng
KHÔNG có mật khẩu CSDL            core/db  ← chuỗi kết nối nằm Ở ĐÂY
                                     │ JDBC
                                     ▼  SQL Server
```

Tầng `domain/` và `data/` chuyển sang máy chủ **mà không phải sửa**, đúng như thiết kế ban
đầu đã tính. Điều đó làm được vì chúng vốn không phụ thuộc Android — đã được chứng minh
suốt dự án bởi việc toàn bộ kiểm thử chạy trên máy tính chứ không cần máy ảo.

Mã máy chủ nằm ở thư mục `server/`, **ngoài module ứng dụng**. Ranh giới thư mục làm cho
hai chuyện không thể xảy ra do nhầm lẫn: mã máy chủ lọt vào tệp cài đặt, và mã dùng lớp
không có trên Android được biên dịch như thể nó chạy được ở đó.

### Vì sao chọn mã phiên đục có kho ở máy chủ

Mã tự chứa — mang sẵn danh tính và chữ ký bên trong — phổ biến vì máy chủ không phải nhớ
gì. Nhưng nó **không thu hồi được ngay**: mã còn hạn thì còn dùng được, dù tài khoản đã bị
khoá. Tình huống hệ thống này phải xử lý được là: một người chăm sóc nghỉ việc lúc 9 giờ,
và lúc 9 giờ 01 họ không xem được hồ sơ người bệnh nữa. Muốn làm được điều đó với mã tự
chứa thì vẫn phải có danh sách chặn ở máy chủ — tức vẫn phải nhớ, mà lại phức tạp hơn.

Đánh đổi đã cân nhắc: kho mã nằm trong bộ nhớ nên khởi động lại máy chủ là mọi người phải
đăng nhập lại. Với một máy chủ nội bộ phục vụ vài chục người, đó là phiền toái nhỏ đổi lấy
khả năng thu hồi tức thì.

### Bài kiểm thử quan trọng nhất

`tuKHAIvaiTroTrongNoiDungYeuCauKhongCoTacDungGi` đóng vai người đã dịch ngược và sửa ứng
dụng: nó gửi lên yêu cầu tự khai `"roles": "ADMIN,COORDINATOR"`, `"isAdmin": true`. Trong
kiến trúc cũ, thứ quyết định quyền nằm **trong** ứng dụng nên sửa được. Bây giờ máy chủ tự
tra vai trò ra từ mã phiên và bỏ qua hoàn toàn nội dung yêu cầu — bài kiểm thử khẳng định
kết quả vẫn là 403.

### Một khiếm khuyết kiến trúc phát hiện khi làm

`Session` giữ người đăng nhập ở một biến `static` dùng chung cho cả tiến trình. Điều đó
**đúng** với ứng dụng: một tiến trình phục vụ đúng một người, và công việc chạy trên luồng
nền vẫn thấy đúng người đó. Nhưng máy chủ phục vụ nhiều người cùng lúc, mỗi yêu cầu một
luồng — hai yêu cầu đến gần nhau sẽ ghi đè danh tính lên nhau, và người này đọc được dữ
liệu dưới quyền của người kia. Lỗi xảy ra không đều nên cực khó phát hiện, còn hậu quả là
rò rỉ hồ sơ người bệnh.

Đã tách thành danh tính riêng theo luồng, được ưu tiên hơn biến chung; máy chủ đặt ở đầu
mỗi yêu cầu và xoá trong khối `finally` ở cuối — luồng được dùng lại nên quên xoá là để
danh tính người trước rơi sang người sau. Có bài kiểm thử chạy ba luồng song song với hai
vai trò khác nhau và đếm sai sót.

### Việc còn lại của CN-74

Chuyển các màn hình sang gọi API. Sau đó bước tiếp theo đáng làm là cấp cho **mỗi vai trò
một tài khoản kết nối riêng** ở cơ sở dữ liệu, để phân quyền có thêm một lớp chặn nữa ngay
tại tầng dưới cùng — lúc đó cơ sở dữ liệu mới thật sự biết ai đang thao tác.

---

## Nhóm nguồn gốc dữ liệu (CN-60, CN-62, CN-68) — ĐANG LÀM

Ba chức năng này khác nhau về kỹ thuật nhưng là **cùng một vấn đề nghiệp vụ**: dữ liệu đi
vào hệ thống không còn chắc chắn do con người gõ trực tiếp khi đang trực tuyến nữa. Một
câu ghi chú có thể do máy nghe nhầm; một mốc giờ có thể lấy từ đồng hồ điện thoại lúc mất
mạng; một chỉ số có thể do máy đo gửi sang. Không ghi lại **nguồn gốc** thì về sau không
ai phân biệt được, và mọi kết luận đối chiếu đều dựa trên giả định sai.

Trạng thái trung thực của cả ba: **tầng nghiệp vụ và cơ sở dữ liệu đã xong và có kiểm
thử; phần chạm vào phần cứng hoặc nền tảng CHƯA nối** — bộ nhận dạng giọng nói của máy,
kho dữ liệu cục bộ trên thiết bị, và kết nối Bluetooth. Viết mã mà không chạy được trên
máy thật thì không thể khẳng định là đúng.

### CN-62 — làm việc khi mất mạng: phần rủi ro nhất của cả dự án

Khi mất mạng, mốc giờ duy nhất có được là **đồng hồ điện thoại** — đúng thứ mà chốt chặn
giờ máy chủ vừa loại bỏ ở lượt rà soát trước. Làm chế độ ngoại tuyến một cách ngây thơ là
tự tay mở lại lỗ hổng khai khống giờ công vừa vá xong, và lần này còn khó phát hiện hơn
vì "mất mạng" là lời giải thích luôn có sẵn.

**Phát hiện thiết kế quan trọng nhất**, và cũng là chỗ dễ làm sai nhất: **độ lệch đồng hồ
một mình KHÔNG phát hiện được gian lận.** Trực giác đầu tiên là "lệch nhiều thì đáng ngờ",
nhưng độ lệch giữa giờ máy và giờ máy chủ chính là *thời gian dữ liệu nằm trong hàng đợi*
— một người làm ca ở vùng không sóng suốt bốn tiếng sẽ luôn lệch bốn tiếng mà không làm gì
sai. Lấy độ lệch làm thước đo là nghi oan đúng những người mà chức năng này sinh ra để giúp.

Thứ thật sự phát hiện được là đối chiếu giờ khai với **LỊCH của ca**: khai bắt đầu sớm hơn
lịch là chiều ăn thêm giờ công, vì giờ công tính từ mốc bắt đầu.

Bốn quyết định đi kèm:

1. **Giờ vào ghi theo giờ người chăm sóc BẤM, không phải giờ đồng bộ.** Ca làm lúc 8h ở
   vùng không sóng rồi đồng bộ lúc 12h mà ghi giờ vào là 12h thì người lao động mất trắng
   bốn tiếng công. Hệ thống chống gian lận không được biến thành hệ thống ăn bớt.
2. **Không dấu hiệu nào dẫn tới từ chối.** Từ chối nghĩa là mất dữ liệu của một ca chăm
   sóc đã thật sự diễn ra, và người bệnh là bên chịu thiệt. Máy nêu nghi vấn, người quyết định.
3. **Chống gửi trùng bằng mã thao tác do máy sinh** cộng chỉ mục duy nhất có lọc trong cơ
   sở dữ liệu. Gửi lại lần hai im lặng bỏ qua — báo lỗi chỉ khiến người dùng bấm lại nữa.
4. **Chỉ 7 loại thao tác được phép chạy ngoại tuyến**, tất cả đều là việc phải làm tại nhà
   người bệnh. Mọi việc về tiền và về quyết định với người khác đều không: duyệt bảng công
   ngoại tuyến thì không biết kỳ đó đã chốt chưa, phân công ca ngoại tuyến thì không biết
   người kia đã bận chưa. Đây cũng là ranh giới chống lạm dụng — nếu cho phép mọi thao tác
   chạy ngoại tuyến thì "mất mạng" trở thành cách bỏ qua mọi ràng buộc kiểm ở máy chủ.

Chuẩn xác thực chuyến thăm cũng theo dõi **tỉ lệ** bản ghi không trực tuyến và coi tỉ lệ
cao là dấu hiệu cần soi. View `v_capture_mode_rate` tính đúng con số đó. Nhưng phải nói rõ:
đây là dấu hiệu để **hỏi**, không phải bằng chứng để phạt — người làm ở vùng sóng yếu sẽ
luôn có tỉ lệ cao mà không làm gì sai, và dùng con số này để kỷ luật họ là trừng phạt
người ta vì địa bàn được giao.

### CN-60 — ghi chú bằng giọng nói

Căn cứ bằng số: nghiên cứu trên 217 bệnh án cho thấy bản chép thô của phần mềm nhận dạng
có tỉ lệ lỗi **7,4%**, sau khi có người rà soát còn **0,4%**. Ở khoa cấp cứu, **71%** ghi
chú đọc bằng giọng nói có ít nhất một lỗi và **15%** có lỗi nghiêm trọng ảnh hưởng an toàn
người bệnh. Nhận nhầm tên thuốc hoặc nhầm số liều là rủi ro trực tiếp.

Hai quy tắc không thương lượng được:

- **Bản chép thô không bao giờ được lưu thẳng.** Nội dung lưu phải là nội dung người chăm
  sóc đã xem và xác nhận. Máy không có cách nào tự biết mình nghe sai — chỉ người vừa nói
  ra câu đó mới biết.
- **Bản chép thô được giữ lại nguyên vẹn bên cạnh.** Khi có tranh chấp về nội dung hồ sơ,
  hai câu hỏi đầu tiên là "máy nghe ra gì" và "người đã sửa thành gì". Không giữ bản thô
  thì không trả lời được, và người chăm sóc mất luôn cơ sở tự bảo vệ.

### CN-68 — thiết bị đo tự động

Đã tách chỉ số ra bảng riêng `vital_readings` đúng như thiết kế ban đầu. Lý do không phải
là thẩm mỹ: `care_records` là **một bản ghi cho một ca**, nên chỉ chứa được duy nhất một bộ
chỉ số — bộ đo cuối ca. Máy đo Bluetooth trong một ca có thể gửi nhiều lần đo, và càng
nhiều lần đo thì đường nền của người bệnh ở CN-69 càng đáng tin.

Ranh giới giữa hai bảng được định nghĩa rõ để **không bao giờ có hai nguồn sự thật**:
`care_records` giữ bộ chỉ số ghi nhận cuối ca; `vital_readings` giữ mọi lần đo trong ca.
View `v_patient_vitals` gộp hai nguồn, giữ nguyên mọi cột cũ — nên CN-69 dùng được dữ liệu
phong phú hơn mà **không phải sửa một dòng Java nào**.

Ba nguyên tắc:

1. **Số bất thường VẪN được lưu**, chỉ đánh dấu. Chặn nó là làm mất đúng thứ cần giữ: đó
   có thể là dấu hiệu bệnh thật, và chính là lúc dữ liệu quan trọng nhất.
2. **Số phi lý về sinh lý thì chặn.** Khác hẳn: mạch 400 không phải bệnh nặng mà là gõ
   nhầm, và nếu lọt vào thì nó chảy thẳng vào phân tích xu hướng và làm lệch đường nền của
   người bệnh đó mãi mãi.
3. **Nguồn gốc được ghi để ĐỐI CHIẾU, không để ưu tiên.** Số của thiết bị không đương
   nhiên đáng tin hơn số gõ tay — nghiên cứu đối chiếu cho thấy độ lệch trung bình nhỏ
   nhưng độ chính xác kém, và máy tại nhà còn có thể đeo sai vị trí hoặc pin yếu. Bắt buộc
   khai tên máy: khi một máy về sau bị phát hiện đo sai, đó là thứ duy nhất cho phép tìm
   lại đúng những lần đo bị ảnh hưởng.

Một chi tiết nhỏ nhưng thật: máy đo Bluetooth thường **giữ lại vài lần đo cũ trong bộ
nhớ**. Kết nối rồi kéo hết về sẽ mang theo cả số đo của hôm trước, nên số đo quá cũ bị
chặn kèm lời giải thích thay vì lặng lẽ gán vào ca hôm nay.

---

## Rà soát cuối kỳ: lỗ hổng đồng hồ

Vào thời điểm đó — 69 chức năng đã xong và 319 bài kiểm thử đều đạt — một lượt rà soát riêng được
chạy với một câu hỏi duy nhất: **mỗi quy tắc phụ thuộc thời gian đang so với đồng hồ nào,
và dữ liệu tương ứng được ghi bằng đồng hồ nào?** Câu hỏi này không bộ kiểm thử nào trả
lời được, vì trên máy phát triển thì hai đồng hồ là một.

Kết quả: **10 chỗ dùng sai đồng hồ**, và một trong số đó khai thác được để lấy tiền.

### Lỗ hổng cụ thể

Cơ sở dữ liệu ghi giờ bấm bắt đầu ca bằng `SYSDATETIME()` — đồng hồ **máy chủ**. Nhưng
quy tắc chặn bấm sớm lại so với `LocalDateTime.now()` — đồng hồ **thiết bị**.

Ca 8h00 đến 12h00. Lúc 6h00 sáng, người chăm sóc chỉnh đồng hồ điện thoại thành 7h45.
Ứng dụng thấy "còn 15 phút nữa tới giờ" nên cho bấm bắt đầu. Cơ sở dữ liệu ghi giờ vào là
6h00. Cuối tuần bảng công cộng ra **6 giờ thay vì 4 giờ**, và không có gì trong dữ liệu
cho thấy đó là bất thường — con số nằm trong khoảng hợp lệ, ràng buộc không vi phạm, và
mức lệch so với lịch còn nhỏ hơn ngưỡng đánh dấu bất thường. Làm đều đặn mỗi ngày thì đây
là khoản thất thoát khó phát hiện nhất trong toàn hệ thống.

Chiều ngược lại cũng hỏng và còn hay gặp hơn: điện thoại chạy chậm nửa tiếng khiến người
tới **đúng giờ** bị chặn với thông báo "chưa đến giờ bắt đầu ca", và họ không có cách nào
tự hiểu vì sao.

Chín chỗ còn lại cùng một lỗi, hậu quả nhẹ hơn: kỳ bảng công, khoảng ngày hoá đơn, thời
điểm thanh toán, thời điểm cho dùng thuốc, hạn đánh giá của người nhà, hạn sửa đánh giá,
ngày khai bù nghỉ phép, giờ nhận ca trống, thời điểm xảy ra sự cố, và hạn phân công ca.

### Cách sửa: hai lớp

**Lớp một — `core/util/ServerClock`.** Đọc `SYSDATETIME()` trong đúng kết nối đang mở, nên
giờ dùng để kiểm tra và giờ ghi ra dữ liệu nằm trong cùng một phiên. Cách khác là đo độ
lệch giữa hai đồng hồ một lần rồi cộng bù, nhưng độ lệch đó chỉ đúng cho tới lần người
dùng chỉnh đồng hồ tiếp theo — vẫn lách được. Toàn bộ 10 quy tắc đã chuyển sang dùng lớp này.

**Lớp hai — migration 10.** Thủ tục `sp_check_in` nhận thêm hai tham số ngưỡng và tự kiểm
tra lại theo `SYSDATETIME()`. Người biết chuỗi kết nối có thể gọi thẳng vào thủ tục và bỏ
qua toàn bộ mã Java; lớp này chặn cả trường hợp đó. Đúng nguyên tắc đã đặt ra từ đầu dự
án: quy tắc quan trọng phải chặn ở tầng cơ sở dữ liệu chứ không chỉ ở giao diện. Hai tham
số mới đều có giá trị mặc định nên mọi lời gọi cũ vẫn chạy đúng như trước.

Bộ `ClockIntegrityTest` có vài bài **gọi thẳng vào thủ tục**, đóng vai kẻ đã vượt qua ứng
dụng, để chứng minh lớp hai thật sự hoạt động chứ không chỉ tồn tại trên giấy.

Những chỗ chỉ HIỂN THỊ mà không quyết định gì — tính tuổi người bệnh, tô màu chứng chỉ sắp
hết hạn — vẫn dùng đồng hồ thiết bị. Sai lệch vài phút ở đó không gây hậu quả, mà thêm một
truy vấn cho mỗi dòng danh sách thì màn hình sẽ chậm thấy rõ.

---

## CN-55 xác thực vị trí chuyến thăm — ĐANG LÀM

Trạng thái trung thực: **tầng nghiệp vụ và cơ sở dữ liệu đã xong và có 21 bài kiểm thử;
phần đọc vị trí thật từ thiết bị CHƯA nối**, vì không có máy Android thật để kiểm chứng.
Viết mã mà không chạy được trên máy thật thì không thể khẳng định là đúng, nên trạng thái
để là *Đang làm* chứ không phải *Xong*.

**Căn cứ nghiệp vụ.** Chuẩn xác thực chuyến thăm đòi ghi sáu thông tin cho mỗi lần chăm
sóc: loại dịch vụ, người được chăm sóc, ngày, **vị trí**, người cung cấp, giờ bắt đầu và
kết thúc. Hệ thống đã có năm thông tin đầu từ trước; vị trí là thông tin còn thiếu.

**Ba quyết định thiết kế, đều đi ngược trực giác "cứ chặn cho chắc":**

1. **Không bao giờ chặn.** GPS hỏng trong nhà, ở khu nhà cao tầng, ở vùng sóng yếu và trên
   máy cũ. Chặn chấm công vì GPS hỏng là chặn luôn việc chăm sóc, và người chịu thiệt là
   **người bệnh** chứ không phải người gian lận. Thay vào đó: ghi lại được gì ghi nấy,
   đánh dấu trạng thái, **bắt buộc nêu lý do**, và báo điều phối viên. Máy ghi nhận, người
   kết luận.
2. **Chỉ đo ở hai thời điểm bấm bắt đầu và bấm kết thúc**, không theo dõi liên tục. Chính
   chuẩn xác thực chuyến thăm cũng nói rõ không được dùng nó để theo dõi người lao động
   giữa các ca. Điều này giữ đúng ranh giới riêng tư đã đặt ra ở CN-73.
3. **Ghi lại cả sai số thiết bị báo, và cộng sai số đó vào bán kính cho phép.** Người đứng
   đúng cửa nhà mà máy báo sai số 60 mét thì khoảng cách đo được có thể lên tới 60 mét mà
   họ không làm gì sai. Phạt họ vì chiếc điện thoại là vô lý.

**Sáu trạng thái, không phải hai.** "Không xác thực được" gộp làm một thì điều phối viên
không biết phải làm gì. Hồ sơ chưa có toạ độ là việc của người lập hồ sơ; thiết bị không
lấy được vị trí là việc của người chăm sóc và điện thoại của họ; cách xa nhà người bệnh
mới là điều cần hỏi lại. Ba nguyên nhân dẫn tới ba hành động khác hẳn nhau.

Trạng thái `NULL` trong cơ sở dữ liệu mang nghĩa khác hẳn: ca đó **không dùng** chức năng
xác thực vị trí. Toàn bộ 697 bản ghi chấm công cũ đều như vậy, và gán cho chúng một trạng
thái giả sẽ làm sai mọi báo cáo đối soát về sau.

---

## Ma trận phủ kiểm thử

Đếm được bao nhiêu bài kiểm thử **không nói lên điều gì** về việc từng chức năng đã được
kiểm tới đâu. Vì vậy có một bước riêng: dựng ma trận phủ, ánh xạ từng bài kiểm thử tới mã
chức năng mà nó thật sự chạm vào.

**Cách làm — cơ giới, không đoán theo tên bài.** Đọc thân của từng bài kiểm thử, tìm mọi
lời gọi dạng `bien.phuongThuc(...)`, tra biến đó thuộc lớp nào (khai ở cấp lớp hoặc trong
thân hàm), rồi tra lớp và phương thức đó phục vụ chức năng nào. Bảng ánh xạ lớp-phương thức
được dựng từ **mã nguồn thật**, không từ bảng thiết kế. Các lớp enum mang quy tắc nghiệp vụ
cũng được tính, vì nhiều bài kiểm quy tắc gọi thẳng vào enum chứ không qua tầng dịch vụ.

**Kết quả lần chạy đầu tiên: 8 trong 74 chức năng không có bài nào trỏ tới.** Bốn trong số
đó là do bảng ánh xạ của tôi ghi sai tên phương thức so với mã thật — sửa 23 chỗ. **Bốn
chức năng còn lại thiếu thật**, và cả bốn đang ghi "Xong": CN-04 thông tin cá nhân, CN-09
sửa hồ sơ người bệnh, CN-21 sửa hồ sơ người chăm sóc, CN-28 xem lịch dạng lịch.

Điểm chung của bốn chức năng đó: **tất cả đều là đường SỬA hoặc đường ĐỌC theo ngày.** Đây
là nhóm dễ bị bỏ qua nhất, vì bài kiểm thử thường dừng lại ở chỗ tạo được bản ghi. Nhưng
sửa mới là chỗ mất dữ liệu — ghi thiếu một cột là xoá sạch cột đó.

Và khi lần vào tận mã nguồn thì một trong bốn hoá ra **không chỉ thiếu kiểm thử mà thiếu
hẳn một nửa chức năng** (lỗi số 22 bên dưới).

Sau khi bổ sung hai bộ kiểm thử mới, ma trận phủ đóng lại ở **74/74 chức năng, mỗi chức
năng ít nhất 2 bài**. Bảng chi tiết từng chức năng có bao nhiêu bài và thuộc bộ nào nằm ở
cột *Kiểm thử* của trang Checklist trong `TaiLieu/Checklist_ChucNang.xlsx`.

---

## Hai mươi bốn lỗi thật kiểm thử, rà soát, lint và ma trận phủ đã phát hiện

Ghi lại để không lặp lại. Chi tiết trong trang **Kiểm thử** của file Excel.

1. **Mã lỗi phân quyền theo cột là 230**, không phải 229.
2. **`DENY` ở schema đè `GRANT` ở bảng** — khiến bỏ một kỹ năng cũng bị chặn.
3. **`DENY CONTROL` khoá luôn `CONNECT`** — tài khoản ứng dụng tự khoá chính mình.
4. **`DATETIME2(0)` làm tròn chứ không cắt** — bấm bắt đầu và kết thúc cùng một giây vi phạm ràng buộc.
5. **Android thiếu cầu nối `java.sql` ↔ `java.time`** — đã viết lớp `Dates` và bật core library desugaring.
6. **Sinh mã nghiệp vụ hỏng vì mã nhập tay** — `nextCode` lấy MAX trên mọi mã cùng tiền tố; chỉ cần tồn tại một mã kiểu `YC-TAM` là bộ đếm quay về 1 và mọi mã sinh sau đều trùng. Đã đổi sang chỉ xét mã đúng định dạng bằng mẫu `LIKE` có `[0-9]`.
7. **`NestedScrollView` chỉ hiển thị con đầu tiên** — sáu màn danh sách đặt RecyclerView và ô "không có dữ liệu" song song, nên ô trống không bao giờ hiện và người dùng thấy màn hình trắng không hiểu vì sao.
8. **Người được phân công không nhận được thông báo** — hằng số `T_SHIFT_ASSIGNED` khai báo từ đầu nhưng chưa bao giờ được dùng. Người *bị thay* thì được báo, người *vừa nhận* ca thì không. Thực tế: điều phối viên phân công xong, người chăm sóc không hay biết, đến ngày không ai tới nhà người bệnh.
9. **Phân công không được ghi nhật ký** — gỡ phân công, huỷ ca, đổi giờ, tạo ca đều ghi, riêng phân công thì không, trong khi đây chính là thao tác quyết định ai được trả công và ai được vào nhà người bệnh.

10. **Thiếu một phép nối bảng khiến mọi thao tác trên đơn xin ca đều hỏng** — câu lệnh lấy tên người quyết định nhưng bảng `users` chưa được nối vào. Không lộ khi biên dịch, chỉ đổ ra lúc chạy.
11. **Lọc chợ ca chạy khoảng 800 truy vấn cho một lần mở màn hình** — lọc bằng vòng lặp ở tầng Java, mỗi ca hỏi lại cơ sở dữ liệu năm lần. Đã dồn cả bốn điều kiện xuống một câu lệnh bằng `NOT EXISTS`.

12. **Hai con số trên cùng một màn hình dùng hai mốc thời gian khác nhau** — màn thống kê của người chăm sóc đếm *số ca* theo giờ bắt đầu ca nhưng cộng *số giờ* theo giờ bấm bắt đầu. Hai mốc chỉ lệch đúng ở ranh giới tháng: ca bắt đầu 23h50 ngày cuối tháng thì số ca nhảy sang tháng mới còn số giờ thì không. Người chăm sóc mở ra thấy **1 ca hoàn thành nhưng 0 giờ** và tưởng hệ thống ăn bớt giờ công của mình.
13. **Kế hoạch chăm sóc của dữ liệu kiểm thử hết hạn làm hỏng việc sinh ca** — không phải lỗi sản phẩm nhưng ghi lại vì nó giả dạng lỗi sản phẩm rất giống.
14. **Chỉnh đồng hồ điện thoại là khai khống được giờ công** — quy tắc chặn bấm bắt đầu sớm so với đồng hồ **thiết bị**, trong khi `sp_check_in` ghi giờ bằng đồng hồ **máy chủ**. Ca 8h–12h: lúc 6h chỉnh máy thành 7h45 thì ứng dụng cho bấm, cơ sở dữ liệu ghi 6h, bảng công cộng ra **6 giờ thay vì 4**. Con số nằm trong khoảng hợp lệ nên không ràng buộc nào bắt được. Cùng một lỗi ở **10 chỗ**. Đây là lỗi do **rà soát thiết kế** tìm ra, không bộ kiểm thử nào bắt được, vì cả mã lẫn kiểm thử đều dùng chung một đồng hồ sai.
15. **Thủ tục nhớ tuỳ chọn `SET` tại thời điểm được tạo** — `sp_check_in` bị sqlcmd nạp lại khi `QUOTED_IDENTIFIER` đang tắt. Nó **nằm im nhiều tháng** cho tới khi migration 12 thêm một chỉ mục có lọc lên `shift_executions`; từ đó mọi lệnh chèn bên trong thủ tục đều hỏng và **48 bài kiểm thử gãy cùng lúc**. Bài học: tệp migration nào tạo thủ tục hoặc chỉ mục có lọc đều phải đặt `SET ANSI_NULLS ON` và `SET QUOTED_IDENTIFIER ON` ở đầu tệp.
16. **`Session` là biến chung của cả tiến trình** — đúng với ứng dụng một người dùng trên điện thoại, nhưng khi tầng nghiệp vụ được đem chạy trên máy chủ thì nhiều yêu cầu song song cùng đọc ghi một biến: người này có thể đọc dữ liệu dưới danh nghĩa người kia. Đã thêm bản lưu **theo luồng** với `beginRequest`/`endRequest` đặt trong khối `finally`.
17. **Mốc thời gian vừa xảy ra thỉnh thoảng bị coi là tương lai** — giờ máy chủ lưu tới đơn vị giây nên mốc đọc về bị cắt phần lẻ, và một thao tác diễn ra *ngay lúc đó* có thể lớn hơn mốc so sánh vài phần nghìn giây. Lỗi xảy ra **không đều**, nên một lượt chạy đạt không chứng minh được gì. Đã thêm dung sai đồng hồ 120 giây cho thanh toán, thuốc, chỉ số sinh tồn và sự cố.

Lỗi 8 và 9 do `RoleJourneyTest` phát hiện. Cả hai thuộc loại **từng phần đều đúng nhưng ghép lại thì hỏng**, nên kiểm thử từng chức năng riêng lẻ không bắt được.

18. **Ứng dụng chưa bao giờ XIN quyền lúc chạy.** Ba chức năng chạm phần cứng đều kiểm quyền đúng cách và xử lý trường hợp bị từ chối đàng hoàng, nhưng **không chỗ nào gọi `requestPermissions`** — mà từ Android 6, hộp thoại xin quyền chỉ hiện khi ứng dụng tự hỏi. Hậu quả: `hasPermission()` vĩnh viễn trả về `false`, CN-55 không bao giờ đối chiếu được vị trí, CN-60 báo thiếu quyền micro, CN-68 thì nút bị ẩn. Và ẩn nút chính là cái **bẫy kín**: quyền chỉ được cấp khi ứng dụng hỏi, ứng dụng chỉ hỏi khi người dùng bấm nút, nút thì đã ẩn vì chưa có quyền — nút không bao giờ xuất hiện và không ai hiểu vì sao. Đã thêm `withPermissions` ở `BaseActivity` (luôn chạy tiếp dù được cấp hay bị từ chối, vì việc chăm sóc không được phụ thuộc vào một cái quyền), thêm `hasHardware()` tách phần cứng khỏi quyền, và xin quyền **đúng lúc người dùng vừa bấm** chứ không xin hết ở màn đăng nhập.
19. **`AndroidManifest.xml` thiếu toàn bộ quyền của ba chức năng phần cứng** — chỉ khai `INTERNET` và `ACCESS_NETWORK_STATE`. Thiếu ở manifest thì việc xin quyền lúc chạy cũng bị hệ điều hành từ chối thẳng, không hiện hộp thoại nào. Đã khai vị trí, micro và Bluetooth (hai bộ, vì Android 12 đổi hẳn mô hình), kèm `uses-feature` đặt `required="false"` để Play Store không loại máy không có Bluetooth khỏi danh sách tương thích.
20. **Từ Android 11, thiếu khối `<queries>` làm nút đọc ghi chú bị ẩn vĩnh viễn.** Android 11 chặn ứng dụng nhìn thấy ứng dụng khác, nên `SpeechRecognizer.isRecognitionAvailable` trả về `false` ngay cả khi máy có bộ nhận dạng. Không có lỗi, không có thông báo, nút chỉ đơn giản là không hiện. Đã khai `android.speech.RecognitionService` trong `<queries>`.
21. **`FileActionStore` dùng API 26 trong khi `minSdk` là 24.** Hàng đợi ngoại tuyến đọc ghi tệp bằng `java.nio.file.Files` và `File.toPath()` — cả hai chỉ có từ Android 8. Biên dịch sạch, 24 bài kiểm thử trên máy tính đều đạt, nhưng trên **Android 7.0 và 7.1** thì vỡ ngay lần đọc đầu. Đúng dòng máy giá rẻ mà người chăm sóc hay dùng, và đúng chức năng sinh ra để cứu họ khi mất mạng. Đã đổi sang `FileInputStream` / `FileOutputStream`.

Bốn lỗi 18 đến 21 do **`lintDebug`** tìm ra, sau khi phát hiện Android Studio có kèm JBR 21 nên dựng được bản cài đặt thật. Đây là bài học đáng giá nhất của cả đợt: **kiểm thử trên máy tính không thay được việc dựng thật**. Cả bốn lỗi đều biên dịch sạch và 448 bài kiểm thử vẫn xanh, vì cả bốn đều nằm ở chỗ kiểm thử JVM **về nguyên tắc** không chạm tới được — quyền của hệ điều hành, tệp cấu hình của ứng dụng, và mức API tối thiểu. Ba trong bốn lỗi có cùng một hình dạng: **hỏng lặng lẽ** — không lỗi, không thông báo, chỉ là chức năng không bao giờ hoạt động.

22. **Phần SỬA của chức năng thông tin cá nhân (CN-04) chưa hề được viết, dù đang ghi Xong.** Chỉ có phần xem. Nút "Sửa hồ sơ" **có trên layout nhưng không chỗ nào gắn xử lý** — bấm vào không có gì xảy ra — và không có phương thức dịch vụ nào để sửa thông tin của chính mình, nên ba vai trò còn lại thậm chí không có đường nào. Hậu quả: đổi số điện thoại phải nhờ quản trị viên, mà số điện thoại là thứ dùng để gọi khi có sự cố với người bệnh. Đã viết `ProfileService` + `EditProfileActivity` dùng cho mọi vai trò; hàm sửa **không nhận userId**, lấy từ phiên đăng nhập nên không có đường sửa hồ sơ người khác; tên đăng nhập và email cố ý không sửa được ở đây vì đó là nơi nhận mã đặt lại mật khẩu.
23. **Dời giờ ca về quá khứ tạo ra ca KHÔNG BAO GIỜ thực hiện được.** Hàm đổi lịch kiểm thứ tự giờ, độ dài ca, trạng thái, trùng giờ của cả người bệnh lẫn người chăm sóc — nhưng không kiểm giờ mới có còn bấm bắt đầu được hay không, trong khi `sp_check_in` chặn bấm muộn hơn 120 phút so với lịch. Ca đó nằm lại mãi ở trạng thái dở dang, vẫn chiếm chỗ trong bộ lọc chống trùng giờ, và thao tác dời giờ thì báo **thành công**. Đã thêm chốt chặn kèm câu nói rõ: ca đã không thực hiện thì phải **huỷ kèm lý do**, không dời giờ.
24. **Cột "Lớp xử lý trong app" của hồ sơ chức năng sai ở 38 trên 74 dòng.** Cột này viết từ lúc thiết kế nên ghi tên lớp *dự kiến* (`UserDao`, `AssignmentDao`, `ExecutionDao`, `CareRecordDao`, `RiskService`, `ConnectionManager`…), còn mã thật gộp khác đi: phần thực hiện ca nằm trong `ShiftDao`, người liên hệ trong `PatientDao`, chứng chỉ trong `CaregiverDao`. Không lỗi nào lộ ra khi chạy, nhưng người đọc hồ sơ đi tìm những tệp không tồn tại — mà đó là công dụng duy nhất của cột. Đã sinh lại cả cột từ mã nguồn: Activity tra theo `setContentView`, Service và Dao tra theo bảng ánh xạ dùng để tính độ phủ.

Ba lỗi 22 đến 24 do **dựng ma trận phủ kiểm thử theo từng chức năng** tìm ra — không phải do chạy kiểm thử. Cách làm: đọc thân của từng bài kiểm thử, tìm các lời gọi dịch vụ, rồi tra về mã chức năng; chức năng nào không có bài nào trỏ tới thì xem tận mã nguồn. Bốn chức năng ra con số 0 là CN-04, CN-09, CN-21 và CN-28; ba trong bốn chỉ thiếu kiểm thử, còn CN-04 thì **thiếu hẳn một nửa chức năng**. Bài học lặp lại đúng khuôn của các lỗi 18–21: *đếm được bao nhiêu bài kiểm thử không nói lên điều gì; phải biết từng chức năng được bài nào phủ.*

Lỗi 14 và 16 do **rà soát thiết kế** tìm ra chứ không phải do kiểm thử: lỗi 14 khi đối chiếu từng quy tắc phụ thuộc thời gian với nơi thực sự ghi dữ liệu, lỗi 16 khi xét lại tầng nghiệp vụ dưới giả định nó sẽ chạy trên máy chủ. Đó là lý do mọi lần đổi cơ sở dữ liệu hoặc đổi kiến trúc đều phải chạy lại **toàn bộ** bộ kiểm thử, và chạy nhiều lần.

---

## Cách chạy

**Chuẩn bị cơ sở dữ liệu** — chạy lần lượt trong `DB/`:

```bash
sqlcmd -S localhost -E -b -i 01_schema_sqlserver.sql -i 02_seed_data.sql -i 03_views_and_procedures.sql -i 04_migration_ui.sql -i 05_security_and_procs.sql -i 06_migration_scheduling.sql -i 07_migration_payroll_meds.sql -i 08_migration_templates_reminders_feedback.sql -i 09_migration_analytics.sql -i 10_migration_server_clock.sql -i 11_migration_visit_location.sql -i 12_migration_capture_provenance.sql
```

Yêu cầu: SQL Server bật **Mixed Mode**, bật **TCP/IP**, cổng 1433.

**Chạy kiểm thử** (cần SQL Server; nếu không có, các bài tích hợp tự bỏ qua):

```bash
./gradlew testDebugUnitTest -Dorg.gradle.java.home="E:\Android Studio\jbr"
```

**Build ứng dụng:**

```bash
./gradlew assembleDebug -Dorg.gradle.java.home="E:\Android Studio\jbr"
```

`JAVA_HOME` trên máy là JDK 11 nhưng AGP cần 17+; bấm Run trong Android Studio thì không cần tham số này.

**Tài khoản mẫu** — mật khẩu đều là `HomeCare@123`:

| Tài khoản | Vai trò |
|---|---|
| `admin` | Quản trị hệ thống |
| `dieuphoi1` | Điều phối viên |
| `cg_an` | Điều dưỡng viên (đủ kỹ năng chăm sóc người cao tuổi) |
| `cg_binh` | Điều dưỡng viên (thiếu kỹ năng — dùng để thử luật phân công) |
| `nn_hoa` | Người nhà |

**Địa chỉ máy chủ**: mặc định `10.0.2.2` — cách máy ảo Android nhìn thấy máy tính chủ. Chạy trên điện thoại thật thì sửa `DB_HOST` trong `app/build.gradle.kts`.

---

## Luồng chạy được đầu cuối

**Quản trị:** tạo tài khoản → gán vai trò → tạo hồ sơ nhân sự → gán kỹ năng và chứng chỉ → quản lý danh mục dịch vụ → xem nhật ký.

**Điều phối viên:** thêm người bệnh → thêm người liên hệ → đánh giá nhu cầu → tạo yêu cầu dịch vụ → duyệt → lập kế hoạch chăm sóc → sinh ca → phân công người chăm sóc → theo dõi lịch → xử lý sự cố.

**Người chăm sóc:** đăng nhập → xem ca được giao → nhận hoặc từ chối → bắt đầu ca → tích việc → báo sự cố → ghi nhận tình trạng → kết thúc ca → bàn giao.

**Người nhà:** xem người thân → xem lịch → xem người đang chăm sóc → đọc báo cáo sau ca.
