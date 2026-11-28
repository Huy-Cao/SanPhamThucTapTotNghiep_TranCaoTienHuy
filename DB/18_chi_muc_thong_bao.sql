/* ============================================================================
   18 - Chi muc cho man "Thong bao"

   Truy van cua man nay la:
       SELECT TOP (n) ... FROM notifications
        WHERE user_id = ?
        ORDER BY created_at DESC, notification_id DESC

   Cot created_at la DATETIME2(0), chi phan giai toi GIAY, ma mot lan quet nhac
   viec sinh ra ca chuc thong bao trong cung mot giay. Neu chi xep theo
   created_at thi SQL Server duoc quyen tra ve cac dong cung giay theo thu tu
   bat ky, nen TOP (n) cat mat nhung dong khac nhau giua hai lan chay y het
   nhau. Nguoi dung mo man Thong bao hai lan thay hai danh sach khac nhau, va
   mot bai kiem thu tu dung xanh tu dung do ma khong ai sua gi.

   Chi muc nay phai xep CHINH XAC nhu menh de ORDER BY thi may chu moi doc duoc
   n dong dau roi dung, khong phai sap xep lai ca bang.

   Chay bang:
     sqlcmd -S localhost -d HomeCareDB -E -b -f 65001 -i 18_chi_muc_thong_bao.sql

   Phai dung -E (quyen Windows): tai khoan homecare_app cua ung dung khong co
   quyen tao chi muc, va -b de sqlcmd DUNG LAI khi loi thay vi chay tiep roi in
   "hoan tat".
============================================================================ */
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

/* CO Y KHONG CO "USE HomeCareDB" o day. Cau USE ben trong tep se de len tham
   so -d cua sqlcmd, nen tep chay vao dung mot co so du lieu bat ke nguoi chay
   go gi — chinh la cach cac migration truoc tung chay nham vao CSDL ung dung
   trong khi tuong la dang dung ban sach. Chay vao CSDL nao thi truyen bang -d. */

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_notif_user_time' AND object_id = OBJECT_ID('dbo.notifications'))
BEGIN
    CREATE INDEX ix_notif_user_time
        ON dbo.notifications (user_id, created_at DESC, notification_id DESC);
    PRINT 'Da tao ix_notif_user_time';
END
ELSE
    PRINT 'ix_notif_user_time da co, bo qua';
GO

PRINT 'Migration 18 hoan tat.';
GO
