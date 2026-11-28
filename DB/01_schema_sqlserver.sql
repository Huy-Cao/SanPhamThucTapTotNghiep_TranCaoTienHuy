/* =========================================================================
   HOME HEALTHCARE CARE OPERATIONS - DATABASE SCHEMA (SQL Server)
   File   : 01_schema_sqlserver.sql
   Engine : SQL Server 2019+
   Note   : Chay tren DB rong. Thu tu tao bang da theo dung phu thuoc FK.
   ========================================================================= */

IF DB_ID('HomeCareDB') IS NULL
    CREATE DATABASE HomeCareDB;
GO
USE HomeCareDB;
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
