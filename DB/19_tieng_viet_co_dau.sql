/* ============================================================================
   19 - Tra lai dau tieng Viet cho du lieu seed

   Tep 02_seed_data.sql duoc viet KHONG DAU ngay tu dau: ca tep khong co lay
   mot ky tu nao ngoai ASCII. Vi vay moi man hinh lay du lieu tu seed deu hien
   ra chu khong dau — "Cham soc nguoi cao tuoi", "Le Van An", "Dieu duong
   vien" — trong khi toan bo chuoi trong ma nguon ung dung deu co dau day du.

   Tep 02_seed_data.sql cung da duoc sua rieng, de lan dung lai co so du lieu
   sau nay dung ngay tu dau. Migration nay sua du lieu DANG CO.

   CHAY LAI BAO NHIEU LAN CUNG DUOC:
     - bang co ma on dinh thi doi chieu theo ma
     - bang khong co ma thi doi chieu theo dung chuoi cu, nen sau lan dau
       khong con dong nao khop

   PHAI CHAY VOI -f 65001, neu khong sqlcmd se doc tep theo bang ma he thong
   va chinh cac dau tieng Viet trong tep nay se bi hong khi nap vao.

   Chay bang:
     sqlcmd -S localhost -d <ten_CSDL> -E -b -f 65001 -i 19_tieng_viet_co_dau.sql

   CO Y KHONG CO "USE HomeCareDB" o day: cau USE ben trong tep se de len tham
   so -d, nen tep chay vao dung mot CSDL bat ke nguoi chay go gi.
============================================================================ */
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
GO

DECLARE @n INT = 0;


/* ---------- Doi chieu theo ma on dinh ---------- */
UPDATE roles SET role_name = N'Quản trị hệ thống' WHERE role_code = N'ADMIN' AND role_name <> N'Quản trị hệ thống';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Quản lý toàn bộ hệ thống' WHERE role_code = N'ADMIN' AND description <> N'Quản lý toàn bộ hệ thống';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Điều phối viên' WHERE role_code = N'COORDINATOR' AND role_name <> N'Điều phối viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên' WHERE role_code = N'COORDINATOR' AND description <> N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Điều dưỡng viên' WHERE role_code = N'CAREGIVER' AND role_name <> N'Điều dưỡng viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Nhận ca, chăm sóc, ghi nhận kết quả' WHERE role_code = N'CAREGIVER' AND description <> N'Nhận ca, chăm sóc, ghi nhận kết quả';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Người nhà' WHERE role_code = N'FAMILY' AND role_name <> N'Người nhà';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Theo dõi lịch và tình trạng chăm sóc' WHERE role_code = N'FAMILY' AND description <> N'Theo dõi lịch và tình trạng chăm sóc';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc người cao tuổi' WHERE skill_code = N'ELDERLY_CARE' AND skill_name <> N'Chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc người bệnh đột quỵ' WHERE skill_code = N'STROKE_CARE' AND skill_name <> N'Chăm sóc người bệnh đột quỵ';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Hỗ trợ vệ sinh cá nhân' WHERE skill_code = N'PERSONAL_HYGIENE' AND skill_name <> N'Hỗ trợ vệ sinh cá nhân';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Hỗ trợ vận động' WHERE skill_code = N'MOBILITY_ASSIST' AND skill_name <> N'Hỗ trợ vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc sau phẫu thuật' WHERE skill_code = N'POST_SURGERY' AND skill_name <> N'Chăm sóc sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Sơ cứu cơ bản' WHERE skill_code = N'FIRST_AID' AND skill_name <> N'Sơ cứu cơ bản';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc cơ bản' WHERE service_code = N'BASIC_CARE' AND service_name <> N'Chăm sóc cơ bản';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Hỗ trợ sinh hoạt hằng ngày' WHERE service_code = N'BASIC_CARE' AND description <> N'Hỗ trợ sinh hoạt hằng ngày';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc người cao tuổi' WHERE service_code = N'ELDERLY_CARE' AND service_name <> N'Chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Chăm sóc chuyên biệt người cao tuổi' WHERE service_code = N'ELDERLY_CARE' AND description <> N'Chăm sóc chuyên biệt người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc sau phẫu thuật' WHERE service_code = N'POST_SURGERY' AND service_name <> N'Chăm sóc sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Theo dõi hồi phục sau mổ' WHERE service_code = N'POST_SURGERY' AND description <> N'Theo dõi hồi phục sau mổ';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Phục hồi chức năng' WHERE service_code = N'REHAB' AND service_name <> N'Phục hồi chức năng';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Hỗ trợ bài tập phục hồi' WHERE service_code = N'REHAB' AND description <> N'Hỗ trợ bài tập phục hồi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc ban đêm' WHERE service_code = N'NIGHT_CARE' AND service_name <> N'Chăm sóc ban đêm';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Trực đêm tại nhà' WHERE service_code = N'NIGHT_CARE' AND description <> N'Trực đêm tại nhà';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Vận động' WHERE domain_code = N'MOBILITY' AND domain_name <> N'Vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Tắm rửa' WHERE domain_code = N'BATHING' AND domain_name <> N'Tắm rửa';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Ăn uống' WHERE domain_code = N'EATING' AND domain_name <> N'Ăn uống';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Mặc quần áo' WHERE domain_code = N'DRESSING' AND domain_name <> N'Mặc quần áo';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Vệ sinh' WHERE domain_code = N'TOILETING' AND domain_name <> N'Vệ sinh';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Uống thuốc' WHERE domain_code = N'MEDICATION' AND domain_name <> N'Uống thuốc';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Quản trị viên' WHERE username = N'admin' AND full_name <> N'Quản trị viên';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'12 Lê Lợi' WHERE username = N'admin' AND address_line <> N'12 Lê Lợi';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Nguyễn Thị Diệu' WHERE username = N'dieuphoi1' AND full_name <> N'Nguyễn Thị Diệu';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'34 Hai Bà Trưng' WHERE username = N'dieuphoi1' AND address_line <> N'34 Hai Bà Trưng';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Lê Văn An' WHERE username = N'cg_an' AND full_name <> N'Lê Văn An';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'56 Xô Viết Nghệ Tĩnh' WHERE username = N'cg_an' AND address_line <> N'56 Xô Viết Nghệ Tĩnh';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Trần Thị Bình' WHERE username = N'cg_binh' AND full_name <> N'Trần Thị Bình';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Phạm Văn Cường' WHERE username = N'cg_cuong' AND full_name <> N'Phạm Văn Cường';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'90 Nguyễn Trãi' WHERE username = N'cg_cuong' AND address_line <> N'90 Nguyễn Trãi';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Nguyễn Thị Hoa' WHERE username = N'nn_hoa' AND full_name <> N'Nguyễn Thị Hoa';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'11 Võ Thị Sáu' WHERE username = N'nn_hoa' AND address_line <> N'11 Võ Thị Sáu';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Kinh nghiệm chăm sóc người cao tuổi' WHERE caregiver_code = N'CG0001' AND bio <> N'Kinh nghiệm chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Chuyên hỗ trợ vệ sinh, vận động' WHERE caregiver_code = N'CG0002' AND bio <> N'Chuyên hỗ trợ vệ sinh, vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Điều dưỡng sau phẫu thuật' WHERE caregiver_code = N'CG0003' AND bio <> N'Điều dưỡng sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET full_name = N'Nguyễn Văn Tâm' WHERE patient_code = N'BN000001' AND full_name <> N'Nguyễn Văn Tâm';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET address_line = N'25 Điện Biên Phủ' WHERE patient_code = N'BN000001' AND address_line <> N'25 Điện Biên Phủ';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET full_name = N'Trần Thị Lan' WHERE patient_code = N'BN000002' AND full_name <> N'Trần Thị Lan';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET address_line = N'47 Cách Mạng Tháng Tám' WHERE patient_code = N'BN000002' AND address_line <> N'47 Cách Mạng Tháng Tám';
SET @n = @n + @@ROWCOUNT;

/* ---------- Doi chieu theo dung chuoi cu ---------- */
UPDATE caregiver_status_history SET reason = N'Khởi tạo hồ sơ' WHERE reason = N'Khoi tao ho so';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET certificate_name = N'Chứng chỉ điều dưỡng' WHERE certificate_name = N'Chung chi dieu duong';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET certificate_name = N'Chứng chỉ sơ cứu nâng cao' WHERE certificate_name = N'Chung chi so cuu nang cao';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET issued_by = N'Trường Cao đẳng Y tế' WHERE issued_by = N'Truong CD Y te';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET issued_by = N'Hội Chữ thập đỏ' WHERE issued_by = N'Hoi Chu thap do';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Nguyễn Thị Hoa' WHERE full_name = N'Nguyen Thi Hoa';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Nguyễn Văn Long' WHERE full_name = N'Nguyen Van Long';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Trần Văn Nam' WHERE full_name = N'Tran Van Nam';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessments SET summary = N'Người bệnh cần hỗ trợ vận động và vệ sinh cá nhân.' WHERE summary = N'Nguoi benh can ho tro van dong va ve sinh ca nhan.';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessment_items SET note = N'Đi lại cần người dìu' WHERE note = N'Di lai can nguoi dua';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessment_items SET note = N'Cần nhắc nhở giờ uống thuốc' WHERE note = N'Can nhac nho gio uong thuoc';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Tiếp nhận yêu cầu' WHERE note = N'Tiep nhan yeu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Đánh giá nhu cầu' WHERE note = N'Danh gia nhu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Duyệt yêu cầu' WHERE note = N'Duyet yeu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Đã lên lịch tháng 9' WHERE note = N'Da len lich thang 9';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plans SET goal = N'Duy trì vận động, hỗ trợ sinh hoạt hằng ngày' WHERE goal = N'Duy tri van dong, ho tro sinh hoat hang ngay';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Hỗ trợ ăn uống' WHERE task_name = N'Ho tro an uong';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Hỗ trợ tắm rửa' WHERE task_name = N'Ho tro tam rua';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Đo huyết áp' WHERE task_name = N'Do huyet ap';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Bài tập vận động' WHERE task_name = N'Bai tap van dong';
SET @n = @n + @@ROWCOUNT;

PRINT N'Migration 19: da sua ' + CAST(@n AS NVARCHAR(10)) + N' gia tri.';
GO
