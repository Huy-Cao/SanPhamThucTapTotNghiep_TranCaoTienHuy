/* =========================================================================
   Migration 11 — CN-55: XAC THUC VI TRI KHI BAT DAU VA KET THUC CA

   Can cu nghiep vu:
     Chuan xac thuc chuyen tham (Electronic Visit Verification) doi ghi lai
     SAU thong tin cho moi lan cham soc: loai dich vu, nguoi duoc cham soc,
     ngay, VI TRI noi cung cap dich vu, nguoi cung cap, gio bat dau va gio
     ket thuc. He thong da co nam thong tin dau; tep nay bo sung thong tin
     con thieu la vi tri.

   Ba quyet dinh thiet ke quan trong, deu di nguoc truc giac "cu chan cho
   chac":

   1. CHI ghi vi tri o hai thoi diem BAT DAU va KET THUC ca, khong theo doi
      lien tuc. Chuan EVV cung noi ro khong duoc dung de theo doi nguoi lao
      dong giua cac ca. Dieu nay giu dung nguyen tac da dat ra o CN-73: gia
      dinh khong nhin thay vi tri nguoi cham soc.

   2. KHONG CHAN khi vi tri sai hoac khong lay duoc. GPS hong trong nha, o
      khu nha cao tang, o vung song yeu, va tren may cu. Chan cham cong vi
      GPS hong la chan luon viec cham soc — nguoi benh la ben chiu thiet.
      Thay vao do: ghi lai duoc gi ghi nay, danh dau trang thai, BAT BUOC
      neu ly do, va bao dieu phoi vien de co nguoi xem.

   3. Ghi lai ca DO CHINH XAC ma thiet bi bao. Mot toa do kem sai so 500m
      thi khong xac thuc duoc gi. Ghi lai de nguoi doc biet con so dang
      xem dang tin toi dau, thay vi tuong la da xac thuc.

   An toan du lieu:
     - Chi THEM cot moi, tat ca deu NULL duoc. Khong sua, khong xoa cot cu.
     - Khong dong toi mot dong du lieu nao dang co.
     - Moi buoc deu co IF NOT EXISTS nen chay lai nhieu lan cho cung ket qua.
     - Quyen da cap o pham vi SCHEMA nen cot moi tu dong duoc phu.
   ========================================================================= */

/* Chon dung co so du lieu truoc khi chay.
   Chin tep truoc deu co dong nay, ba tep cuoi thi khong — chay theo
   dung huong dan "chay lan luot 12 tep" thi ba tep nay roi vao co so
   du lieu dang duoc chon san, thuong la master, va bao loi khong tim
   thay bang. */
USE HomeCareDB;
GO

SET NOCOUNT ON;
GO

PRINT '--- Migration 11: xac thuc vi tri chuyen tham (CN-55) ---';
GO

DECLARE @p_before INT, @e_before INT;
SELECT @p_before = COUNT(*) FROM patients;
SELECT @e_before = COUNT(*) FROM shift_executions;
PRINT 'TRUOC: patients = ' + CAST(@p_before AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@e_before AS VARCHAR(20));
GO

/* -------------------------------------------------------------------------
   1. Toa do nha nguoi benh

   DECIMAL(9,6) du cho do chinh xac khoang 0,1 met — thua cho muc dich nay.
   De NULL vi rat nhieu ho so se khong bao gio co toa do, va do la binh
   thuong: khong co toa do thi khong xac thuc duoc, chu khong phai la loi.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.patients') AND name = 'latitude')
BEGIN
    ALTER TABLE patients ADD latitude DECIMAL(9,6) NULL;
    PRINT 'Da them patients.latitude';
END
ELSE PRINT 'Bo qua: patients.latitude da co';
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.patients') AND name = 'longitude')
BEGIN
    ALTER TABLE patients ADD longitude DECIMAL(9,6) NULL;
    PRINT 'Da them patients.longitude';
END
ELSE PRINT 'Bo qua: patients.longitude da co';
GO

/* Toa do phai nam trong khoang hop le cua Trai Dat, va phai co du ca hai
   thanh phan. Mot nua toa do thi vo nghia va se lam sai moi phep tinh
   khoang cach ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_patients_geo')
BEGIN
    ALTER TABLE patients ADD CONSTRAINT ck_patients_geo CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)
    );
    PRINT 'Da them rang buoc ck_patients_geo';
END
ELSE PRINT 'Bo qua: ck_patients_geo da co';
GO

/* -------------------------------------------------------------------------
   2. Vi tri ghi nhan luc bat dau va luc ket thuc ca
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.shift_executions') AND name = 'check_in_lat')
BEGIN
    ALTER TABLE shift_executions ADD
        check_in_lat        DECIMAL(9,6)  NULL,
        check_in_lng        DECIMAL(9,6)  NULL,
        check_in_accuracy_m INT           NULL,   -- ban kinh sai so thiet bi bao
        check_in_distance_m INT           NULL,   -- cach nha nguoi benh bao xa
        check_in_loc_status VARCHAR(20)   NULL,
        check_out_lat        DECIMAL(9,6) NULL,
        check_out_lng        DECIMAL(9,6) NULL,
        check_out_accuracy_m INT          NULL,
        check_out_distance_m INT          NULL,
        check_out_loc_status VARCHAR(20)  NULL,
        location_note        NVARCHAR(500) NULL;  -- ly do khi vi tri khong khop
    PRINT 'Da them 11 cot vi tri vao shift_executions';
END
ELSE PRINT 'Bo qua: cot vi tri da co trong shift_executions';
GO

/* Trang thai xac thuc vi tri. De NULL cho toan bo du lieu cu — nhung ca da
   lam truoc khi co chuc nang nay khong the co vi tri, va gan cho chung mot
   trang thai gia se lam sai moi bao cao doi soat ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_loc_status')
BEGIN
    ALTER TABLE shift_executions ADD CONSTRAINT ck_se_loc_status CHECK (
        (check_in_loc_status IS NULL OR check_in_loc_status IN
            ('VERIFIED','OUT_OF_RANGE','LOW_ACCURACY','NO_LOCATION','NO_PATIENT_COORDS','MOCKED'))
        AND
        (check_out_loc_status IS NULL OR check_out_loc_status IN
            ('VERIFIED','OUT_OF_RANGE','LOW_ACCURACY','NO_LOCATION','NO_PATIENT_COORDS','MOCKED'))
    );
    PRINT 'Da them rang buoc ck_se_loc_status';
END
ELSE PRINT 'Bo qua: ck_se_loc_status da co';
GO

/* Toa do ghi nhan cung phai hop le neu co. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_geo_range')
BEGIN
    ALTER TABLE shift_executions ADD CONSTRAINT ck_se_geo_range CHECK (
        (check_in_lat  IS NULL OR check_in_lat  BETWEEN -90 AND 90)
        AND (check_in_lng  IS NULL OR check_in_lng  BETWEEN -180 AND 180)
        AND (check_out_lat IS NULL OR check_out_lat BETWEEN -90 AND 90)
        AND (check_out_lng IS NULL OR check_out_lng BETWEEN -180 AND 180)
        AND (check_in_accuracy_m  IS NULL OR check_in_accuracy_m  >= 0)
        AND (check_out_accuracy_m IS NULL OR check_out_accuracy_m >= 0)
        AND (check_in_distance_m  IS NULL OR check_in_distance_m  >= 0)
        AND (check_out_distance_m IS NULL OR check_out_distance_m >= 0)
    );
    PRINT 'Da them rang buoc ck_se_geo_range';
END
ELSE PRINT 'Bo qua: ck_se_geo_range da co';
GO

/* Vi tri khong khop thi BAT BUOC co ly do. Cung mot nguyen tac voi lieu
   thuoc khong cho dung: mot khoang trong khong loi giai thich la thu khong
   the doi chieu duoc ve sau.
   Chi ap dung cho ban ghi MOI — du lieu cu co ca hai cot deu NULL nen menh
   de dau tien luon dung, khong dong nao bi vi pham. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_loc_needs_note')
BEGIN
    ALTER TABLE shift_executions WITH NOCHECK ADD CONSTRAINT ck_se_loc_needs_note CHECK (
        (check_in_loc_status IS NULL OR check_in_loc_status = 'VERIFIED'
            OR location_note IS NOT NULL)
    );
    PRINT 'Da them rang buoc ck_se_loc_needs_note';
END
ELSE PRINT 'Bo qua: ck_se_loc_needs_note da co';
GO

/* -------------------------------------------------------------------------
   3. View doi soat: nhung ca co vi tri dang ngo
   Khong luu ket qua, tinh luc doc — dung nguyen tac khong luu du lieu tinh duoc.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.v_visit_location_review', 'V') IS NOT NULL
    DROP VIEW dbo.v_visit_location_review;
GO
CREATE VIEW v_visit_location_review AS
SELECT
    e.execution_id,
    e.shift_id,
    s.patient_id,
    p.full_name           AS patient_name,
    a.caregiver_id,
    e.check_in_at,
    e.check_out_at,
    e.check_in_loc_status,
    e.check_in_distance_m,
    e.check_in_accuracy_m,
    e.check_out_loc_status,
    e.check_out_distance_m,
    e.location_note
FROM shift_executions e
JOIN shifts s              ON s.shift_id = e.shift_id
JOIN patients p            ON p.patient_id = s.patient_id
JOIN shift_assignments a   ON a.assignment_id = e.assignment_id
WHERE e.check_in_loc_status IS NOT NULL
  AND e.check_in_loc_status <> 'VERIFIED';
GO

DECLARE @p_after INT, @e_after INT;
SELECT @p_after = COUNT(*) FROM patients;
SELECT @e_after = COUNT(*) FROM shift_executions;
PRINT 'SAU:   patients = ' + CAST(@p_after AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@e_after AS VARCHAR(20));
PRINT 'So dong phai KHONG doi — tep nay chi them cot.';
GO

PRINT '--- Migration 11 hoan tat ---';
GO
