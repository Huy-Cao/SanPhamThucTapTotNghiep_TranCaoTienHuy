/* =========================================================================
   Migration 14 — DUNG SAN KICH THUOC TEP CO SO DU LIEU

   Van de duoc sua:
     Mot cau INSERT MOT DONG vao bang shifts het thoi gian cho (timeout) giua
     luot sinh du lieu mau, trong khi:
       - khong co phien nao chan phien nao (kiem tra sys.dm_exec_sessions),
       - hai bang lien quan khong co trigger nao,
       - cau lenh chi them mot dong.

   Nguyen nhan:
     Tep du lieu dang 54 MB va moi lan het cho thi tang THEM 1 MB.
     Tep ghi nhat ky (log) dang 2 MB va tang theo 10 %, tuc moi buoc chi
     khoang 0,2 MB.
     Moi lan tep log phai lon ra, may chu dung lai de xin them cho tren o dia
     roi GHI SO TOAN BO phan moi — viec nay khong the bo qua voi tep log, ke ca
     khi may da bat instant file initialization. Buoc tang 0,2 MB nghia la viec
     nay xay ra lien tuc chu khong phai thi thoang. Mot cau INSERT roi dung
     nham vao luc dang tang tep thi phai cho het ca luot tang, va duoi suc ep
     ghi lien tuc cua bo sinh du lieu thi cho den qua han.

     Day la cau hinh mac dinh cua SQL Server khi tao co so du lieu ma khong
     khai kich thuoc. Khong phai loi cua ung dung, nhung ung dung la ben chiu
     hau qua: nguoi dung thay "Khong ket noi duoc may chu du lieu" dung vao
     luc may chu hoan toan binh thuong.

   Cach sua:
     Dung san tep du mot co de khong con phai tang trong luc dang chay, va dat
     buoc tang CO DINH du lon de neu co tang thi cung chi vai lan.

   An toan du lieu:
     - Chi doi KICH THUOC tep, khong doi mot dong du lieu nao.
     - Khong thu nho tep: neu tep da lon hon muc dung san thi bo qua, vi thu
       nho tep lam phan manh chi muc va tra lai cho cho he dieu hanh de roi lai
       phai xin lai.
     - Chay lai nhieu lan cho cung ket qua.
     - Chay duoc cho ca HomeCareDB va HomeCareDB_sach: ten tep logic duoc doc
       tu sys.database_files chu khong viet cung.

   Can quyen ALTER DATABASE, nen phai chay bang tai khoan quan tri may chu,
   khong chay duoc bang homecare_app.
   ========================================================================= */

SET NOCOUNT ON;

DECLARE @db      SYSNAME = DB_NAME();
DECLARE @duLieu  SYSNAME, @log SYSNAME;
DECLARE @mbDuLieu INT,   @mbLog INT;

SELECT @duLieu = name, @mbDuLieu = size / 128
FROM sys.database_files WHERE type_desc = 'ROWS';

SELECT @log = name, @mbLog = size / 128
FROM sys.database_files WHERE type_desc = 'LOG';

DECLARE @sql NVARCHAR(MAX);

/* --- Tep du lieu: dung san 512 MB, tang 64 MB mot lan --------------------- */
IF @mbDuLieu < 512
BEGIN
    SET @sql = N'ALTER DATABASE ' + QUOTENAME(@db) + N' MODIFY FILE (NAME = '
             + QUOTENAME(@duLieu) + N', SIZE = 512MB, FILEGROWTH = 64MB);';
    EXEC sp_executesql @sql;
    PRINT N'Tep du lieu: ' + CAST(@mbDuLieu AS NVARCHAR) + N' MB -> 512 MB, buoc tang 64 MB.';
END
ELSE
BEGIN
    SET @sql = N'ALTER DATABASE ' + QUOTENAME(@db) + N' MODIFY FILE (NAME = '
             + QUOTENAME(@duLieu) + N', FILEGROWTH = 64MB);';
    EXEC sp_executesql @sql;
    PRINT N'Tep du lieu da ' + CAST(@mbDuLieu AS NVARCHAR) + N' MB, chi dat lai buoc tang 64 MB.';
END

/* --- Tep log: dung san 256 MB, tang 64 MB mot lan ------------------------
   256 MB du cho luot sinh du lieu mau va ca bo kiem thu day nhat. Co so du
   lieu dang o che do SIMPLE nen log tu giai phong sau moi diem kiem tra,
   khong phinh them theo thoi gian.                                          */
IF @mbLog < 256
BEGIN
    SET @sql = N'ALTER DATABASE ' + QUOTENAME(@db) + N' MODIFY FILE (NAME = '
             + QUOTENAME(@log) + N', SIZE = 256MB, FILEGROWTH = 64MB);';
    EXEC sp_executesql @sql;
    PRINT N'Tep log: ' + CAST(@mbLog AS NVARCHAR) + N' MB -> 256 MB, buoc tang 64 MB.';
END
ELSE
BEGIN
    SET @sql = N'ALTER DATABASE ' + QUOTENAME(@db) + N' MODIFY FILE (NAME = '
             + QUOTENAME(@log) + N', FILEGROWTH = 64MB);';
    EXEC sp_executesql @sql;
    PRINT N'Tep log da ' + CAST(@mbLog AS NVARCHAR) + N' MB, chi dat lai buoc tang 64 MB.';
END
GO

PRINT N'Migration 14: da dung san kich thuoc tep.';
GO
