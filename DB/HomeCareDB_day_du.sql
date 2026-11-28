/* ============================================================================
   HomeCareDB — TOAN BO LUOC DO VA DU LIEU MAU, GOP TRONG MOT TEP

   Ban GOP cua 19 tep migration 01-19 trong cung thu muc, theo dung thu tu.
   Noi dung hoan toan giong nhau: da kiem bang cach dung hai co so du lieu —
   mot tu 19 tep, mot tu tep nay — roi so tung doi tuong mot.

   DUNG TEP NAO?
     - Dung CSDL MOI tinh       -> tep nay, mot lenh la xong
     - Nang cap CSDL DANG CHAY  -> 19 tep rieng, chay nhung tep chua chay.
                                   Moi migration chi THEM, khong sua khong xoa
                                   cot dang co, nen khong mat du lieu.

   CACH CHAY
     sqlcmd -S localhost -E -Q "CREATE DATABASE HomeCareDB"
     sqlcmd -S localhost -E -b -f 65001 -d HomeCareDB -v ten="HomeCareDB" -i HomeCareDB_day_du.sql

   Tham so -v ten BAT BUOC phai co va phai trung voi -d.

   BON CAI BAY, deu da gap that trong du an nay:
     -f 65001  THIEU LA HONG HET DAU TIENG VIET. Khong co co nay thi sqlcmd doc
               tep theo bang ma he thong, moi dau thanh ky tu vo nghia — ma lenh
               van chay xong va van bao thanh cong.
     -b        THIEU LA LOI BI NUOT. Khong co co nay thi sqlcmd bo qua loi roi
               chay tiep toi cau PRINT cuoi, in ra "hoan tat".
     -E        Phai dung quyen Windows. Tai khoan ung dung homecare_app CO Y
               khong co quyen tao bang hay chi muc.
     -v ten    BAT BUOC, va tep tu kiem ngay dau: dang o sai CSDL thi dung lai
               chu khong chay tiep. Khong co buoc kiem nay thi mot cau USE sot
               lai o dau do la ca tep chay nham vao CSDL dang dung — da xay ra.

   Sinh tu dong tu 19 tep nguon. Sua thi sua tep nguon roi sinh lai, dung sua
   thang vao day.
============================================================================ */

IF DB_NAME() <> N'$(ten)'
BEGIN
    RAISERROR('Dang o SAI co so du lieu. Hay go: sqlcmd ... -d <ten> -v ten="<ten>" -i ...',
              20, 1) WITH LOG;
END
GO

USE [$(ten)];
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET NOCOUNT ON;
GO


/* ============================================================================
   01_schema_sqlserver.sql
   Bang, khoa, rang buoc, chi muc, trigger
============================================================================ */
GO

/* =========================================================================
   HOME HEALTHCARE CARE OPERATIONS - DATABASE SCHEMA (SQL Server)
   File   : 01_schema_sqlserver.sql
   Engine : SQL Server 2019+
   Note   : Chay tren DB rong. Thu tu tao bang da theo dung phu thuoc FK.
   ========================================================================= */

/* Khoi tu tao CSDL da bo khi gop: tep gop chay vao CSDL truyen qua -v ten= */
GO

GO

/* Bat buoc cho filtered index: sqlcmd mac dinh de QUOTED_IDENTIFIER OFF */
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

/* =========================================================================
   NHOM 0. DANH MUC DIA GIOI (chuan hoa 3NF cho dia chi)
   ========================================================================= */

CREATE TABLE provinces (
    province_id     INT             NOT NULL IDENTITY(1,1),
    province_name   NVARCHAR(100)   NOT NULL,
    CONSTRAINT pk_provinces PRIMARY KEY (province_id),
    CONSTRAINT uq_provinces_name UNIQUE (province_name)
);
GO

CREATE TABLE districts (
    district_id     INT             NOT NULL IDENTITY(1,1),
    province_id     INT             NOT NULL,
    district_name   NVARCHAR(100)   NOT NULL,
    CONSTRAINT pk_districts PRIMARY KEY (district_id),
    CONSTRAINT fk_districts_province FOREIGN KEY (province_id) REFERENCES provinces(province_id),
    CONSTRAINT uq_districts UNIQUE (province_id, district_name)
);
GO

/* =========================================================================
   NHOM I. TAI KHOAN & PHAN QUYEN  (chuc nang 1-5)
   ========================================================================= */

CREATE TABLE roles (
    role_id         INT             NOT NULL IDENTITY(1,1),
    role_code       VARCHAR(20)     NOT NULL,   -- ADMIN / COORDINATOR / CAREGIVER / FAMILY
    role_name       NVARCHAR(50)    NOT NULL,
    description     NVARCHAR(255)   NULL,
    CONSTRAINT pk_roles PRIMARY KEY (role_id),
    CONSTRAINT uq_roles_code UNIQUE (role_code),
    CONSTRAINT ck_roles_code CHECK (role_code IN ('ADMIN','COORDINATOR','CAREGIVER','FAMILY'))
);
GO

CREATE TABLE users (
    user_id         BIGINT          NOT NULL IDENTITY(1,1),
    username        VARCHAR(50)     NOT NULL,
    email           VARCHAR(150)    NOT NULL,
    password_hash   VARCHAR(100)    NOT NULL,   -- BCrypt. KHONG BAO GIO luu plain text
    full_name       NVARCHAR(100)   NOT NULL,
    phone           VARCHAR(20)     NULL,
    avatar_url      VARCHAR(500)    NULL,
    address_line    NVARCHAR(255)   NULL,
    district_id     INT             NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_users_status DEFAULT 'ACTIVE',
    last_login_at   DATETIME2(0)    NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_users_created DEFAULT SYSDATETIME(),
    updated_at      DATETIME2(0)    NULL,
    deleted_at      DATETIME2(0)    NULL,       -- soft delete
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT fk_users_district FOREIGN KEY (district_id) REFERENCES districts(district_id),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE','LOCKED','INACTIVE'))
);
GO

/* Mot user co the mang nhieu role (vd Admin kiem Coordinator) -> bang N-N */
CREATE TABLE user_roles (
    user_id         BIGINT          NOT NULL,
    role_id         INT             NOT NULL,
    granted_at      DATETIME2(0)    NOT NULL CONSTRAINT df_user_roles_granted DEFAULT SYSDATETIME(),
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(user_id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(role_id)
);
GO

/* Chuc nang 3: quen mat khau */
CREATE TABLE password_reset_tokens (
    token_id        BIGINT          NOT NULL IDENTITY(1,1),
    user_id         BIGINT          NOT NULL,
    token_hash      VARCHAR(100)    NOT NULL,
    expires_at      DATETIME2(0)    NOT NULL,
    used_at         DATETIME2(0)    NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_prt_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_password_reset_tokens PRIMARY KEY (token_id),
    CONSTRAINT uq_prt_token UNIQUE (token_hash),
    CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users(user_id)
);
GO
CREATE INDEX ix_prt_user ON password_reset_tokens(user_id, expires_at);
GO

/* =========================================================================
   NHOM II. NGUOI BENH  (chuc nang 6-11)
   ========================================================================= */

CREATE TABLE patients (
    patient_id      BIGINT          NOT NULL IDENTITY(1,1),
    patient_code    VARCHAR(20)     NOT NULL,   -- ma nghiep vu, vd BN000123
    full_name       NVARCHAR(100)   NOT NULL,
    date_of_birth   DATE            NULL,
    gender          VARCHAR(10)     NOT NULL,
    phone           VARCHAR(20)     NULL,
    address_line    NVARCHAR(255)   NULL,
    district_id     INT             NULL,
    note            NVARCHAR(500)   NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_patients_status DEFAULT 'ACTIVE',
    created_by      BIGINT          NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_patients_created DEFAULT SYSDATETIME(),
    updated_at      DATETIME2(0)    NULL,
    CONSTRAINT pk_patients PRIMARY KEY (patient_id),
    CONSTRAINT uq_patients_code UNIQUE (patient_code),
    CONSTRAINT fk_patients_district FOREIGN KEY (district_id) REFERENCES districts(district_id),
    CONSTRAINT fk_patients_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT ck_patients_gender CHECK (gender IN ('MALE','FEMALE','OTHER')),
    CONSTRAINT ck_patients_status CHECK (status IN ('ACTIVE','INACTIVE')),   -- KHONG xoa vat ly
    CONSTRAINT ck_patients_dob CHECK (date_of_birth IS NULL OR date_of_birth <= CAST(SYSDATETIME() AS DATE))
);
GO
CREATE INDEX ix_patients_name ON patients(full_name);
GO

/* Chuc nang 10: nguoi lien he cua benh nhan */
CREATE TABLE patient_contacts (
    contact_id      BIGINT          NOT NULL IDENTITY(1,1),
    patient_id      BIGINT          NOT NULL,
    user_id         BIGINT          NULL,       -- neu nguoi nha co tai khoan FAMILY thi link vao day
    full_name       NVARCHAR(100)   NOT NULL,
    relationship    VARCHAR(20)     NOT NULL,   -- SON/DAUGHTER/SPOUSE/GUARDIAN/OTHER
    phone           VARCHAR(20)     NOT NULL,
    email           VARCHAR(150)    NULL,
    is_primary      BIT             NOT NULL CONSTRAINT df_pc_primary DEFAULT 0,
    can_view_care   BIT             NOT NULL CONSTRAINT df_pc_view DEFAULT 1,  -- quyen xem cua nguoi nha
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_pc_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_patient_contacts PRIMARY KEY (contact_id),
    CONSTRAINT fk_pc_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_pc_user FOREIGN KEY (user_id) REFERENCES users(user_id),
    CONSTRAINT ck_pc_relationship CHECK (relationship IN ('SON','DAUGHTER','SPOUSE','GUARDIAN','OTHER'))
);
GO
CREATE INDEX ix_pc_patient ON patient_contacts(patient_id);
GO
CREATE INDEX ix_pc_user ON patient_contacts(user_id) WHERE user_id IS NOT NULL;
GO
/* Moi benh nhan chi co toi da 1 nguoi lien he chinh */
CREATE UNIQUE INDEX uq_pc_primary_per_patient
    ON patient_contacts(patient_id) WHERE is_primary = 1;
GO

/* =========================================================================
   NHOM III. DANH GIA NHU CAU & YEU CAU DICH VU  (chuc nang 12-16)
   ========================================================================= */

/* Danh muc linh vuc danh gia ADL: Mobility, Bathing, Eating, Medication... */
CREATE TABLE adl_domains (
    domain_id       INT             NOT NULL IDENTITY(1,1),
    domain_code     VARCHAR(30)     NOT NULL,
    domain_name     NVARCHAR(100)   NOT NULL,
    display_order   INT             NOT NULL CONSTRAINT df_adl_order DEFAULT 0,
    is_active       BIT             NOT NULL CONSTRAINT df_adl_active DEFAULT 1,
    CONSTRAINT pk_adl_domains PRIMARY KEY (domain_id),
    CONSTRAINT uq_adl_code UNIQUE (domain_code)
);
GO

/* Chuc nang 12-13: danh gia nhu cau, co VERSION de truy vet lich su */
CREATE TABLE care_assessments (
    assessment_id   BIGINT          NOT NULL IDENTITY(1,1),
    patient_id      BIGINT          NOT NULL,
    version_no      INT             NOT NULL,
    assessed_by     BIGINT          NOT NULL,   -- coordinator
    assessed_at     DATETIME2(0)    NOT NULL CONSTRAINT df_ca_at DEFAULT SYSDATETIME(),
    summary         NVARCHAR(1000)  NULL,
    is_current      BIT             NOT NULL CONSTRAINT df_ca_current DEFAULT 1,
    CONSTRAINT pk_care_assessments PRIMARY KEY (assessment_id),
    CONSTRAINT fk_ca_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_ca_user FOREIGN KEY (assessed_by) REFERENCES users(user_id),
    CONSTRAINT uq_ca_version UNIQUE (patient_id, version_no),
    CONSTRAINT ck_ca_version CHECK (version_no > 0)
);
GO
/* Moi benh nhan chi co toi da 1 ban danh gia dang hieu luc */
CREATE UNIQUE INDEX uq_ca_current_per_patient
    ON care_assessments(patient_id) WHERE is_current = 1;
GO

CREATE TABLE care_assessment_items (
    assessment_id   BIGINT          NOT NULL,
    domain_id       INT             NOT NULL,
    level_code      VARCHAR(25)     NOT NULL,   -- INDEPENDENT / NEEDS_SUPERVISION / NEEDS_ASSISTANCE / DEPENDENT
    note            NVARCHAR(255)   NULL,
    CONSTRAINT pk_care_assessment_items PRIMARY KEY (assessment_id, domain_id),
    CONSTRAINT fk_cai_assessment FOREIGN KEY (assessment_id) REFERENCES care_assessments(assessment_id),
    CONSTRAINT fk_cai_domain FOREIGN KEY (domain_id) REFERENCES adl_domains(domain_id),
    CONSTRAINT ck_cai_level CHECK (level_code IN ('INDEPENDENT','NEEDS_SUPERVISION','NEEDS_ASSISTANCE','DEPENDENT'))
);
GO

/* Chuc nang 14: danh muc loai dich vu */
CREATE TABLE service_types (
    service_type_id INT             NOT NULL IDENTITY(1,1),
    service_code    VARCHAR(30)     NOT NULL,
    service_name    NVARCHAR(100)   NOT NULL,
    description     NVARCHAR(500)   NULL,
    default_hourly_rate DECIMAL(18,2) NOT NULL,  -- tien: DECIMAL, KHONG dung FLOAT
    is_active       BIT             NOT NULL CONSTRAINT df_st_active DEFAULT 1,
    CONSTRAINT pk_service_types PRIMARY KEY (service_type_id),
    CONSTRAINT uq_st_code UNIQUE (service_code),
    CONSTRAINT ck_st_rate CHECK (default_hourly_rate >= 0)
);
GO

CREATE TABLE skills (
    skill_id        INT             NOT NULL IDENTITY(1,1),
    skill_code      VARCHAR(30)     NOT NULL,
    skill_name      NVARCHAR(100)   NOT NULL,
    is_active       BIT             NOT NULL CONSTRAINT df_skills_active DEFAULT 1,
    CONSTRAINT pk_skills PRIMARY KEY (skill_id),
    CONSTRAINT uq_skills_code UNIQUE (skill_code)
);
GO

/* Ky nang bat buoc cua tung loai dich vu -> phuc vu rule "du ky nang moi duoc phan cong" */
CREATE TABLE service_type_required_skills (
    service_type_id INT             NOT NULL,
    skill_id        INT             NOT NULL,
    CONSTRAINT pk_strs PRIMARY KEY (service_type_id, skill_id),
    CONSTRAINT fk_strs_service FOREIGN KEY (service_type_id) REFERENCES service_types(service_type_id),
    CONSTRAINT fk_strs_skill FOREIGN KEY (skill_id) REFERENCES skills(skill_id)
);
GO

/* Chuc nang 15-16: yeu cau dich vu + workflow duyet */
CREATE TABLE service_requests (
    request_id      BIGINT          NOT NULL IDENTITY(1,1),
    request_code    VARCHAR(20)     NOT NULL,
    patient_id      BIGINT          NOT NULL,
    service_type_id INT             NOT NULL,
    requested_by    BIGINT          NOT NULL,   -- coordinator hoac family
    start_date      DATE            NOT NULL,
    end_date        DATE            NOT NULL,
    hours_per_day   DECIMAL(4,1)    NOT NULL,
    agreed_hourly_rate DECIMAL(18,2) NOT NULL,  -- SNAPSHOT gia tai thoi diem chot hop dong
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_sr_status DEFAULT 'PENDING',
    approved_by     BIGINT          NULL,
    approved_at     DATETIME2(0)    NULL,
    reject_reason   NVARCHAR(255)   NULL,
    note            NVARCHAR(500)   NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_sr_created DEFAULT SYSDATETIME(),
    updated_at      DATETIME2(0)    NULL,
    CONSTRAINT pk_service_requests PRIMARY KEY (request_id),
    CONSTRAINT uq_sr_code UNIQUE (request_code),
    CONSTRAINT fk_sr_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_sr_service FOREIGN KEY (service_type_id) REFERENCES service_types(service_type_id),
    CONSTRAINT fk_sr_requested_by FOREIGN KEY (requested_by) REFERENCES users(user_id),
    CONSTRAINT fk_sr_approved_by FOREIGN KEY (approved_by) REFERENCES users(user_id),
    CONSTRAINT ck_sr_status CHECK (status IN ('PENDING','ASSESSING','APPROVED','REJECTED','SCHEDULED','ACTIVE','COMPLETED','CANCELLED')),
    CONSTRAINT ck_sr_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_sr_hours CHECK (hours_per_day > 0 AND hours_per_day <= 24),
    CONSTRAINT ck_sr_rate CHECK (agreed_hourly_rate >= 0),
    CONSTRAINT ck_sr_reject CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)
);
GO
CREATE INDEX ix_sr_patient ON service_requests(patient_id, created_at DESC);
GO
CREATE INDEX ix_sr_status ON service_requests(status, start_date);
GO

/* Lich su chuyen trang thai cua yeu cau (state machine audit) */
CREATE TABLE service_request_status_history (
    history_id      BIGINT          NOT NULL IDENTITY(1,1),
    request_id      BIGINT          NOT NULL,
    from_status     VARCHAR(20)     NULL,
    to_status       VARCHAR(20)     NOT NULL,
    changed_by      BIGINT          NOT NULL,
    changed_at      DATETIME2(0)    NOT NULL CONSTRAINT df_srsh_at DEFAULT SYSDATETIME(),
    note            NVARCHAR(255)   NULL,
    CONSTRAINT pk_srsh PRIMARY KEY (history_id),
    CONSTRAINT fk_srsh_request FOREIGN KEY (request_id) REFERENCES service_requests(request_id),
    CONSTRAINT fk_srsh_user FOREIGN KEY (changed_by) REFERENCES users(user_id)
);
GO
CREATE INDEX ix_srsh_request ON service_request_status_history(request_id, changed_at);
GO

/* =========================================================================
   NHOM IV. CAREGIVER  (chuc nang 17-22)
   ========================================================================= */

CREATE TABLE caregivers (
    caregiver_id    BIGINT          NOT NULL IDENTITY(1,1),
    user_id         BIGINT          NOT NULL,   -- 1-1 voi tai khoan role CAREGIVER
    caregiver_code  VARCHAR(20)     NOT NULL,
    hire_date       DATE            NULL,
    years_of_exp    INT             NOT NULL CONSTRAINT df_cg_exp DEFAULT 0,
    hourly_rate     DECIMAL(18,2)   NOT NULL,   -- gia HIEN TAI; ca lam viec snapshot rieng
    bio             NVARCHAR(1000)  NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_cg_status DEFAULT 'AVAILABLE',
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_cg_created DEFAULT SYSDATETIME(),
    updated_at      DATETIME2(0)    NULL,
    CONSTRAINT pk_caregivers PRIMARY KEY (caregiver_id),
    CONSTRAINT uq_cg_user UNIQUE (user_id),
    CONSTRAINT uq_cg_code UNIQUE (caregiver_code),
    CONSTRAINT fk_cg_user FOREIGN KEY (user_id) REFERENCES users(user_id),
    CONSTRAINT ck_cg_status CHECK (status IN ('AVAILABLE','BUSY','ON_LEAVE','INACTIVE')),
    CONSTRAINT ck_cg_rate CHECK (hourly_rate >= 0),
    CONSTRAINT ck_cg_exp CHECK (years_of_exp >= 0)
);
GO

/* Chuc nang 20: ky nang (M:N) */
CREATE TABLE caregiver_skills (
    caregiver_id    BIGINT          NOT NULL,
    skill_id        INT             NOT NULL,
    proficiency     VARCHAR(20)     NOT NULL CONSTRAINT df_cgs_prof DEFAULT 'BASIC',
    acquired_at     DATE            NULL,
    CONSTRAINT pk_caregiver_skills PRIMARY KEY (caregiver_id, skill_id),
    CONSTRAINT fk_cgs_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
    CONSTRAINT fk_cgs_skill FOREIGN KEY (skill_id) REFERENCES skills(skill_id),
    CONSTRAINT ck_cgs_prof CHECK (proficiency IN ('BASIC','INTERMEDIATE','ADVANCED'))
);
GO

/* Chuc nang 21: chung chi */
CREATE TABLE caregiver_certificates (
    certificate_id  BIGINT          NOT NULL IDENTITY(1,1),
    caregiver_id    BIGINT          NOT NULL,
    certificate_name NVARCHAR(150)  NOT NULL,
    issued_by       NVARCHAR(150)   NULL,
    issue_date      DATE            NOT NULL,
    expiry_date     DATE            NULL,       -- NULL = vo thoi han
    file_url        VARCHAR(500)    NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_cgc_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_caregiver_certificates PRIMARY KEY (certificate_id),
    CONSTRAINT fk_cgc_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
    CONSTRAINT ck_cgc_dates CHECK (expiry_date IS NULL OR expiry_date > issue_date)
);
GO
CREATE INDEX ix_cgc_caregiver ON caregiver_certificates(caregiver_id, expiry_date);
GO

/* Chuc nang 22: current state nam o caregivers.status, HISTORY nam o day */
CREATE TABLE caregiver_status_history (
    history_id      BIGINT          NOT NULL IDENTITY(1,1),
    caregiver_id    BIGINT          NOT NULL,
    from_status     VARCHAR(20)     NULL,
    to_status       VARCHAR(20)     NOT NULL,
    effective_from  DATETIME2(0)    NOT NULL,
    effective_to    DATETIME2(0)    NULL,       -- NULL = dang hieu luc
    reason          NVARCHAR(255)   NULL,
    changed_by      BIGINT          NOT NULL,
    CONSTRAINT pk_cgsh PRIMARY KEY (history_id),
    CONSTRAINT fk_cgsh_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
    CONSTRAINT fk_cgsh_user FOREIGN KEY (changed_by) REFERENCES users(user_id),
    CONSTRAINT ck_cgsh_status CHECK (to_status IN ('AVAILABLE','BUSY','ON_LEAVE','INACTIVE')),
    CONSTRAINT ck_cgsh_range CHECK (effective_to IS NULL OR effective_to > effective_from)
);
GO
CREATE INDEX ix_cgsh_caregiver ON caregiver_status_history(caregiver_id, effective_from DESC);
GO

/* =========================================================================
   NHOM V. KE HOACH CHAM SOC & LICH  (chuc nang 23-30)
   ========================================================================= */

/* Care plan co VERSION: request duoc duyet -> sinh ke hoach cham soc */
CREATE TABLE care_plans (
    care_plan_id    BIGINT          NOT NULL IDENTITY(1,1),
    request_id      BIGINT          NOT NULL,
    patient_id      BIGINT          NOT NULL,
    version_no      INT             NOT NULL,
    effective_from  DATE            NOT NULL,
    effective_to    DATE            NOT NULL,
    goal            NVARCHAR(1000)  NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_cp_status DEFAULT 'ACTIVE',
    created_by      BIGINT          NOT NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_cp_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_care_plans PRIMARY KEY (care_plan_id),
    CONSTRAINT fk_cp_request FOREIGN KEY (request_id) REFERENCES service_requests(request_id),
    CONSTRAINT fk_cp_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_cp_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT uq_cp_version UNIQUE (request_id, version_no),
    CONSTRAINT ck_cp_status CHECK (status IN ('ACTIVE','SUPERSEDED','CLOSED')),
    CONSTRAINT ck_cp_dates CHECK (effective_to >= effective_from)
);
GO

/* Mau checklist cong viec cua ke hoach */
CREATE TABLE care_plan_tasks (
    plan_task_id    BIGINT          NOT NULL IDENTITY(1,1),
    care_plan_id    BIGINT          NOT NULL,
    task_name       NVARCHAR(150)   NOT NULL,
    description     NVARCHAR(500)   NULL,
    is_mandatory    BIT             NOT NULL CONSTRAINT df_cpt_mand DEFAULT 1,
    display_order   INT             NOT NULL CONSTRAINT df_cpt_order DEFAULT 0,
    CONSTRAINT pk_care_plan_tasks PRIMARY KEY (plan_task_id),
    CONSTRAINT fk_cpt_plan FOREIGN KEY (care_plan_id) REFERENCES care_plans(care_plan_id)
);
GO
CREATE INDEX ix_cpt_plan ON care_plan_tasks(care_plan_id, display_order);
GO

/* Chuc nang 23-24, 29-30: ca cham soc */
CREATE TABLE shifts (
    shift_id        BIGINT          NOT NULL IDENTITY(1,1),
    care_plan_id    BIGINT          NOT NULL,
    patient_id      BIGINT          NOT NULL,
    start_datetime  DATETIME2(0)    NOT NULL,
    end_datetime    DATETIME2(0)    NOT NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_shift_status DEFAULT 'CREATED',
    cancel_reason   NVARCHAR(255)   NULL,
    note            NVARCHAR(500)   NULL,
    created_by      BIGINT          NOT NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_shift_created DEFAULT SYSDATETIME(),
    updated_at      DATETIME2(0)    NULL,
    CONSTRAINT pk_shifts PRIMARY KEY (shift_id),
    CONSTRAINT fk_shift_plan FOREIGN KEY (care_plan_id) REFERENCES care_plans(care_plan_id),
    CONSTRAINT fk_shift_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_shift_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT ck_shift_status CHECK (status IN ('CREATED','ASSIGNED','ACCEPTED','IN_PROGRESS','COMPLETED','CANCELLED')),
    CONSTRAINT ck_shift_time CHECK (end_datetime > start_datetime),
    CONSTRAINT ck_shift_cancel CHECK (status <> 'CANCELLED' OR cancel_reason IS NOT NULL)
);
GO
CREATE INDEX ix_shifts_patient_time ON shifts(patient_id, start_datetime);
GO
CREATE INDEX ix_shifts_plan ON shifts(care_plan_id, start_datetime);
GO
CREATE INDEX ix_shifts_status_time ON shifts(status, start_datetime);
GO

/* Chuc nang 25-28, 32: phan cong caregiver.
   Doi caregiver = de-active ban ghi cu (REPLACED) + tao ban ghi moi -> giu lich su. */
CREATE TABLE shift_assignments (
    assignment_id   BIGINT          NOT NULL IDENTITY(1,1),
    shift_id        BIGINT          NOT NULL,
    caregiver_id    BIGINT          NOT NULL,
    assigned_by     BIGINT          NOT NULL,
    assigned_at     DATETIME2(0)    NOT NULL CONSTRAINT df_sa_at DEFAULT SYSDATETIME(),
    agreed_rate     DECIMAL(18,2)   NOT NULL,   -- SNAPSHOT hourly_rate tai thoi diem phan cong
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_sa_status DEFAULT 'PENDING',
    responded_at    DATETIME2(0)    NULL,
    reject_reason   NVARCHAR(255)   NULL,
    is_active       BIT             NOT NULL CONSTRAINT df_sa_active DEFAULT 1,
    /* Hai cot duoi la ban sao co CHU DICH tu shifts, de ep rang buoc chong trung ca
       ngay o tang DB (xem trigger tr_shift_assignments_no_overlap). */
    start_datetime  DATETIME2(0)    NOT NULL,
    end_datetime    DATETIME2(0)    NOT NULL,
    CONSTRAINT pk_shift_assignments PRIMARY KEY (assignment_id),
    CONSTRAINT fk_sa_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_sa_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
    CONSTRAINT fk_sa_assigned_by FOREIGN KEY (assigned_by) REFERENCES users(user_id),
    CONSTRAINT ck_sa_status CHECK (status IN ('PENDING','ACCEPTED','REJECTED','REPLACED','CANCELLED')),
    CONSTRAINT ck_sa_rate CHECK (agreed_rate >= 0),
    CONSTRAINT ck_sa_time CHECK (end_datetime > start_datetime),
    CONSTRAINT ck_sa_reject CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)
);
GO
/* RULE: mot ca chi co toi da MOT caregiver dang hieu luc */
CREATE UNIQUE INDEX uq_sa_active_per_shift
    ON shift_assignments(shift_id) WHERE is_active = 1;
GO
CREATE INDEX ix_sa_caregiver_time ON shift_assignments(caregiver_id, start_datetime, end_datetime)
    WHERE is_active = 1;
GO

/* RULE: caregiver khong duoc nhan 2 ca trung gio.
   SQL Server khong co EXCLUDE constraint nhu PostgreSQL -> dung trigger. */
CREATE TRIGGER tr_shift_assignments_no_overlap
ON shift_assignments
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (
        SELECT 1
        FROM inserted i
        JOIN shift_assignments a
          ON a.caregiver_id = i.caregiver_id
         AND a.assignment_id <> i.assignment_id
         AND a.is_active = 1
         AND a.status IN ('PENDING','ACCEPTED')
         AND a.start_datetime < i.end_datetime
         AND i.start_datetime < a.end_datetime
        WHERE i.is_active = 1
          AND i.status IN ('PENDING','ACCEPTED')
    )
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50001, 'Caregiver da co ca khac trung khoang thoi gian nay.', 1;
    END
END;
GO

/* Chuc nang 33, 36: check-in / check-out. 1 ca chi co 1 ban ghi thuc hien. */
CREATE TABLE shift_executions (
    execution_id    BIGINT          NOT NULL IDENTITY(1,1),
    shift_id        BIGINT          NOT NULL,
    assignment_id   BIGINT          NOT NULL,
    check_in_at     DATETIME2(0)    NOT NULL,
    check_out_at    DATETIME2(0)    NULL,       -- NULL = dang lam
    check_in_note   NVARCHAR(255)   NULL,
    check_out_note  NVARCHAR(255)   NULL,
    CONSTRAINT pk_shift_executions PRIMARY KEY (execution_id),
    CONSTRAINT uq_se_shift UNIQUE (shift_id),
    CONSTRAINT fk_se_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_se_assignment FOREIGN KEY (assignment_id) REFERENCES shift_assignments(assignment_id),
    CONSTRAINT ck_se_time CHECK (check_out_at IS NULL OR check_out_at > check_in_at)
    /* KHONG luu duration: day la derived data = check_out - check_in */
);
GO

/* Chuc nang 34: checklist thuc hien trong ca */
CREATE TABLE shift_task_records (
    task_record_id  BIGINT          NOT NULL IDENTITY(1,1),
    shift_id        BIGINT          NOT NULL,
    plan_task_id    BIGINT          NOT NULL,
    is_done         BIT             NOT NULL CONSTRAINT df_str_done DEFAULT 0,
    done_at         DATETIME2(0)    NULL,
    note            NVARCHAR(500)   NULL,
    CONSTRAINT pk_shift_task_records PRIMARY KEY (task_record_id),
    CONSTRAINT uq_str_shift_task UNIQUE (shift_id, plan_task_id),
    CONSTRAINT fk_str_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_str_task FOREIGN KEY (plan_task_id) REFERENCES care_plan_tasks(plan_task_id),
    CONSTRAINT ck_str_done CHECK ((is_done = 0 AND done_at IS NULL) OR (is_done = 1 AND done_at IS NOT NULL))
);
GO

/* Chuc nang 35, 45: ghi nhan tinh trang + bao cao cuoi ca */
CREATE TABLE care_records (
    care_record_id  BIGINT          NOT NULL IDENTITY(1,1),
    shift_id        BIGINT          NOT NULL,
    caregiver_id    BIGINT          NOT NULL,
    patient_id      BIGINT          NOT NULL,
    condition_code  VARCHAR(20)     NOT NULL,   -- STABLE / IMPROVED / WORSE / CRITICAL
    systolic_bp     SMALLINT        NULL,
    diastolic_bp    SMALLINT        NULL,
    pulse           SMALLINT        NULL,
    temperature_c   DECIMAL(4,1)    NULL,
    note            NVARCHAR(1000)  NULL,
    recorded_at     DATETIME2(0)    NOT NULL CONSTRAINT df_cr_at DEFAULT SYSDATETIME(),
    CONSTRAINT pk_care_records PRIMARY KEY (care_record_id),
    CONSTRAINT uq_cr_shift UNIQUE (shift_id),
    CONSTRAINT fk_cr_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_cr_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
    CONSTRAINT fk_cr_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT ck_cr_condition CHECK (condition_code IN ('STABLE','IMPROVED','WORSE','CRITICAL')),
    CONSTRAINT ck_cr_bp CHECK ((systolic_bp IS NULL OR systolic_bp BETWEEN 50 AND 300)
                           AND (diastolic_bp IS NULL OR diastolic_bp BETWEEN 30 AND 200)),
    CONSTRAINT ck_cr_pulse CHECK (pulse IS NULL OR pulse BETWEEN 20 AND 250),
    CONSTRAINT ck_cr_temp CHECK (temperature_c IS NULL OR temperature_c BETWEEN 30.0 AND 45.0)
);
GO
CREATE INDEX ix_cr_patient_time ON care_records(patient_id, recorded_at DESC);
GO

/* =========================================================================
   NHOM VII. SU CO & BAN GIAO  (chuc nang 37-41)
   ========================================================================= */

CREATE TABLE incidents (
    incident_id     BIGINT          NOT NULL IDENTITY(1,1),
    incident_code   VARCHAR(20)     NOT NULL,
    patient_id      BIGINT          NOT NULL,
    shift_id        BIGINT          NULL,       -- co the bao ngoai ca
    reported_by     BIGINT          NOT NULL,
    incident_type   VARCHAR(30)     NOT NULL,   -- FALL / FEVER / DIZZINESS / MISSED_MEDICATION / OTHER
    severity        VARCHAR(20)     NOT NULL,   -- LOW / MEDIUM / HIGH / CRITICAL
    occurred_at     DATETIME2(0)    NOT NULL,
    description     NVARCHAR(1000)  NOT NULL,
    status          VARCHAR(20)     NOT NULL CONSTRAINT df_inc_status DEFAULT 'OPEN',
    assigned_to     BIGINT          NULL,       -- coordinator xu ly
    resolution      NVARCHAR(1000)  NULL,
    resolved_at     DATETIME2(0)    NULL,
    closed_at       DATETIME2(0)    NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_inc_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_incidents PRIMARY KEY (incident_id),
    CONSTRAINT uq_inc_code UNIQUE (incident_code),
    CONSTRAINT fk_inc_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
    CONSTRAINT fk_inc_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_inc_reporter FOREIGN KEY (reported_by) REFERENCES users(user_id),
    CONSTRAINT fk_inc_assignee FOREIGN KEY (assigned_to) REFERENCES users(user_id),
    CONSTRAINT ck_inc_type CHECK (incident_type IN ('FALL','FEVER','DIZZINESS','MISSED_MEDICATION','OTHER')),
    CONSTRAINT ck_inc_severity CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_inc_status CHECK (status IN ('OPEN','INVESTIGATING','RESOLVED','CLOSED')),
    CONSTRAINT ck_inc_resolved CHECK (status NOT IN ('RESOLVED','CLOSED') OR resolution IS NOT NULL)
);
GO
CREATE INDEX ix_inc_patient_time ON incidents(patient_id, occurred_at DESC);
GO
CREATE INDEX ix_inc_status ON incidents(status, severity);
GO

CREATE TABLE incident_updates (
    update_id       BIGINT          NOT NULL IDENTITY(1,1),
    incident_id     BIGINT          NOT NULL,
    from_status     VARCHAR(20)     NULL,
    to_status       VARCHAR(20)     NOT NULL,
    action_note     NVARCHAR(1000)  NOT NULL,
    updated_by      BIGINT          NOT NULL,
    updated_at      DATETIME2(0)    NOT NULL CONSTRAINT df_iu_at DEFAULT SYSDATETIME(),
    CONSTRAINT pk_incident_updates PRIMARY KEY (update_id),
    CONSTRAINT fk_iu_incident FOREIGN KEY (incident_id) REFERENCES incidents(incident_id),
    CONSTRAINT fk_iu_user FOREIGN KEY (updated_by) REFERENCES users(user_id),
    CONSTRAINT ck_iu_status CHECK (to_status IN ('OPEN','INVESTIGATING','RESOLVED','CLOSED'))
);
GO
CREATE INDEX ix_iu_incident ON incident_updates(incident_id, updated_at);
GO

/* Chuc nang 40: ban giao ca.
   Danh sach viec xong / chua xong KHONG luu lai (derived tu shift_task_records). */
CREATE TABLE shift_handovers (
    handover_id     BIGINT          NOT NULL IDENTITY(1,1),
    from_shift_id   BIGINT          NOT NULL,
    to_shift_id     BIGINT          NULL,       -- ca ke tiep, co the chua ton tai
    handover_note   NVARCHAR(1000)  NOT NULL,
    created_by      BIGINT          NOT NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_ho_created DEFAULT SYSDATETIME(),
    acknowledged_by BIGINT          NULL,
    acknowledged_at DATETIME2(0)    NULL,
    CONSTRAINT pk_shift_handovers PRIMARY KEY (handover_id),
    CONSTRAINT uq_ho_from_shift UNIQUE (from_shift_id),
    CONSTRAINT fk_ho_from FOREIGN KEY (from_shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_ho_to FOREIGN KEY (to_shift_id) REFERENCES shifts(shift_id),
    CONSTRAINT fk_ho_creator FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT fk_ho_ack FOREIGN KEY (acknowledged_by) REFERENCES users(user_id),
    CONSTRAINT ck_ho_not_self CHECK (to_shift_id IS NULL OR to_shift_id <> from_shift_id),
    CONSTRAINT ck_ho_ack CHECK ((acknowledged_by IS NULL AND acknowledged_at IS NULL)
                             OR (acknowledged_by IS NOT NULL AND acknowledged_at IS NOT NULL))
);
GO

/* =========================================================================
   NHOM VIII. HO TRO: THONG BAO & AUDIT LOG
   ========================================================================= */

CREATE TABLE notifications (
    notification_id BIGINT          NOT NULL IDENTITY(1,1),
    user_id         BIGINT          NOT NULL,
    title           NVARCHAR(150)   NOT NULL,
    message         NVARCHAR(500)   NOT NULL,
    notif_type      VARCHAR(30)     NOT NULL,   -- SHIFT_ASSIGNED / SHIFT_REJECTED / INCIDENT / REQUEST_APPROVED ...
    ref_entity_type VARCHAR(30)     NULL,
    ref_entity_id   BIGINT          NULL,
    is_read         BIT             NOT NULL CONSTRAINT df_notif_read DEFAULT 0,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_notif_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_notifications PRIMARY KEY (notification_id),
    CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(user_id)
);
GO
CREATE INDEX ix_notif_user ON notifications(user_id, is_read, created_at DESC);
GO

CREATE TABLE audit_logs (
    audit_id        BIGINT          NOT NULL IDENTITY(1,1),
    user_id         BIGINT          NULL,       -- NULL = he thong
    action          VARCHAR(20)     NOT NULL,
    entity_type     VARCHAR(50)     NOT NULL,
    entity_id       BIGINT          NULL,
    detail          NVARCHAR(1000)  NULL,
    ip_address      VARCHAR(45)     NULL,
    created_at      DATETIME2(0)    NOT NULL CONSTRAINT df_audit_created DEFAULT SYSDATETIME(),
    CONSTRAINT pk_audit_logs PRIMARY KEY (audit_id),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users(user_id),
    CONSTRAINT ck_audit_action CHECK (action IN ('CREATE','UPDATE','DELETE','LOGIN','LOGOUT','APPROVE','REJECT','ASSIGN','CANCEL'))
);
GO
CREATE INDEX ix_audit_entity ON audit_logs(entity_type, entity_id, created_at DESC);
GO
CREATE INDEX ix_audit_user ON audit_logs(user_id, created_at DESC);
GO
GO

/* ============================================================================
   02_seed_data.sql
   Danh muc va du lieu mau
============================================================================ */
GO

/* =========================================================================
   SEED DATA - du lieu danh muc + du lieu mau de test
   File : 02_seed_data.sql  (chay sau 01_schema_sqlserver.sql)
   Luu y: password_hash duoi day la BCrypt cua chuoi "123456" - chi dung DEV.

   PHAI CHAY VOI -f 65001. Tep nay co dau tieng Viet; khong co -f 65001 thi
   sqlcmd doc tep theo bang ma he thong va moi dau se bi hong khi nap vao, ra
   dung nhung chuoi vo nghia kieu "Chm sc ngi cao tui".
     sqlcmd -S localhost -d <ten_CSDL> -E -b -f 65001 -i 02_seed_data.sql
   ========================================================================= */

GO

/* Bat buoc cho filtered index: sqlcmd mac dinh de QUOTED_IDENTIFIER OFF */
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO
SET NOCOUNT ON;
GO

/* ---------- Dia gioi ---------- */
/* Ten CHINH THUC, dung y het trong danh muc 63 tinh o migration 17.
   Viet khac di thi 17 se coi la tinh khac va chen them mot dong nua. */
INSERT INTO provinces (province_name) VALUES
    (N'Thành phố Hồ Chí Minh'), (N'Thành phố Hà Nội');

INSERT INTO districts (province_id, district_name) VALUES
    (1, N'Quận 1'), (1, N'Quận 3'), (1, N'Quận Bình Thạnh'), (1, N'Quận Gò Vấp'),
    (2, N'Quận Ba Đình'), (2, N'Quận Cầu Giấy');
GO

/* ---------- Role ---------- */
INSERT INTO roles (role_code, role_name, description) VALUES
    ('ADMIN',       N'Quản trị hệ thống',  N'Quản lý toàn bộ hệ thống'),
    ('COORDINATOR', N'Điều phối viên',     N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên'),
    ('CAREGIVER',   N'Điều dưỡng viên',    N'Nhận ca, chăm sóc, ghi nhận kết quả'),
    ('FAMILY',      N'Người nhà',          N'Theo dõi lịch và tình trạng chăm sóc');
GO

/* ---------- Skill ---------- */
INSERT INTO skills (skill_code, skill_name) VALUES
    ('ELDERLY_CARE',    N'Chăm sóc người cao tuổi'),
    ('STROKE_CARE',     N'Chăm sóc người bệnh đột quỵ'),
    ('PERSONAL_HYGIENE',N'Hỗ trợ vệ sinh cá nhân'),
    ('MOBILITY_ASSIST', N'Hỗ trợ vận động'),
    ('POST_SURGERY',    N'Chăm sóc sau phẫu thuật'),
    ('FIRST_AID',       N'Sơ cứu cơ bản');
GO

/* ---------- Loai dich vu ---------- */
INSERT INTO service_types (service_code, service_name, description, default_hourly_rate) VALUES
    ('BASIC_CARE',   N'Chăm sóc cơ bản',        N'Hỗ trợ sinh hoạt hằng ngày',        80000.00),
    ('ELDERLY_CARE', N'Chăm sóc người cao tuổi',N'Chăm sóc chuyên biệt người cao tuổi',100000.00),
    ('POST_SURGERY', N'Chăm sóc sau phẫu thuật',N'Theo dõi hồi phục sau mổ',          150000.00),
    ('REHAB',        N'Phục hồi chức năng',     N'Hỗ trợ bài tập phục hồi',           130000.00),
    ('NIGHT_CARE',   N'Chăm sóc ban đêm',       N'Trực đêm tại nhà',                  120000.00);
GO

/* Ky nang bat buoc cho tung dich vu */
INSERT INTO service_type_required_skills (service_type_id, skill_id) VALUES
    (1, 3),          -- Basic care         -> Personal hygiene
    (2, 1), (2, 3),  -- Elderly care       -> Elderly care + hygiene
    (3, 5), (3, 6),  -- Post surgery       -> Post surgery + first aid
    (4, 4),          -- Rehab              -> Mobility assist
    (5, 1);          -- Night care         -> Elderly care
GO

/* ---------- Linh vuc danh gia ADL ---------- */
INSERT INTO adl_domains (domain_code, domain_name, display_order) VALUES
    ('MOBILITY',   N'Vận động',        1),
    ('BATHING',    N'Tắm rửa',         2),
    ('EATING',     N'Ăn uống',         3),
    ('DRESSING',   N'Mặc quần áo',     4),
    ('TOILETING',  N'Vệ sinh',         5),
    ('MEDICATION', N'Uống thuốc',      6);
GO

/* ---------- Tai khoan ---------- */
DECLARE @pwd VARCHAR(100) = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy';

INSERT INTO users (username, email, password_hash, full_name, phone, address_line, district_id) VALUES
    ('admin',    'admin@homecare.vn',    @pwd, N'Quản trị viên',      '0900000001', N'12 Lê Lợi',      1),
    ('dieuphoi1','coord1@homecare.vn',   @pwd, N'Nguyễn Thị Diệu',    '0900000002', N'34 Hai Bà Trưng',2),
    ('cg_an',    'an.cg@homecare.vn',    @pwd, N'Lê Văn An',          '0900000011', N'56 Xô Viết Nghệ Tĩnh',     3),
    ('cg_binh',  'binh.cg@homecare.vn',  @pwd, N'Trần Thị Bình',      '0900000012', N'78 Quang Trung', 4),
    ('cg_cuong', 'cuong.cg@homecare.vn', @pwd, N'Phạm Văn Cường',     '0900000013', N'90 Nguyễn Trãi', 2),
    ('nn_hoa',   'hoa.family@gmail.com', @pwd, N'Nguyễn Thị Hoa',     '0900000021', N'11 Võ Thị Sáu',  2);
GO

INSERT INTO user_roles (user_id, role_id) VALUES
    (1, 1),          -- admin
    (2, 2),          -- coordinator
    (3, 3), (4, 3), (5, 3),   -- caregivers
    (6, 4);          -- family
GO

/* ---------- Caregiver ---------- */
INSERT INTO caregivers (user_id, caregiver_code, hire_date, years_of_exp, hourly_rate, status, bio) VALUES
    (3, 'CG0001', '2023-03-01', 5, 110000.00, 'AVAILABLE', N'Kinh nghiệm chăm sóc người cao tuổi'),
    (4, 'CG0002', '2024-01-15', 3, 100000.00, 'AVAILABLE', N'Chuyên hỗ trợ vệ sinh, vận động'),
    (5, 'CG0003', '2022-06-10', 7, 150000.00, 'AVAILABLE', N'Điều dưỡng sau phẫu thuật');
GO

INSERT INTO caregiver_skills (caregiver_id, skill_id, proficiency) VALUES
    (1, 1, 'ADVANCED'), (1, 3, 'INTERMEDIATE'), (1, 4, 'BASIC'),
    (2, 3, 'ADVANCED'), (2, 4, 'INTERMEDIATE'),
    (3, 5, 'ADVANCED'), (3, 6, 'ADVANCED'), (3, 2, 'INTERMEDIATE'), (3, 1, 'BASIC');
GO

INSERT INTO caregiver_status_history (caregiver_id, from_status, to_status, effective_from, changed_by, reason) VALUES
    (1, NULL, 'AVAILABLE', '2023-03-01T08:00:00', 1, N'Khởi tạo hồ sơ'),
    (2, NULL, 'AVAILABLE', '2024-01-15T08:00:00', 1, N'Khởi tạo hồ sơ'),
    (3, NULL, 'AVAILABLE', '2022-06-10T08:00:00', 1, N'Khởi tạo hồ sơ');
GO

INSERT INTO caregiver_certificates (caregiver_id, certificate_name, issued_by, issue_date, expiry_date) VALUES
    (1, N'Chứng chỉ điều dưỡng',    N'Trường Cao đẳng Y tế',        '2022-06-01', '2027-06-01'),
    (3, N'Chứng chỉ sơ cứu nâng cao', N'Hội Chữ thập đỏ',     '2023-02-01', '2026-02-01');
GO

/* ---------- Benh nhan + nguoi lien he ---------- */
INSERT INTO patients (patient_code, full_name, date_of_birth, gender, phone, address_line, district_id, created_by) VALUES
    ('BN000001', N'Nguyễn Văn Tâm',  '1945-05-20', 'MALE',   '0911000001', N'25 Điện Biên Phủ', 3, 2),
    ('BN000002', N'Trần Thị Lan',    '1950-11-02', 'FEMALE', '0911000002', N'47 Cách Mạng Tháng Tám',  2, 2);
GO

INSERT INTO patient_contacts (patient_id, user_id, full_name, relationship, phone, is_primary) VALUES
    (1, 6,    N'Nguyễn Thị Hoa', 'DAUGHTER', '0900000021', 1),
    (1, NULL, N'Nguyễn Văn Long','SON',      '0911000091', 0),
    (2, NULL, N'Trần Văn Nam',   'SON',      '0911000092', 1);
GO

/* ---------- Danh gia nhu cau ---------- */
INSERT INTO care_assessments (patient_id, version_no, assessed_by, summary) VALUES
    (1, 1, 2, N'Người bệnh cần hỗ trợ vận động và vệ sinh cá nhân.');

INSERT INTO care_assessment_items (assessment_id, domain_id, level_code, note) VALUES
    (1, 1, 'NEEDS_ASSISTANCE',  N'Đi lại cần người dìu'),
    (1, 2, 'NEEDS_ASSISTANCE',  NULL),
    (1, 3, 'INDEPENDENT',       NULL),
    (1, 6, 'NEEDS_SUPERVISION', N'Cần nhắc nhở giờ uống thuốc');
GO

/* ---------- Yeu cau dich vu -> care plan -> ca ---------- */
INSERT INTO service_requests
    (request_code, patient_id, service_type_id, requested_by, start_date, end_date,
     hours_per_day, agreed_hourly_rate, status, approved_by, approved_at)
VALUES
    ('YC000001', 1, 2, 2, '2026-09-01', '2026-09-30', 4.0, 100000.00, 'SCHEDULED', 2, '2026-08-25T09:00:00');

INSERT INTO service_request_status_history (request_id, from_status, to_status, changed_by, note) VALUES
    (1, NULL,       'PENDING',   2, N'Tiếp nhận yêu cầu'),
    (1, 'PENDING',  'ASSESSING', 2, N'Đánh giá nhu cầu'),
    (1, 'ASSESSING','APPROVED',  2, N'Duyệt yêu cầu'),
    (1, 'APPROVED', 'SCHEDULED', 2, N'Đã lên lịch tháng 9');
GO

INSERT INTO care_plans (request_id, patient_id, version_no, effective_from, effective_to, goal, created_by) VALUES
    (1, 1, 1, '2026-09-01', '2026-09-30', N'Duy trì vận động, hỗ trợ sinh hoạt hằng ngày', 2);

INSERT INTO care_plan_tasks (care_plan_id, task_name, is_mandatory, display_order) VALUES
    (1, N'Hỗ trợ ăn uống',    1, 1),
    (1, N'Hỗ trợ tắm rửa',    1, 2),
    (1, N'Đo huyết áp',       1, 3),
    (1, N'Bài tập vận động',  0, 4);
GO

/* 3 ca mau: 01/09 sang, 01/09 chieu, 02/09 sang */
INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, status, created_by) VALUES
    (1, 1, '2026-09-01T08:00:00', '2026-09-01T12:00:00', 'CREATED', 2),
    (1, 1, '2026-09-01T14:00:00', '2026-09-01T18:00:00', 'CREATED', 2),
    (1, 1, '2026-09-02T08:00:00', '2026-09-02T12:00:00', 'CREATED', 2);
GO

/* Phan cong: rate duoc SNAPSHOT tu caregivers.hourly_rate tai thoi diem gan */
INSERT INTO shift_assignments
    (shift_id, caregiver_id, assigned_by, agreed_rate, status, start_datetime, end_datetime)
SELECT s.shift_id, c.caregiver_id, 2, c.hourly_rate, 'PENDING', s.start_datetime, s.end_datetime
FROM shifts s
JOIN caregivers c ON c.caregiver_id = CASE s.shift_id WHEN 1 THEN 1 WHEN 2 THEN 2 ELSE 1 END
WHERE s.shift_id IN (1,2,3);

UPDATE shifts SET status = 'ASSIGNED', updated_at = SYSDATETIME() WHERE shift_id IN (1,2,3);
GO

PRINT N'Seed data hoàn tất.';
GO

/* ---------- Kiem thu rang buoc chong trung ca (bo comment de thu) ----------
   Ca #2 la 14:00-18:00 cua caregiver 2. Gan them caregiver 2 vao 1 ca trung gio
   -> trigger phai bao loi 50001.

INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, status, created_by)
VALUES (1, 2, '2026-09-01T16:00:00', '2026-09-01T20:00:00', 'CREATED', 2);

INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, agreed_rate, status, start_datetime, end_datetime)
VALUES (SCOPE_IDENTITY(), 2, 2, 100000, 'PENDING', '2026-09-01T16:00:00', '2026-09-01T20:00:00');
--------------------------------------------------------------------------- */
GO

/* ============================================================================
   03_views_and_procedures.sql
   View, ham, thu tuc
============================================================================ */
GO

/* =========================================================================
   VIEW + STORED PROCEDURE nghiep vu
   File : 03_views_and_procedures.sql  (chay sau 01, 02)
   Muc dich: nhung truy van dung lai nhieu lan + demo transaction/locking
             cho nghiep vu phan cong caregiver.
   ========================================================================= */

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
GO

/* ============================================================================
   04_migration_ui.sql
   Anh su co
============================================================================ */
GO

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
GO

/* ============================================================================
   05_security_and_procs.sql
   Tai khoan ung dung, phan quyen, thu tuc dang nhap
============================================================================ */
GO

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
             DEFAULT_DATABASE = [$(ten)],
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
GO

/* ============================================================================
   06_migration_scheduling.sql
   On dinh lich lam viec
============================================================================ */
GO

/* ============================================================================
   06_migration_scheduling.sql
   Bo sung nhom chuc nang ON DINH LICH LAM VIEC: CN-56, CN-57, CN-58, CN-59.

   VI SAO LAM NHOM NAY TRUOC
   Bao cao nganh cham soc tai nha 2026 cho thay ti le nghi viec khoang 77%,
   va hai nguyen nhan hang dau la LICH BAT DINH va ganh nang ghi chep. Bon
   chuc nang duoi day danh thang vao nguyen nhan thu nhat.

   NGUYEN TAC KHI VIET FILE NAY
   - CHI THEM, khong sua va khong xoa bat cu thu gi da co. Chay lai nhieu lan
     van ra cung mot ket qua (idempotent).
   - Tach thuc the khoi quan he; khong dung chuoi ngan cach bang dau phay.
   - Khong xoa du lieu nghiep vu: dong lai bang cot hieu luc, khong DELETE.
   - Tach trang thai hien tai khoi lich su.
   - Rang buoc nao DB lam duoc thi de DB lam; logic nhieu buoc de tang dich vu.
   - Them DENY DELETE cho cac bang moi, vi file 05 chay truoc nen chua biet
     toi cac bang nay.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 06_migration_scheduling.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO


GO

PRINT '=== 06: bat dau ===';
GO

/* ============================================================================
   CN-56. LICH RANH CUA NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Nguoi cham soc tu khai khung gio trong tuan minh nhan duoc ca. Dieu phoi
   vien dang phan cong ma khong biet ai ranh khi nao, nen phan xong bi tu choi
   nhieu, mat thoi gian ca hai ben.

   Vi sao co effective_from / effective_to thay vi sua de len:
   Lich ranh thay doi theo mua, theo hoan canh gia dinh. Neu sua de len thi
   khong con biet thang truoc nguoi do dang ky khung gio nao, ma do chinh la
   thu can de doi chieu khi co tranh chap ve viec bi phan ca ngoai gio.
   ============================================================================ */
IF OBJECT_ID('dbo.caregiver_availability', 'U') IS NULL
BEGIN
    CREATE TABLE caregiver_availability (
        availability_id BIGINT          NOT NULL IDENTITY(1,1),
        caregiver_id    BIGINT          NOT NULL,
        /* 1 = Thu Hai ... 7 = Chu Nhat, theo chuan ISO-8601 giong DayOfWeek cua Java */
        day_of_week     TINYINT         NOT NULL,
        start_time      TIME(0)         NOT NULL,
        end_time        TIME(0)         NOT NULL,
        effective_from  DATE            NOT NULL,
        effective_to    DATE            NULL,       -- NULL = con hieu luc
        note            NVARCHAR(255)   NULL,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_cav_created DEFAULT SYSDATETIME(),
        closed_by       BIGINT          NULL,
        closed_at       DATETIME2(0)    NULL,
        CONSTRAINT pk_caregiver_availability PRIMARY KEY (availability_id),
        CONSTRAINT fk_cav_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_cav_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_cav_closed_by FOREIGN KEY (closed_by) REFERENCES users(user_id),
        CONSTRAINT ck_cav_dow CHECK (day_of_week BETWEEN 1 AND 7),
        CONSTRAINT ck_cav_time CHECK (end_time > start_time),
        CONSTRAINT ck_cav_period CHECK (effective_to IS NULL OR effective_to >= effective_from),
        /* Da dong thi phai biet ai dong va dong luc nao */
        CONSTRAINT ck_cav_closed CHECK (
            (effective_to IS NULL AND closed_by IS NULL AND closed_at IS NULL)
         OR (effective_to IS NOT NULL AND closed_by IS NOT NULL AND closed_at IS NOT NULL))
    );
    PRINT 'Da tao bang caregiver_availability';
END
ELSE
    PRINT 'Bang caregiver_availability da co, bo qua';
GO

/* Truy van thuc te: lay khung gio con hieu luc cua mot nguoi trong mot ngay */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_cav_caregiver_day' AND object_id = OBJECT_ID('dbo.caregiver_availability'))
    CREATE INDEX ix_cav_caregiver_day
        ON caregiver_availability(caregiver_id, day_of_week, effective_from);
GO

/* ============================================================================
   CN-57. XIN NGHI PHEP VA DUYET NGHI
   ----------------------------------------------------------------------------
   Truoc day trang thai nghi phep do quan tri vien doi tay, khong co quy trinh
   xin va duyet nen dieu phoi vien khong biet truoc ai sap nghi.

   Vi sao KHONG dung cot caregivers.status de the hien ky nghi:
   status la TRANG THAI HIEN TAI, con ky nghi la mot KHOANG THOI GIAN trong
   tuong lai. Nhet ca hai vao mot cot thi khong tra loi duoc cau hoi quan
   trong nhat: ngay 20 thang sau nguoi nay co di lam khong.
   ============================================================================ */
IF OBJECT_ID('dbo.leave_requests', 'U') IS NULL
BEGIN
    CREATE TABLE leave_requests (
        leave_id        BIGINT          NOT NULL IDENTITY(1,1),
        caregiver_id    BIGINT          NOT NULL,
        from_date       DATE            NOT NULL,
        to_date         DATE            NOT NULL,
        leave_type      VARCHAR(20)     NOT NULL,
        reason          NVARCHAR(500)   NOT NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_lr_status DEFAULT 'PENDING',
        requested_by    BIGINT          NOT NULL,
        requested_at    DATETIME2(0)    NOT NULL
            CONSTRAINT df_lr_requested DEFAULT SYSDATETIME(),
        decided_by      BIGINT          NULL,
        decided_at      DATETIME2(0)    NULL,
        decision_note   NVARCHAR(500)   NULL,
        CONSTRAINT pk_leave_requests PRIMARY KEY (leave_id),
        CONSTRAINT fk_lr_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_lr_requested_by FOREIGN KEY (requested_by) REFERENCES users(user_id),
        CONSTRAINT fk_lr_decided_by FOREIGN KEY (decided_by) REFERENCES users(user_id),
        CONSTRAINT ck_lr_range CHECK (to_date >= from_date),
        /* ANNUAL nghi phep nam, SICK om, PERSONAL viec rieng, EMERGENCY dot xuat */
        CONSTRAINT ck_lr_type CHECK (leave_type IN ('ANNUAL','SICK','PERSONAL','EMERGENCY')),
        CONSTRAINT ck_lr_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
        /* Da quyet dinh thi phai biet ai quyet va luc nao */
        CONSTRAINT ck_lr_decided CHECK (
            (status IN ('PENDING','CANCELLED'))
         OR (decided_by IS NOT NULL AND decided_at IS NOT NULL)),
        /* Tu choi ma khong noi ly do thi nguoi xin khong biet duong sua */
        CONSTRAINT ck_lr_reject CHECK (status <> 'REJECTED' OR decision_note IS NOT NULL)
    );
    PRINT 'Da tao bang leave_requests';
END
ELSE
    PRINT 'Bang leave_requests da co, bo qua';
GO

/* Truy van thuc te: nguoi nay co dang nghi vao ngay X khong */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_lr_caregiver_range' AND object_id = OBJECT_ID('dbo.leave_requests'))
    CREATE INDEX ix_lr_caregiver_range
        ON leave_requests(caregiver_id, from_date, to_date) INCLUDE (status);
GO

/* Truy van thuc te: hang cho duyet cua dieu phoi vien */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_lr_status' AND object_id = OBJECT_ID('dbo.leave_requests'))
    CREATE INDEX ix_lr_status ON leave_requests(status, from_date);
GO

/* ============================================================================
   CN-59. UU TIEN GIU CUNG MOT NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Nguoi cao tuoi, nhat la nguoi sa sut tri tue, rat kho chiu khi lien tuc doi
   nguoi la vao nha. Bang nay ghi hai loai danh dau:
     PREFERRED  nen uu tien nguoi nay
     BLOCKED    khong duoc phan cong nguoi nay nua

   BLOCKED la quyet dinh anh huong truc tiep toi viec lam cua nguoi lao dong,
   nen BAT BUOC co ly do, phai biet ai dat, va go ra cung phai co ly do. Day
   la chuyen cong ty co the bi kien neu khong luu duoc bang chung.

   Khong xoa ban ghi khi go danh dau: chuyen sang het hieu luc de giu lich su.
   ============================================================================ */
IF OBJECT_ID('dbo.patient_caregiver_preference', 'U') IS NULL
BEGIN
    CREATE TABLE patient_caregiver_preference (
        preference_id   BIGINT          NOT NULL IDENTITY(1,1),
        patient_id      BIGINT          NOT NULL,
        caregiver_id    BIGINT          NOT NULL,
        kind            VARCHAR(20)     NOT NULL,
        reason          NVARCHAR(500)   NOT NULL,
        is_active       BIT             NOT NULL
            CONSTRAINT df_pcp_active DEFAULT 1,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_pcp_created DEFAULT SYSDATETIME(),
        revoked_by      BIGINT          NULL,
        revoked_at      DATETIME2(0)    NULL,
        revoke_reason   NVARCHAR(500)   NULL,
        CONSTRAINT pk_patient_caregiver_preference PRIMARY KEY (preference_id),
        CONSTRAINT fk_pcp_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_pcp_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_pcp_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_pcp_revoked_by FOREIGN KEY (revoked_by) REFERENCES users(user_id),
        CONSTRAINT ck_pcp_kind CHECK (kind IN ('PREFERRED','BLOCKED')),
        /* Da go thi phai biet ai go, luc nao va vi sao */
        CONSTRAINT ck_pcp_revoked CHECK (
            (is_active = 1 AND revoked_by IS NULL AND revoked_at IS NULL
                           AND revoke_reason IS NULL)
         OR (is_active = 0 AND revoked_by IS NOT NULL AND revoked_at IS NOT NULL
                           AND revoke_reason IS NOT NULL))
    );
    PRINT 'Da tao bang patient_caregiver_preference';
END
ELSE
    PRINT 'Bang patient_caregiver_preference da co, bo qua';
GO

/* Mot cap nguoi benh - nguoi cham soc chi duoc mot danh dau DANG HIEU LUC.
   Dung chi muc loc thay vi UNIQUE thuong, vi cac ban ghi da het hieu luc
   van phai giu lai va chung se trung khoa neu dung UNIQUE thuong.
   Rang buoc nay la CHOT CHAN o tang DB cho truong hop hai nguoi bam cung luc. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_pcp_active' AND object_id = OBJECT_ID('dbo.patient_caregiver_preference'))
    CREATE UNIQUE INDEX uq_pcp_active
        ON patient_caregiver_preference(patient_id, caregiver_id)
        WHERE is_active = 1;
GO

/* ============================================================================
   CN-58. CHO CA TRONG
   ----------------------------------------------------------------------------
   Dieu phoi vien dang phai goi dien tung nguoi de lap ca gap. Bang nay cho
   nguoi cham soc du dieu kien tu dang ky xin nhan ca chua co ai lam, dieu
   phoi vien duyet.

   Ban dang ky KHONG phai la phan cong. Phai qua buoc duyet, vi nguoi duyet
   con phai can nhac nhung thu ma may khong biet.
   ============================================================================ */
IF OBJECT_ID('dbo.shift_claims', 'U') IS NULL
BEGIN
    CREATE TABLE shift_claims (
        claim_id        BIGINT          NOT NULL IDENTITY(1,1),
        shift_id        BIGINT          NOT NULL,
        caregiver_id    BIGINT          NOT NULL,
        note            NVARCHAR(255)   NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_sc_status DEFAULT 'PENDING',
        claimed_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_sc_claimed DEFAULT SYSDATETIME(),
        decided_by      BIGINT          NULL,
        decided_at      DATETIME2(0)    NULL,
        decision_note   NVARCHAR(500)   NULL,
        CONSTRAINT pk_shift_claims PRIMARY KEY (claim_id),
        CONSTRAINT fk_sc_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_sc_caregiver FOREIGN KEY (caregiver_id)
            REFERENCES caregivers(caregiver_id),
        CONSTRAINT fk_sc_decided_by FOREIGN KEY (decided_by) REFERENCES users(user_id),
        /* WITHDRAWN = nguoi xin tu rut. LOST = ca da giao cho nguoi khac. */
        CONSTRAINT ck_sc_status CHECK (
            status IN ('PENDING','APPROVED','REJECTED','WITHDRAWN','LOST')),
        CONSTRAINT ck_sc_decided CHECK (
            (status IN ('PENDING','WITHDRAWN'))
         OR (decided_at IS NOT NULL))
    );
    PRINT 'Da tao bang shift_claims';
END
ELSE
    PRINT 'Bang shift_claims da co, bo qua';
GO

/* Moi nguoi chi duoc mot ban dang ky DANG CHO cho cung mot ca. Khong co rang
   buoc nay thi bam hai lan se tao hai ban dang ky, va hang cho cua dieu phoi
   vien day len nhung ban trung nhau. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_sc_pending' AND object_id = OBJECT_ID('dbo.shift_claims'))
    CREATE UNIQUE INDEX uq_sc_pending
        ON shift_claims(shift_id, caregiver_id)
        WHERE status = 'PENDING';
GO

/* Truy van thuc te: hang cho duyet theo ca */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sc_status' AND object_id = OBJECT_ID('dbo.shift_claims'))
    CREATE INDEX ix_sc_status ON shift_claims(status, claimed_at);
GO

/* ============================================================================
   PHAN QUYEN CHO TAI KHOAN UNG DUNG
   ----------------------------------------------------------------------------
   File 05 da GRANT SELECT, INSERT, UPDATE tren SCHEMA::dbo nen bang moi tu
   dong duoc thua ke quyen doc ghi. Nhung phan DENY DELETE trong file 05 duyet
   qua danh sach bang TAI THOI DIEM DO, nen cac bang tao sau van con xoa duoc.
   Phai chan lai, neu khong nguyen tac khong xoa du lieu nghiep vu bi thung
   dung o cho vua mo them.
   ============================================================================ */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    DECLARE @newTables TABLE (name SYSNAME PRIMARY KEY);
    INSERT INTO @newTables VALUES
        ('caregiver_availability'), ('leave_requests'),
        ('patient_caregiver_preference'), ('shift_claims');

    SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                       + N' TO homecare_app;' + CHAR(10)
      FROM sys.tables t
      JOIN @newTables n ON n.name = t.name
     WHERE t.schema_id = SCHEMA_ID('dbo');

    IF LEN(@sql) > 0
    BEGIN
        EXEC sp_executesql @sql;
        PRINT 'Da chan xoa tren 4 bang moi';
    END
END
ELSE
    PRINT 'Chua co tai khoan homecare_app, bo qua phan quyen';
GO

/* ============================================================================
   HAM: NGUOI CHAM SOC CO DANG NGHI PHEP DA DUYET VAO NGAY DO KHONG
   ----------------------------------------------------------------------------
   Dat o DB thay vi lap lai trong nhieu cau lenh Java, de chi co MOT dinh
   nghia duy nhat ve viec dang nghi.
   ============================================================================ */
IF OBJECT_ID('dbo.fn_caregiver_on_leave', 'FN') IS NOT NULL
    DROP FUNCTION dbo.fn_caregiver_on_leave;
GO
CREATE FUNCTION dbo.fn_caregiver_on_leave
(
    @caregiver_id BIGINT,
    @day          DATE
)
RETURNS BIT
AS
BEGIN
    DECLARE @r BIT = 0;
    IF EXISTS (SELECT 1 FROM leave_requests
                WHERE caregiver_id = @caregiver_id
                  AND status = 'APPROVED'
                  AND @day BETWEEN from_date AND to_date)
        SET @r = 1;
    RETURN @r;
END;
GO
PRINT 'Da tao ham fn_caregiver_on_leave';
GO

/* ============================================================================
   VIEW: CA CON TRONG DANG MO CHO NGUOI CHAM SOC DANG KY
   ----------------------------------------------------------------------------
   Chi liet ke ca chua co ai nhan va chua toi gio bat dau. Viec loc theo ky
   nang, trung gio va danh dau BLOCKED lam o tang dich vu, vi con phai giai
   thich duoc ly do cho tung nguoi.
   ============================================================================ */
IF OBJECT_ID('dbo.v_open_shifts', 'V') IS NOT NULL
    DROP VIEW dbo.v_open_shifts;
GO
CREATE VIEW dbo.v_open_shifts
AS
SELECT
    s.shift_id,
    s.patient_id,
    p.full_name         AS patient_name,
    p.address_line      AS patient_address,
    s.start_datetime,
    s.end_datetime,
    s.note,
    st.service_type_id,
    st.service_name,
    cp.care_plan_id,
    (SELECT COUNT(*) FROM shift_claims sc
      WHERE sc.shift_id = s.shift_id AND sc.status = 'PENDING') AS pending_claims
FROM shifts s
JOIN patients p       ON p.patient_id = s.patient_id
JOIN care_plans cp    ON cp.care_plan_id = s.care_plan_id
JOIN service_requests sr ON sr.request_id = cp.request_id
JOIN service_types st ON st.service_type_id = sr.service_type_id
WHERE s.status = 'CREATED'
  AND s.start_datetime > SYSDATETIME()
  AND p.status = 'ACTIVE';
GO
PRINT 'Da tao view v_open_shifts';
GO

PRINT '=== 06: hoan tat ===';
GO
GO

/* ============================================================================
   07_migration_payroll_meds.sql
   Bang cong, hoa don, thuoc
============================================================================ */
GO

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
GO

/* ============================================================================
   08_migration_templates_reminders_feedback.sql
   Mau ghi chu, nhac viec, danh gia
============================================================================ */
GO

/* ============================================================================
   08_migration_templates_reminders_feedback.sql
   Bo sung: CN-61 mau ghi chu nhanh, CN-65 nhac viec tu dong,
            CN-66 nguoi nha danh gia chat luong ca.

   CAN CU NGHIEP VU
   - NHAC VIEC: nghien cuu ve met moi vi canh bao cho thay nhan vien y te bo qua
     tu 49% den 96% canh bao khi bi nhac qua nhieu, va so loi tang len chu khong
     giam. Vi vay bang nhat ky nhac viec khong phai de thong ke — no la CO CHE
     CHAN GUI TRUNG va chan gui qua nhieu. Thieu no thi chuc nang nay lam hai
     nhieu hon lam loi.
   - DANH GIA: phan hoi luon lech ve phia nguoi khong hai long, vi ho co dong co
     len tieng manh hon. Mot danh gia don le KHONG du de ket luan ve mot nguoi
     cham soc. Vi vay danh gia gan voi TUNG CA cu the chu khong gan voi con
     nguoi, va diem thap sinh viec cho dieu phoi vien xem xet chu khong tu dong
     thanh hinh phat.

   NGUYEN TAC KHI VIET FILE NAY
   - CHI THEM, khong sua va khong xoa bat cu thu gi da co. Chay lai nhieu lan
     van ra cung mot ket qua.
   - Khong xoa du lieu nghiep vu: dong lai bang cot hieu luc.
   - Them DENY DELETE cho cac bang moi.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 08_migration_templates_reminders_feedback.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO


GO

PRINT '=== 08: bat dau ===';
GO

/* ============================================================================
   CN-61. MAU GHI CHU NHANH
   ----------------------------------------------------------------------------
   Phan lon ghi chu cuoi ca lap lai vai tinh huong quen thuoc. Cho chon mau roi
   sua lai nhanh hon go tu dau rat nhieu, va do chinh la thu giam duoc thoi gian
   ghi chep ngoai gio — nguyen nhan kiet suc duoc nhac toi nhieu nhat trong nganh.

   Mau CHI DIEN SAN. Rui ro di kem: nguoi dung bam chon mau roi luu nguyen xi,
   ca nay qua ca khac, va toan bo ho so cham soc mat gia tri. He thong khong
   CHAN viec do — ghi chu ngan van co the la ghi chu dung — nhung co bao cao
   cho dieu phoi vien thay ai dang lam vay.
   ============================================================================ */
IF OBJECT_ID('dbo.note_templates', 'U') IS NULL
BEGIN
    CREATE TABLE note_templates (
        template_id     BIGINT          NOT NULL IDENTITY(1,1),
        /* NULL = dung duoc cho moi loai dich vu */
        service_type_id INT             NULL,
        title           NVARCHAR(150)   NOT NULL,
        body            NVARCHAR(1000)  NOT NULL,
        is_active       BIT             NOT NULL
            CONSTRAINT df_nt_active DEFAULT 1,
        created_by      BIGINT          NOT NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_nt_created DEFAULT SYSDATETIME(),
        retired_by      BIGINT          NULL,
        retired_at      DATETIME2(0)    NULL,
        retire_reason   NVARCHAR(500)   NULL,
        CONSTRAINT pk_note_templates PRIMARY KEY (template_id),
        CONSTRAINT fk_nt_service FOREIGN KEY (service_type_id)
            REFERENCES service_types(service_type_id),
        CONSTRAINT fk_nt_created_by FOREIGN KEY (created_by) REFERENCES users(user_id),
        CONSTRAINT fk_nt_retired_by FOREIGN KEY (retired_by) REFERENCES users(user_id),
        /* Ngung dung mau thi phai biet ai ngung, luc nao va vi sao */
        CONSTRAINT ck_nt_retired CHECK (
            (is_active = 1 AND retired_by IS NULL AND retired_at IS NULL
                           AND retire_reason IS NULL)
         OR (is_active = 0 AND retired_by IS NOT NULL AND retired_at IS NOT NULL
                           AND retire_reason IS NOT NULL))
    );
    PRINT 'Da tao bang note_templates';
END
ELSE
    PRINT 'Bang note_templates da co, bo qua';
GO

/* Hai mau dang dung cung ten cho cung mot dich vu thi nguoi chon khong biet
   lay cai nao. SQL Server coi cac gia tri NULL la bang nhau trong chi muc duy
   nhat, nen rang buoc nay bao ve ca truong hop mau dung chung moi dich vu. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'uq_nt_title_active' AND object_id = OBJECT_ID('dbo.note_templates'))
    CREATE UNIQUE INDEX uq_nt_title_active
        ON note_templates(service_type_id, title) WHERE is_active = 1;
GO

/* ============================================================================
   CN-65. NHAT KY NHAC VIEC
   ----------------------------------------------------------------------------
   Bang nay TON TAI DE CHAN, khong phai de thong ke.

   Khoa duy nhat tren dedupe_key la co che chan gui trung. Khong co no thi moi
   lan chay quet lai se gui lai toan bo nhac viec cu, nguoi dung tat thong bao,
   va khi co viec gap that thi cung khong toi duoc — dung kieu hong ma nghien
   cuu ve met moi vi canh bao mo ta.

   Cot severity de tang dich vu biet nhac nao duoc phep gui ngoai gio lam viec
   va nhac nao phai doi.
   ============================================================================ */
IF OBJECT_ID('dbo.reminder_log', 'U') IS NULL
BEGIN
    CREATE TABLE reminder_log (
        reminder_id     BIGINT          NOT NULL IDENTITY(1,1),
        reminder_type   VARCHAR(30)     NOT NULL,
        target_user_id  BIGINT          NOT NULL,
        /* Chuoi dinh danh duy nhat cua MOT lan nhac cu the: loai + doi tuong +
           moc thoi gian. Vi du SHIFT_UNCONFIRMED:412 hoac CERT_EXPIRY:88:2026-09. */
        dedupe_key      VARCHAR(200)    NOT NULL,
        severity        VARCHAR(20)     NOT NULL,
        ref_entity_type VARCHAR(30)     NULL,
        ref_entity_id   BIGINT          NULL,
        sent_at         DATETIME2(0)    NOT NULL
            CONSTRAINT df_rl_sent DEFAULT SYSDATETIME(),
        CONSTRAINT pk_reminder_log PRIMARY KEY (reminder_id),
        CONSTRAINT fk_rl_user FOREIGN KEY (target_user_id) REFERENCES users(user_id),
        CONSTRAINT uq_rl_dedupe UNIQUE (dedupe_key),
        CONSTRAINT ck_rl_severity CHECK (severity IN ('URGENT','NORMAL','LOW')),
        CONSTRAINT ck_rl_type CHECK (reminder_type IN
            ('SHIFT_UNCONFIRMED','SHIFT_UPCOMING','CERT_EXPIRY','ASSESSMENT_DUE'))
    );
    PRINT 'Da tao bang reminder_log';
END
ELSE
    PRINT 'Bang reminder_log da co, bo qua';
GO

/* Truy van thuc te: hom nay da nhac nguoi nay bao nhieu lan roi */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_rl_user_time' AND object_id = OBJECT_ID('dbo.reminder_log'))
    CREATE INDEX ix_rl_user_time ON reminder_log(target_user_id, sent_at DESC);
GO

/* ============================================================================
   CN-66. NGUOI NHA DANH GIA CHAT LUONG CA
   ----------------------------------------------------------------------------
   Danh gia gan voi MOT CA cu the chu khong gan voi con nguoi. Ly do: mot ca la
   su kien co that, co ngay gio va noi dung kiem chung duoc; con "nguoi nay lam
   khong tot" thi khong doi chieu duoc voi bat cu thu gi.

   Rang buoc diem thap phai kem nhan xet dat ngay o tang co so du lieu: mot diem
   1 sao khong loi giai thich thi dieu phoi vien khong biet phai xu ly cai gi.
   ============================================================================ */
IF OBJECT_ID('dbo.shift_feedback', 'U') IS NULL
BEGIN
    CREATE TABLE shift_feedback (
        feedback_id     BIGINT          NOT NULL IDENTITY(1,1),
        shift_id        BIGINT          NOT NULL,
        rated_by        BIGINT          NOT NULL,   -- tai khoan nguoi nha
        rating          TINYINT         NOT NULL,
        comment         NVARCHAR(1000)  NULL,
        status          VARCHAR(20)     NOT NULL
            CONSTRAINT df_sf_status DEFAULT 'NEW',
        handled_by      BIGINT          NULL,
        handled_at      DATETIME2(0)    NULL,
        handling_note   NVARCHAR(1000)  NULL,
        created_at      DATETIME2(0)    NOT NULL
            CONSTRAINT df_sf_created DEFAULT SYSDATETIME(),
        updated_at      DATETIME2(0)    NULL,
        CONSTRAINT pk_shift_feedback PRIMARY KEY (feedback_id),
        CONSTRAINT fk_sf_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_sf_rated_by FOREIGN KEY (rated_by) REFERENCES users(user_id),
        CONSTRAINT fk_sf_handled_by FOREIGN KEY (handled_by) REFERENCES users(user_id),
        /* Moi nguoi nha chi danh gia MOT lan cho MOT ca */
        CONSTRAINT uq_sf_shift_user UNIQUE (shift_id, rated_by),
        CONSTRAINT ck_sf_rating CHECK (rating BETWEEN 1 AND 5),
        CONSTRAINT ck_sf_status CHECK (status IN ('NEW','ACKNOWLEDGED','RESOLVED')),
        /* Diem thap ma khong noi vi sao thi khong xu ly duoc */
        CONSTRAINT ck_sf_low_needs_comment CHECK (rating >= 4 OR comment IS NOT NULL),
        /* Da xu ly thi phai biet ai xu ly va luc nao */
        CONSTRAINT ck_sf_handled CHECK (
            (status = 'NEW' AND handled_by IS NULL AND handled_at IS NULL)
         OR (status <> 'NEW' AND handled_by IS NOT NULL AND handled_at IS NOT NULL))
    );
    PRINT 'Da tao bang shift_feedback';
END
ELSE
    PRINT 'Bang shift_feedback da co, bo qua';
GO

/* Truy van thuc te: hang cho xu ly cua dieu phoi vien */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'ix_sf_status' AND object_id = OBJECT_ID('dbo.shift_feedback'))
    CREATE INDEX ix_sf_status ON shift_feedback(status, created_at DESC);
GO

/* ============================================================================
   PHAN QUYEN CHO TAI KHOAN UNG DUNG
   ============================================================================ */
IF EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'homecare_app')
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    DECLARE @newTables TABLE (name SYSNAME PRIMARY KEY);
    INSERT INTO @newTables VALUES
        ('note_templates'), ('reminder_log'), ('shift_feedback');

    SELECT @sql = @sql + N'DENY DELETE ON dbo.' + QUOTENAME(t.name)
                       + N' TO homecare_app;' + CHAR(10)
      FROM sys.tables t
      JOIN @newTables n ON n.name = t.name
     WHERE t.schema_id = SCHEMA_ID('dbo');

    IF LEN(@sql) > 0
    BEGIN
        EXEC sp_executesql @sql;
        PRINT 'Da chan xoa tren 3 bang moi';
    END
END
ELSE
    PRINT 'Chua co tai khoan homecare_app, bo qua phan quyen';
GO

/* ============================================================================
   VIEW: DIEM TRUNG BINH CUA NGUOI CHAM SOC
   ----------------------------------------------------------------------------
   Co cot so luot danh gia di kem, va tang dich vu CHI hien diem trung binh khi
   du so luot toi thieu. Phan hoi lech ve phia nguoi khong hai long, nen mot
   hai luot danh gia khong noi len dieu gi ve mot nguoi — cong bo som la huy
   hoai ho so cua ai do bang mot con so khong co y nghia thong ke.
   ============================================================================ */
IF OBJECT_ID('dbo.v_caregiver_rating', 'V') IS NOT NULL
    DROP VIEW dbo.v_caregiver_rating;
GO
CREATE VIEW dbo.v_caregiver_rating
AS
SELECT
    a.caregiver_id,
    COUNT(*)                AS rating_count,
    AVG(CAST(f.rating AS DECIMAL(4,2))) AS avg_rating,
    SUM(CASE WHEN f.rating <= 2 THEN 1 ELSE 0 END) AS low_count
FROM shift_feedback f
JOIN shifts s            ON s.shift_id = f.shift_id
JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1
GROUP BY a.caregiver_id;
GO
PRINT 'Da tao view v_caregiver_rating';
GO

PRINT '=== 08: hoan tat ===';
GO
GO

/* ============================================================================
   09_migration_analytics.sql
   Thong ke va du bao
============================================================================ */
GO

/* ============================================================================
   09_migration_analytics.sql
   Bo sung nen tang cho: CN-69 canh bao xu huong chi so, CN-70 uoc luong nguy co
   te nga, CN-71 goi y phan cong, CN-72 du bao nhu cau nhan su,
   CN-73 nguoi nha theo doi ca dang dien ra.

   VI SAO FILE NAY RAT NGAN
   Nam chuc nang tren deu la SUY RA tu du lieu da co, khong phai du lieu moi.
   Nguyen tac cua du an la khong luu du lieu tinh duoc, nen tat ca tinh luc doc
   chu khong luu vao bang. Neu luu, moi lan doi cach tinh la toan bo so cu lech
   voi so moi ma khong ai biet.

   Viec duy nhat can lam o tang co so du lieu: cho phep them mot loai nhac viec.
   Canh bao xu huong chi so dung lai HET co che chong met moi vi canh bao da
   dung o CN-65 — chong gui trung, han muc moi ngay, khoang yen tinh. Viet rieng
   mot co che khac cho canh bao suc khoe la vua thua vua de lech nhau.

   AN TOAN
   Doi rang buoc CHECK la thao tac tren bang DA CO. Chi NOI RONG danh sach gia
   tri cho phep, khong dong tac nao cham vao du lieu. Van kiem tra so dong
   truoc va sau de chac chan.

   Chay: sqlcmd -S localhost\SQLEXPRESS -E -b -i 09_migration_analytics.sql
   ============================================================================ */

SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO


GO

PRINT '=== 09: bat dau ===';
GO

DECLARE @before INT = (SELECT COUNT(*) FROM reminder_log);
PRINT 'So ban ghi nhac viec truoc khi doi: ' + CAST(@before AS VARCHAR(20));
GO

/* ----------------------------------------------------------------------------
   Noi rong danh sach loai nhac viec de nhan them canh bao xu huong chi so.
   Chi chay khi rang buoc hien tai CHUA cho phep gia tri moi.
   ---------------------------------------------------------------------------- */
IF EXISTS (SELECT 1 FROM sys.check_constraints
            WHERE name = 'ck_rl_type'
              AND definition NOT LIKE '%VITAL_TREND%')
BEGIN
    ALTER TABLE reminder_log DROP CONSTRAINT ck_rl_type;

    ALTER TABLE reminder_log ADD CONSTRAINT ck_rl_type CHECK (reminder_type IN
        ('SHIFT_UNCONFIRMED','SHIFT_UPCOMING','CERT_EXPIRY','ASSESSMENT_DUE',
         'VITAL_TREND'));

    PRINT 'Da noi rong loai nhac viec: them VITAL_TREND';
END
ELSE
    PRINT 'Loai nhac viec da cho phep VITAL_TREND, bo qua';
GO

DECLARE @after INT = (SELECT COUNT(*) FROM reminder_log);
PRINT 'So ban ghi nhac viec sau khi doi: ' + CAST(@after AS VARCHAR(20));
GO

/* ============================================================================
   VIEW: CHI SO SINH TON THEO THU TU THOI GIAN
   ----------------------------------------------------------------------------
   Gom san phan doc cua CN-69. Chi lay ban ghi CO do chi so — ca khong do gi
   thi khong noi len dieu gi ve xu huong, va de lan vao se lam duong xu huong
   dut quang mot cach vo nghia.
   ============================================================================ */
IF OBJECT_ID('dbo.v_patient_vitals', 'V') IS NOT NULL
    DROP VIEW dbo.v_patient_vitals;
GO
CREATE VIEW dbo.v_patient_vitals
AS
SELECT
    r.patient_id,
    r.care_record_id,
    r.recorded_at,
    r.systolic_bp,
    r.diastolic_bp,
    r.pulse,
    r.temperature_c,
    r.condition_code
FROM care_records r
WHERE r.systolic_bp IS NOT NULL
   OR r.pulse IS NOT NULL
   OR r.temperature_c IS NOT NULL;
GO
PRINT 'Da tao view v_patient_vitals';
GO

/* ============================================================================
   VIEW: NHU CAU CA THEO TUAN
   ----------------------------------------------------------------------------
   Nen cho CN-72. Dem so ca va so gio theo tung tuan, tach rieng phan DA CO
   nguoi va phan CHUA CO nguoi — do moi la con so noi len thieu hut nhan su.
   ============================================================================ */
IF OBJECT_ID('dbo.v_weekly_demand', 'V') IS NOT NULL
    DROP VIEW dbo.v_weekly_demand;
GO
CREATE VIEW dbo.v_weekly_demand
AS
SELECT
    /* Thu Hai cua tuan chua ngay bat dau ca. Dung phep chia lay du tu
       01/01/1900 (mot thu Hai) de khong phu thuoc cai dat DATEFIRST. */
    DATEADD(DAY,
        -(DATEDIFF(DAY, '1900-01-01', CAST(s.start_datetime AS DATE)) % 7),
        CAST(s.start_datetime AS DATE))          AS week_start,
    COUNT(*)                                     AS total_shifts,
    SUM(CASE WHEN s.status = 'CREATED' THEN 1 ELSE 0 END) AS unassigned_shifts,
    SUM(DATEDIFF(MINUTE, s.start_datetime, s.end_datetime)) / 60.0 AS total_hours,
    SUM(CASE WHEN s.status = 'CREATED'
             THEN DATEDIFF(MINUTE, s.start_datetime, s.end_datetime)
             ELSE 0 END) / 60.0                  AS unassigned_hours
FROM shifts s
WHERE s.status <> 'CANCELLED'
GROUP BY DATEADD(DAY,
        -(DATEDIFF(DAY, '1900-01-01', CAST(s.start_datetime AS DATE)) % 7),
        CAST(s.start_datetime AS DATE));
GO
PRINT 'Da tao view v_weekly_demand';
GO

PRINT '=== 09: hoan tat ===';
GO
GO

/* ============================================================================
   10_migration_server_clock.sql
   Dong ho may chu
============================================================================ */
GO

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
GO

/* ============================================================================
   11_migration_visit_location.sql
   Xac thuc vi tri khi diem danh
============================================================================ */
GO

/* =========================================================================
   Migration 11 — CN-55: XAC THUC VI TRI KHI BAT DAU VA KET THUC CA

   Can cu nghiep vu:
     Chuan xac thuc chuyen tham (Electronic Visit Verification) doi ghi lai
     SAU thong tin cho moi lan cham soc: loai dich vu, nguoi duoc cham soc,
     ngay, VI TRI noi cung cap dich vu, nguoi cung cap, gio bat dau va gio
     ket thuc. He thong da co nam thong tin dau; tep nay bo sung thong tin
     con thieu la vi tri.

   Ba quyet dinh thiet ke quan trong, deu di nguoc truc giac "cu chan cho
   chac":

   1. CHI ghi vi tri o hai thoi diem BAT DAU va KET THUC ca, khong theo doi
      lien tuc. Chuan EVV cung noi ro khong duoc dung de theo doi nguoi lao
      dong giua cac ca. Dieu nay giu dung nguyen tac da dat ra o CN-73: gia
      dinh khong nhin thay vi tri nguoi cham soc.

   2. KHONG CHAN khi vi tri sai hoac khong lay duoc. GPS hong trong nha, o
      khu nha cao tang, o vung song yeu, va tren may cu. Chan cham cong vi
      GPS hong la chan luon viec cham soc — nguoi benh la ben chiu thiet.
      Thay vao do: ghi lai duoc gi ghi nay, danh dau trang thai, BAT BUOC
      neu ly do, va bao dieu phoi vien de co nguoi xem.

   3. Ghi lai ca DO CHINH XAC ma thiet bi bao. Mot toa do kem sai so 500m
      thi khong xac thuc duoc gi. Ghi lai de nguoi doc biet con so dang
      xem dang tin toi dau, thay vi tuong la da xac thuc.

   An toan du lieu:
     - Chi THEM cot moi, tat ca deu NULL duoc. Khong sua, khong xoa cot cu.
     - Khong dong toi mot dong du lieu nao dang co.
     - Moi buoc deu co IF NOT EXISTS nen chay lai nhieu lan cho cung ket qua.
     - Quyen da cap o pham vi SCHEMA nen cot moi tu dong duoc phu.
   ========================================================================= */

/* Chon dung co so du lieu truoc khi chay.
   Chin tep truoc deu co dong nay, ba tep cuoi thi khong — chay theo
   dung huong dan "chay lan luot 12 tep" thi ba tep nay roi vao co so
   du lieu dang duoc chon san, thuong la master, va bao loi khong tim
   thay bang. */

GO

SET NOCOUNT ON;
GO

PRINT '--- Migration 11: xac thuc vi tri chuyen tham (CN-55) ---';
GO

DECLARE @p_before INT, @e_before INT;
SELECT @p_before = COUNT(*) FROM patients;
SELECT @e_before = COUNT(*) FROM shift_executions;
PRINT 'TRUOC: patients = ' + CAST(@p_before AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@e_before AS VARCHAR(20));
GO

/* -------------------------------------------------------------------------
   1. Toa do nha nguoi benh

   DECIMAL(9,6) du cho do chinh xac khoang 0,1 met — thua cho muc dich nay.
   De NULL vi rat nhieu ho so se khong bao gio co toa do, va do la binh
   thuong: khong co toa do thi khong xac thuc duoc, chu khong phai la loi.
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.patients') AND name = 'latitude')
BEGIN
    ALTER TABLE patients ADD latitude DECIMAL(9,6) NULL;
    PRINT 'Da them patients.latitude';
END
ELSE PRINT 'Bo qua: patients.latitude da co';
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.patients') AND name = 'longitude')
BEGIN
    ALTER TABLE patients ADD longitude DECIMAL(9,6) NULL;
    PRINT 'Da them patients.longitude';
END
ELSE PRINT 'Bo qua: patients.longitude da co';
GO

/* Toa do phai nam trong khoang hop le cua Trai Dat, va phai co du ca hai
   thanh phan. Mot nua toa do thi vo nghia va se lam sai moi phep tinh
   khoang cach ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_patients_geo')
BEGIN
    ALTER TABLE patients ADD CONSTRAINT ck_patients_geo CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180)
    );
    PRINT 'Da them rang buoc ck_patients_geo';
END
ELSE PRINT 'Bo qua: ck_patients_geo da co';
GO

/* -------------------------------------------------------------------------
   2. Vi tri ghi nhan luc bat dau va luc ket thuc ca
   ------------------------------------------------------------------------- */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.shift_executions') AND name = 'check_in_lat')
BEGIN
    ALTER TABLE shift_executions ADD
        check_in_lat        DECIMAL(9,6)  NULL,
        check_in_lng        DECIMAL(9,6)  NULL,
        check_in_accuracy_m INT           NULL,   -- ban kinh sai so thiet bi bao
        check_in_distance_m INT           NULL,   -- cach nha nguoi benh bao xa
        check_in_loc_status VARCHAR(20)   NULL,
        check_out_lat        DECIMAL(9,6) NULL,
        check_out_lng        DECIMAL(9,6) NULL,
        check_out_accuracy_m INT          NULL,
        check_out_distance_m INT          NULL,
        check_out_loc_status VARCHAR(20)  NULL,
        location_note        NVARCHAR(500) NULL;  -- ly do khi vi tri khong khop
    PRINT 'Da them 11 cot vi tri vao shift_executions';
END
ELSE PRINT 'Bo qua: cot vi tri da co trong shift_executions';
GO

/* Trang thai xac thuc vi tri. De NULL cho toan bo du lieu cu — nhung ca da
   lam truoc khi co chuc nang nay khong the co vi tri, va gan cho chung mot
   trang thai gia se lam sai moi bao cao doi soat ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_loc_status')
BEGIN
    ALTER TABLE shift_executions ADD CONSTRAINT ck_se_loc_status CHECK (
        (check_in_loc_status IS NULL OR check_in_loc_status IN
            ('VERIFIED','OUT_OF_RANGE','LOW_ACCURACY','NO_LOCATION','NO_PATIENT_COORDS','MOCKED'))
        AND
        (check_out_loc_status IS NULL OR check_out_loc_status IN
            ('VERIFIED','OUT_OF_RANGE','LOW_ACCURACY','NO_LOCATION','NO_PATIENT_COORDS','MOCKED'))
    );
    PRINT 'Da them rang buoc ck_se_loc_status';
END
ELSE PRINT 'Bo qua: ck_se_loc_status da co';
GO

/* Toa do ghi nhan cung phai hop le neu co. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_geo_range')
BEGIN
    ALTER TABLE shift_executions ADD CONSTRAINT ck_se_geo_range CHECK (
        (check_in_lat  IS NULL OR check_in_lat  BETWEEN -90 AND 90)
        AND (check_in_lng  IS NULL OR check_in_lng  BETWEEN -180 AND 180)
        AND (check_out_lat IS NULL OR check_out_lat BETWEEN -90 AND 90)
        AND (check_out_lng IS NULL OR check_out_lng BETWEEN -180 AND 180)
        AND (check_in_accuracy_m  IS NULL OR check_in_accuracy_m  >= 0)
        AND (check_out_accuracy_m IS NULL OR check_out_accuracy_m >= 0)
        AND (check_in_distance_m  IS NULL OR check_in_distance_m  >= 0)
        AND (check_out_distance_m IS NULL OR check_out_distance_m >= 0)
    );
    PRINT 'Da them rang buoc ck_se_geo_range';
END
ELSE PRINT 'Bo qua: ck_se_geo_range da co';
GO

/* Vi tri khong khop thi BAT BUOC co ly do. Cung mot nguyen tac voi lieu
   thuoc khong cho dung: mot khoang trong khong loi giai thich la thu khong
   the doi chieu duoc ve sau.
   Chi ap dung cho ban ghi MOI — du lieu cu co ca hai cot deu NULL nen menh
   de dau tien luon dung, khong dong nao bi vi pham. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_loc_needs_note')
BEGIN
    ALTER TABLE shift_executions WITH NOCHECK ADD CONSTRAINT ck_se_loc_needs_note CHECK (
        (check_in_loc_status IS NULL OR check_in_loc_status = 'VERIFIED'
            OR location_note IS NOT NULL)
    );
    PRINT 'Da them rang buoc ck_se_loc_needs_note';
END
ELSE PRINT 'Bo qua: ck_se_loc_needs_note da co';
GO

/* -------------------------------------------------------------------------
   3. View doi soat: nhung ca co vi tri dang ngo
   Khong luu ket qua, tinh luc doc — dung nguyen tac khong luu du lieu tinh duoc.
   ------------------------------------------------------------------------- */
IF OBJECT_ID('dbo.v_visit_location_review', 'V') IS NOT NULL
    DROP VIEW dbo.v_visit_location_review;
GO
CREATE VIEW v_visit_location_review AS
SELECT
    e.execution_id,
    e.shift_id,
    s.patient_id,
    p.full_name           AS patient_name,
    a.caregiver_id,
    e.check_in_at,
    e.check_out_at,
    e.check_in_loc_status,
    e.check_in_distance_m,
    e.check_in_accuracy_m,
    e.check_out_loc_status,
    e.check_out_distance_m,
    e.location_note
FROM shift_executions e
JOIN shifts s              ON s.shift_id = e.shift_id
JOIN patients p            ON p.patient_id = s.patient_id
JOIN shift_assignments a   ON a.assignment_id = e.assignment_id
WHERE e.check_in_loc_status IS NOT NULL
  AND e.check_in_loc_status <> 'VERIFIED';
GO

DECLARE @p_after INT, @e_after INT;
SELECT @p_after = COUNT(*) FROM patients;
SELECT @e_after = COUNT(*) FROM shift_executions;
PRINT 'SAU:   patients = ' + CAST(@p_after AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@e_after AS VARCHAR(20));
PRINT 'So dong phai KHONG doi — tep nay chi them cot.';
GO

PRINT '--- Migration 11 hoan tat ---';
GO
GO

/* ============================================================================
   12_migration_capture_provenance.sql
   Nguon goc so lieu do
============================================================================ */
GO

/* =========================================================================
   Migration 12 — NGUON GOC VA DO TIN CAY CUA DU LIEU THU THAP
   CN-60 ghi chu bang giong noi · CN-62 lam viec khi mat mang · CN-68 thiet bi do

   Ba chuc nang nay khac nhau ve ky thuat nhung CUNG MOT VAN DE nghiep vu:
   du lieu di vao he thong khong con chac chan do con nguoi go truc tiep khi
   dang online nua. Mot cau ghi chu co the do may nghe nham; mot moc gio co the
   lay tu dong ho dien thoai luc mat mang; mot chi so co the do may do gui sang.
   Neu he thong khong ghi lai NGUON GOC thi ve sau khong ai phan biet duoc, va
   moi ket luan doi soat deu dua tren gia dinh sai.

   Nguyen tac chung cua ca ba: KHONG chan, KHONG tu loc bo, nhung LUON ghi ro
   nguon goc va bat buoc co ly do khi du lieu khong duoc thu thap theo cach
   chuan. Nguoi doc ve sau phai biet minh dang nhin con so dang tin toi dau.

   Can cu:
   - CN-62: chuan xac thuc chuyen tham yeu cau he thong PHAN BIET duoc du lieu
     thu tu dong voi du lieu nhap tay, bat buoc co ma ly do cho moi lan nhap
     tay hoac sua, va theo doi TI LE nhap tay — ti le cao la dau hieu gian lan
     duoc co quan quan ly soi ky.
   - CN-60: nghien cuu tren 217 benh an cho thay ban chep tho tu phan mem nhan
     dang giong noi co ti le loi 7,4%, sau khi co nguoi ra soat con 0,4%. Trong
     mot nghien cuu o khoa cap cuu, 71% ghi chu doc bang giong noi co it nhat
     mot loi va 15% co loi nghiem trong anh huong an toan nguoi benh. Vi vay
     ban chep tho TUYET DOI khong duoc luu thang.
   - CN-68: so do tu thiet bi khong duong nhien dang tin hon so nhap tay — mot
     nghien cuu doi chieu thay do lech trung binh nho nhung DO CHINH XAC kem.
     Nen ghi nguon goc de doi chieu, chu khong de uu tien mu quang.

   An toan du lieu:
     - Them 1 bang MOI (vital_readings) va cac cot MOI deu NULL duoc.
     - KHONG sua cot cu, KHONG xoa du lieu, KHONG dong toi dong nao dang co.
     - View v_patient_vitals duoc tao lai voi DU cac cot cu, chi THEM du lieu.
     - Moi buoc co IF NOT EXISTS nen chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

/* Chon dung co so du lieu truoc khi chay.
   Chin tep truoc deu co dong nay, ba tep cuoi thi khong — chay theo
   dung huong dan "chay lan luot 12 tep" thi ba tep nay roi vao co so
   du lieu dang duoc chon san, thuong la master, va bao loi khong tim
   thay bang. */

GO

SET NOCOUNT ON;
GO
/* Bat buoc cho chi muc CO LOC (filtered index): sqlcmd mac dinh de OFF
   nen CREATE INDEX ... WHERE se bi tu choi neu khong dat o day. */
SET ANSI_NULLS ON;
GO
SET QUOTED_IDENTIFIER ON;
GO

PRINT '--- Migration 12: nguon goc du lieu thu thap ---';
GO

DECLARE @cr INT, @se INT, @tb INT;
SELECT @cr = COUNT(*) FROM care_records;
SELECT @se = COUNT(*) FROM shift_executions;
SELECT @tb = COUNT(*) FROM sys.tables;
PRINT 'TRUOC: care_records = ' + CAST(@cr AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@se AS VARCHAR(20))
    + ', so bang = ' + CAST(@tb AS VARCHAR(10));
GO

/* =========================================================================
   PHAN 1 — CN-60: GHI CHU BANG GIONG NOI
   -------------------------------------------------------------------------
   Chi them hai cot vao care_records, dung nhu mo ta nghiep vu ban dau:
   "khong doi cau truc, chi them cach nhap".

   note_source     cach ghi chu duoc tao ra
   voice_raw_text  ban chep THO cua may, giu lai de truy vet

   Vi sao giu ca ban tho: khi co tranh chap ve noi dung ho so cham soc, cau hoi
   dau tien la "may nghe ra gi" va "nguoi da sua thanh gi". Khong giu ban tho
   thi khong tra loi duoc, va nguoi cham soc mat luon co so de tu bao ve.
   ========================================================================= */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.care_records') AND name = 'note_source')
BEGIN
    ALTER TABLE care_records ADD
        note_source    VARCHAR(20)    NULL,
        voice_raw_text NVARCHAR(2000) NULL;
    PRINT 'Da them care_records.note_source va voice_raw_text';
END
ELSE PRINT 'Bo qua: cot ghi chu giong noi da co';
GO

/* NULL nghia la ghi chu duoc go tay theo cach cu — KHONG gan gia tri gia cho
   du lieu cu, vi lam vay se noi doi rang chung da duoc phan loai. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_cr_note_source')
BEGIN
    ALTER TABLE care_records WITH NOCHECK ADD CONSTRAINT ck_cr_note_source CHECK (
        (note_source IS NULL OR note_source IN ('TYPED','TEMPLATE','VOICE'))
        /* Ban chep tho chi co nghia khi ghi chu that su den tu giong noi */
        AND (voice_raw_text IS NULL OR note_source = 'VOICE')
    );
    PRINT 'Da them rang buoc ck_cr_note_source';
END
ELSE PRINT 'Bo qua: ck_cr_note_source da co';
GO

/* =========================================================================
   PHAN 2 — CN-62: LAM VIEC KHI MAT MANG
   -------------------------------------------------------------------------
   Day la phan rui ro nhat cua ca ba chuc nang, vi no dung thang vao tien.

   Khi mat mang, moc gio duy nhat co duoc la dong ho DIEN THOAI. Migration 10
   vua dong lo hong "chinh dong ho de khai khong gio cong" bang cach bat buoc
   dung dong ho may chu — che do ngoai tuyen se mo lai chinh lo hong do neu lam
   au. Cach xu ly:

     - Luu CA HAI moc: gio may bao luc bam (device_check_in_at) va gio may chu
       luc du lieu duoc gui len (synced_at).
     - Tinh do lech giua hai moc va luu lai (clock_skew_seconds).
     - Lech qua nguong thi danh dau de dieu phoi vien duyet, KHONG tu chap nhan
       va cung KHONG tu tu choi.
     - Bat buoc co ly do cho moi lan bam ngoai tuyen, dung nguyen tac "ma ly do"
       cua chuan xac thuc chuyen tham.
     - client_action_id la ma do may sinh ra cho tung thao tac. Bam gui nhieu
       lan hoac mang chap chon lam gui lai deu chi tao DUNG MOT ban ghi.
   ========================================================================= */
IF NOT EXISTS (SELECT 1 FROM sys.columns
               WHERE object_id = OBJECT_ID('dbo.shift_executions') AND name = 'capture_mode')
BEGIN
    ALTER TABLE shift_executions ADD
        capture_mode        VARCHAR(20)       NULL,  -- ONLINE / OFFLINE / MANUAL
        device_check_in_at  DATETIME2(0)      NULL,  -- gio dong ho may luc bam
        synced_at           DATETIME2(0)      NULL,  -- gio may chu luc dong bo
        clock_skew_seconds  INT               NULL,  -- do lech hai dong ho
        capture_reason      NVARCHAR(500)     NULL,  -- ly do bat buoc khi khong ONLINE
        client_action_id    UNIQUEIDENTIFIER  NULL;  -- ma chong gui trung
    PRINT 'Da them 6 cot che do thu thap vao shift_executions';
END
ELSE PRINT 'Bo qua: cot che do thu thap da co';
GO

/* Khong phai ONLINE thi BAT BUOC co ly do. Cung nguyen tac voi lieu thuoc
   khong cho dung va voi vi tri khong khop: mot khoang trong khong loi giai
   thich la thu khong doi chieu duoc ve sau. */
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'ck_se_capture')
BEGIN
    ALTER TABLE shift_executions WITH NOCHECK ADD CONSTRAINT ck_se_capture CHECK (
        (capture_mode IS NULL OR capture_mode IN ('ONLINE','OFFLINE','MANUAL'))
        AND (capture_mode IS NULL OR capture_mode = 'ONLINE' OR capture_reason IS NOT NULL)
        AND (device_check_in_at IS NULL OR capture_mode IN ('OFFLINE','MANUAL'))
    );
    PRINT 'Da them rang buoc ck_se_capture';
END
ELSE PRINT 'Bo qua: ck_se_capture da co';
GO

/* Chot chan chong gui trung o tang CSDL. Chi mun co loc de cac ban ghi cu
   (client_action_id NULL) khong bi anh huong. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'uq_se_client_action')
BEGIN
    CREATE UNIQUE INDEX uq_se_client_action ON shift_executions(client_action_id)
        WHERE client_action_id IS NOT NULL;
    PRINT 'Da tao chi muc duy nhat uq_se_client_action';
END
ELSE PRINT 'Bo qua: uq_se_client_action da co';
GO

/* =========================================================================
   PHAN 3 — CN-68: THIET BI DO TU DONG
   -------------------------------------------------------------------------
   Bang MOI vital_readings, dung nhu mo ta nghiep vu ban dau: tach chi so ra
   khoi care_records de khong lam phinh bang do.

   Vi sao can bang rieng chu khong them cot: care_records la MOT ban ghi cho
   MOT ca (rang buoc uq_cr_shift). No chi chua duoc DUY NHAT mot bo chi so —
   bo do cuoi ca. Nhung mot may do Bluetooth trong mot ca co the gui sang nhieu
   lan do, va cang nhieu lan do thi duong nen cua CN-69 cang dang tin.

   Ranh gioi giua hai bang, phai ro rang de khong bao gio co hai nguon su that:
     - care_records  : bo chi so GHI NHAN CUOI CA. Giu nguyen, khong doi.
     - vital_readings: moi lan do TRONG ca. Chi them, khong sua, khong xoa.
   View v_patient_vitals gop ca hai lai, nen CN-69 tu dong dung duoc so lieu
   phong phu hon ma KHONG phai sua mot dong ma Java nao.
   ========================================================================= */
IF OBJECT_ID('dbo.vital_readings', 'U') IS NULL
BEGIN
    CREATE TABLE vital_readings (
        reading_id      BIGINT        NOT NULL IDENTITY(1,1),
        shift_id        BIGINT        NOT NULL,
        patient_id      BIGINT        NOT NULL,
        caregiver_id    BIGINT        NOT NULL,

        systolic_bp     SMALLINT      NULL,
        diastolic_bp    SMALLINT      NULL,
        pulse           SMALLINT      NULL,
        temperature_c   DECIMAL(4,1)  NULL,
        spo2            TINYINT       NULL,
        weight_kg       DECIMAL(5,2)  NULL,

        /* Nguon goc so lieu. Day la ly do bang nay ton tai. */
        reading_source  VARCHAR(20)   NOT NULL,   -- MANUAL / DEVICE
        device_model    NVARCHAR(100) NULL,       -- ten may do, vd "Omron HEM-7156T"
        device_id       NVARCHAR(100) NULL,       -- ma may, de truy nguoc khi may hong

        measured_at     DATETIME2(0)  NOT NULL,
        recorded_at     DATETIME2(0)  NOT NULL CONSTRAINT df_vr_at DEFAULT SYSDATETIME(),
        note            NVARCHAR(500) NULL,

        /* Chi so bat thuong VAN duoc luu — do co the la dau hieu benh that.
           Cot nay chi de danh dau cho nguoi xem, khong de loc bo. */
        is_abnormal     BIT           NOT NULL CONSTRAINT df_vr_abnormal DEFAULT 0,

        /* Khong xoa vat ly, dung nguyen tac chung cua toan he thong. */
        is_active       BIT           NOT NULL CONSTRAINT df_vr_active DEFAULT 1,

        CONSTRAINT pk_vital_readings PRIMARY KEY (reading_id),
        CONSTRAINT fk_vr_shift FOREIGN KEY (shift_id) REFERENCES shifts(shift_id),
        CONSTRAINT fk_vr_patient FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
        CONSTRAINT fk_vr_caregiver FOREIGN KEY (caregiver_id) REFERENCES caregivers(caregiver_id),
        CONSTRAINT ck_vr_source CHECK (reading_source IN ('MANUAL','DEVICE')),
        /* May do phai khai ten may. So do khong biet tu may nao thi khong doi
           chieu duoc khi may bi phat hien do sai. */
        CONSTRAINT ck_vr_device_named CHECK (reading_source <> 'DEVICE' OR device_model IS NOT NULL),
        /* Khoang sinh ly, trung voi rang buoc da co cua care_records */
        CONSTRAINT ck_vr_bp CHECK ((systolic_bp IS NULL OR systolic_bp BETWEEN 50 AND 300)
                               AND (diastolic_bp IS NULL OR diastolic_bp BETWEEN 30 AND 200)),
        CONSTRAINT ck_vr_bp_order CHECK (systolic_bp IS NULL OR diastolic_bp IS NULL
                                      OR systolic_bp > diastolic_bp),
        CONSTRAINT ck_vr_pulse CHECK (pulse IS NULL OR pulse BETWEEN 20 AND 250),
        CONSTRAINT ck_vr_temp CHECK (temperature_c IS NULL OR temperature_c BETWEEN 30.0 AND 45.0),
        CONSTRAINT ck_vr_spo2 CHECK (spo2 IS NULL OR spo2 BETWEEN 50 AND 100),
        CONSTRAINT ck_vr_weight CHECK (weight_kg IS NULL OR weight_kg BETWEEN 2.0 AND 400.0),
        /* Mot lan do rong thi vo nghia */
        CONSTRAINT ck_vr_not_empty CHECK (systolic_bp IS NOT NULL OR pulse IS NOT NULL
                                       OR temperature_c IS NOT NULL OR spo2 IS NOT NULL
                                       OR weight_kg IS NOT NULL),
        /* Khong nhan so do o tuong lai */
        CONSTRAINT ck_vr_time CHECK (measured_at <= DATEADD(MINUTE, 5, recorded_at))
    );
    PRINT 'Da tao bang vital_readings';
END
ELSE PRINT 'Bo qua: bang vital_readings da co';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'ix_vr_patient_time')
BEGIN
    CREATE INDEX ix_vr_patient_time ON vital_readings(patient_id, measured_at DESC)
        WHERE is_active = 1;
    PRINT 'Da tao chi muc ix_vr_patient_time';
END
ELSE PRINT 'Bo qua: ix_vr_patient_time da co';
GO

/* =========================================================================
   PHAN 4 — GOP HAI NGUON CHI SO VAO MOT VIEW
   -------------------------------------------------------------------------
   Giu NGUYEN ten va NGUYEN cac cot cu, chi them cot reading_source o cuoi.
   Nho vay CN-69 (canh bao xu huong chi so) dung duoc them so lieu tu may do
   ma khong phai sua mot dong ma nao.

   Ma dinh danh cua dong den tu vital_readings duoc lay AM (-reading_id) de hai
   khong gian ma khong bao gio dam nhau. Doc ky: hai bang co day so rieng, neu
   de nguyen thi ban ghi so 5 cua bang nay va so 5 cua bang kia trung ma.
   ========================================================================= */
IF OBJECT_ID('dbo.v_patient_vitals', 'V') IS NOT NULL
    DROP VIEW dbo.v_patient_vitals;
GO
CREATE VIEW dbo.v_patient_vitals
AS
SELECT
    r.patient_id,
    r.care_record_id,
    r.recorded_at,
    r.systolic_bp,
    r.diastolic_bp,
    r.pulse,
    r.temperature_c,
    r.condition_code,
    'MANUAL' AS reading_source
FROM care_records r
WHERE r.systolic_bp IS NOT NULL
   OR r.pulse IS NOT NULL
   OR r.temperature_c IS NOT NULL

UNION ALL

SELECT
    v.patient_id,
    -v.reading_id      AS care_record_id,
    v.measured_at      AS recorded_at,
    v.systolic_bp,
    v.diastolic_bp,
    v.pulse,
    v.temperature_c,
    NULL               AS condition_code,
    v.reading_source
FROM vital_readings v
WHERE v.is_active = 1
  AND (v.systolic_bp IS NOT NULL OR v.pulse IS NOT NULL OR v.temperature_c IS NOT NULL);
GO
PRINT 'Da tao lai view v_patient_vitals (gop care_records va vital_readings)';
GO

/* =========================================================================
   PHAN 5 — VIEW DOI SOAT TI LE THU THAP KHONG CHUAN
   -------------------------------------------------------------------------
   Chuan xac thuc chuyen tham theo doi TI LE ban ghi nhap tay tren tong so, va
   coi ti le cao la dau hieu can soi. View nay tinh dung con so do cho tung
   nguoi cham soc, tinh LUC DOC chu khong luu — dung nguyen tac khong luu du
   lieu tinh duoc.

   Luu y nghiep vu: con so nay KHONG duoc dung de ky luat mot cach may moc.
   Nguoi lam viec o vung song yeu se luon co ti le cao ma khong lam gi sai. No
   la dau hieu de HOI, khong phai bang chung de phat.
   ========================================================================= */
IF OBJECT_ID('dbo.v_capture_mode_rate', 'V') IS NOT NULL
    DROP VIEW dbo.v_capture_mode_rate;
GO
CREATE VIEW dbo.v_capture_mode_rate
AS
SELECT
    a.caregiver_id,
    COUNT(*)                                                    AS total_captured,
    SUM(CASE WHEN e.capture_mode = 'ONLINE'  THEN 1 ELSE 0 END) AS online_count,
    SUM(CASE WHEN e.capture_mode = 'OFFLINE' THEN 1 ELSE 0 END) AS offline_count,
    SUM(CASE WHEN e.capture_mode = 'MANUAL'  THEN 1 ELSE 0 END) AS manual_count,
    SUM(CASE WHEN e.clock_skew_seconds IS NOT NULL
              AND ABS(e.clock_skew_seconds) > 900 THEN 1 ELSE 0 END) AS big_skew_count
FROM shift_executions e
JOIN shift_assignments a ON a.assignment_id = e.assignment_id
WHERE e.capture_mode IS NOT NULL
GROUP BY a.caregiver_id;
GO
PRINT 'Da tao view v_capture_mode_rate';
GO

DECLARE @cr2 INT, @se2 INT, @tb2 INT;
SELECT @cr2 = COUNT(*) FROM care_records;
SELECT @se2 = COUNT(*) FROM shift_executions;
SELECT @tb2 = COUNT(*) FROM sys.tables;
PRINT 'SAU:   care_records = ' + CAST(@cr2 AS VARCHAR(20))
    + ', shift_executions = ' + CAST(@se2 AS VARCHAR(20))
    + ', so bang = ' + CAST(@tb2 AS VARCHAR(10)) + ' (them dung 1 bang moi)';
GO

PRINT '--- Migration 12 hoan tat ---';
GO
GO

/* ============================================================================
   13_chi_muc_hieu_nang.sql
   Chi muc cho cac truy van cham
============================================================================ */
GO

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
GO

/* ============================================================================
   14_kich_thuoc_tep.sql
   Dat truoc kich thuoc tep du lieu
============================================================================ */
GO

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
GO

/* ============================================================================
   15_chi_muc_nhat_ky_theo_id.sql
   Chi muc nhat ky thao tac
============================================================================ */
GO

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
GO

/* ============================================================================
   16_quyen_doi_vai_tro.sql
   Quyen doi vai tro nguoi dung
============================================================================ */
GO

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
GO

/* ============================================================================
   17_danh_muc_hanh_chinh.sql
   63 tinh thanh, 696 quan huyen
============================================================================ */
GO

/* =========================================================================
   Migration 17 — DANH MUC HANH CHINH DAY DU (63 tinh, 696 quan/huyen)

   Van de duoc sua:
     Bang provinces chi co 2 dong va districts co 6 dong, nen hai o chon
     "Tinh / Thanh pho" va "Quan / Huyen" o man ho so gan nhu trong. Khong the
     nhap dia chi cho nguoi benh hay nhan vien o bat ky dau ngoai Ha Noi va
     TP Ho Chi Minh.

   CACH CHAY — DOC KY:
     Tep nay chua tieng Viet CO DAU, nen BAT BUOC chay voi tham so -f 65001:

         sqlcmd -S localhost -E -d HomeCareDB -f 65001 -i 17_danh_muc_hanh_chinh.sql

     Thieu -f 65001 thi sqlcmd doc tep theo bang ma he thong va du lieu vao co
     so du lieu bi hong AM THAM: cau lenh van chay xong, van bao thanh cong,
     chi co chu la sai. Da do thu: chu "Quan" (co dau) luu khong dung tham so
     thi thanh 6 ky tu voi ma 225, thay vi 4 ky tu voi ma 7853.
     Day cung la ly do du lieu mau ban dau dat ten khong dau.

   KHONG co cau USE: chay vao dung co so du lieu truyen bang -d. Viet cung ten
   co so du lieu tung lam migration 05 bo sot mot cau lenh khi dung ban kiem
   thu, nen o day khong lap lai cach do.

   An toan du lieu:
     - Chi THEM dong moi va DOI TEN sau dong cu cho dung chinh ta.
     - Khong xoa dong nao, khong doi province_id hay district_id, nen moi tham
       chieu tu users va patients van nguyen ven.
     - Chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
GO

/* --- 1. Dua 2 tinh va 6 quan san co ve dung ten chinh thuc ---------------
   Giu nguyen id vi users.district_id va patients.district_id dang tro toi. */
/* Nhan MOI cach viet cu cua hai tinh nay. Seed da qua ba doi ten:
   khong dau, roi co dau dang ngan, roi ten chinh thuc. Chi nhan mot
   dang thi co so du lieu dung dang kia se khong duoc doi ten, va buoc
   nap danh muc ben duoi se chen them mot dong trung. */
UPDATE provinces SET province_name = N'Thành phố Hồ Chí Minh'
 WHERE province_name IN (N'TP. Ho Chi Minh', N'TP. Hồ Chí Minh',
                         N'Hồ Chí Minh');
UPDATE provinces SET province_name = N'Thành phố Hà Nội'
 WHERE province_name IN (N'Ha Noi', N'Hà Nội');

UPDATE districts SET district_name = N'Quận 1'            WHERE district_name = N'Quan 1';
UPDATE districts SET district_name = N'Quận 3'            WHERE district_name = N'Quan 3';
UPDATE districts SET district_name = N'Quận Bình Thạnh'   WHERE district_name = N'Quan Binh Thanh';
UPDATE districts SET district_name = N'Quận Gò Vấp'       WHERE district_name = N'Quan Go Vap';
UPDATE districts SET district_name = N'Quận Ba Đình'      WHERE district_name = N'Quan Ba Dinh';
UPDATE districts SET district_name = N'Quận Cầu Giấy'     WHERE district_name = N'Quan Cau Giay';
GO

/* --- 2. Them cac tinh con thieu ---------------------------------------- */
INSERT INTO provinces (province_name)
SELECT v.ten
  FROM (VALUES
          (N'Thành phố Cần Thơ'),
          (N'Thành phố Huế'),
          (N'Thành phố Hà Nội'),
          (N'Thành phố Hải Phòng'),
          (N'Thành phố Hồ Chí Minh'),
          (N'Thành phố Đà Nẵng'),
          (N'Tỉnh An Giang'),
          (N'Tỉnh Bà Rịa - Vũng Tàu'),
          (N'Tỉnh Bình Dương'),
          (N'Tỉnh Bình Phước'),
          (N'Tỉnh Bình Thuận'),
          (N'Tỉnh Bình Định'),
          (N'Tỉnh Bạc Liêu'),
          (N'Tỉnh Bắc Giang'),
          (N'Tỉnh Bắc Kạn'),
          (N'Tỉnh Bắc Ninh'),
          (N'Tỉnh Bến Tre'),
          (N'Tỉnh Cao Bằng'),
          (N'Tỉnh Cà Mau'),
          (N'Tỉnh Gia Lai'),
          (N'Tỉnh Hoà Bình'),
          (N'Tỉnh Hà Giang'),
          (N'Tỉnh Hà Nam'),
          (N'Tỉnh Hà Tĩnh'),
          (N'Tỉnh Hưng Yên'),
          (N'Tỉnh Hải Dương'),
          (N'Tỉnh Hậu Giang'),
          (N'Tỉnh Khánh Hòa'),
          (N'Tỉnh Kiên Giang'),
          (N'Tỉnh Kon Tum'),
          (N'Tỉnh Lai Châu'),
          (N'Tỉnh Long An'),
          (N'Tỉnh Lào Cai'),
          (N'Tỉnh Lâm Đồng'),
          (N'Tỉnh Lạng Sơn'),
          (N'Tỉnh Nam Định'),
          (N'Tỉnh Nghệ An'),
          (N'Tỉnh Ninh Bình'),
          (N'Tỉnh Ninh Thuận'),
          (N'Tỉnh Phú Thọ'),
          (N'Tỉnh Phú Yên'),
          (N'Tỉnh Quảng Bình'),
          (N'Tỉnh Quảng Nam'),
          (N'Tỉnh Quảng Ngãi'),
          (N'Tỉnh Quảng Ninh'),
          (N'Tỉnh Quảng Trị'),
          (N'Tỉnh Sóc Trăng'),
          (N'Tỉnh Sơn La'),
          (N'Tỉnh Thanh Hóa'),
          (N'Tỉnh Thái Bình'),
          (N'Tỉnh Thái Nguyên'),
          (N'Tỉnh Tiền Giang'),
          (N'Tỉnh Trà Vinh'),
          (N'Tỉnh Tuyên Quang'),
          (N'Tỉnh Tây Ninh'),
          (N'Tỉnh Vĩnh Long'),
          (N'Tỉnh Vĩnh Phúc'),
          (N'Tỉnh Yên Bái'),
          (N'Tỉnh Điện Biên'),
          (N'Tỉnh Đắk Lắk'),
          (N'Tỉnh Đắk Nông'),
          (N'Tỉnh Đồng Nai'),
          (N'Tỉnh Đồng Tháp')
       ) AS v(ten)
 WHERE NOT EXISTS (SELECT 1 FROM provinces p WHERE p.province_name = v.ten);
GO

/* --- 3. Them cac quan/huyen con thieu, moi tinh mot cau lenh ------------ */

/* Thành phố Cần Thơ — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cờ Đỏ'),
          (N'Huyện Phong Điền'),
          (N'Huyện Thới Lai'),
          (N'Huyện Vĩnh Thạnh'),
          (N'Quận Bình Thuỷ'),
          (N'Quận Cái Răng'),
          (N'Quận Ninh Kiều'),
          (N'Quận Thốt Nốt'),
          (N'Quận Ô Môn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Cần Thơ'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Huế — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện A Lưới'),
          (N'Huyện Phú Lộc'),
          (N'Huyện Phú Vang'),
          (N'Huyện Quảng Điền'),
          (N'Quận Phú Xuân'),
          (N'Quận Thuận Hóa'),
          (N'Thị xã Hương Thủy'),
          (N'Thị xã Hương Trà'),
          (N'Thị xã Phong Điền')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Huế'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hà Nội — 30 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Vì'),
          (N'Huyện Chương Mỹ'),
          (N'Huyện Gia Lâm'),
          (N'Huyện Hoài Đức'),
          (N'Huyện Mê Linh'),
          (N'Huyện Mỹ Đức'),
          (N'Huyện Phú Xuyên'),
          (N'Huyện Phúc Thọ'),
          (N'Huyện Quốc Oai'),
          (N'Huyện Sóc Sơn'),
          (N'Huyện Thanh Oai'),
          (N'Huyện Thanh Trì'),
          (N'Huyện Thường Tín'),
          (N'Huyện Thạch Thất'),
          (N'Huyện Đan Phượng'),
          (N'Huyện Đông Anh'),
          (N'Huyện Ứng Hòa'),
          (N'Quận Ba Đình'),
          (N'Quận Bắc Từ Liêm'),
          (N'Quận Cầu Giấy'),
          (N'Quận Hai Bà Trưng'),
          (N'Quận Hoàn Kiếm'),
          (N'Quận Hoàng Mai'),
          (N'Quận Hà Đông'),
          (N'Quận Long Biên'),
          (N'Quận Nam Từ Liêm'),
          (N'Quận Thanh Xuân'),
          (N'Quận Tây Hồ'),
          (N'Quận Đống Đa'),
          (N'Thị xã Sơn Tây')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hà Nội'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hải Phòng — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Lão'),
          (N'Huyện Bạch Long Vĩ'),
          (N'Huyện Cát Hải'),
          (N'Huyện Kiến Thuỵ'),
          (N'Huyện Tiên Lãng'),
          (N'Huyện Vĩnh Bảo'),
          (N'Quận An Dương'),
          (N'Quận Dương Kinh'),
          (N'Quận Hải An'),
          (N'Quận Hồng Bàng'),
          (N'Quận Kiến An'),
          (N'Quận Lê Chân'),
          (N'Quận Ngô Quyền'),
          (N'Quận Đồ Sơn'),
          (N'Thành phố Thuỷ Nguyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hải Phòng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hồ Chí Minh — 22 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Chánh'),
          (N'Huyện Cần Giờ'),
          (N'Huyện Củ Chi'),
          (N'Huyện Hóc Môn'),
          (N'Huyện Nhà Bè'),
          (N'Quận 1'),
          (N'Quận 10'),
          (N'Quận 11'),
          (N'Quận 12'),
          (N'Quận 3'),
          (N'Quận 4'),
          (N'Quận 5'),
          (N'Quận 6'),
          (N'Quận 7'),
          (N'Quận 8'),
          (N'Quận Bình Thạnh'),
          (N'Quận Bình Tân'),
          (N'Quận Gò Vấp'),
          (N'Quận Phú Nhuận'),
          (N'Quận Tân Bình'),
          (N'Quận Tân Phú'),
          (N'Thành phố Thủ Đức')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hồ Chí Minh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Đà Nẵng — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hoàng Sa'),
          (N'Huyện Hòa Vang'),
          (N'Quận Cẩm Lệ'),
          (N'Quận Hải Châu'),
          (N'Quận Liên Chiểu'),
          (N'Quận Ngũ Hành Sơn'),
          (N'Quận Sơn Trà'),
          (N'Quận Thanh Khê')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Đà Nẵng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh An Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Phú'),
          (N'Huyện Châu Phú'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Mới'),
          (N'Huyện Phú Tân'),
          (N'Huyện Thoại Sơn'),
          (N'Huyện Tri Tôn'),
          (N'Thành phố Châu Đốc'),
          (N'Thành phố Long Xuyên'),
          (N'Thị xã Tân Châu'),
          (N'Thị xã Tịnh Biên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh An Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bà Rịa - Vũng Tàu — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Đức'),
          (N'Huyện Côn Đảo'),
          (N'Huyện Long Đất'),
          (N'Huyện Xuyên Mộc'),
          (N'Thành phố Bà Rịa'),
          (N'Thành phố Vũng Tàu'),
          (N'Thị xã Phú Mỹ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bà Rịa - Vũng Tàu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Dương — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bàu Bàng'),
          (N'Huyện Bắc Tân Uyên'),
          (N'Huyện Dầu Tiếng'),
          (N'Huyện Phú Giáo'),
          (N'Thành phố Bến Cát'),
          (N'Thành phố Dĩ An'),
          (N'Thành phố Thuận An'),
          (N'Thành phố Thủ Dầu Một'),
          (N'Thành phố Tân Uyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Dương'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Phước — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bù Gia Mập'),
          (N'Huyện Bù Đăng'),
          (N'Huyện Bù Đốp'),
          (N'Huyện Hớn Quản'),
          (N'Huyện Lộc Ninh'),
          (N'Huyện Phú Riềng'),
          (N'Huyện Đồng Phú'),
          (N'Thành phố Đồng Xoài'),
          (N'Thị xã Bình Long'),
          (N'Thị xã Chơn Thành'),
          (N'Thị xã Phước Long')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Phước'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Thuận — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Bình'),
          (N'Huyện Hàm Thuận Bắc'),
          (N'Huyện Hàm Thuận Nam'),
          (N'Huyện Hàm Tân'),
          (N'Huyện Phú Quí'),
          (N'Huyện Tuy Phong'),
          (N'Huyện Tánh Linh'),
          (N'Huyện Đức Linh'),
          (N'Thành phố Phan Thiết'),
          (N'Thị xã La Gi')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Thuận'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Định — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Lão'),
          (N'Huyện Hoài Ân'),
          (N'Huyện Phù Cát'),
          (N'Huyện Phù Mỹ'),
          (N'Huyện Tuy Phước'),
          (N'Huyện Tây Sơn'),
          (N'Huyện Vân Canh'),
          (N'Huyện Vĩnh Thạnh'),
          (N'Thành phố Quy Nhơn'),
          (N'Thị xã An Nhơn'),
          (N'Thị xã Hoài Nhơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Định'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bạc Liêu — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hoà Bình'),
          (N'Huyện Hồng Dân'),
          (N'Huyện Phước Long'),
          (N'Huyện Vĩnh Lợi'),
          (N'Huyện Đông Hải'),
          (N'Thành phố Bạc Liêu'),
          (N'Thị xã Giá Rai')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bạc Liêu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Giang — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hiệp Hòa'),
          (N'Huyện Lạng Giang'),
          (N'Huyện Lục Nam'),
          (N'Huyện Lục Ngạn'),
          (N'Huyện Sơn Động'),
          (N'Huyện Tân Yên'),
          (N'Huyện Yên Thế'),
          (N'Thành phố Bắc Giang'),
          (N'Thị xã Chũ'),
          (N'Thị xã Việt Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Kạn — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Bể'),
          (N'Huyện Bạch Thông'),
          (N'Huyện Chợ Mới'),
          (N'Huyện Chợ Đồn'),
          (N'Huyện Na Rì'),
          (N'Huyện Ngân Sơn'),
          (N'Huyện Pác Nặm'),
          (N'Thành Phố Bắc Kạn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Kạn'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Ninh — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Gia Bình'),
          (N'Huyện Lương Tài'),
          (N'Huyện Tiên Du'),
          (N'Huyện Yên Phong'),
          (N'Thành phố Bắc Ninh'),
          (N'Thành phố Từ Sơn'),
          (N'Thị xã Quế Võ'),
          (N'Thị xã Thuận Thành')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bến Tre — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Tri'),
          (N'Huyện Bình Đại'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Lách'),
          (N'Huyện Giồng Trôm'),
          (N'Huyện Mỏ Cày Bắc'),
          (N'Huyện Mỏ Cày Nam'),
          (N'Huyện Thạnh Phú'),
          (N'Thành phố Bến Tre')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bến Tre'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Cao Bằng — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bảo Lâm'),
          (N'Huyện Bảo Lạc'),
          (N'Huyện Hoà An'),
          (N'Huyện Hà Quảng'),
          (N'Huyện Hạ Lang'),
          (N'Huyện Nguyên Bình'),
          (N'Huyện Quảng Hòa'),
          (N'Huyện Thạch An'),
          (N'Huyện Trùng Khánh'),
          (N'Thành phố Cao Bằng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Cao Bằng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Cà Mau — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cái Nước'),
          (N'Huyện Ngọc Hiển'),
          (N'Huyện Năm Căn'),
          (N'Huyện Phú Tân'),
          (N'Huyện Thới Bình'),
          (N'Huyện Trần Văn Thời'),
          (N'Huyện U Minh'),
          (N'Huyện Đầm Dơi'),
          (N'Thành phố Cà Mau')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Cà Mau'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Gia Lai — 17 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Chư Prông'),
          (N'Huyện Chư Păh'),
          (N'Huyện Chư Pưh'),
          (N'Huyện Chư Sê'),
          (N'Huyện Ia Grai'),
          (N'Huyện Ia Pa'),
          (N'Huyện KBang'),
          (N'Huyện Krông Pa'),
          (N'Huyện Kông Chro'),
          (N'Huyện Mang Yang'),
          (N'Huyện Phú Thiện'),
          (N'Huyện Đăk Pơ'),
          (N'Huyện Đăk Đoa'),
          (N'Huyện Đức Cơ'),
          (N'Thành phố Pleiku'),
          (N'Thị xã An Khê'),
          (N'Thị xã Ayun Pa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Gia Lai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hoà Bình — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cao Phong'),
          (N'Huyện Kim Bôi'),
          (N'Huyện Lương Sơn'),
          (N'Huyện Lạc Sơn'),
          (N'Huyện Lạc Thủy'),
          (N'Huyện Mai Châu'),
          (N'Huyện Tân Lạc'),
          (N'Huyện Yên Thủy'),
          (N'Huyện Đà Bắc'),
          (N'Thành phố Hòa Bình')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hoà Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Mê'),
          (N'Huyện Bắc Quang'),
          (N'Huyện Hoàng Su Phì'),
          (N'Huyện Mèo Vạc'),
          (N'Huyện Quang Bình'),
          (N'Huyện Quản Bạ'),
          (N'Huyện Vị Xuyên'),
          (N'Huyện Xín Mần'),
          (N'Huyện Yên Minh'),
          (N'Huyện Đồng Văn'),
          (N'Thành phố Hà Giang')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Nam — 6 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Lục'),
          (N'Huyện Lý Nhân'),
          (N'Huyện Thanh Liêm'),
          (N'Thành phố Phủ Lý'),
          (N'Thị xã Duy Tiên'),
          (N'Thị xã Kim Bảng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Nam'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Tĩnh — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Can Lộc'),
          (N'Huyện Cẩm Xuyên'),
          (N'Huyện Hương Khê'),
          (N'Huyện Hương Sơn'),
          (N'Huyện Kỳ Anh'),
          (N'Huyện Nghi Xuân'),
          (N'Huyện Thạch Hà'),
          (N'Huyện Vũ Quang'),
          (N'Huyện Đức Thọ'),
          (N'Thành phố Hà Tĩnh'),
          (N'Thị xã Hồng Lĩnh'),
          (N'Thị xã Kỳ Anh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Tĩnh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hưng Yên — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Khoái Châu'),
          (N'Huyện Kim Động'),
          (N'Huyện Phù Cừ'),
          (N'Huyện Tiên Lữ'),
          (N'Huyện Văn Giang'),
          (N'Huyện Văn Lâm'),
          (N'Huyện Yên Mỹ'),
          (N'Huyện Ân Thi'),
          (N'Thành phố Hưng Yên'),
          (N'Thị xã Mỹ Hào')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hưng Yên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hải Dương — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Giang'),
          (N'Huyện Cẩm Giàng'),
          (N'Huyện Gia Lộc'),
          (N'Huyện Kim Thành'),
          (N'Huyện Nam Sách'),
          (N'Huyện Ninh Giang'),
          (N'Huyện Thanh Hà'),
          (N'Huyện Thanh Miện'),
          (N'Huyện Tứ Kỳ'),
          (N'Thành phố Chí Linh'),
          (N'Thành phố Hải Dương'),
          (N'Thị xã Kinh Môn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hải Dương'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hậu Giang — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Châu Thành A'),
          (N'Huyện Long Mỹ'),
          (N'Huyện Phụng Hiệp'),
          (N'Huyện Vị Thuỷ'),
          (N'Thành phố Ngã Bảy'),
          (N'Thành phố Vị Thanh'),
          (N'Thị xã Long Mỹ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hậu Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Khánh Hòa — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cam Lâm'),
          (N'Huyện Diên Khánh'),
          (N'Huyện Khánh Sơn'),
          (N'Huyện Khánh Vĩnh'),
          (N'Huyện Trường Sa'),
          (N'Huyện Vạn Ninh'),
          (N'Thành phố Cam Ranh'),
          (N'Thành phố Nha Trang'),
          (N'Thị xã Ninh Hòa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Khánh Hòa'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Kiên Giang — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Biên'),
          (N'Huyện An Minh'),
          (N'Huyện Châu Thành'),
          (N'Huyện Giang Thành'),
          (N'Huyện Giồng Riềng'),
          (N'Huyện Gò Quao'),
          (N'Huyện Hòn Đất'),
          (N'Huyện Kiên Hải'),
          (N'Huyện Kiên Lương'),
          (N'Huyện Tân Hiệp'),
          (N'Huyện U Minh Thượng'),
          (N'Huyện Vĩnh Thuận'),
          (N'Thành phố Hà Tiên'),
          (N'Thành phố Phú Quốc'),
          (N'Thành phố Rạch Giá')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Kiên Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Kon Tum — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ia H'' Drai'),
          (N'Huyện Kon Plông'),
          (N'Huyện Kon Rẫy'),
          (N'Huyện Ngọc Hồi'),
          (N'Huyện Sa Thầy'),
          (N'Huyện Tu Mơ Rông'),
          (N'Huyện Đắk Glei'),
          (N'Huyện Đắk Hà'),
          (N'Huyện Đắk Tô'),
          (N'Thành phố Kon Tum')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Kon Tum'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lai Châu — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Mường Tè'),
          (N'Huyện Nậm Nhùn'),
          (N'Huyện Phong Thổ'),
          (N'Huyện Sìn Hồ'),
          (N'Huyện Tam Đường'),
          (N'Huyện Than Uyên'),
          (N'Huyện Tân Uyên'),
          (N'Thành phố Lai Châu')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lai Châu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Long An — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bến Lức'),
          (N'Huyện Châu Thành'),
          (N'Huyện Cần Giuộc'),
          (N'Huyện Cần Đước'),
          (N'Huyện Mộc Hóa'),
          (N'Huyện Thạnh Hóa'),
          (N'Huyện Thủ Thừa'),
          (N'Huyện Tân Hưng'),
          (N'Huyện Tân Thạnh'),
          (N'Huyện Tân Trụ'),
          (N'Huyện Vĩnh Hưng'),
          (N'Huyện Đức Huệ'),
          (N'Huyện Đức Hòa'),
          (N'Thành phố Tân An'),
          (N'Thị xã Kiến Tường')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Long An'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lào Cai — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bát Xát'),
          (N'Huyện Bảo Thắng'),
          (N'Huyện Bảo Yên'),
          (N'Huyện Bắc Hà'),
          (N'Huyện Mường Khương'),
          (N'Huyện Si Ma Cai'),
          (N'Huyện Văn Bàn'),
          (N'Thành phố Lào Cai'),
          (N'Thị xã Sa Pa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lào Cai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lâm Đồng — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bảo Lâm'),
          (N'Huyện Di Linh'),
          (N'Huyện Lâm Hà'),
          (N'Huyện Lạc Dương'),
          (N'Huyện Đam Rông'),
          (N'Huyện Đơn Dương'),
          (N'Huyện Đạ Huoai'),
          (N'Huyện Đức Trọng'),
          (N'Thành phố Bảo Lộc'),
          (N'Thành phố Đà Lạt')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lâm Đồng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lạng Sơn — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Gia'),
          (N'Huyện Bắc Sơn'),
          (N'Huyện Cao Lộc'),
          (N'Huyện Chi Lăng'),
          (N'Huyện Hữu Lũng'),
          (N'Huyện Lộc Bình'),
          (N'Huyện Tràng Định'),
          (N'Huyện Văn Lãng'),
          (N'Huyện Văn Quan'),
          (N'Huyện Đình Lập'),
          (N'Thành phố Lạng Sơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lạng Sơn'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Nam Định — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Giao Thủy'),
          (N'Huyện Hải Hậu'),
          (N'Huyện Nam Trực'),
          (N'Huyện Nghĩa Hưng'),
          (N'Huyện Trực Ninh'),
          (N'Huyện Vụ Bản'),
          (N'Huyện Xuân Trường'),
          (N'Huyện Ý Yên'),
          (N'Thành phố Nam Định')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Nam Định'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Nghệ An — 20 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Anh Sơn'),
          (N'Huyện Con Cuông'),
          (N'Huyện Diễn Châu'),
          (N'Huyện Hưng Nguyên'),
          (N'Huyện Kỳ Sơn'),
          (N'Huyện Nam Đàn'),
          (N'Huyện Nghi Lộc'),
          (N'Huyện Nghĩa Đàn'),
          (N'Huyện Quế Phong'),
          (N'Huyện Quỳ Châu'),
          (N'Huyện Quỳ Hợp'),
          (N'Huyện Quỳnh Lưu'),
          (N'Huyện Thanh Chương'),
          (N'Huyện Tân Kỳ'),
          (N'Huyện Tương Dương'),
          (N'Huyện Yên Thành'),
          (N'Huyện Đô Lương'),
          (N'Thành phố Vinh'),
          (N'Thị xã Hoàng Mai'),
          (N'Thị xã Thái Hoà')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Nghệ An'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Ninh Bình — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Gia Viễn'),
          (N'Huyện Kim Sơn'),
          (N'Huyện Nho Quan'),
          (N'Huyện Yên Khánh'),
          (N'Huyện Yên Mô'),
          (N'Thành phố Hoa Lư'),
          (N'Thành phố Tam Điệp')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Ninh Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Ninh Thuận — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bác Ái'),
          (N'Huyện Ninh Hải'),
          (N'Huyện Ninh Phước'),
          (N'Huyện Ninh Sơn'),
          (N'Huyện Thuận Bắc'),
          (N'Huyện Thuận Nam'),
          (N'Thành phố Phan Rang - Tháp Chàm')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Ninh Thuận'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Phú Thọ — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cẩm Khê'),
          (N'Huyện Hạ Hoà'),
          (N'Huyện Lâm Thao'),
          (N'Huyện Phù Ninh'),
          (N'Huyện Tam Nông'),
          (N'Huyện Thanh Ba'),
          (N'Huyện Thanh Sơn'),
          (N'Huyện Thanh Thuỷ'),
          (N'Huyện Tân Sơn'),
          (N'Huyện Yên Lập'),
          (N'Huyện Đoan Hùng'),
          (N'Thành phố Việt Trì'),
          (N'Thị xã Phú Thọ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Phú Thọ'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Phú Yên — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Phú Hoà'),
          (N'Huyện Sông Hinh'),
          (N'Huyện Sơn Hòa'),
          (N'Huyện Tuy An'),
          (N'Huyện Tây Hoà'),
          (N'Huyện Đồng Xuân'),
          (N'Thành phố Tuy Hoà'),
          (N'Thị xã Sông Cầu'),
          (N'Thị xã Đông Hòa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Phú Yên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Bình — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bố Trạch'),
          (N'Huyện Lệ Thủy'),
          (N'Huyện Minh Hóa'),
          (N'Huyện Quảng Ninh'),
          (N'Huyện Quảng Trạch'),
          (N'Huyện Tuyên Hóa'),
          (N'Thành Phố Đồng Hới'),
          (N'Thị xã Ba Đồn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Nam — 17 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Trà My'),
          (N'Huyện Duy Xuyên'),
          (N'Huyện Hiệp Đức'),
          (N'Huyện Nam Giang'),
          (N'Huyện Nam Trà My'),
          (N'Huyện Núi Thành'),
          (N'Huyện Phú Ninh'),
          (N'Huyện Phước Sơn'),
          (N'Huyện Quế Sơn'),
          (N'Huyện Thăng Bình'),
          (N'Huyện Tiên Phước'),
          (N'Huyện Tây Giang'),
          (N'Huyện Đông Giang'),
          (N'Huyện Đại Lộc'),
          (N'Thành phố Hội An'),
          (N'Thành phố Tam Kỳ'),
          (N'Thị xã Điện Bàn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Nam'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Ngãi — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Tơ'),
          (N'Huyện Bình Sơn'),
          (N'Huyện Lý Sơn'),
          (N'Huyện Minh Long'),
          (N'Huyện Mộ Đức'),
          (N'Huyện Nghĩa Hành'),
          (N'Huyện Sơn Hà'),
          (N'Huyện Sơn Tây'),
          (N'Huyện Sơn Tịnh'),
          (N'Huyện Trà Bồng'),
          (N'Huyện Tư Nghĩa'),
          (N'Thành phố Quảng Ngãi'),
          (N'Thị xã Đức Phổ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Ngãi'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Ninh — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Chẽ'),
          (N'Huyện Bình Liêu'),
          (N'Huyện Cô Tô'),
          (N'Huyện Hải Hà'),
          (N'Huyện Tiên Yên'),
          (N'Huyện Vân Đồn'),
          (N'Huyện Đầm Hà'),
          (N'Thành phố Cẩm Phả'),
          (N'Thành phố Hạ Long'),
          (N'Thành phố Móng Cái'),
          (N'Thành phố Uông Bí'),
          (N'Thành phố Đông Triều'),
          (N'Thị xã Quảng Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Trị — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cam Lộ'),
          (N'Huyện Cồn Cỏ'),
          (N'Huyện Gio Linh'),
          (N'Huyện Hướng Hóa'),
          (N'Huyện Hải Lăng'),
          (N'Huyện Triệu Phong'),
          (N'Huyện Vĩnh Linh'),
          (N'Huyện Đa Krông'),
          (N'Thành phố Đông Hà'),
          (N'Thị xã Quảng Trị')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Trị'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Sóc Trăng — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Cù Lao Dung'),
          (N'Huyện Kế Sách'),
          (N'Huyện Long Phú'),
          (N'Huyện Mỹ Tú'),
          (N'Huyện Mỹ Xuyên'),
          (N'Huyện Thạnh Trị'),
          (N'Huyện Trần Đề'),
          (N'Thành phố Sóc Trăng'),
          (N'Thị xã Ngã Năm'),
          (N'Thị xã Vĩnh Châu')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Sóc Trăng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Sơn La — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Yên'),
          (N'Huyện Mai Sơn'),
          (N'Huyện Mường La'),
          (N'Huyện Mộc Châu'),
          (N'Huyện Phù Yên'),
          (N'Huyện Quỳnh Nhai'),
          (N'Huyện Sông Mã'),
          (N'Huyện Sốp Cộp'),
          (N'Huyện Thuận Châu'),
          (N'Huyện Vân Hồ'),
          (N'Huyện Yên Châu'),
          (N'Thành phố Sơn La')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Sơn La'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thanh Hóa — 26 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bá Thước'),
          (N'Huyện Cẩm Thủy'),
          (N'Huyện Hoằng Hóa'),
          (N'Huyện Hà Trung'),
          (N'Huyện Hậu Lộc'),
          (N'Huyện Lang Chánh'),
          (N'Huyện Mường Lát'),
          (N'Huyện Nga Sơn'),
          (N'Huyện Ngọc Lặc'),
          (N'Huyện Như Thanh'),
          (N'Huyện Như Xuân'),
          (N'Huyện Nông Cống'),
          (N'Huyện Quan Hóa'),
          (N'Huyện Quan Sơn'),
          (N'Huyện Quảng Xương'),
          (N'Huyện Thiệu Hóa'),
          (N'Huyện Thường Xuân'),
          (N'Huyện Thạch Thành'),
          (N'Huyện Thọ Xuân'),
          (N'Huyện Triệu Sơn'),
          (N'Huyện Vĩnh Lộc'),
          (N'Huyện Yên Định'),
          (N'Thành phố Sầm Sơn'),
          (N'Thành phố Thanh Hóa'),
          (N'Thị xã Bỉm Sơn'),
          (N'Thị xã Nghi Sơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thanh Hóa'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thái Bình — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hưng Hà'),
          (N'Huyện Kiến Xương'),
          (N'Huyện Quỳnh Phụ'),
          (N'Huyện Thái Thụy'),
          (N'Huyện Tiền Hải'),
          (N'Huyện Vũ Thư'),
          (N'Huyện Đông Hưng'),
          (N'Thành phố Thái Bình')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thái Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thái Nguyên — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Phú Bình'),
          (N'Huyện Phú Lương'),
          (N'Huyện Võ Nhai'),
          (N'Huyện Đại Từ'),
          (N'Huyện Định Hóa'),
          (N'Huyện Đồng Hỷ'),
          (N'Thành phố Phổ Yên'),
          (N'Thành phố Sông Công'),
          (N'Thành phố Thái Nguyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thái Nguyên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tiền Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cai Lậy'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Gạo'),
          (N'Huyện Cái Bè'),
          (N'Huyện Gò Công Tây'),
          (N'Huyện Gò Công Đông'),
          (N'Huyện Tân Phú Đông'),
          (N'Huyện Tân Phước'),
          (N'Thành phố Gò Công'),
          (N'Thành phố Mỹ Tho'),
          (N'Thị xã Cai Lậy')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tiền Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Trà Vinh — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Càng Long'),
          (N'Huyện Cầu Kè'),
          (N'Huyện Cầu Ngang'),
          (N'Huyện Duyên Hải'),
          (N'Huyện Tiểu Cần'),
          (N'Huyện Trà Cú'),
          (N'Thành phố Trà Vinh'),
          (N'Thị xã Duyên Hải')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Trà Vinh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tuyên Quang — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Chiêm Hóa'),
          (N'Huyện Hàm Yên'),
          (N'Huyện Lâm Bình'),
          (N'Huyện Na Hang'),
          (N'Huyện Sơn Dương'),
          (N'Huyện Yên Sơn'),
          (N'Thành phố Tuyên Quang')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tuyên Quang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tây Ninh — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bến Cầu'),
          (N'Huyện Châu Thành'),
          (N'Huyện Dương Minh Châu'),
          (N'Huyện Gò Dầu'),
          (N'Huyện Tân Biên'),
          (N'Huyện Tân Châu'),
          (N'Thành phố Tây Ninh'),
          (N'Thị xã Hòa Thành'),
          (N'Thị xã Trảng Bàng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tây Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Vĩnh Long — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Tân'),
          (N'Huyện Long Hồ'),
          (N'Huyện Mang Thít'),
          (N'Huyện Tam Bình'),
          (N'Huyện Trà Ôn'),
          (N'Huyện Vũng Liêm'),
          (N'Thành phố Vĩnh Long'),
          (N'Thị xã Bình Minh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Vĩnh Long'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Vĩnh Phúc — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Xuyên'),
          (N'Huyện Lập Thạch'),
          (N'Huyện Sông Lô'),
          (N'Huyện Tam Dương'),
          (N'Huyện Tam Đảo'),
          (N'Huyện Vĩnh Tường'),
          (N'Huyện Yên Lạc'),
          (N'Thành phố Phúc Yên'),
          (N'Thành phố Vĩnh Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Vĩnh Phúc'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Yên Bái — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Lục Yên'),
          (N'Huyện Mù Căng Chải'),
          (N'Huyện Trạm Tấu'),
          (N'Huyện Trấn Yên'),
          (N'Huyện Văn Chấn'),
          (N'Huyện Văn Yên'),
          (N'Huyện Yên Bình'),
          (N'Thành phố Yên Bái'),
          (N'Thị xã Nghĩa Lộ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Yên Bái'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Điện Biên — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Mường Chà'),
          (N'Huyện Mường Nhé'),
          (N'Huyện Mường Ảng'),
          (N'Huyện Nậm Pồ'),
          (N'Huyện Tuần Giáo'),
          (N'Huyện Tủa Chùa'),
          (N'Huyện Điện Biên'),
          (N'Huyện Điện Biên Đông'),
          (N'Thành phố Điện Biên Phủ'),
          (N'Thị xã Mường Lay')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Điện Biên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đắk Lắk — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Buôn Đôn'),
          (N'Huyện Cư Kuin'),
          (N'Huyện Cư M''gar'),
          (N'Huyện Ea H''leo'),
          (N'Huyện Ea Kar'),
          (N'Huyện Ea Súp'),
          (N'Huyện Krông A Na'),
          (N'Huyện Krông Bông'),
          (N'Huyện Krông Búk'),
          (N'Huyện Krông Năng'),
          (N'Huyện Krông Pắc'),
          (N'Huyện Lắk'),
          (N'Huyện M''Đrắk'),
          (N'Thành phố Buôn Ma Thuột'),
          (N'Thị xã Buôn Hồ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đắk Lắk'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đắk Nông — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cư Jút'),
          (N'Huyện Krông Nô'),
          (N'Huyện Tuy Đức'),
          (N'Huyện Đăk Glong'),
          (N'Huyện Đắk Mil'),
          (N'Huyện Đắk R''Lấp'),
          (N'Huyện Đắk Song'),
          (N'Thành phố Gia Nghĩa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đắk Nông'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đồng Nai — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cẩm Mỹ'),
          (N'Huyện Long Thành'),
          (N'Huyện Nhơn Trạch'),
          (N'Huyện Thống Nhất'),
          (N'Huyện Trảng Bom'),
          (N'Huyện Tân Phú'),
          (N'Huyện Vĩnh Cửu'),
          (N'Huyện Xuân Lộc'),
          (N'Huyện Định Quán'),
          (N'Thành phố Biên Hòa'),
          (N'Thành phố Long Khánh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đồng Nai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đồng Tháp — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cao Lãnh'),
          (N'Huyện Châu Thành'),
          (N'Huyện Hồng Ngự'),
          (N'Huyện Lai Vung'),
          (N'Huyện Lấp Vò'),
          (N'Huyện Tam Nông'),
          (N'Huyện Thanh Bình'),
          (N'Huyện Tháp Mười'),
          (N'Huyện Tân Hồng'),
          (N'Thành phố Cao Lãnh'),
          (N'Thành phố Hồng Ngự'),
          (N'Thành phố Sa Đéc')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đồng Tháp'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

GO

DECLARE @t INT = (SELECT COUNT(*) FROM provinces);
DECLARE @q INT = (SELECT COUNT(*) FROM districts);
PRINT N'Migration 17: ' + CAST(@t AS NVARCHAR) + N' tinh/thanh, '
    + CAST(@q AS NVARCHAR) + N' quan/huyen.';
IF @t < 63 THROW 50017, N'Migration 17: thieu tinh — co the chua dung -f 65001.', 1;
GO
GO

/* ============================================================================
   18_chi_muc_thong_bao.sql
   Chi muc man thong bao
============================================================================ */
GO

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
GO

/* ============================================================================
   19_tieng_viet_co_dau.sql
   Tra lai dau tieng Viet cho du lieu cu
============================================================================ */
GO

/* ============================================================================
   19 - Tra lai dau tieng Viet cho du lieu seed

   Tep 02_seed_data.sql duoc viet KHONG DAU ngay tu dau: ca tep khong co lay
   mot ky tu nao ngoai ASCII. Vi vay moi man hinh lay du lieu tu seed deu hien
   ra chu khong dau — "Cham soc nguoi cao tuoi", "Le Van An", "Dieu duong
   vien" — trong khi toan bo chuoi trong ma nguon ung dung deu co dau day du.

   Tep 02_seed_data.sql cung da duoc sua rieng, de lan dung lai co so du lieu
   sau nay dung ngay tu dau. Migration nay sua du lieu DANG CO.

   CHAY LAI BAO NHIEU LAN CUNG DUOC:
     - bang co ma on dinh thi doi chieu theo ma
     - bang khong co ma thi doi chieu theo dung chuoi cu, nen sau lan dau
       khong con dong nao khop

   PHAI CHAY VOI -f 65001, neu khong sqlcmd se doc tep theo bang ma he thong
   va chinh cac dau tieng Viet trong tep nay se bi hong khi nap vao.

   Chay bang:
     sqlcmd -S localhost -d <ten_CSDL> -E -b -f 65001 -i 19_tieng_viet_co_dau.sql

   CO Y KHONG CO "USE HomeCareDB" o day: cau USE ben trong tep se de len tham
   so -d, nen tep chay vao dung mot CSDL bat ke nguoi chay go gi.
============================================================================ */
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
GO

DECLARE @n INT = 0;


/* ---------- Doi chieu theo ma on dinh ---------- */
UPDATE roles SET role_name = N'Quản trị hệ thống' WHERE role_code = N'ADMIN' AND role_name <> N'Quản trị hệ thống';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Quản lý toàn bộ hệ thống' WHERE role_code = N'ADMIN' AND description <> N'Quản lý toàn bộ hệ thống';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Điều phối viên' WHERE role_code = N'COORDINATOR' AND role_name <> N'Điều phối viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên' WHERE role_code = N'COORDINATOR' AND description <> N'Tiếp nhận người bệnh, tạo lịch, phân công điều dưỡng viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Điều dưỡng viên' WHERE role_code = N'CAREGIVER' AND role_name <> N'Điều dưỡng viên';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Nhận ca, chăm sóc, ghi nhận kết quả' WHERE role_code = N'CAREGIVER' AND description <> N'Nhận ca, chăm sóc, ghi nhận kết quả';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET role_name = N'Người nhà' WHERE role_code = N'FAMILY' AND role_name <> N'Người nhà';
SET @n = @n + @@ROWCOUNT;
UPDATE roles SET description = N'Theo dõi lịch và tình trạng chăm sóc' WHERE role_code = N'FAMILY' AND description <> N'Theo dõi lịch và tình trạng chăm sóc';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc người cao tuổi' WHERE skill_code = N'ELDERLY_CARE' AND skill_name <> N'Chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc người bệnh đột quỵ' WHERE skill_code = N'STROKE_CARE' AND skill_name <> N'Chăm sóc người bệnh đột quỵ';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Hỗ trợ vệ sinh cá nhân' WHERE skill_code = N'PERSONAL_HYGIENE' AND skill_name <> N'Hỗ trợ vệ sinh cá nhân';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Hỗ trợ vận động' WHERE skill_code = N'MOBILITY_ASSIST' AND skill_name <> N'Hỗ trợ vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Chăm sóc sau phẫu thuật' WHERE skill_code = N'POST_SURGERY' AND skill_name <> N'Chăm sóc sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE skills SET skill_name = N'Sơ cứu cơ bản' WHERE skill_code = N'FIRST_AID' AND skill_name <> N'Sơ cứu cơ bản';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc cơ bản' WHERE service_code = N'BASIC_CARE' AND service_name <> N'Chăm sóc cơ bản';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Hỗ trợ sinh hoạt hằng ngày' WHERE service_code = N'BASIC_CARE' AND description <> N'Hỗ trợ sinh hoạt hằng ngày';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc người cao tuổi' WHERE service_code = N'ELDERLY_CARE' AND service_name <> N'Chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Chăm sóc chuyên biệt người cao tuổi' WHERE service_code = N'ELDERLY_CARE' AND description <> N'Chăm sóc chuyên biệt người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc sau phẫu thuật' WHERE service_code = N'POST_SURGERY' AND service_name <> N'Chăm sóc sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Theo dõi hồi phục sau mổ' WHERE service_code = N'POST_SURGERY' AND description <> N'Theo dõi hồi phục sau mổ';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Phục hồi chức năng' WHERE service_code = N'REHAB' AND service_name <> N'Phục hồi chức năng';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Hỗ trợ bài tập phục hồi' WHERE service_code = N'REHAB' AND description <> N'Hỗ trợ bài tập phục hồi';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET service_name = N'Chăm sóc ban đêm' WHERE service_code = N'NIGHT_CARE' AND service_name <> N'Chăm sóc ban đêm';
SET @n = @n + @@ROWCOUNT;
UPDATE service_types SET description = N'Trực đêm tại nhà' WHERE service_code = N'NIGHT_CARE' AND description <> N'Trực đêm tại nhà';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Vận động' WHERE domain_code = N'MOBILITY' AND domain_name <> N'Vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Tắm rửa' WHERE domain_code = N'BATHING' AND domain_name <> N'Tắm rửa';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Ăn uống' WHERE domain_code = N'EATING' AND domain_name <> N'Ăn uống';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Mặc quần áo' WHERE domain_code = N'DRESSING' AND domain_name <> N'Mặc quần áo';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Vệ sinh' WHERE domain_code = N'TOILETING' AND domain_name <> N'Vệ sinh';
SET @n = @n + @@ROWCOUNT;
UPDATE adl_domains SET domain_name = N'Uống thuốc' WHERE domain_code = N'MEDICATION' AND domain_name <> N'Uống thuốc';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Quản trị viên' WHERE username = N'admin' AND full_name <> N'Quản trị viên';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'12 Lê Lợi' WHERE username = N'admin' AND address_line <> N'12 Lê Lợi';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Nguyễn Thị Diệu' WHERE username = N'dieuphoi1' AND full_name <> N'Nguyễn Thị Diệu';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'34 Hai Bà Trưng' WHERE username = N'dieuphoi1' AND address_line <> N'34 Hai Bà Trưng';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Lê Văn An' WHERE username = N'cg_an' AND full_name <> N'Lê Văn An';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'56 Xô Viết Nghệ Tĩnh' WHERE username = N'cg_an' AND address_line <> N'56 Xô Viết Nghệ Tĩnh';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Trần Thị Bình' WHERE username = N'cg_binh' AND full_name <> N'Trần Thị Bình';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Phạm Văn Cường' WHERE username = N'cg_cuong' AND full_name <> N'Phạm Văn Cường';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'90 Nguyễn Trãi' WHERE username = N'cg_cuong' AND address_line <> N'90 Nguyễn Trãi';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET full_name = N'Nguyễn Thị Hoa' WHERE username = N'nn_hoa' AND full_name <> N'Nguyễn Thị Hoa';
SET @n = @n + @@ROWCOUNT;
UPDATE users SET address_line = N'11 Võ Thị Sáu' WHERE username = N'nn_hoa' AND address_line <> N'11 Võ Thị Sáu';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Kinh nghiệm chăm sóc người cao tuổi' WHERE caregiver_code = N'CG0001' AND bio <> N'Kinh nghiệm chăm sóc người cao tuổi';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Chuyên hỗ trợ vệ sinh, vận động' WHERE caregiver_code = N'CG0002' AND bio <> N'Chuyên hỗ trợ vệ sinh, vận động';
SET @n = @n + @@ROWCOUNT;
UPDATE caregivers SET bio = N'Điều dưỡng sau phẫu thuật' WHERE caregiver_code = N'CG0003' AND bio <> N'Điều dưỡng sau phẫu thuật';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET full_name = N'Nguyễn Văn Tâm' WHERE patient_code = N'BN000001' AND full_name <> N'Nguyễn Văn Tâm';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET address_line = N'25 Điện Biên Phủ' WHERE patient_code = N'BN000001' AND address_line <> N'25 Điện Biên Phủ';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET full_name = N'Trần Thị Lan' WHERE patient_code = N'BN000002' AND full_name <> N'Trần Thị Lan';
SET @n = @n + @@ROWCOUNT;
UPDATE patients SET address_line = N'47 Cách Mạng Tháng Tám' WHERE patient_code = N'BN000002' AND address_line <> N'47 Cách Mạng Tháng Tám';
SET @n = @n + @@ROWCOUNT;

/* ---------- Doi chieu theo dung chuoi cu ---------- */
UPDATE caregiver_status_history SET reason = N'Khởi tạo hồ sơ' WHERE reason = N'Khoi tao ho so';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET certificate_name = N'Chứng chỉ điều dưỡng' WHERE certificate_name = N'Chung chi dieu duong';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET certificate_name = N'Chứng chỉ sơ cứu nâng cao' WHERE certificate_name = N'Chung chi so cuu nang cao';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET issued_by = N'Trường Cao đẳng Y tế' WHERE issued_by = N'Truong CD Y te';
SET @n = @n + @@ROWCOUNT;
UPDATE caregiver_certificates SET issued_by = N'Hội Chữ thập đỏ' WHERE issued_by = N'Hoi Chu thap do';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Nguyễn Thị Hoa' WHERE full_name = N'Nguyen Thi Hoa';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Nguyễn Văn Long' WHERE full_name = N'Nguyen Van Long';
SET @n = @n + @@ROWCOUNT;
UPDATE patient_contacts SET full_name = N'Trần Văn Nam' WHERE full_name = N'Tran Van Nam';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessments SET summary = N'Người bệnh cần hỗ trợ vận động và vệ sinh cá nhân.' WHERE summary = N'Nguoi benh can ho tro van dong va ve sinh ca nhan.';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessment_items SET note = N'Đi lại cần người dìu' WHERE note = N'Di lai can nguoi dua';
SET @n = @n + @@ROWCOUNT;
UPDATE care_assessment_items SET note = N'Cần nhắc nhở giờ uống thuốc' WHERE note = N'Can nhac nho gio uong thuoc';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Tiếp nhận yêu cầu' WHERE note = N'Tiep nhan yeu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Đánh giá nhu cầu' WHERE note = N'Danh gia nhu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Duyệt yêu cầu' WHERE note = N'Duyet yeu cau';
SET @n = @n + @@ROWCOUNT;
UPDATE service_request_status_history SET note = N'Đã lên lịch tháng 9' WHERE note = N'Da len lich thang 9';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plans SET goal = N'Duy trì vận động, hỗ trợ sinh hoạt hằng ngày' WHERE goal = N'Duy tri van dong, ho tro sinh hoat hang ngay';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Hỗ trợ ăn uống' WHERE task_name = N'Ho tro an uong';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Hỗ trợ tắm rửa' WHERE task_name = N'Ho tro tam rua';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Đo huyết áp' WHERE task_name = N'Do huyet ap';
SET @n = @n + @@ROWCOUNT;
UPDATE care_plan_tasks SET task_name = N'Bài tập vận động' WHERE task_name = N'Bai tap van dong';
SET @n = @n + @@ROWCOUNT;

PRINT N'Migration 19: da sua ' + CAST(@n AS NVARCHAR(10)) + N' gia tri.';
GO
GO

/* ========================================================================= */
PRINT N'HomeCareDB: da dung xong toan bo luoc do va du lieu mau.';
GO
