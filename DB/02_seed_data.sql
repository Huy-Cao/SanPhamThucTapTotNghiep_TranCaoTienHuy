/* =========================================================================
   SEED DATA - du lieu danh muc + du lieu mau de test
   File : 02_seed_data.sql  (chay sau 01_schema_sqlserver.sql)
   Luu y: password_hash duoi day la BCrypt cua chuoi "123456" - chi dung DEV.

   PHAI CHAY VOI -f 65001. Tep nay co dau tieng Viet; khong co -f 65001 thi
   sqlcmd doc tep theo bang ma he thong va moi dau se bi hong khi nap vao, ra
   dung nhung chuoi vo nghia kieu "Chm sc ngi cao tui".
     sqlcmd -S localhost -d <ten_CSDL> -E -b -f 65001 -i 02_seed_data.sql
   ========================================================================= */
USE HomeCareDB;
GO

/* Bat buoc cho filtered index: sqlcmd mac dinh de QUOTED_IDENTIFIER OFF */
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO
SET NOCOUNT ON;
GO

/* ---------- Dia gioi ---------- */
/* Ten CHINH THUC, dung y het trong danh muc 63 tinh o migration 17.
   Viet khac di thi 17 se coi la tinh khac va chen them mot dong nua. */
INSERT INTO provinces (province_name) VALUES
    (N'Thành phố Hồ Chí Minh'), (N'Thành phố Hà Nội');

INSERT INTO districts (province_id, district_name) VALUES
    (1, N'Quận 1'), (1, N'Quận 3'), (1, N'Quận Bình Thạnh'), (1, N'Quận Gò Vấp'),
    (2, N'Quận Ba Đình'), (2, N'Quận Cầu Giấy');
GO

/* ---------- Role ---------- */
INSERT INTO roles (role_code, role_name, description) VALUES
    ('ADMIN',       N'Quản trị hệ thống',  N'Quản lý toàn bộ hệ thống'),
    ('COORDINATOR', N'Điều phối viên',     N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên'),
    ('CAREGIVER',   N'Điều dưỡng viên',    N'Nhận ca, chăm sóc, ghi nhận kết quả'),
    ('FAMILY',      N'Người nhà',          N'Theo dõi lịch và tình trạng chăm sóc');
GO

/* ---------- Skill ---------- */
INSERT INTO skills (skill_code, skill_name) VALUES
    ('ELDERLY_CARE',    N'Chăm sóc người cao tuổi'),
    ('STROKE_CARE',     N'Chăm sóc người bệnh đột quỵ'),
    ('PERSONAL_HYGIENE',N'Hỗ trợ vệ sinh cá nhân'),
    ('MOBILITY_ASSIST', N'Hỗ trợ vận động'),
    ('POST_SURGERY',    N'Chăm sóc sau phẫu thuật'),
    ('FIRST_AID',       N'Sơ cứu cơ bản');
GO

/* ---------- Loai dich vu ---------- */
INSERT INTO service_types (service_code, service_name, description, default_hourly_rate) VALUES
    ('BASIC_CARE',   N'Chăm sóc cơ bản',        N'Hỗ trợ sinh hoạt hằng ngày',        80000.00),
    ('ELDERLY_CARE', N'Chăm sóc người cao tuổi',N'Chăm sóc chuyên biệt người cao tuổi',100000.00),
    ('POST_SURGERY', N'Chăm sóc sau phẫu thuật',N'Theo dõi hồi phục sau mổ',          150000.00),
    ('REHAB',        N'Phục hồi chức năng',     N'Hỗ trợ bài tập phục hồi',           130000.00),
    ('NIGHT_CARE',   N'Chăm sóc ban đêm',       N'Trực đêm tại nhà',                  120000.00);
GO

/* Ky nang bat buoc cho tung dich vu */
INSERT INTO service_type_required_skills (service_type_id, skill_id) VALUES
    (1, 3),          -- Basic care         -> Personal hygiene
    (2, 1), (2, 3),  -- Elderly care       -> Elderly care + hygiene
    (3, 5), (3, 6),  -- Post surgery       -> Post surgery + first aid
    (4, 4),          -- Rehab              -> Mobility assist
    (5, 1);          -- Night care         -> Elderly care
GO

/* ---------- Linh vuc danh gia ADL ---------- */
INSERT INTO adl_domains (domain_code, domain_name, display_order) VALUES
    ('MOBILITY',   N'Vận động',        1),
    ('BATHING',    N'Tắm rửa',         2),
    ('EATING',     N'Ăn uống',         3),
    ('DRESSING',   N'Mặc quần áo',     4),
    ('TOILETING',  N'Vệ sinh',         5),
    ('MEDICATION', N'Uống thuốc',      6);
GO

/* ---------- Tai khoan ---------- */
DECLARE @pwd VARCHAR(100) = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy';

INSERT INTO users (username, email, password_hash, full_name, phone, address_line, district_id) VALUES
    ('admin',    'admin@homecare.vn',    @pwd, N'Quản trị viên',      '0900000001', N'12 Lê Lợi',      1),
    ('dieuphoi1','coord1@homecare.vn',   @pwd, N'Nguyễn Thị Diệu',    '0900000002', N'34 Hai Bà Trưng',2),
    ('cg_an',    'an.cg@homecare.vn',    @pwd, N'Lê Văn An',          '0900000011', N'56 Xô Viết Nghệ Tĩnh',     3),
    ('cg_binh',  'binh.cg@homecare.vn',  @pwd, N'Trần Thị Bình',      '0900000012', N'78 Quang Trung', 4),
    ('cg_cuong', 'cuong.cg@homecare.vn', @pwd, N'Phạm Văn Cường',     '0900000013', N'90 Nguyễn Trãi', 2),
    ('nn_hoa',   'hoa.family@gmail.com', @pwd, N'Nguyễn Thị Hoa',     '0900000021', N'11 Võ Thị Sáu',  2);
GO

INSERT INTO user_roles (user_id, role_id) VALUES
    (1, 1),          -- admin
    (2, 2),          -- coordinator
    (3, 3), (4, 3), (5, 3),   -- caregivers
    (6, 4);          -- family
GO

/* ---------- Caregiver ---------- */
INSERT INTO caregivers (user_id, caregiver_code, hire_date, years_of_exp, hourly_rate, status, bio) VALUES
    (3, 'CG0001', '2023-03-01', 5, 110000.00, 'AVAILABLE', N'Kinh nghiệm chăm sóc người cao tuổi'),
    (4, 'CG0002', '2024-01-15', 3, 100000.00, 'AVAILABLE', N'Chuyên hỗ trợ vệ sinh, vận động'),
    (5, 'CG0003', '2022-06-10', 7, 150000.00, 'AVAILABLE', N'Điều dưỡng sau phẫu thuật');
GO

INSERT INTO caregiver_skills (caregiver_id, skill_id, proficiency) VALUES
    (1, 1, 'ADVANCED'), (1, 3, 'INTERMEDIATE'), (1, 4, 'BASIC'),
    (2, 3, 'ADVANCED'), (2, 4, 'INTERMEDIATE'),
    (3, 5, 'ADVANCED'), (3, 6, 'ADVANCED'), (3, 2, 'INTERMEDIATE'), (3, 1, 'BASIC');
GO

INSERT INTO caregiver_status_history (caregiver_id, from_status, to_status, effective_from, changed_by, reason) VALUES
    (1, NULL, 'AVAILABLE', '2023-03-01T08:00:00', 1, N'Khởi tạo hồ sơ'),
    (2, NULL, 'AVAILABLE', '2024-01-15T08:00:00', 1, N'Khởi tạo hồ sơ'),
    (3, NULL, 'AVAILABLE', '2022-06-10T08:00:00', 1, N'Khởi tạo hồ sơ');
GO

INSERT INTO caregiver_certificates (caregiver_id, certificate_name, issued_by, issue_date, expiry_date) VALUES
    (1, N'Chứng chỉ điều dưỡng',    N'Trường Cao đẳng Y tế',        '2022-06-01', '2027-06-01'),
    (3, N'Chứng chỉ sơ cứu nâng cao', N'Hội Chữ thập đỏ',     '2023-02-01', '2026-02-01');
GO

/* ---------- Benh nhan + nguoi lien he ---------- */
INSERT INTO patients (patient_code, full_name, date_of_birth, gender, phone, address_line, district_id, created_by) VALUES
    ('BN000001', N'Nguyễn Văn Tâm',  '1945-05-20', 'MALE',   '0911000001', N'25 Điện Biên Phủ', 3, 2),
    ('BN000002', N'Trần Thị Lan',    '1950-11-02', 'FEMALE', '0911000002', N'47 Cách Mạng Tháng Tám',  2, 2);
GO

INSERT INTO patient_contacts (patient_id, user_id, full_name, relationship, phone, is_primary) VALUES
    (1, 6,    N'Nguyễn Thị Hoa', 'DAUGHTER', '0900000021', 1),
    (1, NULL, N'Nguyễn Văn Long','SON',      '0911000091', 0),
    (2, NULL, N'Trần Văn Nam',   'SON',      '0911000092', 1);
GO

/* ---------- Danh gia nhu cau ---------- */
INSERT INTO care_assessments (patient_id, version_no, assessed_by, summary) VALUES
    (1, 1, 2, N'Người bệnh cần hỗ trợ vận động và vệ sinh cá nhân.');

INSERT INTO care_assessment_items (assessment_id, domain_id, level_code, note) VALUES
    (1, 1, 'NEEDS_ASSISTANCE',  N'Đi lại cần người dìu'),
    (1, 2, 'NEEDS_ASSISTANCE',  NULL),
    (1, 3, 'INDEPENDENT',       NULL),
    (1, 6, 'NEEDS_SUPERVISION', N'Cần nhắc nhở giờ uống thuốc');
GO

/* ---------- Yeu cau dich vu -> care plan -> ca ---------- */
INSERT INTO service_requests
    (request_code, patient_id, service_type_id, requested_by, start_date, end_date,
     hours_per_day, agreed_hourly_rate, status, approved_by, approved_at)
VALUES
    ('YC000001', 1, 2, 2, '2026-09-01', '2026-09-30', 4.0, 100000.00, 'SCHEDULED', 2, '2026-08-25T09:00:00');

INSERT INTO service_request_status_history (request_id, from_status, to_status, changed_by, note) VALUES
    (1, NULL,       'PENDING',   2, N'Tiếp nhận yêu cầu'),
    (1, 'PENDING',  'ASSESSING', 2, N'Đánh giá nhu cầu'),
    (1, 'ASSESSING','APPROVED',  2, N'Duyệt yêu cầu'),
    (1, 'APPROVED', 'SCHEDULED', 2, N'Đã lên lịch tháng 9');
GO

INSERT INTO care_plans (request_id, patient_id, version_no, effective_from, effective_to, goal, created_by) VALUES
    (1, 1, 1, '2026-09-01', '2026-09-30', N'Duy trì vận động, hỗ trợ sinh hoạt hằng ngày', 2);

INSERT INTO care_plan_tasks (care_plan_id, task_name, is_mandatory, display_order) VALUES
    (1, N'Hỗ trợ ăn uống',    1, 1),
    (1, N'Hỗ trợ tắm rửa',    1, 2),
    (1, N'Đo huyết áp',       1, 3),
    (1, N'Bài tập vận động',  0, 4);
GO

/* 3 ca mau: 01/09 sang, 01/09 chieu, 02/09 sang */
INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, status, created_by) VALUES
    (1, 1, '2026-09-01T08:00:00', '2026-09-01T12:00:00', 'CREATED', 2),
    (1, 1, '2026-09-01T14:00:00', '2026-09-01T18:00:00', 'CREATED', 2),
    (1, 1, '2026-09-02T08:00:00', '2026-09-02T12:00:00', 'CREATED', 2);
GO

/* Phan cong: rate duoc SNAPSHOT tu caregivers.hourly_rate tai thoi diem gan */
INSERT INTO shift_assignments
    (shift_id, caregiver_id, assigned_by, agreed_rate, status, start_datetime, end_datetime)
SELECT s.shift_id, c.caregiver_id, 2, c.hourly_rate, 'PENDING', s.start_datetime, s.end_datetime
FROM shifts s
JOIN caregivers c ON c.caregiver_id = CASE s.shift_id WHEN 1 THEN 1 WHEN 2 THEN 2 ELSE 1 END
WHERE s.shift_id IN (1,2,3);

UPDATE shifts SET status = 'ASSIGNED', updated_at = SYSDATETIME() WHERE shift_id IN (1,2,3);
GO

PRINT N'Seed data hoàn tất.';
GO

/* ---------- Kiem thu rang buoc chong trung ca (bo comment de thu) ----------
   Ca #2 la 14:00-18:00 cua caregiver 2. Gan them caregiver 2 vao 1 ca trung gio
   -> trigger phai bao loi 50001.

INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, status, created_by)
VALUES (1, 2, '2026-09-01T16:00:00', '2026-09-01T20:00:00', 'CREATED', 2);

INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, agreed_rate, status, start_datetime, end_datetime)
VALUES (SCOPE_IDENTITY(), 2, 2, 100000, 'PENDING', '2026-09-01T16:00:00', '2026-09-01T20:00:00');
--------------------------------------------------------------------------- */
