/* ============================================================================
   06_migration_scheduling.sql
   Bo sung nhom chuc nang ON DINH LICH LAM VIEC: CN-56, CN-57, CN-58, CN-59.

   VI SAO LAM NHOM NAY TRUOC
   Bao cao nganh cham soc tai nha 2026 cho thay ti le nghi viec khoang 77%,
   va hai nguyen nhan hang dau la LICH BAT DINH va ganh nang ghi chep. Bon
   chuc nang duoi day danh thang vao nguyen nhan thu nhat.

   NGUYEN TAC KHI VIET FILE NAY
   - CHI THEM, khong sua va khong xoa bat cu thu gi da co. Chay lai nhieu lan
     van ra cung mot ket qua (idempotent).
   - Tach thuc the khoi quan he; khong dung chuoi ngan cach bang dau phay.
   - Khong xoa du lieu nghiep vu: dong lai bang cot hieu luc, khong DELETE.
   - Tach trang thai hien tai khoi lich su.
   - Rang buoc nao DB lam duoc thi de DB lam; logic nhieu buoc de tang dich vu.
   - Them DENY DELETE cho cac bang moi, vi file 05 chay truoc nen chua biet
     toi cac bang nay.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 06_migration_scheduling.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

USE HomeCareDB;
GO

PRINT '=== 06: bat dau ===';
GO

/* ============================================================================
   CN-56. LICH RANH CUA NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Nguoi cham soc tu khai khung gio trong tuan minh nhan duoc ca. Dieu phoi
   vien dang phan cong ma khong biet ai ranh khi nao, nen phan xong bi tu choi
   nhieu, mat thoi gian ca hai ben.

   Vi sao co effective_from / effective_to thay vi sua de len:
   Lich ranh thay doi theo mua, theo hoan canh gia dinh. Neu sua de len thi
   khong con biet thang truoc nguoi do dang ky khung gio nao, ma do chinh la
   thu can de doi chieu khi co tranh chap ve viec bi phan ca ngoai gio.
   ============================================================================ */
IF OBJECT_ID('dbo.caregiver_availability', 'U') IS NULL
BEGIN
    CREATE TABLE caregiver_availability (
        availability_id BIGINT          NOT NULL IDENTITY(1,1),
        caregiver_id    BIGINT          NOT NULL,
        /* 1 = Thu Hai ... 7 = Chu Nhat, theo chuan ISO-8601 giong DayOfWeek cua Java */
        day_of_week     TINYINT         NOT NULL,
        start_time      TIME(0)         NOT NULL,
        end_time        TIME(0)         NOT NULL,
        effective_from  DATE            NOT NULL,
        effective_to    DATE            NULL,       -- NULL = con hieu luc
        note            NVARCHAR(255)   NULL,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_cav_created DEFAULT SYSDATETIME(),
        closed_by       BIGINT          NULL,
        closed_at       DATETIME2(0)    NULL,
        CONSTRAINT pk_caregiver_availability PRIMARY KEY (availability_id),
        CONSTRAINT fk_cav_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_cav_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_cav_closed_by FOREIGN KEY (closed_by) REFERENCES users(user_id),
        CONSTRAINT ck_cav_dow CHECK (day_of_week BETWEEN 1 AND 7),
        CONSTRAINT ck_cav_time CHECK (end_time > start_time),
        CONSTRAINT ck_cav_period CHECK (effective_to IS NULL OR effective_to >= effective_from),
        /* Da dong thi phai biet ai dong va dong luc nao */
        CONSTRAINT ck_cav_closed CHECK (
            (effective_to IS NULL AND closed_by IS NULL AND closed_at IS NULL)
         OR (effective_to IS NOT NULL AND closed_by IS NOT NULL AND closed_at IS NOT NULL))
    );
    PRINT 'Da tao bang caregiver_availability';
END
ELSE
    PRINT 'Bang caregiver_availability da co, bo qua';
GO

/* Truy van thuc te: lay khung gio con hieu luc cua mot nguoi trong mot ngay */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_cav_caregiver_day' AND object_id = OBJECT_ID('dbo.caregiver_availability'))
    CREATE INDEX ix_cav_caregiver_day
        ON caregiver_availability(caregiver_id, day_of_week, effective_from);
GO

/* ============================================================================
   CN-57. XIN NGHI PHEP VA DUYET NGHI
   ----------------------------------------------------------------------------
   Truoc day trang thai nghi phep do quan tri vien doi tay, khong co quy trinh
   xin va duyet nen dieu phoi vien khong biet truoc ai sap nghi.

   Vi sao KHONG dung cot caregivers.status de the hien ky nghi:
   status la TRANG THAI HIEN TAI, con ky nghi la mot KHOANG THOI GIAN trong
   tuong lai. Nhet ca hai vao mot cot thi khong tra loi duoc cau hoi quan
   trong nhat: ngay 20 thang sau nguoi nay co di lam khong.
   ============================================================================ */
IF OBJECT_ID('dbo.leave_requests', 'U') IS NULL
BEGIN
    CREATE TABLE leave_requests (
        leave_id        BIGINT          NOT NULL IDENTITY(1,1),
        caregiver_id    BIGINT          NOT NULL,
        from_date       DATE            NOT NULL,
        to_date         DATE            NOT NULL,
        leave_type      VARCHAR(20)     NOT NULL,
        reason          NVARCHAR(500)   NOT NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_lr_status DEFAULT 'PENDING',
        requested_by    BIGINT          NOT NULL,
        requested_at    DATETIME2(0)    NOT NULL
            CONSTRAINT df_lr_requested DEFAULT SYSDATETIME(),
        decided_by      BIGINT          NULL,
        decided_at      DATETIME2(0)    NULL,
        decision_note   NVARCHAR(500)   NULL,
        CONSTRAINT pk_leave_requests PRIMARY KEY (leave_id),
        CONSTRAINT fk_lr_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_lr_requested_by FOREIGN KEY (requested_by) REFERENCES users(user_id),
        CONSTRAINT fk_lr_decided_by FOREIGN KEY (decided_by) REFERENCES users(user_id),
        CONSTRAINT ck_lr_range CHECK (to_date >= from_date),
        /* ANNUAL nghi phep nam, SICK om, PERSONAL viec rieng, EMERGENCY dot xuat */
        CONSTRAINT ck_lr_type CHECK (leave_type IN ('ANNUAL','SICK','PERSONAL','EMERGENCY')),
        CONSTRAINT ck_lr_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
        /* Da quyet dinh thi phai biet ai quyet va luc nao */
        CONSTRAINT ck_lr_decided CHECK (
            (status IN ('PENDING','CANCELLED'))
         OR (decided_by IS NOT NULL AND decided_at IS NOT NULL)),
        /* Tu choi ma khong noi ly do thi nguoi xin khong biet duong sua */
        CONSTRAINT ck_lr_reject CHECK (status <> 'REJECTED' OR decision_note IS NOT NULL)
    );
    PRINT 'Da tao bang leave_requests';
END
ELSE
    PRINT 'Bang leave_requests da co, bo qua';
GO

/* Truy van thuc te: nguoi nay co dang nghi vao ngay X khong */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_lr_caregiver_range' AND object_id = OBJECT_ID('dbo.leave_requests'))
    CREATE INDEX ix_lr_caregiver_range
        ON leave_requests(caregiver_id, from_date, to_date) INCLUDE (status);
GO

/* Truy van thuc te: hang cho duyet cua dieu phoi vien */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_lr_status' AND object_id = OBJECT_ID('dbo.leave_requests'))
    CREATE INDEX ix_lr_status ON leave_requests(status, from_date);
GO

/* ============================================================================
   CN-59. UU TIEN GIU CUNG MOT NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Nguoi cao tuoi, nhat la nguoi sa sut tri tue, rat kho chiu khi lien tuc doi
   nguoi la vao nha. Bang nay ghi hai loai danh dau:
     PREFERRED  nen uu tien nguoi nay
     BLOCKED    khong duoc phan cong nguoi nay nua

   BLOCKED la quyet dinh anh huong truc tiep toi viec lam cua nguoi lao dong,
   nen BAT BUOC co ly do, phai biet ai dat, va go ra cung phai co ly do. Day
   la chuyen cong ty co the bi kien neu khong luu duoc bang chung.

   Khong xoa ban ghi khi go danh dau: chuyen sang het hieu luc de giu lich su.
   ============================================================================ */
IF OBJECT_ID('dbo.patient_caregiver_preference', 'U') IS NULL
BEGIN
    CREATE TABLE patient_caregiver_preference (
        preference_id   BIGINT          NOT NULL IDENTITY(1,1),
        patient_id      BIGINT          NOT NULL,
        caregiver_id    BIGINT          NOT NULL,
        kind            VARCHAR(20)     NOT NULL,
        reason          NVARCHAR(500)   NOT NULL,
        is_active       BIT             NOT NULL
            CONSTRAINT df_pcp_active DEFAULT 1,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_pcp_created DEFAULT SYSDATETIME(),
        revoked_by      BIGINT          NULL,
        revoked_at      DATETIME2(0)    NULL,
        revoke_reason   NVARCHAR(500)   NULL,
        CONSTRAINT pk_patient_caregiver_preference PRIMARY KEY (preference_id),
        CONSTRAINT fk_pcp_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_pcp_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_pcp_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_pcp_revoked_by FOREIGN KEY (revoked_by) REFERENCES users(user_id),
        CONSTRAINT ck_pcp_kind CHECK (kind IN ('PREFERRED','BLOCKED')),
        /* Da go thi phai biet ai go, luc nao va vi sao */
        CONSTRAINT ck_pcp_revoked CHECK (
            (is_active = 1 AND revoked_by IS NULL AND revoked_at IS NULL
                           AND revoke_reason IS NULL)
         OR (is_active = 0 AND revoked_by IS NOT NULL AND revoked_at IS NOT NULL
                           AND revoke_reason IS NOT NULL))
    );
    PRINT 'Da tao bang patient_caregiver_preference';
END
ELSE
    PRINT 'Bang patient_caregiver_preference da co, bo qua';
GO

/* Mot cap nguoi benh - nguoi cham soc chi duoc mot danh dau DANG HIEU LUC.
   Dung chi muc loc thay vi UNIQUE thuong, vi cac ban ghi da het hieu luc
   van phai giu lai va chung se trung khoa neu dung UNIQUE thuong.
   Rang buoc nay la CHOT CHAN o tang DB cho truong hop hai nguoi bam cung luc. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_pcp_active' AND object_id = OBJECT_ID('dbo.patient_caregiver_preference'))
    CREATE UNIQUE INDEX uq_pcp_active
        ON patient_caregiver_preference(patient_id, caregiver_id)
        WHERE is_active = 1;
GO

/* ============================================================================
   CN-58. CHO CA TRONG
   ----------------------------------------------------------------------------
   Dieu phoi vien dang phai goi dien tung nguoi de lap ca gap. Bang nay cho
   nguoi cham soc du dieu kien tu dang ky xin nhan ca chua co ai lam, dieu
   phoi vien duyet.

   Ban dang ky KHONG phai la phan cong. Phai qua buoc duyet, vi nguoi duyet
   con phai can nhac nhung thu ma may khong biet.
   ============================================================================ */
IF OBJECT_ID('dbo.shift_claims', 'U') IS NULL
BEGIN
    CREATE TABLE shift_claims (
        claim_id        BIGINT          NOT NULL IDENTITY(1,1),
        shift_id        BIGINT          NOT NULL,
        caregiver_id    BIGINT          NOT NULL,
        note            NVARCHAR(255)   NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_sc_status DEFAULT 'PENDING',
        claimed_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_sc_claimed DEFAULT SYSDATETIME(),
        decided_by      BIGINT          NULL,
        decided_at      DATETIME2(0)    NULL,
        decision_note   NVARCHAR(500)   NULL,
        CONSTRAINT pk_shift_claims PRIMARY KEY (claim_id),
        CONSTRAINT fk_sc_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_sc_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_sc_decided_by FOREIGN KEY (decided_by) REFERENCES users(user_id),
        /* WITHDRAWN = nguoi xin tu rut. LOST = ca da giao cho nguoi khac. */
        CONSTRAINT ck_sc_status CHECK (
            status IN ('PENDING','APPROVED','REJECTED','WITHDRAWN','LOST')),
        CONSTRAINT ck_sc_decided CHECK (
            (status IN ('PENDING','WITHDRAWN'))
         OR (decided_at IS NOT NULL))
    );
    PRINT 'Da tao bang shift_claims';
END
ELSE
    PRINT 'Bang shift_claims da co, bo qua';
GO

/* Moi nguoi chi duoc mot ban dang ky DANG CHO cho cung mot ca. Khong co rang
   buoc nay thi bam hai lan se tao hai ban dang ky, va hang cho cua dieu phoi
   vien day len nhung ban trung nhau. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_sc_pending' AND object_id = OBJECT_ID('dbo.shift_claims'))
    CREATE UNIQUE INDEX uq_sc_pending
        ON shift_claims(shift_id, caregiver_id)
        WHERE status = 'PENDING';
GO

/* Truy van thuc te: hang cho duyet theo ca */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sc_status' AND object_id = OBJECT_ID('dbo.shift_claims'))
    CREATE INDEX ix_sc_status ON shift_claims(status, claimed_at);
GO

/* ============================================================================
   PHAN QUYEN CHO TAI KHOAN UNG DUNG
   ----------------------------------------------------------------------------
   File 05 da GRANT SELECT, INSERT, UPDATE tren SCHEMA::dbo nen bang moi tu
   dong duoc thua ke quyen doc ghi. Nhung phan DENY DELETE trong file 05 duyet
   qua danh sach bang TAI THOI DIEM DO, nen cac bang tao sau van con xoa duoc.
   Phai chan lai, neu khong nguyen tac khong xoa du lieu nghiep vu bi thung
   dung o cho vua mo them.
   ============================================================================ */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    DECLARE @newTables TABLE (name SYSNAME PRIMARY KEY);
    INSERT INTO @newTables VALUES
        ('caregiver_availability'), ('leave_requests'),
        ('patient_caregiver_preference'), ('shift_claims');

    SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                       + N' TO homecare_app;' + CHAR(10)
      FROM sys.tables t
      JOIN @newTables n ON n.name = t.name
     WHERE t.schema_id = SCHEMA_ID('dbo');

    IF LEN(@sql) > 0
    BEGIN
        EXEC sp_executesql @sql;
        PRINT 'Da chan xoa tren 4 bang moi';
    END
END
ELSE
    PRINT 'Chua co tai khoan homecare_app, bo qua phan quyen';
GO

/* ============================================================================
   HAM: NGUOI CHAM SOC CO DANG NGHI PHEP DA DUYET VAO NGAY DO KHONG
   ----------------------------------------------------------------------------
   Dat o DB thay vi lap lai trong nhieu cau lenh Java, de chi co MOT dinh
   nghia duy nhat ve viec dang nghi.
   ============================================================================ */
IF OBJECT_ID('dbo.fn_caregiver_on_leave', 'FN') IS NOT NULL
    DROP FUNCTION dbo.fn_caregiver_on_leave;
GO
CREATE FUNCTION dbo.fn_caregiver_on_leave
(
    @caregiver_id BIGINT,
    @day          DATE
)
RETURNS BIT
AS
BEGIN
    DECLARE @r BIT = 0;
    IF EXISTS (SELECT 1 FROM leave_requests
                WHERE caregiver_id = @caregiver_id
                  AND status = 'APPROVED'
                  AND @day BETWEEN from_date AND to_date)
        SET @r = 1;
    RETURN @r;
END;
GO
PRINT 'Da tao ham fn_caregiver_on_leave';
GO

/* ============================================================================
   VIEW: CA CON TRONG DANG MO CHO NGUOI CHAM SOC DANG KY
   ----------------------------------------------------------------------------
   Chi liet ke ca chua co ai nhan va chua toi gio bat dau. Viec loc theo ky
   nang, trung gio va danh dau BLOCKED lam o tang dich vu, vi con phai giai
   thich duoc ly do cho tung nguoi.
   ============================================================================ */
IF OBJECT_ID('dbo.v_open_shifts', 'V') IS NOT NULL
    DROP VIEW dbo.v_open_shifts;
GO
CREATE VIEW dbo.v_open_shifts
AS
SELECT
    s.shift_id,
    s.patient_id,
    p.full_name         AS patient_name,
    p.address_line      AS patient_address,
    s.start_datetime,
    s.end_datetime,
    s.note,
    st.service_type_id,
    st.service_name,
    cp.care_plan_id,
    (SELECT COUNT(*) FROM shift_claims sc
      WHERE sc.shift_id = s.shift_id AND sc.status = 'PENDING') AS pending_claims
FROM shifts s
JOIN patients p       ON p.patient_id = s.patient_id
JOIN care_plans cp    ON cp.care_plan_id = s.care_plan_id
JOIN service_requests sr ON sr.request_id = cp.request_id
JOIN service_types st ON st.service_type_id = sr.service_type_id
WHERE s.status = 'CREATED'
  AND s.start_datetime > SYSDATETIME()
  AND p.status = 'ACTIVE';
GO
PRINT 'Da tao view v_open_shifts';
GO

PRINT '=== 06: hoan tat ===';
GO
