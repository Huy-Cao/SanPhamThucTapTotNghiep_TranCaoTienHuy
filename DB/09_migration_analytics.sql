/* ============================================================================
   09_migration_analytics.sql
   Bo sung nen tang cho: CN-69 canh bao xu huong chi so, CN-70 uoc luong nguy co
   te nga, CN-71 goi y phan cong, CN-72 du bao nhu cau nhan su,
   CN-73 nguoi nha theo doi ca dang dien ra.

   VI SAO FILE NAY RAT NGAN
   Nam chuc nang tren deu la SUY RA tu du lieu da co, khong phai du lieu moi.
   Nguyen tac cua du an la khong luu du lieu tinh duoc, nen tat ca tinh luc doc
   chu khong luu vao bang. Neu luu, moi lan doi cach tinh la toan bo so cu lech
   voi so moi ma khong ai biet.

   Viec duy nhat can lam o tang co so du lieu: cho phep them mot loai nhac viec.
   Canh bao xu huong chi so dung lai HET co che chong met moi vi canh bao da
   dung o CN-65 — chong gui trung, han muc moi ngay, khoang yen tinh. Viet rieng
   mot co che khac cho canh bao suc khoe la vua thua vua de lech nhau.

   AN TOAN
   Doi rang buoc CHECK la thao tac tren bang DA CO. Chi NOI RONG danh sach gia
   tri cho phep, khong dong tac nao cham vao du lieu. Van kiem tra so dong
   truoc va sau de chac chan.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 09_migration_analytics.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

USE HomeCareDB;
GO

PRINT '=== 09: bat dau ===';
GO

DECLARE @before INT = (SELECT COUNT(*) FROM reminder_log);
PRINT 'So ban ghi nhac viec truoc khi doi: ' + CAST(@before AS VARCHAR(20));
GO

/* ----------------------------------------------------------------------------
   Noi rong danh sach loai nhac viec de nhan them canh bao xu huong chi so.
   Chi chay khi rang buoc hien tai CHUA cho phep gia tri moi.
   ---------------------------------------------------------------------------- */
IF EXISTS (SELECT 1 FROM sys.check_constraints
            WHERE name = 'ck_rl_type'
              AND definition NOT LIKE '%VITAL_TREND%')
BEGIN
    ALTER TABLE reminder_log DROP CONSTRAINT ck_rl_type;

    ALTER TABLE reminder_log ADD CONSTRAINT ck_rl_type CHECK (reminder_type IN
        ('SHIFT_UNCONFIRMED','SHIFT_UPCOMING','CERT_EXPIRY','ASSESSMENT_DUE',
         'VITAL_TREND'));

    PRINT 'Da noi rong loai nhac viec: them VITAL_TREND';
END
ELSE
    PRINT 'Loai nhac viec da cho phep VITAL_TREND, bo qua';
GO

DECLARE @after INT = (SELECT COUNT(*) FROM reminder_log);
PRINT 'So ban ghi nhac viec sau khi doi: ' + CAST(@after AS VARCHAR(20));
GO

/* ============================================================================
   VIEW: CHI SO SINH TON THEO THU TU THOI GIAN
   ----------------------------------------------------------------------------
   Gom san phan doc cua CN-69. Chi lay ban ghi CO do chi so — ca khong do gi
   thi khong noi len dieu gi ve xu huong, va de lan vao se lam duong xu huong
   dut quang mot cach vo nghia.
   ============================================================================ */
IF OBJECT_ID('dbo.v_patient_vitals', 'V') IS NOT NULL
    DROP VIEW dbo.v_patient_vitals;
GO
CREATE VIEW dbo.v_patient_vitals
AS
SELECT
    r.patient_id,
    r.care_record_id,
    r.recorded_at,
    r.systolic_bp,
    r.diastolic_bp,
    r.pulse,
    r.temperature_c,
    r.condition_code
FROM care_records r
WHERE r.systolic_bp IS NOT NULL
   OR r.pulse IS NOT NULL
   OR r.temperature_c IS NOT NULL;
GO
PRINT 'Da tao view v_patient_vitals';
GO

/* ============================================================================
   VIEW: NHU CAU CA THEO TUAN
   ----------------------------------------------------------------------------
   Nen cho CN-72. Dem so ca va so gio theo tung tuan, tach rieng phan DA CO
   nguoi va phan CHUA CO nguoi — do moi la con so noi len thieu hut nhan su.
   ============================================================================ */
IF OBJECT_ID('dbo.v_weekly_demand', 'V') IS NOT NULL
    DROP VIEW dbo.v_weekly_demand;
GO
CREATE VIEW dbo.v_weekly_demand
AS
SELECT
    /* Thu Hai cua tuan chua ngay bat dau ca. Dung phep chia lay du tu
       01/01/1900 (mot thu Hai) de khong phu thuoc cai dat DATEFIRST. */
    DATEADD(DAY,
        -(DATEDIFF(DAY, '1900-01-01', CAST(s.start_datetime AS DATE)) % 7),
        CAST(s.start_datetime AS DATE))          AS week_start,
    COUNT(*)                                     AS total_shifts,
    SUM(CASE WHEN s.status = 'CREATED' THEN 1 ELSE 0 END) AS unassigned_shifts,
    SUM(DATEDIFF(MINUTE, s.start_datetime, s.end_datetime)) / 60.0 AS total_hours,
    SUM(CASE WHEN s.status = 'CREATED'
             THEN DATEDIFF(MINUTE, s.start_datetime, s.end_datetime)
             ELSE 0 END) / 60.0                  AS unassigned_hours
FROM shifts s
WHERE s.status <> 'CANCELLED'
GROUP BY DATEADD(DAY,
        -(DATEDIFF(DAY, '1900-01-01', CAST(s.start_datetime AS DATE)) % 7),
        CAST(s.start_datetime AS DATE));
GO
PRINT 'Da tao view v_weekly_demand';
GO

PRINT '=== 09: hoan tat ===';
GO
