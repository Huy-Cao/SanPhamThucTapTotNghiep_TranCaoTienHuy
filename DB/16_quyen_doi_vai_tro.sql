/* =========================================================================
   Migration 16 — CHO PHEP GO VAI TRO CUA TAI KHOAN

   Van de duoc sua:
     Chuc nang "Doi vai tro" (CN-05) khong chay duoc tren co so du lieu that.
     Ma nguon dung, bo kiem thu goi duoc, nhung khi chay bang tai khoan ung
     dung thi may chu tra ve:

         The DELETE permission was denied on the object 'user_roles'

     Vi migration 05 cam DELETE tren MOI bang tru mot danh sach cho phep, va
     user_roles khong nam trong danh sach do. Doi vai tro phai go dong cu roi
     them dong moi, nen khong go duoc thi khong doi duoc.

   Vi sao cho phep xoa o bang nay:
     user_roles la bang GAN QUYEN, khong phai du lieu nghiep vu.
       - No khong ghi lai dieu gi da xay ra voi nguoi benh hay voi ca cham soc.
       - Mot dong trong do chi tra loi "hom nay tai khoan nay duoc lam gi".
       - Dung y cua migration 05 la khong cho xoa LICH SU: ca cham soc, ban ghi
         cham soc, su co, nhat ky. Khong phai de dong bang bang phan quyen.
     Dieu nay dung voi tien le san co: caregiver_skills va
     service_type_required_skills cung la bang gan, cung da duoc phep xoa.

   Vet kiem toan khong mat:
     AdminService.setRoles ghi mot dong nhat ky kieu UPDATE tren doi tuong USER
     voi noi dung "Doi vai tro thanh ...". Ai doi, doi luc nao, doi thanh gi
     deu con nguyen trong audit_logs — bang ma chinh migration 05 cam xoa.

   Nhung gi KHONG doi:
     - Moi bang khac giu nguyen lenh cam xoa.
     - Khong them quyen nao khac ngoai DELETE tren dung mot bang nay.
     - Khong dong du lieu nao bi dong toi.

   Ghi chu ve thu tu chay:
     Tep 05 cung da duoc sua de danh sach cho phep co san user_roles, nen co so
     du lieu dung moi tu dau se dung ngay. Tep 16 nay danh cho co so du lieu DA
     chay 05 ban cu. Chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

SET NOCOUNT ON;
GO

/* REVOKE go bo lenh CAM da dat o migration 05.
   Phai REVOKE truoc roi moi GRANT: trong SQL Server, DENY luon thang GRANT,
   nen chi GRANT khong thoi se khong co tac dung gi. */
REVOKE DELETE ON dbo.user_roles TO homecare_app;
GO

GRANT DELETE ON dbo.user_roles TO homecare_app;
GO

/* --- Kiem chung ngay tai cho, de khong phai doan --- */
IF EXISTS (
    SELECT 1
      FROM sys.database_permissions p
      JOIN sys.database_principals u ON u.principal_id = p.grantee_principal_id
     WHERE u.name = 'homecare_app'
       AND p.major_id = OBJECT_ID('dbo.user_roles')
       AND p.permission_name = 'DELETE'
       AND p.state_desc = 'DENY')
    THROW 50016, N'Migration 16: van con lenh cam xoa tren user_roles.', 1;

PRINT N'Migration 16: da cho phep go vai tro cua tai khoan.';
GO
