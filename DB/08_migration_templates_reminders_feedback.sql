/* ============================================================================
   08_migration_templates_reminders_feedback.sql
   Bo sung: CN-61 mau ghi chu nhanh, CN-65 nhac viec tu dong,
            CN-66 nguoi nha danh gia chat luong ca.

   CAN CU NGHIEP VU
   - NHAC VIEC: nghien cuu ve met moi vi canh bao cho thay nhan vien y te bo qua
     tu 49% den 96% canh bao khi bi nhac qua nhieu, va so loi tang len chu khong
     giam. Vi vay bang nhat ky nhac viec khong phai de thong ke — no la CO CHE
     CHAN GUI TRUNG va chan gui qua nhieu. Thieu no thi chuc nang nay lam hai
     nhieu hon lam loi.
   - DANH GIA: phan hoi luon lech ve phia nguoi khong hai long, vi ho co dong co
     len tieng manh hon. Mot danh gia don le KHONG du de ket luan ve mot nguoi
     cham soc. Vi vay danh gia gan voi TUNG CA cu the chu khong gan voi con
     nguoi, va diem thap sinh viec cho dieu phoi vien xem xet chu khong tu dong
     thanh hinh phat.

   NGUYEN TAC KHI VIET FILE NAY
   - CHI THEM, khong sua va khong xoa bat cu thu gi da co. Chay lai nhieu lan
     van ra cung mot ket qua.
   - Khong xoa du lieu nghiep vu: dong lai bang cot hieu luc.
   - Them DENY DELETE cho cac bang moi.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 08_migration_templates_reminders_feedback.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

USE HomeCareDB;
GO

PRINT '=== 08: bat dau ===';
GO

/* ============================================================================
   CN-61. MAU GHI CHU NHANH
   ----------------------------------------------------------------------------
   Phan lon ghi chu cuoi ca lap lai vai tinh huong quen thuoc. Cho chon mau roi
   sua lai nhanh hon go tu dau rat nhieu, va do chinh la thu giam duoc thoi gian
   ghi chep ngoai gio — nguyen nhan kiet suc duoc nhac toi nhieu nhat trong nganh.

   Mau CHI DIEN SAN. Rui ro di kem: nguoi dung bam chon mau roi luu nguyen xi,
   ca nay qua ca khac, va toan bo ho so cham soc mat gia tri. He thong khong
   CHAN viec do — ghi chu ngan van co the la ghi chu dung — nhung co bao cao
   cho dieu phoi vien thay ai dang lam vay.
   ============================================================================ */
IF OBJECT_ID('dbo.note_templates', 'U') IS NULL
BEGIN
    CREATE TABLE note_templates (
        template_id     BIGINT          NOT NULL IDENTITY(1,1),
        /* NULL = dung duoc cho moi loai dich vu */
        service_type_id INT             NULL,
        title           NVARCHAR(150)   NOT NULL,
        body            NVARCHAR(1000)  NOT NULL,
        is_active       BIT             NOT NULL
            CONSTRAINT df_nt_active DEFAULT 1,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_nt_created DEFAULT SYSDATETIME(),
        retired_by      BIGINT          NULL,
        retired_at      DATETIME2(0)    NULL,
        retire_reason   NVARCHAR(500)   NULL,
        CONSTRAINT pk_note_templates PRIMARY KEY (template_id),
        CONSTRAINT fk_nt_service FOREIGN KEY (service_type_id)
            REFERENCES service_types(service_type_id),
        CONSTRAINT fk_nt_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_nt_retired_by FOREIGN KEY (retired_by) REFERENCES users(user_id),
        /* Ngung dung mau thi phai biet ai ngung, luc nao va vi sao */
        CONSTRAINT ck_nt_retired CHECK (
            (is_active = 1 AND retired_by IS NULL AND retired_at IS NULL
                           AND retire_reason IS NULL)
         OR (is_active = 0 AND retired_by IS NOT NULL AND retired_at IS NOT NULL
                           AND retire_reason IS NOT NULL))
    );
    PRINT 'Da tao bang note_templates';
END
ELSE
    PRINT 'Bang note_templates da co, bo qua';
GO

/* Hai mau dang dung cung ten cho cung mot dich vu thi nguoi chon khong biet
   lay cai nao. SQL Server coi cac gia tri NULL la bang nhau trong chi muc duy
   nhat, nen rang buoc nay bao ve ca truong hop mau dung chung moi dich vu. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_nt_title_active' AND object_id = OBJECT_ID('dbo.note_templates'))
    CREATE UNIQUE INDEX uq_nt_title_active
        ON note_templates(service_type_id, title) WHERE is_active = 1;
GO

/* ============================================================================
   CN-65. NHAT KY NHAC VIEC
   ----------------------------------------------------------------------------
   Bang nay TON TAI DE CHAN, khong phai de thong ke.

   Khoa duy nhat tren dedupe_key la co che chan gui trung. Khong co no thi moi
   lan chay quet lai se gui lai toan bo nhac viec cu, nguoi dung tat thong bao,
   va khi co viec gap that thi cung khong toi duoc — dung kieu hong ma nghien
   cuu ve met moi vi canh bao mo ta.

   Cot severity de tang dich vu biet nhac nao duoc phep gui ngoai gio lam viec
   va nhac nao phai doi.
   ============================================================================ */
IF OBJECT_ID('dbo.reminder_log', 'U') IS NULL
BEGIN
    CREATE TABLE reminder_log (
        reminder_id     BIGINT          NOT NULL IDENTITY(1,1),
        reminder_type   VARCHAR(30)     NOT NULL,
        target_user_id  BIGINT          NOT NULL,
        /* Chuoi dinh danh duy nhat cua MOT lan nhac cu the: loai + doi tuong +
           moc thoi gian. Vi du SHIFT_UNCONFIRMED:412 hoac CERT_EXPIRY:88:2026-09. */
        dedupe_key      VARCHAR(200)    NOT NULL,
        severity        VARCHAR(20)     NOT NULL,
        ref_entity_type VARCHAR(30)     NULL,
        ref_entity_id   BIGINT          NULL,
        sent_at         DATETIME2(0)    NOT NULL
            CONSTRAINT df_rl_sent DEFAULT SYSDATETIME(),
        CONSTRAINT pk_reminder_log PRIMARY KEY (reminder_id),
        CONSTRAINT fk_rl_user FOREIGN KEY (target_user_id) REFERENCES users(user_id),
        CONSTRAINT uq_rl_dedupe UNIQUE (dedupe_key),
        CONSTRAINT ck_rl_severity CHECK (severity IN ('URGENT','NORMAL','LOW')),
        CONSTRAINT ck_rl_type CHECK (reminder_type IN
            ('SHIFT_UNCONFIRMED','SHIFT_UPCOMING','CERT_EXPIRY','ASSESSMENT_DUE'))
    );
    PRINT 'Da tao bang reminder_log';
END
ELSE
    PRINT 'Bang reminder_log da co, bo qua';
GO

/* Truy van thuc te: hom nay da nhac nguoi nay bao nhieu lan roi */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_rl_user_time' AND object_id = OBJECT_ID('dbo.reminder_log'))
    CREATE INDEX ix_rl_user_time ON reminder_log(target_user_id, sent_at DESC);
GO

/* ============================================================================
   CN-66. NGUOI NHA DANH GIA CHAT LUONG CA
   ----------------------------------------------------------------------------
   Danh gia gan voi MOT CA cu the chu khong gan voi con nguoi. Ly do: mot ca la
   su kien co that, co ngay gio va noi dung kiem chung duoc; con "nguoi nay lam
   khong tot" thi khong doi chieu duoc voi bat cu thu gi.

   Rang buoc diem thap phai kem nhan xet dat ngay o tang co so du lieu: mot diem
   1 sao khong loi giai thich thi dieu phoi vien khong biet phai xu ly cai gi.
   ============================================================================ */
IF OBJECT_ID('dbo.shift_feedback', 'U') IS NULL
BEGIN
    CREATE TABLE shift_feedback (
        feedback_id     BIGINT          NOT NULL IDENTITY(1,1),
        shift_id        BIGINT          NOT NULL,
        rated_by        BIGINT          NOT NULL,   -- tai khoan nguoi nha
        rating          TINYINT         NOT NULL,
        comment         NVARCHAR(1000)  NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_sf_status DEFAULT 'NEW',
        handled_by      BIGINT          NULL,
        handled_at      DATETIME2(0)    NULL,
        handling_note   NVARCHAR(1000)  NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_sf_created DEFAULT SYSDATETIME(),
        updated_at      DATETIME2(0)    NULL,
        CONSTRAINT pk_shift_feedback PRIMARY KEY (feedback_id),
        CONSTRAINT fk_sf_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_sf_rated_by FOREIGN KEY (rated_by) REFERENCES users(user_id),
        CONSTRAINT fk_sf_handled_by FOREIGN KEY (handled_by) REFERENCES users(user_id),
        /* Moi nguoi nha chi danh gia MOT lan cho MOT ca */
        CONSTRAINT uq_sf_shift_user UNIQUE (shift_id, rated_by),
        CONSTRAINT ck_sf_rating CHECK (rating BETWEEN 1 AND 5),
        CONSTRAINT ck_sf_status CHECK (status IN ('NEW','ACKNOWLEDGED','RESOLVED')),
        /* Diem thap ma khong noi vi sao thi khong xu ly duoc */
        CONSTRAINT ck_sf_low_needs_comment CHECK (rating >= 4 OR comment IS NOT NULL),
        /* Da xu ly thi phai biet ai xu ly va luc nao */
        CONSTRAINT ck_sf_handled CHECK (
            (status = 'NEW' AND handled_by IS NULL AND handled_at IS NULL)
         OR (status <> 'NEW' AND handled_by IS NOT NULL AND handled_at IS NOT NULL))
    );
    PRINT 'Da tao bang shift_feedback';
END
ELSE
    PRINT 'Bang shift_feedback da co, bo qua';
GO

/* Truy van thuc te: hang cho xu ly cua dieu phoi vien */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sf_status' AND object_id = OBJECT_ID('dbo.shift_feedback'))
    CREATE INDEX ix_sf_status ON shift_feedback(status, created_at DESC);
GO

/* ============================================================================
   PHAN QUYEN CHO TAI KHOAN UNG DUNG
   ============================================================================ */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    DECLARE @newTables TABLE (name SYSNAME PRIMARY KEY);
    INSERT INTO @newTables VALUES
        ('note_templates'), ('reminder_log'), ('shift_feedback');

    SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                       + N' TO homecare_app;' + CHAR(10)
      FROM sys.tables t
      JOIN @newTables n ON n.name = t.name
     WHERE t.schema_id = SCHEMA_ID('dbo');

    IF LEN(@sql) > 0
    BEGIN
        EXEC sp_executesql @sql;
        PRINT 'Da chan xoa tren 3 bang moi';
    END
END
ELSE
    PRINT 'Chua co tai khoan homecare_app, bo qua phan quyen';
GO

/* ============================================================================
   VIEW: DIEM TRUNG BINH CUA NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Co cot so luot danh gia di kem, va tang dich vu CHI hien diem trung binh khi
   du so luot toi thieu. Phan hoi lech ve phia nguoi khong hai long, nen mot
   hai luot danh gia khong noi len dieu gi ve mot nguoi — cong bo som la huy
   hoai ho so cua ai do bang mot con so khong co y nghia thong ke.
   ============================================================================ */
IF OBJECT_ID('dbo.v_caregiver_rating', 'V') IS NOT NULL
    DROP VIEW dbo.v_caregiver_rating;
GO
CREATE VIEW dbo.v_caregiver_rating
AS
SELECT
    a.caregiver_id,
    COUNT(*)                AS rating_count,
    AVG(CAST(f.rating AS DECIMAL(4,2))) AS avg_rating,
    SUM(CASE WHEN f.rating <= 2 THEN 1 ELSE 0 END) AS low_count
FROM shift_feedback f
JOIN shifts s            ON s.shift_id = f.shift_id
JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1
GROUP BY a.caregiver_id;
GO
PRINT 'Da tao view v_caregiver_rating';
GO

PRINT '=== 08: hoan tat ===';
GO
