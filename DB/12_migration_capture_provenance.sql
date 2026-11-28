/* =========================================================================
   Migration 12 — NGUON GOC VA DO TIN CAY CUA DU LIEU THU THAP
   CN-60 ghi chu bang giong noi · CN-62 lam viec khi mat mang · CN-68 thiet bi do

   Ba chuc nang nay khac nhau ve ky thuat nhung CUNG MOT VAN DE nghiep vu:
   du lieu di vao he thong khong con chac chan do con nguoi go truc tiep khi
   dang online nua. Mot cau ghi chu co the do may nghe nham; mot moc gio co the
   lay tu dong ho dien thoai luc mat mang; mot chi so co the do may do gui sang.
   Neu he thong khong ghi lai NGUON GOC thi ve sau khong ai phan biet duoc, va
   moi ket luan doi soat deu dua tren gia dinh sai.

   Nguyen tac chung cua ca ba: KHONG chan, KHONG tu loc bo, nhung LUON ghi ro
   nguon goc va bat buoc co ly do khi du lieu khong duoc thu thap theo cach
   chuan. Nguoi doc ve sau phai biet minh dang nhin con so dang tin toi dau.

   Can cu:
   - CN-62: chuan xac thuc chuyen tham yeu cau he thong PHAN BIET duoc du lieu
     thu tu dong voi du lieu nhap tay, bat buoc co ma ly do cho moi lan nhap
     tay hoac sua, va theo doi TI LE nhap tay — ti le cao la dau hieu gian lan
     duoc co quan quan ly soi ky.
   - CN-60: nghien cuu tren 217 benh an cho thay ban chep tho tu phan mem nhan
     dang giong noi co ti le loi 7,4%, sau khi co nguoi ra soat con 0,4%. Trong
     mot nghien cuu o khoa cap cuu, 71% ghi chu doc bang giong noi co it nhat
     mot loi va 15% co loi nghiem trong anh huong an toan nguoi benh. Vi vay
     ban chep tho TUYET DOI khong duoc luu thang.
   - CN-68: so do tu thiet bi khong duong nhien dang tin hon so nhap tay — mot
     nghien cuu doi chieu thay do lech trung binh nho nhung DO CHINH XAC kem.
     Nen ghi nguon goc de doi chieu, chu khong de uu tien mu quang.

   An toan du lieu:
     - Them 1 bang MOI (vital_readings) va cac cot MOI deu NULL duoc.
     - KHONG sua cot cu, KHONG xoa du lieu, KHONG dong toi dong nao dang co.
     - View v_patient_vitals duoc tao lai voi DU cac cot cu, chi THEM du lieu.
     - Moi buoc co IF NOT EXISTS nen chay lai nhieu lan cho cung ket qua.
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
/* Bat buoc cho chi muc CO LOC (filtered index): sqlcmd mac dinh de OFF
   nen CREATE INDEX ... WHERE se bi tu choi neu khong dat o day. */
SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

PRINT '--- Migration 12: nguon goc du lieu thu thap ---';
GO

DECLARE @cr INT, @se INT, @tb INT;
SELECT @cr = COUNT(*) FROM care_records;
SELECT @se = COUNT(*) FROM shift_executions;
SELECT @tb = COUNT(*) FROM sys.tables;
PRINT 'TRUOC: care_records = ' + CAST(@cr AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@se AS VARCHAR(20))
    + ', so bang = ' + CAST(@tb AS VARCHAR(10));
GO

/* =========================================================================
   PHAN 1 — CN-60: GHI CHU BANG GIONG NOI
   -------------------------------------------------------------------------
   Chi them hai cot vao care_records, dung nhu mo ta nghiep vu ban dau:
   "khong doi cau truc, chi them cach nhap".

   note_source     cach ghi chu duoc tao ra
   voice_raw_text  ban chep THO cua may, giu lai de truy vet

   Vi sao giu ca ban tho: khi co tranh chap ve noi dung ho so cham soc, cau hoi
   dau tien la "may nghe ra gi" va "nguoi da sua thanh gi". Khong giu ban tho
   thi khong tra loi duoc, va nguoi cham soc mat luon co so de tu bao ve.
   ========================================================================= */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.care_records') AND name = 'note_source')
BEGIN
    ALTER TABLE care_records ADD
        note_source    VARCHAR(20)    NULL,
        voice_raw_text NVARCHAR(2000) NULL;
    PRINT 'Da them care_records.note_source va voice_raw_text';
END
ELSE PRINT 'Bo qua: cot ghi chu giong noi da co';
GO

/* NULL nghia la ghi chu duoc go tay theo cach cu — KHONG gan gia tri gia cho
   du lieu cu, vi lam vay se noi doi rang chung da duoc phan loai. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_cr_note_source')
BEGIN
    ALTER TABLE care_records WITH NOCHECK ADD CONSTRAINT ck_cr_note_source CHECK (
        (note_source IS NULL OR note_source IN ('TYPED','TEMPLATE','VOICE'))
        /* Ban chep tho chi co nghia khi ghi chu that su den tu giong noi */
        AND (voice_raw_text IS NULL OR note_source = 'VOICE')
    );
    PRINT 'Da them rang buoc ck_cr_note_source';
END
ELSE PRINT 'Bo qua: ck_cr_note_source da co';
GO

/* =========================================================================
   PHAN 2 — CN-62: LAM VIEC KHI MAT MANG
   -------------------------------------------------------------------------
   Day la phan rui ro nhat cua ca ba chuc nang, vi no dung thang vao tien.

   Khi mat mang, moc gio duy nhat co duoc la dong ho DIEN THOAI. Migration 10
   vua dong lo hong "chinh dong ho de khai khong gio cong" bang cach bat buoc
   dung dong ho may chu — che do ngoai tuyen se mo lai chinh lo hong do neu lam
   au. Cach xu ly:

     - Luu CA HAI moc: gio may bao luc bam (device_check_in_at) va gio may chu
       luc du lieu duoc gui len (synced_at).
     - Tinh do lech giua hai moc va luu lai (clock_skew_seconds).
     - Lech qua nguong thi danh dau de dieu phoi vien duyet, KHONG tu chap nhan
       va cung KHONG tu tu choi.
     - Bat buoc co ly do cho moi lan bam ngoai tuyen, dung nguyen tac "ma ly do"
       cua chuan xac thuc chuyen tham.
     - client_action_id la ma do may sinh ra cho tung thao tac. Bam gui nhieu
       lan hoac mang chap chon lam gui lai deu chi tao DUNG MOT ban ghi.
   ========================================================================= */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.shift_executions') AND name = 'capture_mode')
BEGIN
    ALTER TABLE shift_executions ADD
        capture_mode        VARCHAR(20)       NULL,  -- ONLINE / OFFLINE / MANUAL
        device_check_in_at  DATETIME2(0)      NULL,  -- gio dong ho may luc bam
        synced_at           DATETIME2(0)      NULL,  -- gio may chu luc dong bo
        clock_skew_seconds  INT               NULL,  -- do lech hai dong ho
        capture_reason      NVARCHAR(500)     NULL,  -- ly do bat buoc khi khong ONLINE
        client_action_id    UNIQUEIDENTIFIER  NULL;  -- ma chong gui trung
    PRINT 'Da them 6 cot che do thu thap vao shift_executions';
END
ELSE PRINT 'Bo qua: cot che do thu thap da co';
GO

/* Khong phai ONLINE thi BAT BUOC co ly do. Cung nguyen tac voi lieu thuoc
   khong cho dung va voi vi tri khong khop: mot khoang trong khong loi giai
   thich la thu khong doi chieu duoc ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_capture')
BEGIN
    ALTER TABLE shift_executions WITH NOCHECK ADD CONSTRAINT ck_se_capture CHECK (
        (capture_mode IS NULL OR capture_mode IN ('ONLINE','OFFLINE','MANUAL'))
        AND (capture_mode IS NULL OR capture_mode = 'ONLINE' OR capture_reason IS NOT NULL)
        AND (device_check_in_at IS NULL OR capture_mode IN ('OFFLINE','MANUAL'))
    );
    PRINT 'Da them rang buoc ck_se_capture';
END
ELSE PRINT 'Bo qua: ck_se_capture da co';
GO

/* Chot chan chong gui trung o tang CSDL. Chi mun co loc de cac ban ghi cu
   (client_action_id NULL) khong bi anh huong. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'uq_se_client_action')
BEGIN
    CREATE UNIQUE INDEX uq_se_client_action ON shift_executions(client_action_id)
        WHERE client_action_id IS NOT NULL;
    PRINT 'Da tao chi muc duy nhat uq_se_client_action';
END
ELSE PRINT 'Bo qua: uq_se_client_action da co';
GO

/* =========================================================================
   PHAN 3 — CN-68: THIET BI DO TU DONG
   -------------------------------------------------------------------------
   Bang MOI vital_readings, dung nhu mo ta nghiep vu ban dau: tach chi so ra
   khoi care_records de khong lam phinh bang do.

   Vi sao can bang rieng chu khong them cot: care_records la MOT ban ghi cho
   MOT ca (rang buoc uq_cr_shift). No chi chua duoc DUY NHAT mot bo chi so —
   bo do cuoi ca. Nhung mot may do Bluetooth trong mot ca co the gui sang nhieu
   lan do, va cang nhieu lan do thi duong nen cua CN-69 cang dang tin.

   Ranh gioi giua hai bang, phai ro rang de khong bao gio co hai nguon su that:
     - care_records  : bo chi so GHI NHAN CUOI CA. Giu nguyen, khong doi.
     - vital_readings: moi lan do TRONG ca. Chi them, khong sua, khong xoa.
   View v_patient_vitals gop ca hai lai, nen CN-69 tu dong dung duoc so lieu
   phong phu hon ma KHONG phai sua mot dong ma Java nao.
   ========================================================================= */
IF OBJECT_ID('dbo.vital_readings', 'U') IS NULL
BEGIN
    CREATE TABLE vital_readings (
        reading_id      BIGINT        NOT NULL IDENTITY(1,1),
        shift_id        BIGINT        NOT NULL,
        patient_id      BIGINT        NOT NULL,
        caregiver_id    BIGINT        NOT NULL,

        systolic_bp     SMALLINT      NULL,
        diastolic_bp    SMALLINT      NULL,
        pulse           SMALLINT      NULL,
        temperature_c   DECIMAL(4,1)  NULL,
        spo2            TINYINT       NULL,
        weight_kg       DECIMAL(5,2)  NULL,

        /* Nguon goc so lieu. Day la ly do bang nay ton tai. */
        reading_source  VARCHAR(20)   NOT NULL,   -- MANUAL / DEVICE
        device_model    NVARCHAR(100) NULL,       -- ten may do, vd "Omron HEM-7156T"
        device_id       NVARCHAR(100) NULL,       -- ma may, de truy nguoc khi may hong

        measured_at     DATETIME2(0)  NOT NULL,
        recorded_at     DATETIME2(0)  NOT NULL CONSTRAINT df_vr_at DEFAULT SYSDATETIME(),
        note            NVARCHAR(500) NULL,

        /* Chi so bat thuong VAN duoc luu — do co the la dau hieu benh that.
           Cot nay chi de danh dau cho nguoi xem, khong de loc bo. */
        is_abnormal     BIT           NOT NULL CONSTRAINT df_vr_abnormal DEFAULT 0,

        /* Khong xoa vat ly, dung nguyen tac chung cua toan he thong. */
        is_active       BIT           NOT NULL CONSTRAINT df_vr_active DEFAULT 1,

        CONSTRAINT pk_vital_readings PRIMARY KEY (reading_id),
        CONSTRAINT fk_vr_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_vr_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_vr_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
        CONSTRAINT ck_vr_source CHECK (reading_source IN ('MANUAL','DEVICE')),
        /* May do phai khai ten may. So do khong biet tu may nao thi khong doi
           chieu duoc khi may bi phat hien do sai. */
        CONSTRAINT ck_vr_device_named CHECK (reading_source <> 'DEVICE' OR device_model IS NOT NULL),
        /* Khoang sinh ly, trung voi rang buoc da co cua care_records */
        CONSTRAINT ck_vr_bp CHECK ((systolic_bp IS NULL OR systolic_bp BETWEEN 50 AND 300)
                               AND (diastolic_bp IS NULL OR diastolic_bp BETWEEN 30 AND 200)),
        CONSTRAINT ck_vr_bp_order CHECK (systolic_bp IS NULL OR diastolic_bp IS NULL
                                      OR systolic_bp > diastolic_bp),
        CONSTRAINT ck_vr_pulse CHECK (pulse IS NULL OR pulse BETWEEN 20 AND 250),
        CONSTRAINT ck_vr_temp CHECK (temperature_c IS NULL OR temperature_c BETWEEN 30.0 AND 45.0),
        CONSTRAINT ck_vr_spo2 CHECK (spo2 IS NULL OR spo2 BETWEEN 50 AND 100),
        CONSTRAINT ck_vr_weight CHECK (weight_kg IS NULL OR weight_kg BETWEEN 2.0 AND 400.0),
        /* Mot lan do rong thi vo nghia */
        CONSTRAINT ck_vr_not_empty CHECK (systolic_bp IS NOT NULL OR pulse IS NOT NULL
                                       OR temperature_c IS NOT NULL OR spo2 IS NOT NULL
                                       OR weight_kg IS NOT NULL),
        /* Khong nhan so do o tuong lai */
        CONSTRAINT ck_vr_time CHECK (measured_at <= DATEADD(MINUTE, 5, recorded_at))
    );
    PRINT 'Da tao bang vital_readings';
END
ELSE PRINT 'Bo qua: bang vital_readings da co';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'ix_vr_patient_time')
BEGIN
    CREATE INDEX ix_vr_patient_time ON vital_readings(patient_id, measured_at DESC)
        WHERE is_active = 1;
    PRINT 'Da tao chi muc ix_vr_patient_time';
END
ELSE PRINT 'Bo qua: ix_vr_patient_time da co';
GO

/* =========================================================================
   PHAN 4 — GOP HAI NGUON CHI SO VAO MOT VIEW
   -------------------------------------------------------------------------
   Giu NGUYEN ten va NGUYEN cac cot cu, chi them cot reading_source o cuoi.
   Nho vay CN-69 (canh bao xu huong chi so) dung duoc them so lieu tu may do
   ma khong phai sua mot dong ma nao.

   Ma dinh danh cua dong den tu vital_readings duoc lay AM (-reading_id) de hai
   khong gian ma khong bao gio dam nhau. Doc ky: hai bang co day so rieng, neu
   de nguyen thi ban ghi so 5 cua bang nay va so 5 cua bang kia trung ma.
   ========================================================================= */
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
    r.condition_code,
    'MANUAL' AS reading_source
FROM care_records r
WHERE r.systolic_bp IS NOT NULL
   OR r.pulse IS NOT NULL
   OR r.temperature_c IS NOT NULL

UNION ALL

SELECT
    v.patient_id,
    -v.reading_id      AS care_record_id,
    v.measured_at      AS recorded_at,
    v.systolic_bp,
    v.diastolic_bp,
    v.pulse,
    v.temperature_c,
    NULL               AS condition_code,
    v.reading_source
FROM vital_readings v
WHERE v.is_active = 1
  AND (v.systolic_bp IS NOT NULL OR v.pulse IS NOT NULL OR v.temperature_c IS NOT NULL);
GO
PRINT 'Da tao lai view v_patient_vitals (gop care_records va vital_readings)';
GO

/* =========================================================================
   PHAN 5 — VIEW DOI SOAT TI LE THU THAP KHONG CHUAN
   -------------------------------------------------------------------------
   Chuan xac thuc chuyen tham theo doi TI LE ban ghi nhap tay tren tong so, va
   coi ti le cao la dau hieu can soi. View nay tinh dung con so do cho tung
   nguoi cham soc, tinh LUC DOC chu khong luu — dung nguyen tac khong luu du
   lieu tinh duoc.

   Luu y nghiep vu: con so nay KHONG duoc dung de ky luat mot cach may moc.
   Nguoi lam viec o vung song yeu se luon co ti le cao ma khong lam gi sai. No
   la dau hieu de HOI, khong phai bang chung de phat.
   ========================================================================= */
IF OBJECT_ID('dbo.v_capture_mode_rate', 'V') IS NOT NULL
    DROP VIEW dbo.v_capture_mode_rate;
GO
CREATE VIEW dbo.v_capture_mode_rate
AS
SELECT
    a.caregiver_id,
    COUNT(*)                                                    AS total_captured,
    SUM(CASE WHEN e.capture_mode = 'ONLINE'  THEN 1 ELSE 0 END) AS online_count,
    SUM(CASE WHEN e.capture_mode = 'OFFLINE' THEN 1 ELSE 0 END) AS offline_count,
    SUM(CASE WHEN e.capture_mode = 'MANUAL'  THEN 1 ELSE 0 END) AS manual_count,
    SUM(CASE WHEN e.clock_skew_seconds IS NOT NULL
              AND ABS(e.clock_skew_seconds) > 900 THEN 1 ELSE 0 END) AS big_skew_count
FROM shift_executions e
JOIN shift_assignments a ON a.assignment_id = e.assignment_id
WHERE e.capture_mode IS NOT NULL
GROUP BY a.caregiver_id;
GO
PRINT 'Da tao view v_capture_mode_rate';
GO

DECLARE @cr2 INT, @se2 INT, @tb2 INT;
SELECT @cr2 = COUNT(*) FROM care_records;
SELECT @se2 = COUNT(*) FROM shift_executions;
SELECT @tb2 = COUNT(*) FROM sys.tables;
PRINT 'SAU:   care_records = ' + CAST(@cr2 AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@se2 AS VARCHAR(20))
    + ', so bang = ' + CAST(@tb2 AS VARCHAR(10)) + ' (them dung 1 bang moi)';
GO

PRINT '--- Migration 12 hoan tat ---';
GO
