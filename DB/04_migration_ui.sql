/* =========================================================================
   MIGRATION 04 — bổ sung cho phần giao diện
   File : 04_migration_ui.sql   (chạy sau 01, 02, 03)

   Vì sao có file này:
   Giao diện màn báo cáo sự cố cho phép caregiver đính kèm ảnh, nhưng schema
   gốc chưa có chỗ lưu. Thay vì nhét thêm cột vào bảng incidents (một sự cố
   có thể có nhiều ảnh — quan hệ 1-N, nhét vào một cột là vi phạm 1NF),
   ta tách thành bảng riêng.

   Nguyên tắc giữ an toàn dữ liệu:
   - Chỉ THÊM, không sửa và không xoá bất kỳ bảng, cột hay ràng buộc nào đang có.
   - Viết idempotent: chạy nhiều lần vẫn cho cùng kết quả, không báo lỗi.
   - Bảng mới có đủ khoá chính, khoá ngoại, NOT NULL và CHECK như các bảng khác.
   ========================================================================= */
USE HomeCareDB;
GO

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

/* -------------------------------------------------------------------------
   1. Ảnh đính kèm của sự cố  (quan hệ 1-N với incidents)

   Một sự cố có nhiều ảnh, nên đây là bảng con chứ không phải cột.
   Xoá cứng ảnh thì được phép — ảnh là dữ liệu bổ trợ, không phải bản ghi
   nghiệp vụ — nhưng bản thân sự cố thì vẫn không cho xoá.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.incident_attachments', 'U') IS NULL
BEGIN
    CREATE TABLE incident_attachments (
        attachment_id   BIGINT          NOT NULL IDENTITY(1,1),
        incident_id     BIGINT          NOT NULL,
        file_url        VARCHAR(500)    NOT NULL,
        file_type       VARCHAR(20)     NOT NULL,
        caption         NVARCHAR(255)   NULL,
        uploaded_by     BIGINT          NOT NULL,
        uploaded_at     DATETIME2(0)    NOT NULL
            CONSTRAINT df_ia_uploaded DEFAULT SYSDATETIME(),
        CONSTRAINT pk_incident_attachments PRIMARY KEY (attachment_id),
        CONSTRAINT fk_ia_incident FOREIGN KEY (incident_id)
            REFERENCES incidents(incident_id),
        CONSTRAINT fk_ia_user FOREIGN KEY (uploaded_by)
            REFERENCES users(user_id),
        CONSTRAINT ck_ia_type CHECK (file_type IN ('IMAGE','PDF')),
        CONSTRAINT uq_ia_file UNIQUE (incident_id, file_url)
    );

    CREATE INDEX ix_ia_incident ON incident_attachments(incident_id, uploaded_at);

    PRINT N'Da tao bang incident_attachments.';
END
ELSE
    PRINT N'Bang incident_attachments da ton tai, bo qua.';
GO

/* -------------------------------------------------------------------------
   2. Ảnh đại diện người bệnh

   Màn hình của người nhà và danh sách người bệnh đều hiển thị ảnh.
   Bảng users đã có avatar_url, nhưng người bệnh KHÔNG phải là user
   (người bệnh không đăng nhập), nên cần cột riêng.

   Cho phép NULL: thiếu ảnh thì hồ sơ vẫn hợp lệ, giao diện dùng ảnh mặc định.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('dbo.patients') AND name = 'photo_url')
BEGIN
    ALTER TABLE patients ADD photo_url VARCHAR(500) NULL;
    PRINT N'Da them cot patients.photo_url.';
END
ELSE
    PRINT N'Cot patients.photo_url da ton tai, bo qua.';
GO

/* -------------------------------------------------------------------------
   3. View phục vụ màn phân công caregiver

   Màn phân công cần biết vì sao mỗi caregiver phù hợp hay không. View này
   gom sẵn phần "đủ kỹ năng hay thiếu kỹ năng nào" để ứng dụng không phải
   ghép nhiều truy vấn rời.

   Phần kiểm tra trùng giờ KHÔNG nằm ở đây vì nó phụ thuộc vào ca cụ thể
   đang xét, tầng dịch vụ sẽ tự kiểm bằng khoảng thời gian truyền vào.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.v_caregiver_skill_gap', 'V') IS NOT NULL
    DROP VIEW dbo.v_caregiver_skill_gap;
GO

CREATE VIEW v_caregiver_skill_gap AS
SELECT
    c.caregiver_id,
    u.full_name         AS caregiver_name,
    c.caregiver_code,
    c.status            AS caregiver_status,
    c.hourly_rate,
    st.service_type_id,
    st.service_name,
    /* Số kỹ năng dịch vụ đòi hỏi mà caregiver này chưa có */
    (SELECT COUNT(*)
       FROM service_type_required_skills rs
      WHERE rs.service_type_id = st.service_type_id
        AND NOT EXISTS (SELECT 1 FROM caregiver_skills cs
                         WHERE cs.caregiver_id = c.caregiver_id
                           AND cs.skill_id = rs.skill_id)
    ) AS missing_skill_count
FROM caregivers c
JOIN users u          ON u.user_id = c.user_id
CROSS JOIN service_types st
WHERE st.is_active = 1;
GO

PRINT N'Migration 04 hoan tat.';
GO
