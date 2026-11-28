/* ============================================================================
   07_migration_payroll_meds.sql
   Bo sung: CN-63 bang cong, CN-64 hoa don, CN-67 quan ly thuoc.

   VI SAO LAM BA CHUC NANG NAY
   - Bang cong va hoa don la CHUOI TIEN. Day la cho de truc loi nhat trong toan
     he thong: mot ca duoc tra cong hai lan, hoac mot ca duoc thu tien hai lan,
     deu rat kho phat hien neu khong chan tu dau.
   - Quan ly thuoc la AN TOAN NGUOI BENH. Ke hoach cham soc hien chi co viec
     chung chung kieu "ho tro uong thuoc", khong biet thuoc gi, lieu bao nhieu,
     da cho uong chua.

   CAN CU NGHIEP VU
   - Gio lam vuot 40 gio mot tuan phai tra 1,5 lan don gia. Vi vay ky cong bat
     buoc bat dau vao THU HAI va dai boi so 7 ngay: neu mot tuan bi cat doi
     giua hai ky cong thi phan gio vuot hoac bi mat hoac bi dem hai lan.
   - Ho so cham soc phai ghi lai MOI lieu thuoc: da cho uong, bi tu choi, hay
     co y hoan lai. Lieu khong duoc ghi la mot thieu sot, khong phai la "khong
     co gi xay ra".

   NGUYEN TAC KHI VIET FILE NAY
   - CHI THEM, khong sua va khong xoa bat cu thu gi da co. Chay lai nhieu lan
     van ra cung mot ket qua.
   - Khong xoa du lieu nghiep vu: dong lai bang cot hieu luc.
   - Them DENY DELETE cho cac bang moi.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 07_migration_payroll_meds.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

USE HomeCareDB;
GO

PRINT '=== 07: bat dau ===';
GO

/* ============================================================================
   CN-63. BANG CONG
   ----------------------------------------------------------------------------
   VI SAO LUU CA SO GIO VA SO TIEN, du day la du lieu tinh ra duoc
   Nguyen tac chung cua du an la khong luu du lieu tinh duoc. Bang cong la
   NGOAI LE CO CHU DICH, cung ly do voi cot agreed_rate: khi ky cong da CHOT,
   no tro thanh chung tu tra luong. Don gia co the doi ve sau, cach tinh gio
   vuot cung co the doi, nhung so tien da tra thi khong duoc doi theo. Neu
   tinh lai moi lan mo ra xem thi bang cong nam ngoai se hien mot con so khac
   voi so tien that su da tra — va do la thu khong the giai trinh khi bi kiem
   toan lao dong.

   Khi con o trang thai nhap, sinh lai bang cong se tinh lai tu dau.
   ============================================================================ */
IF OBJECT_ID('dbo.timesheets', 'U') IS NULL
BEGIN
    CREATE TABLE timesheets (
        timesheet_id    BIGINT          NOT NULL IDENTITY(1,1),
        caregiver_id    BIGINT          NOT NULL,
        period_start    DATE            NOT NULL,
        period_end      DATE            NOT NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_ts_status DEFAULT 'DRAFT',
        regular_hours   DECIMAL(9,2)    NOT NULL CONSTRAINT df_ts_reg DEFAULT 0,
        overtime_hours  DECIMAL(9,2)    NOT NULL CONSTRAINT df_ts_ot DEFAULT 0,
        total_amount    DECIMAL(18,2)   NOT NULL CONSTRAINT df_ts_total DEFAULT 0,
        note            NVARCHAR(500)   NULL,
        generated_by    BIGINT          NOT NULL,
        generated_at    DATETIME2(0)    NOT NULL
            CONSTRAINT df_ts_gen DEFAULT SYSDATETIME(),
        locked_by       BIGINT          NULL,
        locked_at       DATETIME2(0)    NULL,
        CONSTRAINT pk_timesheets PRIMARY KEY (timesheet_id),
        CONSTRAINT fk_ts_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_ts_generated_by FOREIGN KEY (generated_by) REFERENCES users(user_id),
        CONSTRAINT fk_ts_locked_by FOREIGN KEY (locked_by) REFERENCES users(user_id),
        CONSTRAINT ck_ts_status CHECK (status IN ('DRAFT','LOCKED')),
        CONSTRAINT ck_ts_period CHECK (period_end >= period_start),
        /* Ky cong phai bat dau vao THU HAI. Ngay 01/01/1900 la thu Hai, nen
           phep chia lay du duoi day khong phu thuoc cai dat DATEFIRST cua may
           chu — dieu bat buoc voi rang buoc CHECK. */
        CONSTRAINT ck_ts_starts_monday
            CHECK (DATEDIFF(DAY, '1900-01-01', period_start) % 7 = 0),
        /* ...va dai boi so 7 ngay, de mot tuan khong bi cat doi giua hai ky
           cong. Cat doi thi phan gio vuot 40 gio hoac bi mat hoac bi dem hai lan. */
        CONSTRAINT ck_ts_whole_weeks
            CHECK ((DATEDIFF(DAY, period_start, period_end) + 1) % 7 = 0),
        CONSTRAINT ck_ts_hours CHECK (regular_hours >= 0 AND overtime_hours >= 0),
        CONSTRAINT ck_ts_amount CHECK (total_amount >= 0),
        /* Da chot thi phai biet ai chot va luc nao */
        CONSTRAINT ck_ts_locked CHECK (
            (status = 'DRAFT' AND locked_by IS NULL AND locked_at IS NULL)
         OR (status = 'LOCKED' AND locked_by IS NOT NULL AND locked_at IS NOT NULL))
    );
    PRINT 'Da tao bang timesheets';
END
ELSE
    PRINT 'Bang timesheets da co, bo qua';
GO

/* Moi nguoi chi co MOT bang cong cho moi ky. Khong co rang buoc nay thi sinh
   hai lan se ra hai bang cong cung ky, va tra luong hai lan. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_ts_period' AND object_id = OBJECT_ID('dbo.timesheets'))
    CREATE UNIQUE INDEX uq_ts_period ON timesheets(caregiver_id, period_start);
GO

IF OBJECT_ID('dbo.timesheet_lines', 'U') IS NULL
BEGIN
    CREATE TABLE timesheet_lines (
        line_id         BIGINT          NOT NULL IDENTITY(1,1),
        timesheet_id    BIGINT          NOT NULL,
        shift_id        BIGINT          NOT NULL,
        work_date       DATE            NOT NULL,
        scheduled_hours DECIMAL(9,2)    NOT NULL,
        actual_hours    DECIMAL(9,2)    NOT NULL,
        payable_hours   DECIMAL(9,2)    NOT NULL,
        agreed_rate     DECIMAL(18,2)   NOT NULL,   -- lay tu shift_assignments
        amount          DECIMAL(18,2)   NOT NULL,
        /* Danh dau khi gio thuc te lech nhieu so voi gio theo lich. Nguoi duyet
           phai xem va ghi chu truoc khi chot ky cong. */
        variance_flag   VARCHAR(20)     NULL,
        review_note     NVARCHAR(500)   NULL,
        is_active       BIT             NOT NULL CONSTRAINT df_tsl_active DEFAULT 1,
        CONSTRAINT pk_timesheet_lines PRIMARY KEY (line_id),
        CONSTRAINT fk_tsl_timesheet FOREIGN KEY (timesheet_id)
            REFERENCES timesheets(timesheet_id),
        CONSTRAINT fk_tsl_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT ck_tsl_hours CHECK (scheduled_hours >= 0 AND actual_hours >= 0
                                   AND payable_hours >= 0),
        CONSTRAINT ck_tsl_rate CHECK (agreed_rate >= 0),
        CONSTRAINT ck_tsl_amount CHECK (amount >= 0),
        CONSTRAINT ck_tsl_flag CHECK (variance_flag IS NULL OR variance_flag IN
            ('OVER_SCHEDULE','UNDER_SCHEDULE','NO_CHECKOUT','MANUAL'))
    );
    PRINT 'Da tao bang timesheet_lines';
END
ELSE
    PRINT 'Bang timesheet_lines da co, bo qua';
GO

/* CHOT CHAN QUAN TRONG NHAT CUA CN-63: mot ca chi duoc tra cong MOT LAN.
   Dung chi muc loc theo is_active de van sinh lai duoc bang cong nhap ma
   khong phai xoa dong cu — xoa du lieu nghiep vu la dieu he thong nay cam. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_tsl_shift_active' AND object_id = OBJECT_ID('dbo.timesheet_lines'))
    CREATE UNIQUE INDEX uq_tsl_shift_active
        ON timesheet_lines(shift_id) WHERE is_active = 1;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_tsl_timesheet' AND object_id = OBJECT_ID('dbo.timesheet_lines'))
    CREATE INDEX ix_tsl_timesheet ON timesheet_lines(timesheet_id, work_date);
GO

/* ============================================================================
   CN-64. HOA DON
   ----------------------------------------------------------------------------
   PHAN BIET HAI DON GIA — cho nay rat de sai:
     shift_assignments.agreed_rate    = tien TRA cho nguoi cham soc  (chi phi)
     service_requests.agreed_hourly_rate = tien THU cua gia dinh      (doanh thu)
   Lay nham mot trong hai la vua tra sai luong vua thu sai tien.
   ============================================================================ */
IF OBJECT_ID('dbo.invoices', 'U') IS NULL
BEGIN
    CREATE TABLE invoices (
        invoice_id      BIGINT          NOT NULL IDENTITY(1,1),
        invoice_code    VARCHAR(20)     NOT NULL,
        patient_id      BIGINT          NOT NULL,
        period_start    DATE            NOT NULL,
        period_end      DATE            NOT NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_inv_status DEFAULT 'DRAFT',
        total_amount    DECIMAL(18,2)   NOT NULL CONSTRAINT df_inv_total DEFAULT 0,
        note            NVARCHAR(500)   NULL,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_inv_created DEFAULT SYSDATETIME(),
        issued_by       BIGINT          NULL,
        issued_at       DATETIME2(0)    NULL,
        cancelled_by    BIGINT          NULL,
        cancelled_at    DATETIME2(0)    NULL,
        cancel_reason   NVARCHAR(500)   NULL,
        CONSTRAINT pk_invoices PRIMARY KEY (invoice_id),
        CONSTRAINT uq_inv_code UNIQUE (invoice_code),
        CONSTRAINT fk_inv_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_inv_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_inv_issued_by FOREIGN KEY (issued_by) REFERENCES users(user_id),
        CONSTRAINT fk_inv_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(user_id),
        CONSTRAINT ck_inv_status CHECK (status IN ('DRAFT','ISSUED','PAID','CANCELLED')),
        CONSTRAINT ck_inv_period CHECK (period_end >= period_start),
        CONSTRAINT ck_inv_total CHECK (total_amount >= 0),
        /* Da phat hanh thi phai biet ai phat hanh va luc nao */
        CONSTRAINT ck_inv_issued CHECK (
            status = 'DRAFT' OR status = 'CANCELLED'
         OR (issued_by IS NOT NULL AND issued_at IS NOT NULL)),
        /* Huy phai co ly do: day la chung tu tai chinh */
        CONSTRAINT ck_inv_cancel CHECK (
            status <> 'CANCELLED'
         OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL
             AND cancel_reason IS NOT NULL))
    );
    PRINT 'Da tao bang invoices';
END
ELSE
    PRINT 'Bang invoices da co, bo qua';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_inv_patient' AND object_id = OBJECT_ID('dbo.invoices'))
    CREATE INDEX ix_inv_patient ON invoices(patient_id, period_start DESC);
GO

IF OBJECT_ID('dbo.invoice_lines', 'U') IS NULL
BEGIN
    CREATE TABLE invoice_lines (
        line_id         BIGINT          NOT NULL IDENTITY(1,1),
        invoice_id      BIGINT          NOT NULL,
        /* NULL cho dong dieu chinh thu cong, vi dong do khong gan voi ca nao */
        shift_id        BIGINT          NULL,
        description     NVARCHAR(255)   NOT NULL,
        hours           DECIMAL(9,2)    NOT NULL,
        unit_price      DECIMAL(18,2)   NOT NULL,
        amount          DECIMAL(18,2)   NOT NULL,
        is_active       BIT             NOT NULL CONSTRAINT df_invl_active DEFAULT 1,
        CONSTRAINT pk_invoice_lines PRIMARY KEY (line_id),
        CONSTRAINT fk_invl_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(invoice_id),
        CONSTRAINT fk_invl_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT ck_invl_hours CHECK (hours >= 0),
        CONSTRAINT ck_invl_price CHECK (unit_price >= 0),
        CONSTRAINT ck_invl_amount CHECK (amount >= 0)
    );
    PRINT 'Da tao bang invoice_lines';
END
ELSE
    PRINT 'Bang invoice_lines da co, bo qua';
GO

/* CHOT CHAN QUAN TRONG NHAT CUA CN-64: mot ca chi duoc thu tien MOT LAN.
   Chi muc loc bo qua cac dong dieu chinh thu cong vi chung khong gan voi ca. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_invl_shift_active' AND object_id = OBJECT_ID('dbo.invoice_lines'))
    CREATE UNIQUE INDEX uq_invl_shift_active
        ON invoice_lines(shift_id) WHERE is_active = 1 AND shift_id IS NOT NULL;
GO

IF OBJECT_ID('dbo.invoice_payments', 'U') IS NULL
BEGIN
    CREATE TABLE invoice_payments (
        payment_id      BIGINT          NOT NULL IDENTITY(1,1),
        invoice_id      BIGINT          NOT NULL,
        amount          DECIMAL(18,2)   NOT NULL,
        paid_at         DATETIME2(0)    NOT NULL,
        method          VARCHAR(20)     NOT NULL,
        note            NVARCHAR(255)   NULL,
        recorded_by     BIGINT          NOT NULL,
        recorded_at     DATETIME2(0)    NOT NULL
            CONSTRAINT df_pay_recorded DEFAULT SYSDATETIME(),
        CONSTRAINT pk_invoice_payments PRIMARY KEY (payment_id),
        CONSTRAINT fk_pay_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(invoice_id),
        CONSTRAINT fk_pay_recorded_by FOREIGN KEY (recorded_by) REFERENCES users(user_id),
        CONSTRAINT ck_pay_amount CHECK (amount > 0),
        CONSTRAINT ck_pay_method CHECK (method IN ('CASH','TRANSFER','CARD','OTHER'))
    );
    PRINT 'Da tao bang invoice_payments';
END
ELSE
    PRINT 'Bang invoice_payments da co, bo qua';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_pay_invoice' AND object_id = OBJECT_ID('dbo.invoice_payments'))
    CREATE INDEX ix_pay_invoice ON invoice_payments(invoice_id, paid_at);
GO

/* ============================================================================
   CN-67. QUAN LY THUOC
   ----------------------------------------------------------------------------
   VI SAO KHONG CHO SUA TEN THUOC VA LIEU TAI CHO
   Neu sua lieu ngay tren ban ghi cu, toan bo lich su "da cho uong" truoc do
   bong nhien mang y nghia khac: nguoi doc se tuong hom qua da cho uong theo
   lieu MOI. Doi lieu bat buoc phai ngung thuoc cu va tao ban ghi moi, de moi
   lan cho uong luon truy nguoc duoc ve dung lieu tai thoi diem do.

   Van giu nguyen tac khong thu thap qua muc: chi ghi thu can cho viec cham
   soc, khong bien day thanh benh an dien tu.
   ============================================================================ */
IF OBJECT_ID('dbo.medications', 'U') IS NULL
BEGIN
    CREATE TABLE medications (
        medication_id   BIGINT          NOT NULL IDENTITY(1,1),
        patient_id      BIGINT          NOT NULL,
        drug_name       NVARCHAR(200)   NOT NULL,
        dose            NVARCHAR(100)   NOT NULL,
        route           VARCHAR(20)     NOT NULL,
        frequency       NVARCHAR(100)   NOT NULL,
        instruction     NVARCHAR(500)   NULL,
        prescribed_by   NVARCHAR(150)   NULL,   -- ten bac si ke, chi de doi chieu
        start_date      DATE            NOT NULL,
        end_date        DATE            NULL,
        is_active       BIT             NOT NULL CONSTRAINT df_med_active DEFAULT 1,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_med_created DEFAULT SYSDATETIME(),
        stopped_by      BIGINT          NULL,
        stopped_at      DATETIME2(0)    NULL,
        stop_reason     NVARCHAR(500)   NULL,
        CONSTRAINT pk_medications PRIMARY KEY (medication_id),
        CONSTRAINT fk_med_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_med_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_med_stopped_by FOREIGN KEY (stopped_by) REFERENCES users(user_id),
        CONSTRAINT ck_med_route CHECK (route IN ('ORAL','TOPICAL','INJECTION','INHALED','OTHER')),
        CONSTRAINT ck_med_dates CHECK (end_date IS NULL OR end_date >= start_date),
        /* Ngung thuoc phai biet ai ngung, luc nao va vi sao */
        CONSTRAINT ck_med_stopped CHECK (
            (is_active = 1 AND stopped_by IS NULL AND stopped_at IS NULL
                           AND stop_reason IS NULL)
         OR (is_active = 0 AND stopped_by IS NOT NULL AND stopped_at IS NOT NULL
                           AND stop_reason IS NOT NULL))
    );
    PRINT 'Da tao bang medications';
END
ELSE
    PRINT 'Bang medications da co, bo qua';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_med_patient' AND object_id = OBJECT_ID('dbo.medications'))
    CREATE INDEX ix_med_patient ON medications(patient_id, is_active);
GO

IF OBJECT_ID('dbo.medication_administrations', 'U') IS NULL
BEGIN
    CREATE TABLE medication_administrations (
        admin_id        BIGINT          NOT NULL IDENTITY(1,1),
        medication_id   BIGINT          NOT NULL,
        shift_id        BIGINT          NOT NULL,
        /* GIVEN da cho uong, REFUSED nguoi benh tu choi,
           HELD co y hoan lai, NOT_AVAILABLE khong co thuoc de dung */
        status          VARCHAR(20)     NOT NULL,
        administered_at DATETIME2(0)    NOT NULL,
        /* Bat buoc khi khong phai GIVEN. Lieu khong duoc cho uong ma khong noi
           ly do la mot khoang trong trong ho so, khong phai "khong co gi xay ra". */
        reason          NVARCHAR(500)   NULL,
        /* Loi ke cua nguoi benh, giu nguyen van khi ho tu choi */
        patient_words   NVARCHAR(500)   NULL,
        notified_coordinator BIT        NOT NULL
            CONSTRAINT df_ma_notified DEFAULT 0,
        recorded_by     BIGINT          NOT NULL,
        recorded_at     DATETIME2(0)    NOT NULL
            CONSTRAINT df_ma_recorded DEFAULT SYSDATETIME(),
        CONSTRAINT pk_medication_administrations PRIMARY KEY (admin_id),
        CONSTRAINT fk_ma_medication FOREIGN KEY (medication_id)
            REFERENCES medications(medication_id),
        CONSTRAINT fk_ma_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_ma_recorded_by FOREIGN KEY (recorded_by) REFERENCES users(user_id),
        CONSTRAINT ck_ma_status CHECK (status IN ('GIVEN','REFUSED','HELD','NOT_AVAILABLE')),
        CONSTRAINT ck_ma_reason CHECK (status = 'GIVEN' OR reason IS NOT NULL)
    );
    PRINT 'Da tao bang medication_administrations';
END
ELSE
    PRINT 'Bang medication_administrations da co, bo qua';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_ma_shift' AND object_id = OBJECT_ID('dbo.medication_administrations'))
    CREATE INDEX ix_ma_shift ON medication_administrations(shift_id, medication_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_ma_medication' AND object_id = OBJECT_ID('dbo.medication_administrations'))
    CREATE INDEX ix_ma_medication
        ON medication_administrations(medication_id, administered_at DESC);
GO

/* ============================================================================
   PHAN QUYEN CHO TAI KHOAN UNG DUNG
   ----------------------------------------------------------------------------
   File 05 duyet danh sach bang tai thoi diem do nen cac bang tao sau van con
   xoa duoc. Voi bang tien va bang thuoc thi cho nay dac biet nghiem trong.
   ============================================================================ */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    DECLARE @newTables TABLE (name SYSNAME PRIMARY KEY);
    INSERT INTO @newTables VALUES
        ('timesheets'), ('timesheet_lines'),
        ('invoices'), ('invoice_lines'), ('invoice_payments'),
        ('medications'), ('medication_administrations');

    SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                       + N' TO homecare_app;' + CHAR(10)
      FROM sys.tables t
      JOIN @newTables n ON n.name = t.name
     WHERE t.schema_id = SCHEMA_ID('dbo');

    IF LEN(@sql) > 0
    BEGIN
        EXEC sp_executesql @sql;
        PRINT 'Da chan xoa tren 7 bang moi';
    END
END
ELSE
    PRINT 'Chua co tai khoan homecare_app, bo qua phan quyen';
GO

/* ============================================================================
   VIEW: CA DA HOAN THANH CHUA VAO BANG CONG
   ----------------------------------------------------------------------------
   Dung khi sinh bang cong. Chi lay ca DA HOAN THANH va CHUA nam trong dong
   bang cong nao dang hieu luc — do la cach chan tra cong hai lan ngay tu buoc
   chon du lieu, truoc khi cham toi chi muc loc o tang co so du lieu.
   ============================================================================ */
IF OBJECT_ID('dbo.v_payable_shifts', 'V') IS NOT NULL
    DROP VIEW dbo.v_payable_shifts;
GO
CREATE VIEW dbo.v_payable_shifts
AS
SELECT
    s.shift_id,
    a.caregiver_id,
    a.agreed_rate,
    s.patient_id,
    p.full_name             AS patient_name,
    s.start_datetime,
    s.end_datetime,
    e.check_in_at,
    e.check_out_at
FROM shifts s
JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1
JOIN patients p          ON p.patient_id = s.patient_id
LEFT JOIN shift_executions e ON e.shift_id = s.shift_id
WHERE s.status = 'COMPLETED'
  AND NOT EXISTS (SELECT 1 FROM timesheet_lines l
                   WHERE l.shift_id = s.shift_id AND l.is_active = 1);
GO
PRINT 'Da tao view v_payable_shifts';
GO

/* ============================================================================
   VIEW: CA DA HOAN THANH CHUA XUAT HOA DON
   ----------------------------------------------------------------------------
   Lay don gia tu service_requests (tien THU cua gia dinh), khong phai tu
   shift_assignments (tien TRA cho nguoi cham soc).
   ============================================================================ */
IF OBJECT_ID('dbo.v_billable_shifts', 'V') IS NOT NULL
    DROP VIEW dbo.v_billable_shifts;
GO
CREATE VIEW dbo.v_billable_shifts
AS
SELECT
    s.shift_id,
    s.patient_id,
    p.full_name             AS patient_name,
    st.service_name,
    sr.agreed_hourly_rate,
    s.start_datetime,
    s.end_datetime,
    e.check_in_at,
    e.check_out_at
FROM shifts s
JOIN patients p          ON p.patient_id = s.patient_id
JOIN care_plans cp       ON cp.care_plan_id = s.care_plan_id
JOIN service_requests sr ON sr.request_id = cp.request_id
JOIN service_types st    ON st.service_type_id = sr.service_type_id
LEFT JOIN shift_executions e ON e.shift_id = s.shift_id
WHERE s.status = 'COMPLETED'
  AND NOT EXISTS (SELECT 1 FROM invoice_lines l
                   WHERE l.shift_id = s.shift_id AND l.is_active = 1);
GO
PRINT 'Da tao view v_billable_shifts';
GO

PRINT '=== 07: hoan tat ===';
GO
