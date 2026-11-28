/* =========================================================================
   Migration 13 — CHI MUC CHO CAC MAN HINH CHAM

   Van de duoc sua:
     Do tren co so du lieu co 91.910 dong nhat ky va 14.186 ca:
       - Man "Nhat ky thao tac" mat 13,8 GIAY -> ung dung bao loi ket noi
       - Man "Phan cong" mat 6,3 giay
       - Man "Cho ca trong" mat 2,8 giay
       - Man "Nguy co te nga" mat 2,9 giay

     Nguyen nhan chung: cau truy van sap xep hoac loc theo THOI GIAN, nhung
     moi chi muc hien co deu dat cot thoi gian o vi tri thu hai hoac thu ba.
     Chi muc chi dung duoc khi cot dau tien cua no nam trong dieu kien loc,
     nen voi mot cau "lay 200 dong moi nhat" thi may chu phai doc TOAN BO bang
     roi sap xep lai.

   An toan du lieu:
     - CHI THEM chi muc. Khong tao bang, khong sua bang, khong xoa du lieu.
     - Chi muc khong doi ket qua cua bat ky cau truy van nao, chi doi duong di
       may chu chon de lay ket qua do.
     - Chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

USE HomeCareDB;
GO

/* Hai tuy chon nay PHAI bat truoc khi tao chi muc.
   sqlcmd mac dinh chay voi QUOTED_IDENTIFIER OFF, va khi do SQL Server tu choi
   CREATE INDEX tren bang co chi muc loc hoac cot tinh, bao loi 1934. Chay cung
   mot tep bang SSMS thi khong sao vi SSMS bat san — nen loi chi lo ra khi dung
   lai co so du lieu bang dong lenh, dung luc khong ai ngo. Dat o day thi tep
   chay dung du goi bang cach nao. */
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
GO

/* -------------------------------------------------------------------------
   1. NHAT KY THAO TAC — nang nhat trong bon man

   Man hinh mac dinh hien "200 dong moi nhat", khong loc gi. Hai chi muc cu
   deu bat dau bang entity_type hoac user_id nen khong dung duoc cho cau nay.

   Cot INCLUDE giup lay du du lieu ngay tren chi muc, khoi phai quay ve bang
   chinh cho tung dong. Khong dua cot detail vao vi no dai, va chi 200 dong
   can no nen quay ve bang chinh cho tung dong van re hon.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_audit_time' AND object_id = OBJECT_ID('dbo.audit_logs'))
    CREATE INDEX ix_audit_time
        ON audit_logs(created_at DESC)
        INCLUDE (user_id, action, entity_type, entity_id);
GO

/* Ba the loc tren man nhat ky: Tao moi / Cap nhat / Xoa */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_audit_action_time' AND object_id = OBJECT_ID('dbo.audit_logs'))
    CREATE INDEX ix_audit_action_time
        ON audit_logs(action, created_at DESC)
        INCLUDE (user_id, entity_type, entity_id);
GO

/* -------------------------------------------------------------------------
   2. PHAN CONG — xet ca danh sach nhan su cho mot ca

   Cac cau gop hoi "trong khung gio nay, ai dang ban" nen chi loc theo thoi
   gian, khong loc theo tung nguoi. Chi muc cu ix_sa_caregiver_time dat
   caregiver_id o dau nen khong dung duoc.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sa_time' AND object_id = OBJECT_ID('dbo.shift_assignments'))
    CREATE INDEX ix_sa_time
        ON shift_assignments(start_datetime, end_datetime)
        INCLUDE (caregiver_id, shift_id, is_active, status, agreed_rate);
GO

/* Tra nguoc tu ca ra luot phan cong: dung o man chi tiet ca, bang cong,
   hoa don va moi cho chot quyen theo ca. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sa_shift' AND object_id = OBJECT_ID('dbo.shift_assignments'))
    CREATE INDEX ix_sa_shift
        ON shift_assignments(shift_id, is_active)
        INCLUDE (caregiver_id, status, agreed_rate);
GO

/* -------------------------------------------------------------------------
   3. CHO CA TRONG va LICH THEO NGAY

   Ca duoc loc theo khoang thoi gian trong ngay. Chi muc cu
   ix_shifts_status_time dat status o dau, nen cau "ca cua ngay hom nay,
   moi trang thai" khong dung duoc.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_shifts_time' AND object_id = OBJECT_ID('dbo.shifts'))
    CREATE INDEX ix_shifts_time
        ON shifts(start_datetime)
        INCLUDE (patient_id, care_plan_id, end_datetime, status);
GO

/* -------------------------------------------------------------------------
   4. SU CO — man danh sach sap theo muc do roi toi thoi gian
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_inc_time' AND object_id = OBJECT_ID('dbo.incidents'))
    CREATE INDEX ix_inc_time
        ON incidents(occurred_at DESC)
        INCLUDE (patient_id, reported_by, incident_type, severity, status, shift_id);
GO

/* -------------------------------------------------------------------------
   5. BAN GHI CHAM SOC — phan suy luan doc toan bo lich su cua nguoi benh
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_cr_shift' AND object_id = OBJECT_ID('dbo.care_records'))
    CREATE INDEX ix_cr_shift
        ON care_records(shift_id)
        INCLUDE (patient_id, caregiver_id, condition_code, recorded_at);
GO

PRINT N'Migration 13: da them chi muc cho cac man hinh cham.';
GO
