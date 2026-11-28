/* =========================================================================
   VIEW + STORED PROCEDURE nghiep vu
   File : 03_views_and_procedures.sql  (chay sau 01, 02)
   Muc dich: nhung truy van dung lai nhieu lan + demo transaction/locking
             cho nghiep vu phan cong caregiver.
   ========================================================================= */
USE HomeCareDB;
GO

/* Bat buoc cho filtered index: sqlcmd mac dinh de QUOTED_IDENTIFIER OFF */
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

/* -------------------------------------------------------------------------
   VIEW 1: Lich cham soc day du (dung cho man hinh calendar cua ca 3 role)
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.v_shift_schedule', 'V') IS NOT NULL DROP VIEW dbo.v_shift_schedule;
GO
CREATE VIEW v_shift_schedule AS
SELECT
    s.shift_id,
    s.start_datetime,
    s.end_datetime,
    DATEDIFF(MINUTE, s.start_datetime, s.end_datetime) / 60.0 AS duration_hours,  -- TINH, khong luu
    s.status                AS shift_status,
    p.patient_id,
    p.patient_code,
    p.full_name             AS patient_name,
    st.service_name,
    a.assignment_id,
    a.status                AS assignment_status,
    a.agreed_rate,
    c.caregiver_id,
    c.caregiver_code,
    ucg.full_name           AS caregiver_name,
    ucg.avatar_url          AS caregiver_avatar,
    e.check_in_at,
    e.check_out_at
FROM shifts s
JOIN patients p          ON p.patient_id = s.patient_id
JOIN care_plans cp       ON cp.care_plan_id = s.care_plan_id
JOIN service_requests sr ON sr.request_id = cp.request_id
JOIN service_types st    ON st.service_type_id = sr.service_type_id
LEFT JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1
LEFT JOIN caregivers c   ON c.caregiver_id = a.caregiver_id
LEFT JOIN users ucg      ON ucg.user_id = c.user_id
LEFT JOIN shift_executions e ON e.shift_id = s.shift_id;
GO

/* -------------------------------------------------------------------------
   VIEW 2: Bao cao cuoi ca cho nguoi nha (chuc nang 45)
   So viec hoan thanh la DERIVED - tinh tu shift_task_records.
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.v_shift_report', 'V') IS NOT NULL DROP VIEW dbo.v_shift_report;
GO
CREATE VIEW v_shift_report AS
SELECT
    s.shift_id,
    s.patient_id,
    s.start_datetime,
    s.end_datetime,
    s.status                AS shift_status,
    cr.condition_code,
    cr.note                 AS caregiver_note,
    cr.systolic_bp, cr.diastolic_bp, cr.pulse, cr.temperature_c,
    (SELECT COUNT(*) FROM shift_task_records t WHERE t.shift_id = s.shift_id)                  AS total_tasks,
    (SELECT COUNT(*) FROM shift_task_records t WHERE t.shift_id = s.shift_id AND t.is_done = 1) AS done_tasks,
    (SELECT COUNT(*) FROM incidents i WHERE i.shift_id = s.shift_id)                            AS incident_count
FROM shifts s
LEFT JOIN care_records cr ON cr.shift_id = s.shift_id;
GO

/* -------------------------------------------------------------------------
   VIEW 3: Ky nang caregiver dang co (phuc vu kiem tra matching)
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.v_caregiver_skill', 'V') IS NOT NULL DROP VIEW dbo.v_caregiver_skill;
GO
CREATE VIEW v_caregiver_skill AS
SELECT cs.caregiver_id, sk.skill_id, sk.skill_code, sk.skill_name, cs.proficiency
FROM caregiver_skills cs
JOIN skills sk ON sk.skill_id = cs.skill_id
WHERE sk.is_active = 1;
GO

/* -------------------------------------------------------------------------
   FUNCTION: caregiver co du ky nang cho ca nay khong? (chuc nang 27)
   Tra ve 1 neu du, 0 neu thieu.
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.fn_caregiver_has_required_skills', 'FN') IS NOT NULL DROP FUNCTION dbo.fn_caregiver_has_required_skills;
GO
CREATE FUNCTION fn_caregiver_has_required_skills
(
    @caregiver_id BIGINT,
    @shift_id     BIGINT
)
RETURNS BIT
AS
BEGIN
    DECLARE @missing INT;

    SELECT @missing = COUNT(*)
    FROM shifts s
    JOIN care_plans cp       ON cp.care_plan_id = s.care_plan_id
    JOIN service_requests sr ON sr.request_id = cp.request_id
    JOIN service_type_required_skills rs ON rs.service_type_id = sr.service_type_id
    WHERE s.shift_id = @shift_id
      AND NOT EXISTS (
            SELECT 1 FROM caregiver_skills cs
            WHERE cs.caregiver_id = @caregiver_id
              AND cs.skill_id = rs.skill_id
      );

    RETURN CASE WHEN ISNULL(@missing, 0) = 0 THEN 1 ELSE 0 END;
END;
GO

/* -------------------------------------------------------------------------
   PROC: Phan cong caregiver cho ca (chuc nang 25-27)
   Demo day du: TRANSACTION + LOCK + kiem tra nghiep vu nhieu buoc.
   UPDLOCK/HOLDLOCK chan race condition khi 2 dieu phoi vien cung gan
   1 caregiver vao 2 ca trung gio.
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.sp_assign_caregiver', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_assign_caregiver;
GO
CREATE PROCEDURE sp_assign_caregiver
    @shift_id       BIGINT,
    @caregiver_id   BIGINT,
    @assigned_by    BIGINT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    BEGIN TRANSACTION;

    DECLARE @start DATETIME2(0), @end DATETIME2(0), @shift_status VARCHAR(20), @rate DECIMAL(18,2);

    /* B1. Khoa dong ca lai trong suot transaction */
    SELECT @start = start_datetime, @end = end_datetime, @shift_status = status
    FROM shifts WITH (UPDLOCK, HOLDLOCK)
    WHERE shift_id = @shift_id;

    IF @start IS NULL
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50010, 'Ca cham soc khong ton tai.', 1;
    END

    IF @shift_status NOT IN ('CREATED','ASSIGNED')
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50011, 'Chi phan cong duoc ca o trang thai CREATED hoac ASSIGNED.', 1;
    END

    /* B2. Caregiver phai dang lam viec */
    SELECT @rate = hourly_rate
    FROM caregivers WITH (UPDLOCK, HOLDLOCK)
    WHERE caregiver_id = @caregiver_id AND status IN ('AVAILABLE','BUSY');

    IF @rate IS NULL
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50012, 'Caregiver khong ton tai hoac dang nghi/ngung hoat dong.', 1;
    END

    /* B3. Kiem tra ky nang */
    IF dbo.fn_caregiver_has_required_skills(@caregiver_id, @shift_id) = 0
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50013, 'Caregiver khong du ky nang yeu cau cua dich vu.', 1;
    END

    /* B4. Kiem tra trung ca (trigger van la chot chan cuoi cung) */
    IF EXISTS (
        SELECT 1 FROM shift_assignments WITH (UPDLOCK, HOLDLOCK)
        WHERE caregiver_id = @caregiver_id
          AND is_active = 1
          AND status IN ('PENDING','ACCEPTED')
          AND start_datetime < @end
          AND @start < end_datetime
    )
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50014, 'Caregiver da co ca khac trung khoang thoi gian nay.', 1;
    END

    /* B5. Neu ca da co nguoi -> danh dau bi thay the (chuc nang 28) */
    UPDATE shift_assignments
       SET is_active = 0, status = 'REPLACED'
     WHERE shift_id = @shift_id AND is_active = 1;

    /* B6. Tao phan cong moi, SNAPSHOT don gia */
    INSERT INTO shift_assignments
        (shift_id, caregiver_id, assigned_by, agreed_rate, status, is_active, start_datetime, end_datetime)
    VALUES
        (@shift_id, @caregiver_id, @assigned_by, @rate, 'PENDING', 1, @start, @end);

    DECLARE @assignment_id BIGINT = SCOPE_IDENTITY();

    /* B7. Cap nhat ca */
    UPDATE shifts SET status = 'ASSIGNED', updated_at = SYSDATETIME() WHERE shift_id = @shift_id;

    /* B8. Thong bao cho caregiver */
    INSERT INTO notifications (user_id, title, message, notif_type, ref_entity_type, ref_entity_id)
    SELECT c.user_id,
           N'Bạn có ca chăm sóc mới',
           N'Ca lúc ' + CONVERT(NVARCHAR(20), @start, 120),
           'SHIFT_ASSIGNED', 'SHIFT', @shift_id
    FROM caregivers c WHERE c.caregiver_id = @caregiver_id;

    /* B9. Audit log */
    INSERT INTO audit_logs (user_id, action, entity_type, entity_id, detail)
    VALUES (@assigned_by, 'ASSIGN', 'SHIFT', @shift_id,
            N'Phân công điều dưỡng viên #' + CAST(@caregiver_id AS NVARCHAR(20)));

    COMMIT TRANSACTION;

    SELECT @assignment_id AS assignment_id;
END;
GO

/* -------------------------------------------------------------------------
   PROC: Check-in (chuc nang 33) - dong thoi sinh checklist cua ca tu care plan
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.sp_check_in', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_check_in;
GO
CREATE PROCEDURE sp_check_in
    @shift_id     BIGINT,
    @caregiver_id BIGINT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;

    DECLARE @assignment_id BIGINT, @care_plan_id BIGINT;

    SELECT @assignment_id = a.assignment_id, @care_plan_id = s.care_plan_id
    FROM shift_assignments a WITH (UPDLOCK, HOLDLOCK)
    JOIN shifts s ON s.shift_id = a.shift_id
    WHERE a.shift_id = @shift_id
      AND a.caregiver_id = @caregiver_id
      AND a.is_active = 1
      AND a.status = 'ACCEPTED'
      AND s.status = 'ACCEPTED';

    IF @assignment_id IS NULL
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50020, 'Khong tim thay ca da duoc nhan cua caregiver nay.', 1;
    END

    INSERT INTO shift_executions (shift_id, assignment_id, check_in_at)
    VALUES (@shift_id, @assignment_id, SYSDATETIME());

    /* Sinh checklist tu mau cua care plan */
    INSERT INTO shift_task_records (shift_id, plan_task_id, is_done)
    SELECT @shift_id, t.plan_task_id, 0
    FROM care_plan_tasks t
    WHERE t.care_plan_id = @care_plan_id;

    UPDATE shifts SET status = 'IN_PROGRESS', updated_at = SYSDATETIME() WHERE shift_id = @shift_id;

    COMMIT TRANSACTION;
END;
GO

/* -------------------------------------------------------------------------
   PROC: Ket thuc ca (chuc nang 36) - bat buoc phai co ghi nhan tinh trang
   va da lam het cac task BAT BUOC.
   ------------------------------------------------------------------------- */
/* Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+) */
IF OBJECT_ID('dbo.sp_check_out', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_check_out;
GO
CREATE PROCEDURE sp_check_out
    @shift_id       BIGINT,
    @caregiver_id   BIGINT,
    @condition_code VARCHAR(20),
    @note           NVARCHAR(1000) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;

    IF NOT EXISTS (
        SELECT 1 FROM shifts WITH (UPDLOCK, HOLDLOCK)
        WHERE shift_id = @shift_id AND status = 'IN_PROGRESS')
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50021, 'Ca khong o trang thai IN_PROGRESS.', 1;
    END

    IF EXISTS (
        SELECT 1
        FROM shift_task_records r
        JOIN care_plan_tasks t ON t.plan_task_id = r.plan_task_id
        WHERE r.shift_id = @shift_id AND t.is_mandatory = 1 AND r.is_done = 0)
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50022, 'Con cong viec bat buoc chua hoan thanh.', 1;
    END

    UPDATE shift_executions SET check_out_at = SYSDATETIME() WHERE shift_id = @shift_id;

    INSERT INTO care_records (shift_id, caregiver_id, patient_id, condition_code, note)
    SELECT @shift_id, @caregiver_id, s.patient_id, @condition_code, @note
    FROM shifts s WHERE s.shift_id = @shift_id;

    UPDATE shifts SET status = 'COMPLETED', updated_at = SYSDATETIME() WHERE shift_id = @shift_id;

    COMMIT TRANSACTION;
END;
GO

/* =========================================================================
   MOT SO TRUY VAN NGHIEP VU MAU (de tham khao khi viet repository)
   =========================================================================

-- 1) Lich cua 1 caregiver trong ngay (dung index ix_sa_caregiver_time)
SELECT * FROM v_shift_schedule
WHERE caregiver_id = 1
  AND start_datetime >= '2026-09-01' AND start_datetime < '2026-09-02'
ORDER BY start_datetime;

-- 2) Tim caregiver rank theo do phu hop cho 1 ca: du ky nang + khong trung gio
DECLARE @sid BIGINT = 1, @st DATETIME2(0), @en DATETIME2(0);
SELECT @st = start_datetime, @en = end_datetime FROM shifts WHERE shift_id = @sid;

SELECT c.caregiver_id, u.full_name, c.hourly_rate
FROM caregivers c
JOIN users u ON u.user_id = c.user_id
WHERE c.status = 'AVAILABLE'
  AND dbo.fn_caregiver_has_required_skills(c.caregiver_id, @sid) = 1
  AND NOT EXISTS (
        SELECT 1 FROM shift_assignments a
        WHERE a.caregiver_id = c.caregiver_id AND a.is_active = 1
          AND a.status IN ('PENDING','ACCEPTED')
          AND a.start_datetime < @en AND @st < a.end_datetime);

-- 3) Lich su cham soc cua 1 benh nhan (chuc nang 11)
SELECT start_datetime, caregiver_name, shift_status
FROM v_shift_schedule WHERE patient_id = 1 ORDER BY start_datetime DESC;

-- 4) Lich su su co (chuc nang 41)
SELECT i.incident_code, p.full_name AS patient, i.incident_type, i.severity,
       i.occurred_at, u.full_name AS reported_by, i.status, i.resolution
FROM incidents i
JOIN patients p ON p.patient_id = i.patient_id
JOIN users u ON u.user_id = i.reported_by
ORDER BY i.occurred_at DESC;

-- 5) Doanh thu du kien theo ca (dung agreed_rate da snapshot, KHONG lay rate hien tai)
SELECT s.shift_id, a.agreed_rate,
       a.agreed_rate * (DATEDIFF(MINUTE, s.start_datetime, s.end_datetime) / 60.0) AS amount
FROM shifts s
JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1
WHERE s.status = 'COMPLETED';

-- 6) Chung chi sap het han trong 30 ngay
SELECT c.caregiver_code, u.full_name, cc.certificate_name, cc.expiry_date
FROM caregiver_certificates cc
JOIN caregivers c ON c.caregiver_id = cc.caregiver_id
JOIN users u ON u.user_id = c.user_id
WHERE cc.expiry_date IS NOT NULL
  AND cc.expiry_date BETWEEN CAST(SYSDATETIME() AS DATE) AND DATEADD(DAY, 30, CAST(SYSDATETIME() AS DATE));

========================================================================= */
