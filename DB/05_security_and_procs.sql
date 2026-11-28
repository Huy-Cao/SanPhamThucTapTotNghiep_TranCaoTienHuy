/* =========================================================================
   MIGRATION 05 — BẢO MẬT VÀ THỦ TỤC CHO KIẾN TRÚC "BACKEND TRONG APP"
   File : 05_security_and_procs.sql   (chạy sau 01, 02, 03, 04)

   ---------------------------------------------------------------------
   VÌ SAO CẦN FILE NÀY
   ---------------------------------------------------------------------
   App Android nối thẳng tới SQL Server, không có máy chủ trung gian.
   Nghĩa là chuỗi kết nối nằm trong file APK và BẤT KỲ AI cài app đều có
   thể dịch ngược để lấy tài khoản đăng nhập cơ sở dữ liệu.

   Không thể xoá bỏ rủi ro đó trong kiến trúc này, nhưng THU HẸP ĐƯỢC
   thiệt hại. Nguyên tắc: cứ coi như tài khoản kết nối đã bị lộ, rồi thiết
   kế sao cho kẻ cầm nó vẫn không phá được gì.

   Bốn lớp phòng vệ dựng ở đây:

   1. Tài khoản riêng, quyền tối thiểu — KHÔNG dùng sa, không db_owner.
      Không có quyền tạo/sửa/xoá bảng, không đọc được cơ sở dữ liệu khác.

   2. Chặn xoá dữ liệu nghiệp vụ — DENY DELETE trên toàn bộ bảng lịch sử.
      Kẻ cầm tài khoản không thể xoá ca, bản ghi chăm sóc, sự cố hay nhật ký.

   3. Giấu thông tin xác thực — DENY SELECT trên các cột mật khẩu. Kể cả
      kết nối thẳng bằng SSMS cũng không đọc được, nên không thể lấy về
      để bẻ khoá ngoại tuyến.

   4. Xác thực chạy TRONG cơ sở dữ liệu — sp_login tự băm và tự so sánh.
      Ứng dụng gửi mật khẩu vào và chỉ nhận lại kết quả đúng/sai.

   ---------------------------------------------------------------------
   RỦI RO CÒN LẠI (phải nói rõ, không giấu)
   ---------------------------------------------------------------------
   - jTDS 1.3.1 chỉ hỗ trợ TLS đời cũ. Nếu máy chủ không bật mã hoá thì dữ
     liệu đi trên mạng ở dạng đọc được. Chỉ dùng trong mạng nội bộ.
   - Kẻ cầm tài khoản vẫn ĐỌC được hồ sơ người bệnh và GHI thêm dữ liệu giả.
     Chống triệt để thì phải có máy chủ API ở giữa.
   - Vì vậy kiến trúc này phù hợp cho môi trường nội bộ và demo đồ án,
     không nên đưa ra dùng thật với dữ liệu người bệnh có thật.
   ========================================================================= */
USE HomeCareDB;
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

/* =========================================================================
   PHẦN 1 — LƯU TRỮ MẬT KHẨU AN TOÀN

   Cột password_hash cũ giữ nguyên, không đụng tới, để dành cho phương án
   có máy chủ API về sau (BCrypt tính ở tầng Java).

   Kiến trúc hiện tại buộc phải băm TRONG cơ sở dữ liệu, vì nếu băm ở app
   thì app phải đọc được cột băm — mà đọc được nghĩa là lấy được toàn bộ
   để bẻ khoá. T-SQL không có BCrypt, nên dùng SHA2_512 lặp nhiều vòng
   kèm muối ngẫu nhiên: cách này chậm hơn băm một lần hàng nghìn lần,
   đủ để việc dò mật khẩu ngoại tuyến trở nên tốn kém.
   ========================================================================= */

IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.users') AND name = 'pwd_salt')
BEGIN
    ALTER TABLE users ADD
        pwd_salt        VARBINARY(32)   NULL,
        pwd_hash        VARBINARY(64)   NULL,
        pwd_iterations  INT             NOT NULL CONSTRAINT df_users_pwd_iter DEFAULT 1000,
        pwd_updated_at  DATETIME2(0)    NULL;
    PRINT N'Da them cot luu mat khau moi vao users.';
END
ELSE
    PRINT N'Cot mat khau moi da ton tai, bo qua.';
GO

/* Chống dò mật khẩu bằng cách thử liên tục.
   Không có hai cột này thì kẻ tấn công cứ thử vô hạn cho tới khi trúng. */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.users') AND name = 'failed_login_count')
BEGIN
    ALTER TABLE users ADD
        failed_login_count  INT          NOT NULL CONSTRAINT df_users_failed DEFAULT 0,
        locked_until        DATETIME2(0) NULL,
        last_failed_at      DATETIME2(0) NULL;
    PRINT N'Da them cot chong do mat khau vao users.';
END
ELSE
    PRINT N'Cot chong do mat khau da ton tai, bo qua.';
GO

/* -------------------------------------------------------------------------
   Hàm băm mật khẩu — dùng chung cho cả đăng nhập lẫn đổi mật khẩu,
   để hai nơi không bao giờ tính lệch nhau.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.fn_hash_password', 'FN') IS NOT NULL DROP FUNCTION dbo.fn_hash_password;
GO
CREATE FUNCTION dbo.fn_hash_password
(
    @password    NVARCHAR(200),
    @salt        VARBINARY(32),
    @iterations  INT
)
RETURNS VARBINARY(64)
AS
BEGIN
    DECLARE @h VARBINARY(64) = HASHBYTES('SHA2_512', CAST(@password AS VARBINARY(400)) + @salt);
    DECLARE @i INT = 1;
    WHILE @i < @iterations
    BEGIN
        SET @h = HASHBYTES('SHA2_512', @h + @salt);
        SET @i = @i + 1;
    END
    RETURN @h;
END;
GO

/* -------------------------------------------------------------------------
   Đặt mật khẩu. Chỉ dùng cho quản trị viên tạo tài khoản hoặc đặt lại.
   Tự sinh muối mới mỗi lần, nên hai người đặt cùng mật khẩu vẫn ra chuỗi
   băm khác nhau — bảng cầu vồng vô dụng.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.sp_set_password', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_set_password;
GO
CREATE PROCEDURE dbo.sp_set_password
    @user_id    BIGINT,
    @password   NVARCHAR(200)
AS
BEGIN
    SET NOCOUNT ON;

    IF @password IS NULL OR LEN(@password) < 8
        THROW 51001, 'Mat khau phai co it nhat 8 ky tu.', 1;

    DECLARE @salt VARBINARY(32) = CRYPT_GEN_RANDOM(32);
    DECLARE @iter INT = 1000;

    UPDATE users
       SET pwd_salt           = @salt,
           pwd_hash           = dbo.fn_hash_password(@password, @salt, @iter),
           pwd_iterations     = @iter,
           pwd_updated_at     = SYSDATETIME(),
           failed_login_count = 0,
           locked_until       = NULL
     WHERE user_id = @user_id;

    IF @@ROWCOUNT = 0
        THROW 51002, 'Khong tim thay tai khoan.', 1;
END;
GO

/* -------------------------------------------------------------------------
   ĐĂNG NHẬP — chức năng CN-02

   Các trường hợp đặc biệt đã xử lý:
   - Sai tên đăng nhập và sai mật khẩu trả về CÙNG một thông báo, để kẻ tấn
     công không dò được tài khoản nào có thật.
   - Đếm số lần sai; sai 5 lần thì khoá 15 phút. Đăng nhập đúng thì đếm lại từ 0.
   - Tài khoản LOCKED hoặc INACTIVE không vào được dù mật khẩu đúng.
   - Tài khoản đã xoá mềm (deleted_at) coi như không tồn tại.
   - Tài khoản chưa đặt mật khẩu mới (pwd_hash NULL) bị từ chối, tránh
     trường hợp so sánh với NULL rồi lọt.
   - Trả về luôn danh sách vai trò, để app không phải hỏi thêm lần nữa.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.sp_login', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_login;
GO
CREATE PROCEDURE dbo.sp_login
    @username   NVARCHAR(150),
    @password   NVARCHAR(200)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @user_id BIGINT, @salt VARBINARY(32), @hash VARBINARY(64),
            @iter INT, @status VARCHAR(20), @locked DATETIME2(0),
            @failed INT, @deleted DATETIME2(0);

    SELECT @user_id = user_id, @salt = pwd_salt, @hash = pwd_hash,
           @iter = pwd_iterations, @status = status, @locked = locked_until,
           @failed = failed_login_count, @deleted = deleted_at
      FROM users
     WHERE (username = @username OR email = @username);

    /* Không tìm thấy, đã xoá mềm, hoặc chưa đặt mật khẩu:
       đều trả cùng một lỗi để không lộ tài khoản nào tồn tại. */
    IF @user_id IS NULL OR @deleted IS NOT NULL OR @hash IS NULL
    BEGIN
        THROW 51010, 'Ten dang nhap hoac mat khau khong dung.', 1;
        RETURN;
    END

    IF @locked IS NOT NULL AND @locked > SYSDATETIME()
    BEGIN
        THROW 51011, 'Tai khoan dang bi khoa tam thoi. Vui long thu lai sau.', 1;
        RETURN;
    END

    IF dbo.fn_hash_password(@password, @salt, @iter) <> @hash
    BEGIN
        UPDATE users
           SET failed_login_count = failed_login_count + 1,
               last_failed_at     = SYSDATETIME(),
               locked_until       = CASE WHEN failed_login_count + 1 >= 5
                                         THEN DATEADD(MINUTE, 15, SYSDATETIME())
                                         ELSE locked_until END
         WHERE user_id = @user_id;

        INSERT INTO audit_logs (user_id, action, entity_type, entity_id, detail)
        VALUES (@user_id, 'LOGIN', 'USER', @user_id, N'Đăng nhập thất bại');

        THROW 51010, 'Ten dang nhap hoac mat khau khong dung.', 1;
        RETURN;
    END

    /* Mật khẩu đúng nhưng tài khoản không còn hoạt động */
    IF @status <> 'ACTIVE'
    BEGIN
        THROW 51012, 'Tai khoan da bi khoa hoac ngung hoat dong.', 1;
        RETURN;
    END

    UPDATE users
       SET failed_login_count = 0,
           locked_until       = NULL,
           last_login_at      = SYSDATETIME()
     WHERE user_id = @user_id;

    INSERT INTO audit_logs (user_id, action, entity_type, entity_id, detail)
    VALUES (@user_id, 'LOGIN', 'USER', @user_id, N'Đăng nhập thành công');

    /* Thông tin phiên. Tuyệt đối không trả về cột mật khẩu nào. */
    SELECT u.user_id, u.username, u.email, u.full_name, u.phone, u.avatar_url,
           u.status,
           (SELECT c.caregiver_id FROM caregivers c WHERE c.user_id = u.user_id) AS caregiver_id,
           STUFF((SELECT ',' + r.role_code
                    FROM user_roles ur JOIN roles r ON r.role_id = ur.role_id
                   WHERE ur.user_id = u.user_id
                   FOR XML PATH('')), 1, 1, '') AS roles
      FROM users u
     WHERE u.user_id = @user_id;
END;
GO

/* -------------------------------------------------------------------------
   ĐỔI MẬT KHẨU — chức năng CN-03
   Bắt buộc biết mật khẩu cũ, để người khác mượn máy đang mở sẵn cũng
   không chiếm được tài khoản.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.sp_change_password', 'P') IS NOT NULL DROP PROCEDURE dbo.sp_change_password;
GO
CREATE PROCEDURE dbo.sp_change_password
    @user_id        BIGINT,
    @old_password   NVARCHAR(200),
    @new_password   NVARCHAR(200)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @salt VARBINARY(32), @hash VARBINARY(64), @iter INT;
    SELECT @salt = pwd_salt, @hash = pwd_hash, @iter = pwd_iterations
      FROM users WHERE user_id = @user_id AND deleted_at IS NULL;

    IF @hash IS NULL
        THROW 51002, 'Khong tim thay tai khoan.', 1;

    IF dbo.fn_hash_password(@old_password, @salt, @iter) <> @hash
        THROW 51013, 'Mat khau hien tai khong dung.', 1;

    IF @new_password = @old_password
        THROW 51014, 'Mat khau moi phai khac mat khau cu.', 1;

    EXEC dbo.sp_set_password @user_id = @user_id, @password = @new_password;

    INSERT INTO audit_logs (user_id, action, entity_type, entity_id, detail)
    VALUES (@user_id, 'UPDATE', 'USER', @user_id, N'Đổi mật khẩu');
END;
GO

/* Đặt mật khẩu cho các tài khoản mẫu. Chỉ dùng cho môi trường phát triển. */
DECLARE @uid BIGINT;
DECLARE cur CURSOR LOCAL FAST_FORWARD FOR
    SELECT user_id FROM users WHERE pwd_hash IS NULL;
OPEN cur;
FETCH NEXT FROM cur INTO @uid;
WHILE @@FETCH_STATUS = 0
BEGIN
    EXEC dbo.sp_set_password @user_id = @uid, @password = N'HomeCare@123';
    FETCH NEXT FROM cur INTO @uid;
END
CLOSE cur; DEALLOCATE cur;
PRINT N'Da dat mat khau mac dinh cho tai khoan mau: HomeCare@123';
GO

/* =========================================================================
   PHẦN 2 — TÀI KHOẢN KẾT NỐI QUYỀN TỐI THIỂU
   ========================================================================= */

IF NOT EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = 'homecare_app')
BEGIN
    CREATE LOGIN homecare_app
        WITH PASSWORD = 'HomeCare#App2026',
             DEFAULT_DATABASE = HomeCareDB,
             CHECK_POLICY = OFF;
    PRINT N'Da tao login homecare_app.';
END
ELSE
    PRINT N'Login homecare_app da ton tai.';
GO

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    CREATE USER homecare_app FOR LOGIN homecare_app;
    PRINT N'Da tao user homecare_app trong HomeCareDB.';
END
GO

/* --- Quyền đọc và ghi dữ liệu nghiệp vụ --- */
GRANT SELECT, INSERT, UPDATE ON SCHEMA::dbo TO homecare_app;
GRANT EXECUTE ON SCHEMA::dbo TO homecare_app;
GO

/* --- Chặn xoá: dữ liệu nghiệp vụ chỉ được đánh dấu ngừng, không được xoá ---
   Đây là lớp bảo vệ mạnh nhất. Kẻ có tài khoản kết nối vẫn không thể
   xoá ca, bản ghi chăm sóc, sự cố hay nhật ký.

   LỖI ĐÃ GẶP KHI KIỂM THỬ, GHI LẠI ĐỂ KHÔNG LẶP LẠI:
   Ban đầu viết DENY DELETE ON SCHEMA::dbo rồi GRANT DELETE lại cho vài bảng
   phụ trợ. Cách đó KHÔNG chạy, vì trong SQL Server, DENY ở phạm vi rộng hơn
   (schema) luôn thắng GRANT ở phạm vi hẹp hơn (bảng). Kết quả là bỏ một kỹ
   năng của người chăm sóc cũng bị chặn.

   Cách đúng: DENY DELETE trên TỪNG bảng cần bảo vệ, và không đụng tới các
   bảng được phép xoá. Dùng vòng lặp để bảng thêm về sau vẫn tự được bảo vệ. */

DECLARE @allowDelete TABLE (name SYSNAME PRIMARY KEY);
INSERT INTO @allowDelete (name) VALUES
    ('incident_attachments'),        -- ảnh đính kèm, dữ liệu bổ trợ
    ('password_reset_tokens'),       -- mã dùng một lần, hết hạn thì dọn
    ('caregiver_skills'),            -- bỏ kỹ năng của người chăm sóc
    ('service_type_required_skills'),-- sửa yêu cầu kỹ năng của dịch vụ
    ('care_plan_tasks'),             -- sửa mẫu checklist khi lập kế hoạch
    -- Bảng GÁN QUYỀN, không phải dữ liệu nghiệp vụ: một dòng ở đây chỉ trả lời
    -- "hôm nay tài khoản này được làm gì", không ghi lại điều gì đã xảy ra với
    -- người bệnh hay ca chăm sóc. Đổi vai trò phải gỡ dòng cũ rồi thêm dòng
    -- mới, nên cấm xoá là chặn đứng chức năng đổi vai trò (CN-05). Vết kiểm
    -- toán vẫn còn nguyên trong audit_logs — bảng mà chính chỗ này cấm xoá.
    ('user_roles');

DECLARE @sql NVARCHAR(MAX) = N'';
SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                   + N' TO homecare_app;' + CHAR(10)
  FROM sys.tables t
 WHERE t.schema_id = SCHEMA_ID('dbo')
   AND t.name NOT IN (SELECT name FROM @allowDelete);

EXEC sp_executesql @sql;
PRINT N'Da chan xoa tren cac bang nghiep vu.';
GO

/* Gỡ lệnh cấm cũ ở mức schema nếu bản trước đã đặt, nếu không nó vẫn thắng */
REVOKE DELETE ON SCHEMA::dbo TO homecare_app;
GRANT DELETE ON dbo.incident_attachments TO homecare_app;
GRANT DELETE ON dbo.password_reset_tokens TO homecare_app;
GRANT DELETE ON dbo.caregiver_skills TO homecare_app;
GRANT DELETE ON dbo.service_type_required_skills TO homecare_app;
GRANT DELETE ON dbo.care_plan_tasks TO homecare_app;
GO

/* --- Giấu cột mật khẩu: kể cả nối thẳng bằng SSMS cũng không đọc được --- */
DENY SELECT ON dbo.users (pwd_hash, pwd_salt, password_hash) TO homecare_app;
GO

/* --- Nhật ký phải không sửa được, nếu không thì ghi nhật ký thành vô nghĩa --- */
DENY UPDATE ON dbo.audit_logs TO homecare_app;
GO

/* --- Không cho tự thay đổi cấu trúc hay phân quyền ---
   CẢNH BÁO đã gặp khi kiểm thử: KHÔNG được đưa CONTROL vào danh sách DENY.
   CONTROL bao trùm mọi quyền trên cơ sở dữ liệu, kể cả CONNECT, nên
   DENY CONTROL khiến tài khoản tự khoá chính mình, đăng nhập báo
   "Cannot open user default database". Chỉ chặn đúng các quyền đổi cấu trúc. */
GRANT CONNECT TO homecare_app;
/* Lấy tên cơ sở dữ liệu ĐANG CHẠY thay vì viết cứng "HomeCareDB".
   Viết cứng thì tệp này chỉ đúng với một cơ sở dữ liệu duy nhất: dựng một bản
   khác để kiểm thử là câu lệnh báo "You can only grant or revoke permissions on
   objects in the current database" rồi bị bỏ qua — và bản đó thiếu hẳn lớp chặn
   quyền đổi cấu trúc mà không ai biết, vì migration vẫn in ra "hoan tat". */
DECLARE @denyDb NVARCHAR(MAX) =
    N'DENY ALTER ANY SCHEMA, CREATE TABLE, CREATE VIEW, CREATE PROCEDURE, '
  + N'CREATE FUNCTION, ALTER ANY USER, ALTER ANY ROLE, BACKUP DATABASE '
  + N'ON DATABASE::' + QUOTENAME(DB_NAME()) + N' TO homecare_app;';
EXEC sp_executesql @denyDb;
DENY ALTER ON SCHEMA::dbo TO homecare_app;
GO

PRINT N'Migration 05 hoan tat.';
GO
