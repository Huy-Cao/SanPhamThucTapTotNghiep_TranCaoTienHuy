# Thiết kế Database — Home Healthcare Care Operations App

**Hệ quản trị:** SQL Server 2014+ (đã chạy kiểm chứng trên SQL Server 2014 SP3 local) · **Số bảng:** 32 · **Chuẩn hoá:** 3NF (có 2 chỗ phi chuẩn hoá *có chủ đích*, ghi rõ lý do bên dưới).

| File | Nội dung |
|---|---|
| `01_schema_sqlserver.sql` | DDL: bảng, PK/FK, UNIQUE, CHECK, index, trigger |
| `02_seed_data.sql` | Danh mục (role, skill, service type, ADL) + dữ liệu mẫu |
| `03_views_and_procedures.sql` | View, function matching kỹ năng, stored proc có transaction, truy vấn mẫu |

Chạy theo thứ tự 01 → 02 → 03:

```bash
sqlcmd -S localhost -E -b -i 01_schema_sqlserver.sql -i 02_seed_data.sql -i 03_views_and_procedures.sql
```

Mỗi file đều bắt đầu bằng `SET QUOTED_IDENTIFIER ON` — bắt buộc, vì `sqlcmd` mặc định để OFF và filtered index sẽ tạo lỗi 1934.

**Đã kiểm chứng:** 32 bảng · 56 FK · 44 CHECK · 44 index (5 filtered) · 3 view · 1 function · 3 stored proc · 1 trigger. Cả 3 script chạy sạch, không lỗi.

> **Phạm vi của tài liệu này.** Đây là thiết kế gốc, tương ứng ba tệp `01`–`03` ở trên. Từ đó
> tới nay có thêm **9 migration** (`04`–`12`) nâng tổng lên **48 bảng**, phục vụ các nhóm chức
> năng làm sau: ảnh sự cố (04), ổn định lịch làm việc (06), tiền công và thuốc (07), mẫu ghi chú
> cùng nhắc việc và đánh giá (08), và chỉ số đo từ máy (12). Ba migration `09`–`11` **không thêm
> bảng nào** — phần suy luận tính lúc đọc, còn xác thực vị trí chỉ thêm cột. Mọi migration đều
> **chỉ THÊM**, không sửa và không xoá cột đang có, nên chạy lại nhiều lần cho cùng kết quả.
> Nguyên tắc và ràng buộc trong tài liệu này vẫn áp dụng nguyên vẹn cho các bảng thêm sau.

---

## Dựng lại cơ sở dữ liệu cho sạch

Sau nhiều lượt chạy kiểm thử, cơ sở dữ liệu tích đầy dữ liệu rác: tài khoản
`cg_test_*`, người bệnh tên sinh tự động, hàng chục nghìn dòng nhật ký. Xoá lẻ
từng bảng là cách **dễ làm hỏng nhất**, vì chuỗi khoá ngoại trải qua khoảng 20
bảng. Cách an toàn là dựng một cơ sở dữ liệu MỚI song song, kiểm xong mới đổi
tên hoán vị — bản đang chạy không bao giờ ở trạng thái dở dang.

```bash
# 1. Sao lưu trước đã, và kiểm tra bản sao lưu đọc được
sqlcmd -S localhost -E -b -Q "BACKUP DATABASE HomeCareDB TO DISK='...\\sao_luu\\truoc.bak' WITH INIT"
sqlcmd -S localhost -E -b -Q "RESTORE VERIFYONLY FROM DISK='...\\sao_luu\\truoc.bak'"

# 2. Dựng CSDL mới, chạy 01 -> 19 theo đúng thứ tự
sqlcmd -S localhost -E -b -Q "CREATE DATABASE HomeCareDB_moi"
#    (xem bốn cái bẫy bên dưới trước khi chạy vòng lặp)

# 3. Sinh dữ liệu mẫu QUA TẦNG NGHIỆP VỤ, đúng MỘT lần
java -Dhomecare.testdb=HomeCareDB_moi -cp <classes>;<jtds> \
     com.example.appchamsocbenhnhan.DuLieuMau

# 4. Kiểm trước khi đổi: 20 bài truy vết nguồn gốc phải xanh
java -Dhomecare.testdb=HomeCareDB_moi -cp <classes>;<jtds>;<junit> \
     org.junit.runner.JUnitCore com.example.appchamsocbenhnhan.NguonGocDuLieuTest

# 5. Đổi tên hoán vị. Giữ bản cũ lại, đừng xoá ngay
sqlcmd -S localhost -E -b -Q "
  ALTER DATABASE HomeCareDB     SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
  ALTER DATABASE HomeCareDB     MODIFY NAME = HomeCareDB_cu;
  ALTER DATABASE HomeCareDB_cu  SET MULTI_USER;
  ALTER DATABASE HomeCareDB_moi SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
  ALTER DATABASE HomeCareDB_moi MODIFY NAME = HomeCareDB;
  ALTER DATABASE HomeCareDB     SET MULTI_USER;"
```

### Bốn cái bẫy, đều đã dính thật

1. **Câu `USE HomeCareDB;` trong tệp đè lên tham số `-d`.** 13 trong 19 tệp mở
   đầu bằng câu ấy, nên dù gõ `-d HomeCareDB_moi` thì tệp vẫn chạy thẳng vào
   `HomeCareDB`. Phải đổi hẳn tên trong bản sao của từng tệp trước khi chạy.
2. **`sqlcmd` đọc stdin.** Trong vòng lặp `while read f`, nó nuốt sạch danh
   sách tệp nên vòng lặp chỉ chạy tệp đầu rồi lặp lại. Mọi lệnh `sqlcmd` trong
   vòng lặp phải có `< /dev/null`.
3. **Thiếu `-f 65001` là hỏng dấu tiếng Việt.** Các tệp seed và migration có
   dấu; không có cờ này thì `sqlcmd` đọc theo bảng mã hệ thống và mọi dấu biến
   thành ký tự vô nghĩa. Lệnh vẫn chạy xong, vẫn báo thành công.
4. **Dùng `-b`, nếu không tệp lỗi vẫn in "hoàn tất".** Không có `-b` thì
   `sqlcmd` bỏ qua lỗi và chạy tiếp tới câu `PRINT` cuối cùng.

### Làm mới dữ liệu "hôm nay" trước khi trình diễn

Một phần dữ liệu mẫu gắn chặt với **hôm nay**: ca hôm nay, ca đang diễn ra.
Qua nửa đêm là những ca ấy thành ca của hôm qua, và trang chủ của điều dưỡng
viên lại trống. Đó là tính chất cố hữu, không phải lỗi.

```bash
java -cp <classes>;<jtds> com.example.appchamsocbenhnhan.DuLieuMau --bosung
```

Chế độ `--bosung` chỉ lấp lại phần của hôm nay, **không tạo gì mới nếu đã có**.
Chạy ba lần liên tiếp cho đúng một kết quả: số ca, số lượt phân công và số dòng
nhật ký không đổi.

**Đừng chạy lại toàn bộ bộ sinh để lấp.** Mỗi lượt chạy đầy đủ sẽ tạo thêm một
bộ người bệnh mới trùng tên — đúng loại rác mà việc dọn dẹp vừa xoá đi.

Một cái bẫy đã dính thật khi viết bước lấp bù: vòng dò khung giờ gọi
`createSingleShift` trước rồi `assign` sau. Ca đã được tạo và ghi xuống cơ sở dữ
liệu; `assign` mới là cái hỏng, và ca vừa tạo nằm lại vĩnh viễn vì quy tắc
nghiệp vụ không cho xoá dữ liệu ca. Một lượt chạy dò hàng chục khung giờ nhân
năm kế hoạch để lại hàng chục ca mồ côi, vài lượt là có hàng nghìn. Nay bước ấy
**hỏi trước** — đọc xem người chăm sóc và người bệnh có bận khung giờ đó không
— rồi mới tạo.

### Chạy bộ kiểm thử thì KHÔNG trỏ vào cơ sở dữ liệu ứng dụng

Bộ kiểm thử dọn dẹp theo điều kiện chứ không theo danh sách khoá, nên trỏ vào
`HomeCareDB` là nó quét sạch dữ liệu mẫu. Mặc định đã là `HomeCareDB_sach`.

`HomeCareDB_sach` cũng cần dựng lại định kỳ: bảng công đã chốt và ca đã hoàn
thành **không xoá được** — đúng chủ ý thiết kế — nên mỗi lượt chạy chiếm thêm
vài tuần vĩnh viễn, và tới lúc nào đó bài kiểm thử tiền công sẽ hỏng với thông
báo "không còn tuần trống". Dựng lại bằng chính 19 tệp trên, không cần dữ liệu
mẫu vì các bài kiểm thử tự dựng dữ liệu của mình.

---

## 1. Business rules → ràng buộc DB

Thiết kế đi từ nghiệp vụ, không đi từ "cần bảng gì". Bảng dưới là ánh xạ từng quy tắc sang cơ chế bảo vệ cụ thể:

| # | Business rule | Được bảo vệ bởi |
|---|---|---|
| R1 | Một bệnh nhân có nhiều ca chăm sóc | FK `shifts.patient_id → patients` |
| R2 | Một ca chỉ có **tối đa một** caregiver tại một thời điểm | Filtered unique index `uq_sa_active_per_shift` trên `shift_assignments(shift_id) WHERE is_active = 1` |
| R3 | Caregiver **không được nhận 2 ca trùng giờ** | Trigger `tr_shift_assignments_no_overlap` + kiểm tra trong `sp_assign_caregiver` (có `UPDLOCK`) |
| R4 | Caregiver chỉ nhận ca phù hợp kỹ năng | `service_type_required_skills` × `caregiver_skills`, kiểm qua `fn_caregiver_has_required_skills` |
| R5 | Ca đã hoàn thành không được sửa/xoá tuỳ tiện | `shifts.status` state machine + `care_records`/`incidents`/`audit_logs` không cho DELETE ở tầng service |
| R6 | Không xoá vật lý bệnh nhân đã có lịch sử | `patients.status IN ('ACTIVE','INACTIVE')`, `users.deleted_at` (soft delete) |
| R7 | Ca phải có giờ kết thúc sau giờ bắt đầu | `CHECK (end_datetime > start_datetime)` |
| R8 | Từ chối phải có lý do | `CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)` |
| R9 | Mỗi bệnh nhân chỉ có 1 người liên hệ chính, 1 bản đánh giá hiệu lực | Filtered unique index `uq_pc_primary_per_patient`, `uq_ca_current_per_patient` |
| R10 | Giá đã chốt không đổi khi bảng giá tăng | Snapshot `shift_assignments.agreed_rate`, `service_requests.agreed_hourly_rate` |

---

## 2. Sơ đồ quan hệ (ERD)

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : in
    users ||--o| caregivers : "is a"
    users ||--o{ patient_contacts : "family account"
    districts ||--o{ users : lives_in
    districts ||--o{ patients : lives_in
    provinces ||--o{ districts : has

    patients ||--o{ patient_contacts : has
    patients ||--o{ care_assessments : assessed_by
    care_assessments ||--o{ care_assessment_items : contains
    adl_domains ||--o{ care_assessment_items : rates

    patients ||--o{ service_requests : requests
    service_types ||--o{ service_requests : of_type
    service_types ||--o{ service_type_required_skills : requires
    skills ||--o{ service_type_required_skills : required_by
    service_requests ||--o{ service_request_status_history : logs
    service_requests ||--o{ care_plans : produces

    care_plans ||--o{ care_plan_tasks : defines
    care_plans ||--o{ shifts : schedules
    patients ||--o{ shifts : receives

    caregivers ||--o{ caregiver_skills : has
    skills ||--o{ caregiver_skills : held_by
    caregivers ||--o{ caregiver_certificates : holds
    caregivers ||--o{ caregiver_status_history : logs
    caregivers ||--o{ shift_assignments : assigned_to

    shifts ||--o{ shift_assignments : assigned_via
    shifts ||--o| shift_executions : executed_as
    shifts ||--o{ shift_task_records : checklist
    care_plan_tasks ||--o{ shift_task_records : instantiates
    shifts ||--o| care_records : reports
    shifts ||--o{ incidents : may_have
    shifts ||--o| shift_handovers : hands_over
    incidents ||--o{ incident_updates : tracked_by

    users ||--o{ notifications : receives
    users ||--o{ audit_logs : performs
```

### Luồng dữ liệu chính

```
service_request (PENDING → APPROVED)
        ↓
care_plan (v1, v2…) ──→ care_plan_tasks (mẫu checklist)
        ↓
shifts (CREATED → ASSIGNED → ACCEPTED → IN_PROGRESS → COMPLETED)
        ↓
shift_assignments ──→ shift_executions (check-in/out)
        ↓                    ↓
   care_records        shift_task_records (checklist thực tế)
        ↓
  incidents / shift_handovers
```

---

## 3. State machine

**`shifts.status`** — chuyển trạng thái hợp lệ (enforce ở service layer, `CHECK` chỉ giới hạn tập giá trị):

```
CREATED ──→ ASSIGNED ──→ ACCEPTED ──→ IN_PROGRESS ──→ COMPLETED
   │            │             │              │
   └────────────┴─────────────┴──────────────┴──→ CANCELLED
```
Caregiver từ chối → `shift_assignments.status = REJECTED`, `is_active = 0`, ca quay về `CREATED` để điều phối viên phân công lại. Không cho phép `COMPLETED → *`.

**`service_requests.status`:** `PENDING → ASSESSING → APPROVED → SCHEDULED → ACTIVE → COMPLETED`, nhánh phụ `REJECTED` / `CANCELLED`.

**`incidents.status`:** `OPEN → INVESTIGATING → RESOLVED → CLOSED`.

Mọi lần chuyển trạng thái quan trọng đều ghi vào bảng history riêng (`service_request_status_history`, `incident_updates`, `caregiver_status_history`) — **current state** nằm ở cột `status`, **history** nằm ở bảng riêng.

---

## 4. Ánh xạ 45 chức năng → bảng

| Nhóm | Chức năng | Bảng chính |
|---|---|---|
| I. Tài khoản | 1–5 | `users`, `roles`, `user_roles`, `password_reset_tokens` |
| II. Người bệnh | 6–11 | `patients`, `patient_contacts`, (lịch sử: `shifts` + `care_records`) |
| III. Nhu cầu & dịch vụ | 12–16 | `care_assessments`, `care_assessment_items`, `adl_domains`, `service_types`, `service_requests`, `service_request_status_history` |
| IV. Caregiver | 17–22 | `caregivers`, `skills`, `caregiver_skills`, `caregiver_certificates`, `caregiver_status_history` |
| V. Lịch & phân công | 23–30 | `care_plans`, `care_plan_tasks`, `shifts`, `shift_assignments` |
| VI. Thực hiện ca | 31–36 | `shift_assignments`, `shift_executions`, `shift_task_records`, `care_records` |
| VII. Sự cố & bàn giao | 37–41 | `incidents`, `incident_updates`, `shift_handovers` |
| VIII. Người nhà | 42–45 | `patient_contacts.can_view_care` + view `v_shift_schedule`, `v_shift_report` |
| Hỗ trợ | — | `notifications`, `audit_logs`, `provinces`, `districts` |

---

## 5. Các quyết định thiết kế đáng chú ý

**Tách `shifts` và `shift_assignments`.** Ca chăm sóc tồn tại độc lập với việc ai làm ca đó. Đổi caregiver = đánh dấu bản ghi cũ `is_active = 0, status = 'REPLACED'` rồi tạo bản ghi mới → giữ nguyên lịch sử "ai đã từng được phân công, ai từ chối vì lý do gì".

**Phi chuẩn hoá có chủ đích (2 chỗ).**
1. `shift_assignments.start_datetime/end_datetime` copy từ `shifts`. Lý do: trigger chống trùng giờ cần so sánh trực tiếp trên một bảng; nếu phải JOIN sang `shifts` trong trigger thì logic và khoá đều phức tạp hơn. Đổi lịch ca phải cập nhật cả hai (làm trong cùng transaction).
2. `care_records.patient_id` copy từ `shifts`. Lý do: truy vấn lịch sử tình trạng theo bệnh nhân là truy vấn nóng nhất của màn hình người nhà; tránh JOIN qua `shifts` mỗi lần.

**Không lưu dữ liệu tính được.** Không có cột `duration_hours` trong `shifts` (tính `end - start` trong view `v_shift_schedule`), không lưu "số việc đã hoàn thành" trong `shift_handovers` (đếm từ `shift_task_records`).

**Có snapshot khi cần.** `agreed_rate` được chốt tại thời điểm phân công. Bảng giá tăng về sau không làm sai lệch các ca đã hoàn thành.

**Care plan và care assessment đều có `version_no`.** Bệnh nhân được đánh giá lại → tạo version mới, version cũ giữ nguyên để truy vết. Filtered unique index đảm bảo chỉ một bản `is_current = 1` / `status = 'ACTIVE'`.

**Phạm vi y tế được giữ hẹp.** Đây là app vận hành, không phải EMR. Không có bệnh án, xét nghiệm, chẩn đoán, đơn thuốc. Chỉ số sinh tồn trong `care_records` giới hạn ở huyết áp / mạch / nhiệt độ vì checklist chăm sóc có mục "đo huyết áp" — không mở rộng thêm.

**Tiền dùng `DECIMAL(18,2)`**, không dùng `FLOAT`/`REAL`. Mật khẩu chỉ lưu `password_hash` (BCrypt).

---

## 6. Index và lý do

| Index | Phục vụ truy vấn |
|---|---|
| `ix_sa_caregiver_time` (filtered `is_active = 1`) | Lịch của caregiver theo ngày + kiểm tra trùng ca |
| `ix_shifts_patient_time` | Lịch chăm sóc của bệnh nhân (màn hình người nhà) |
| `ix_shifts_status_time` | Dashboard điều phối: ca chưa phân công / sắp tới |
| `ix_cr_patient_time` | Lịch sử tình trạng bệnh nhân |
| `ix_inc_patient_time`, `ix_inc_status` | Lịch sử sự cố, hàng đợi sự cố chưa xử lý |
| `ix_notif_user` | Chuông thông báo (lọc `is_read`) |
| `ix_cgc_caregiver` | Cảnh báo chứng chỉ sắp hết hạn |

Không index tràn lan: các bảng danh mục nhỏ (`roles`, `skills`, `adl_domains`) chỉ có PK + UNIQUE.

---

## 7. Xử lý concurrency

Kịch bản race condition: hai điều phối viên cùng gán caregiver Huy cho hai ca trùng giờ. Cả hai cùng đọc "Huy rảnh" rồi cùng ghi.

Ba lớp bảo vệ, từ ngoài vào trong:
1. **Service layer** (`@Transactional`) — kiểm tra nghiệp vụ, sinh thông báo, ghi audit log trong cùng một transaction.
2. **Stored proc `sp_assign_caregiver`** — `UPDLOCK, HOLDLOCK` trên dòng `shifts` và tập `shift_assignments` liên quan, giữ khoá đến hết transaction nên request thứ hai phải chờ.
3. **Trigger `tr_shift_assignments_no_overlap`** — chốt chặn cuối. Kể cả khi có ai đó INSERT thẳng vào DB, ràng buộc vẫn không bị phá.

Ranh giới trách nhiệm: DB lo PK/FK/UNIQUE/CHECK/transaction và các bất biến không được phép sai; Spring Boot lo workflow, phân quyền, matching, thông báo.

### Kết quả test ràng buộc (đã chạy thật)

| Tình huống | Kết quả |
|---|---|
| Caregiver nhận 2 ca trùng giờ | Bị chặn — lỗi 50001 từ trigger |
| Gán caregiver thiếu kỹ năng bắt buộc | Bị chặn — lỗi 50013 từ `sp_assign_caregiver` |
| Ca có giờ kết thúc trước giờ bắt đầu | Bị chặn — `CHECK ck_shift_time` |
| Một ca có 2 caregiver đang hiệu lực | Bị chặn — `uq_sa_active_per_shift` |
| Đổi caregiver hợp lệ | Thành công — bản ghi cũ thành `REPLACED/is_active=0`, bản mới snapshot đúng đơn giá mới, notification + audit log sinh trong cùng transaction |

**Một bài học từ lần test:** khi tạo ca rồi gán caregiver bằng 2 câu lệnh rời, trigger rollback câu gán nhưng câu tạo ca **đã commit** → còn lại ca mồ côi. Nghiệp vụ "tạo ca + phân công" phải nằm trong **cùng một transaction** ở tầng service (`@Transactional`), không dựa vào việc trigger tự dọn.

---

## 8. Việc còn lại khi lên Spring Boot

- Enum trong Java phải khớp đúng tập giá trị trong `CHECK` constraint (hoặc sinh ngược từ DB).
- Bảng `flyway`/`liquibase` để version hoá schema thay vì chạy tay file `.sql`.
- Sinh `patient_code` / `request_code` / `incident_code` bằng sequence hoặc format `BN` + số thứ tự — hiện đang để service tự sinh.
- Nếu cần xuất hoá đơn: thêm `invoices` + `invoice_items` tham chiếu `shift_assignments.agreed_rate` (chưa có trong MVP vì không nằm trong 45 chức năng).
