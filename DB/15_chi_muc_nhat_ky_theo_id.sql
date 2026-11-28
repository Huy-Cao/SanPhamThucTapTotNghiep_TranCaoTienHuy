/* =========================================================================
   Migration 15 — CHI MUC NHAT KY SAP THEM THEO audit_id

   Van de duoc sua:
     Cot created_at kieu DATETIME2(0), tuc chi chinh xac toi GIAY. Trong mot
     giay ban co toi 121 dong nhat ky. Cau "lay 200 dong moi nhat" chi sap theo
     created_at nen o nhom trung giay may chu tra ve thu tu TUY Y: trang dau co
     the thieu dung nhung viec vua lam xong, va hai lan mo cung mot man hinh co
     the ra hai ket qua khac nhau.

     Da sua cau truy van thanh: ORDER BY created_at DESC, audit_id DESC.

   Vi sao can doi chi muc:
     Chi muc ix_audit_time o migration 13 chi co khoa (created_at DESC). Quet
     xuoi chi muc do cho ra created_at DESC nhung audit_id TANG DAN trong nhom
     trung giay — nguoc voi thu tu vua yeu cau. May chu se phai sap xep lai
     TOAN BO bang, dung lai canh cham 13,8 giay ma migration 13 vua sua xong.

     Dua audit_id DESC vao lam khoa thu hai thi quet xuoi chi muc cho ra dung
     thu tu can, va TOP 200 chi doc 200 dong dau.

   An toan du lieu:
     - Chi thay chi muc, khong doi mot dong du lieu nao.
     - DROP_EXISTING giu bang luon co chi muc dung trong suot qua trinh thay.
     - Chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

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

IF EXISTS (SELECT 1 FROM sys.indexes
           WHERE name = 'ix_audit_time' AND object_id = OBJECT_ID('dbo.audit_logs'))
    CREATE INDEX ix_audit_time
        ON dbo.audit_logs(created_at DESC, audit_id DESC)
        INCLUDE (user_id, action, entity_type, entity_id)
        WITH (DROP_EXISTING = ON);
ELSE
    CREATE INDEX ix_audit_time
        ON dbo.audit_logs(created_at DESC, audit_id DESC)
        INCLUDE (user_id, action, entity_type, entity_id);
GO

/* Ba the loc tren man nhat ky: Tao moi / Cap nhat / Xoa */
IF EXISTS (SELECT 1 FROM sys.indexes
           WHERE name = 'ix_audit_action_time' AND object_id = OBJECT_ID('dbo.audit_logs'))
    CREATE INDEX ix_audit_action_time
        ON dbo.audit_logs(action, created_at DESC, audit_id DESC)
        INCLUDE (user_id, entity_type, entity_id)
        WITH (DROP_EXISTING = ON);
ELSE
    CREATE INDEX ix_audit_action_time
        ON dbo.audit_logs(action, created_at DESC, audit_id DESC)
        INCLUDE (user_id, entity_type, entity_id);
GO

PRINT N'Migration 15: chi muc nhat ky da sap them theo audit_id.';
GO
