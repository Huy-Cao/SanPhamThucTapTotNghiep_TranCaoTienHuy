/* =========================================================================
   Migration 10 — CHOT CHAN GIO BAM CA O TANG CO SO DU LIEU

   Van de duoc sua:
     Ung dung chan "bam bat dau ca qua som / qua muon" bang dong ho cua
     THIET BI, con co so du lieu ghi gio vao bang SYSDATETIME() cua MAY CHU.
     Hai moc khac nhau o hai cho khac nhau tao ra mot lo hong khai thac duoc:
     voi ca 8h00-12h00, luc 6h00 nguoi cham soc chinh dong ho dien thoai
     thanh 7h45 thi ung dung cho bam bat dau, con co so du lieu ghi gio vao
     la 6h00. Bang cong cuoi tuan cong ra 6 gio thay vi 4 gio, va khong co
     gi trong du lieu cho thay do la bat thuong.

   Da sua o tang ung dung (ServerClock doc SYSDATETIME trong cung giao dich).
   Tep nay them LOP CHAN THU HAI ngay trong thu tuc, dung nguyen tac cua du
   an: quy tac quan trong phai chan o tang co so du lieu chu khong chi o
   giao dien. Ke ca goi thang vao thu tuc cung khong lach duoc.

   An toan du lieu:
     - KHONG tao bang, KHONG sua bang, KHONG xoa du lieu.
     - Chi tao lai MOT thu tuc. Hai tham so moi deu co gia tri mac dinh nen
       moi loi goi cu van chay dung nhu truoc.
     - Chay lai nhieu lan cho cung ket qua.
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
/* BAT BUOC phai dat truoc khi tao thu tuc.
   Thu tuc GHI NHO cac tuy chon SET tai thoi diem duoc tao, va tuy chon da
   ghi nho se DE LEN tuy chon cua phien goi no. Neu tao thu tuc voi
   QUOTED_IDENTIFIER OFF (mac dinh cua sqlcmd) thi ve sau, khi bang ma thu
   tuc ghi vao co them mot chi muc CO LOC, moi lenh INSERT trong thu tuc se
   bi tu choi — du phien goi da dat dung tuy chon. Loi bao ra khong he nhac
   toi thu tuc nen rat kho lan ra nguyen nhan. */
SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

PRINT '--- Migration 10: chot chan gio bam ca ---';
GO

/* Kiem tra truoc: dem so ban ghi cham cong hien co, de doi chieu sau khi chay */
DECLARE @before INT;
SELECT @before = COUNT(*) FROM shift_executions;
PRINT 'So ban ghi shift_executions TRUOC khi chay: ' + CAST(@before AS VARCHAR(20));
GO

/* -------------------------------------------------------------------------
   sp_check_in — them kiem tra gio theo dong ho MAY CHU

   Hai tham so moi:
     @earliest_minutes  duoc bam som nhat bao nhieu phut truoc gio ca
     @latest_minutes    muon nhat bao nhieu phut sau gio ca thi con bam duoc
   Mac dinh trung voi Rules.CHECK_IN_EARLIEST_MINUTES va
   Rules.CHECK_IN_LATEST_MINUTES ben ung dung. Truyen 0 de bo qua kiem tra —
   danh cho du lieu kiem thu can dung gio tuy y.

   Tuong thich SQL Server 2014: khong dung CREATE OR ALTER (2016 SP1+)
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.sp_check_in', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_check_in;
GO
CREATE PROCEDURE sp_check_in
    @shift_id         BIGINT,
    @caregiver_id     BIGINT,
    @earliest_minutes INT = 30,
    @latest_minutes   INT = 120
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRANSACTION;

    DECLARE @assignment_id BIGINT, @care_plan_id BIGINT, @start DATETIME2(0);
    DECLARE @now DATETIME2(0) = CAST(SYSDATETIME() AS DATETIME2(0));

    SELECT @assignment_id = a.assignment_id,
           @care_plan_id  = s.care_plan_id,
           @start         = s.start_datetime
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

    /* Chot chan gio, tinh theo dong ho may chu.
       So sanh bang DATEDIFF de khong phu thuoc mui gio cua may khach. */
    IF @earliest_minutes > 0 AND DATEDIFF(MINUTE, @now, @start) > @earliest_minutes
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50030, 'Chua den gio bat dau ca (gio may chu).', 1;
    END

    IF @latest_minutes > 0 AND DATEDIFF(MINUTE, @start, @now) > @latest_minutes
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50031, 'Da qua han bam bat dau ca (gio may chu).', 1;
    END

    INSERT INTO shift_executions (shift_id, assignment_id, check_in_at)
    VALUES (@shift_id, @assignment_id, @now);

    /* Sinh checklist tu mau cua care plan */
    INSERT INTO shift_task_records (shift_id, plan_task_id, is_done)
    SELECT @shift_id, t.plan_task_id, 0
    FROM care_plan_tasks t
    WHERE t.care_plan_id = @care_plan_id;

    UPDATE shifts SET status = 'IN_PROGRESS', updated_at = SYSDATETIME() WHERE shift_id = @shift_id;

    COMMIT TRANSACTION;
END;
GO

/* Cap lai quyen chay cho tai khoan ung dung: DROP PROCEDURE xoa luon quyen
   da cap tren thu tuc cu. Bo qua neu login chua ton tai (moi truong dev). */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    GRANT EXECUTE ON dbo.sp_check_in TO homecare_app;
    PRINT 'Da cap lai quyen EXECUTE tren sp_check_in cho homecare_app.';
END
ELSE
    PRINT 'Bo qua cap quyen: chua co user homecare_app trong CSDL nay.';
GO

/* Kiem tra sau: so ban ghi phai KHONG doi — tep nay khong dung toi du lieu */
DECLARE @after INT;
SELECT @after = COUNT(*) FROM shift_executions;
PRINT 'So ban ghi shift_executions SAU khi chay: ' + CAST(@after AS VARCHAR(20));
DECLARE @procs INT;
SELECT @procs = COUNT(*) FROM sys.procedures WHERE name = 'sp_check_in';
PRINT 'So thu tuc sp_check_in hien co: ' + CAST(@procs AS VARCHAR(10));
GO

PRINT '--- Migration 10 hoan tat ---';
GO
