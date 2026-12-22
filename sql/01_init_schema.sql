-- =====================================================================
-- BossAI 智能招聘平台 —— PostgreSQL 初始化 DDL
-- 版本: v1.0   数据库: PostgreSQL 14+   字符集: UTF8   时区: Asia/Shanghai
-- 说明:
--   1) 共 8 个 Schema、63 张表：boss_user(9) boss_job(6) boss_resume(8)
--      boss_application(5) boss_im(4) boss_notification(4) boss_payment(6) boss_ops(21)
--   2) 金额单位：分(int)；时间：timestamptz；逻辑删除：deleted smallint 0/1
--   3) 敏感/隐私字段采用 *_cipher(AES-256-GCM) + *_hash(HMAC-SHA256) 双列
--   4) 初始化执行：psql -U postgres -d boss_ai -f 01_init_schema.sql
-- =====================================================================

SET client_encoding = 'UTF8';
SET TIME ZONE 'Asia/Shanghai';

CREATE SCHEMA IF NOT EXISTS boss_user;
CREATE SCHEMA IF NOT EXISTS boss_job;
CREATE SCHEMA IF NOT EXISTS boss_resume;
CREATE SCHEMA IF NOT EXISTS boss_application;
CREATE SCHEMA IF NOT EXISTS boss_im;
CREATE SCHEMA IF NOT EXISTS boss_notification;
CREATE SCHEMA IF NOT EXISTS boss_payment;
CREATE SCHEMA IF NOT EXISTS boss_ops;
CREATE SCHEMA IF NOT EXISTS boss_file;

-- 通用 updated_at 触发器函数
CREATE OR REPLACE FUNCTION public.boss_set_updated_at()
RETURNS trigger AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =====================================================================
-- 1. Schema: boss_user（用户 / 招聘者 / 企业 / 认证）
-- =====================================================================

-- 1.1 用户主表（求职者与招聘者共用）
CREATE TABLE boss_user.u_user (
    id                bigserial PRIMARY KEY,
    user_no           varchar(32)  NOT NULL,
    phone_cipher      varchar(128) NOT NULL,
    phone_hash        varchar(64)  NOT NULL,
    password          varchar(100),
    nickname          varchar(64)  NOT NULL DEFAULT '',
    avatar            varchar(500) NOT NULL DEFAULT '',
    gender            smallint     NOT NULL DEFAULT 0,
    birth_year        smallint,
    real_name_cipher  varchar(128),
    id_card_cipher    varchar(128),
    id_card_hash      varchar(64),
    real_name_status  smallint     NOT NULL DEFAULT 0,
    cancel_apply_at   timestamptz,
    cancel_effective_at timestamptz,
    status            smallint     NOT NULL DEFAULT 0,
    ban_until         timestamptz,
    register_channel  varchar(20)  NOT NULL DEFAULT 'app',
    register_ip       varchar(64),
    last_login_at     timestamptz,
    last_login_ip     varchar(64),
    last_active_at    timestamptz,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now(),
    deleted           smallint     NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_u_user_user_no    ON boss_user.u_user (user_no);
CREATE UNIQUE INDEX uk_u_user_phone_hash ON boss_user.u_user (phone_hash);
CREATE INDEX idx_u_user_status  ON boss_user.u_user (status);
CREATE INDEX idx_u_user_active  ON boss_user.u_user (last_active_at DESC);

-- 1.2 求职者资料
CREATE TABLE boss_user.u_user_profile (
    user_id               bigint PRIMARY KEY,
    current_city_code     varchar(12),
    work_years_code       varchar(8)   NOT NULL DEFAULT '0',
    highest_degree_code   varchar(8)   NOT NULL DEFAULT '0',
    job_status            smallint     NOT NULL DEFAULT 0,
    job_status_updated_at timestamptz,
    self_intro            varchar(1000) NOT NULL DEFAULT '',
    advantage             varchar(1000) NOT NULL DEFAULT '',
    updated_at            timestamptz  NOT NULL DEFAULT now()
);

-- 1.3 用户设置（隐私 / 通知 / 屏蔽企业）
CREATE TABLE boss_user.u_user_setting (
    user_id              bigint PRIMARY KEY,
    hide_online          smallint NOT NULL DEFAULT 0,
    resume_visibility    smallint NOT NULL DEFAULT 1,
    notify_im            smallint NOT NULL DEFAULT 1,
    notify_push          smallint NOT NULL DEFAULT 1,
    notify_sms           smallint NOT NULL DEFAULT 1,
    notify_marketing     smallint NOT NULL DEFAULT 0,
    blocked_company_ids  jsonb    NOT NULL DEFAULT '[]'::jsonb,
    updated_at           timestamptz NOT NULL DEFAULT now()
);

-- 1.4 第三方登录绑定
CREATE TABLE boss_user.u_oauth (
    id         bigserial PRIMARY KEY,
    user_id    bigint       NOT NULL,
    provider   varchar(20)  NOT NULL,
    open_id    varchar(128) NOT NULL,
    union_id   varchar(128),
    extra      jsonb        NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_u_oauth_provider_open ON boss_user.u_oauth (provider, open_id);
CREATE INDEX idx_u_oauth_user ON boss_user.u_oauth (user_id);

-- 1.5 用户登录日志
CREATE TABLE boss_user.u_login_log (
    id         bigserial PRIMARY KEY,
    user_id    bigint,
    user_type  varchar(16) NOT NULL DEFAULT 'user',
    account    varchar(64),
    login_type varchar(20) NOT NULL DEFAULT 'sms',
    client     varchar(16) NOT NULL DEFAULT 'app',
    ip         varchar(64),
    ua         varchar(500),
    status     smallint    NOT NULL DEFAULT 1,
    msg        varchar(200),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_u_login_log_user ON boss_user.u_login_log (user_id, created_at DESC);
CREATE INDEX idx_u_login_log_time ON boss_user.u_login_log (created_at DESC);

-- 1.6 招聘者身份（一个用户最多一个招聘者身份，可切换所属企业）
CREATE TABLE boss_user.u_recruiter (
    id                  bigserial PRIMARY KEY,
    user_id             bigint      NOT NULL,
    company_id          bigint,
    real_name           varchar(64) NOT NULL DEFAULT '',
    position_title      varchar(64) NOT NULL DEFAULT '',
    work_email          varchar(128),
    work_email_verified smallint    NOT NULL DEFAULT 0,
    verify_status       smallint    NOT NULL DEFAULT 0,
    status              smallint    NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_u_recruiter_user ON boss_user.u_recruiter (user_id);
CREATE INDEX idx_u_recruiter_company ON boss_user.u_recruiter (company_id);

-- 1.7 企业
CREATE TABLE boss_user.u_company (
    id                   bigserial PRIMARY KEY,
    name                 varchar(128) NOT NULL,
    short_name           varchar(64)  NOT NULL DEFAULT '',
    logo                 varchar(500) NOT NULL DEFAULT '',
    industry_code        varchar(16),
    scale_code           varchar(16),
    stage_code           varchar(16),
    city_code            varchar(12),
    district_code        varchar(12),
    address              varchar(255) NOT NULL DEFAULT '',
    lng                  numeric(10,6),
    lat                  numeric(10,6),
    intro                text         NOT NULL DEFAULT '',
    business_license_no  varchar(64),
    business_license_url varchar(500),
    legal_person         varchar(64),
    registered_capital   varchar(64),
    founded_date         date,
    website              varchar(255),
    benefits             jsonb        NOT NULL DEFAULT '[]'::jsonb,
    photo_urls           jsonb        NOT NULL DEFAULT '[]'::jsonb,
    verify_status        smallint     NOT NULL DEFAULT 0,
    verify_remark        varchar(500),
    verified_at          timestamptz,
    status               smallint     NOT NULL DEFAULT 0,
    created_by           bigint,
    created_at           timestamptz  NOT NULL DEFAULT now(),
    updated_at           timestamptz  NOT NULL DEFAULT now(),
    deleted              smallint     NOT NULL DEFAULT 0
);
CREATE INDEX idx_u_company_verify ON boss_user.u_company (verify_status, created_at DESC);
CREATE INDEX idx_u_company_name   ON boss_user.u_company (name);
CREATE INDEX idx_u_company_city   ON boss_user.u_company (city_code);

-- 1.8 企业成员（团队与角色）
CREATE TABLE boss_user.u_company_member (
    id          bigserial PRIMARY KEY,
    company_id  bigint      NOT NULL,
    user_id     bigint      NOT NULL,
    member_role smallint    NOT NULL DEFAULT 2,
    status      smallint    NOT NULL DEFAULT 0,
    joined_at   timestamptz NOT NULL DEFAULT now(),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_u_company_member ON boss_user.u_company_member (company_id, user_id);
CREATE INDEX idx_u_company_member_user ON boss_user.u_company_member (user_id);

-- 1.9 企业认证审核记录
CREATE TABLE boss_user.u_company_audit (
    id          bigserial PRIMARY KEY,
    company_id  bigint       NOT NULL,
    submit_by   bigint       NOT NULL,
    status      smallint     NOT NULL DEFAULT 1,
    snapshot    jsonb        NOT NULL,
    reviewer_id bigint,
    remark      varchar(500),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    reviewed_at timestamptz
);
CREATE INDEX idx_u_company_audit_company ON boss_user.u_company_audit (company_id, created_at DESC);
CREATE INDEX idx_u_company_audit_status  ON boss_user.u_company_audit (status, created_at);

-- =====================================================================
-- 2. Schema: boss_job（职位）
-- =====================================================================

-- 2.1 职位分类（二级）
CREATE TABLE boss_job.job_category (
    id         bigserial PRIMARY KEY,
    parent_id  bigint      NOT NULL DEFAULT 0,
    code       varchar(32) NOT NULL,
    name       varchar(64) NOT NULL,
    level      smallint    NOT NULL DEFAULT 1,
    icon       varchar(255),
    sort       int         NOT NULL DEFAULT 0,
    status     smallint    NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_job_category_code ON boss_job.job_category (code);

-- 2.2 职位主表
CREATE TABLE boss_job.job (
    id             bigserial PRIMARY KEY,
    job_no         varchar(32)   NOT NULL,
    company_id     bigint        NOT NULL,
    recruiter_id   bigint        NOT NULL,
    publisher_id   bigint        NOT NULL,
    title          varchar(100)  NOT NULL,
    category_id    bigint        NOT NULL,
    salary_min     int           NOT NULL,
    salary_max     int           NOT NULL,
    salary_months  smallint      NOT NULL DEFAULT 12,
    city_code      varchar(12)   NOT NULL,
    district_code  varchar(12),
    business_area  varchar(64),
    address        varchar(255)  NOT NULL DEFAULT '',
    lng            numeric(10,6),
    lat            numeric(10,6),
    experience_code varchar(8)   NOT NULL DEFAULT '0',
    degree_code    varchar(8)    NOT NULL DEFAULT '0',
    job_type       smallint      NOT NULL DEFAULT 1,
    headcount      smallint      NOT NULL DEFAULT 1,
    description    text          NOT NULL,
    benefits       jsonb         NOT NULL DEFAULT '[]'::jsonb,
    status         smallint      NOT NULL DEFAULT 0,
    audit_remark   varchar(500),
    online_at      timestamptz,
    expire_at      timestamptz,
    refresh_at     timestamptz,
    top_until      timestamptz,
    urgent_until   timestamptz,
    view_count     int           NOT NULL DEFAULT 0,
    chat_count     int           NOT NULL DEFAULT 0,
    apply_count    int           NOT NULL DEFAULT 0,
    favorite_count int           NOT NULL DEFAULT 0,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    deleted        smallint      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_job_no ON boss_job.job (job_no);
CREATE INDEX idx_job_recruit_list ON boss_job.job (recruiter_id, status, refresh_at DESC);
CREATE INDEX idx_job_company      ON boss_job.job (company_id, status);
CREATE INDEX idx_job_city_cat     ON boss_job.job (city_code, category_id, status);
CREATE INDEX idx_job_status_sort  ON boss_job.job (status, refresh_at DESC);
CREATE INDEX idx_job_expire       ON boss_job.job (expire_at) WHERE status = 2 AND deleted = 0;

-- 2.3 职位审核/状态流水
CREATE TABLE boss_job.job_audit_log (
    id            bigserial PRIMARY KEY,
    job_id        bigint      NOT NULL,
    action        varchar(24) NOT NULL,
    operator_type smallint    NOT NULL,
    operator_id   bigint,
    remark        varchar(500),
    snapshot      jsonb,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_job_audit_log_job ON boss_job.job_audit_log (job_id, created_at DESC);

-- 2.4 职位收藏
CREATE TABLE boss_job.job_favorite (
    id         bigserial PRIMARY KEY,
    user_id    bigint      NOT NULL,
    job_id     bigint      NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_job_favorite ON boss_job.job_favorite (user_id, job_id);
CREATE INDEX idx_job_favorite_job ON boss_job.job_favorite (job_id);

-- 2.5 职位浏览历史（同一用户同一职位仅保留最近一次）
CREATE TABLE boss_job.job_browse_history (
    id         bigserial PRIMARY KEY,
    user_id    bigint      NOT NULL,
    job_id     bigint      NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_job_browse ON boss_job.job_browse_history (user_id, job_id);
CREATE INDEX idx_job_browse_user_time ON boss_job.job_browse_history (user_id, created_at DESC);

-- 2.6 职位刷新记录
CREATE TABLE boss_job.job_refresh_log (
    id           bigserial PRIMARY KEY,
    job_id       bigint      NOT NULL,
    recruiter_id bigint      NOT NULL,
    refresh_type smallint    NOT NULL DEFAULT 1,
    created_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_job_refresh_job ON boss_job.job_refresh_log (job_id, created_at DESC);

-- =====================================================================
-- 3. Schema: boss_resume（简历）
-- =====================================================================

-- 3.1 在线简历主表（与用户一对一）
CREATE TABLE boss_resume.resume (
    id           bigserial PRIMARY KEY,
    user_id      bigint      NOT NULL,
    title        varchar(100) NOT NULL DEFAULT '',
    completeness smallint    NOT NULL DEFAULT 0,
    is_open      smallint    NOT NULL DEFAULT 1,
    top_until    timestamptz,
    refreshed_at timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_resume_user ON boss_resume.resume (user_id);
CREATE INDEX idx_resume_refreshed ON boss_resume.resume (refreshed_at DESC);

-- 3.2 求职意向（期望职位，可多条）
CREATE TABLE boss_resume.resume_intention (
    id          bigserial PRIMARY KEY,
    resume_id   bigint      NOT NULL,
    city_code   varchar(12) NOT NULL,
    category_id bigint      NOT NULL,
    salary_min  int         NOT NULL DEFAULT 0,
    salary_max  int         NOT NULL DEFAULT 0,
    job_type    smallint    NOT NULL DEFAULT 1,
    is_default  smallint    NOT NULL DEFAULT 0,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_intention_resume ON boss_resume.resume_intention (resume_id);
CREATE INDEX idx_resume_intention_cat    ON boss_resume.resume_intention (category_id, city_code);

-- 3.3 教育经历
CREATE TABLE boss_resume.resume_education (
    id           bigserial PRIMARY KEY,
    resume_id    bigint       NOT NULL,
    school       varchar(128) NOT NULL,
    major        varchar(100) NOT NULL DEFAULT '',
    degree_code  varchar(8)   NOT NULL,
    start_ym     varchar(7)   NOT NULL,
    end_ym       varchar(7),
    description  varchar(1000) NOT NULL DEFAULT '',
    sort         int          NOT NULL DEFAULT 0,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_edu_resume ON boss_resume.resume_education (resume_id);

-- 3.4 工作/实习经历
CREATE TABLE boss_resume.resume_work (
    id             bigserial PRIMARY KEY,
    resume_id      bigint       NOT NULL,
    company_name   varchar(128) NOT NULL,
    position_title varchar(100) NOT NULL,
    department     varchar(100) NOT NULL DEFAULT '',
    start_ym       varchar(7)   NOT NULL,
    end_ym         varchar(7),
    is_current     smallint     NOT NULL DEFAULT 0,
    description    text         NOT NULL DEFAULT '',
    sort           int          NOT NULL DEFAULT 0,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_work_resume ON boss_resume.resume_work (resume_id);

-- 3.5 项目经历
CREATE TABLE boss_resume.resume_project (
    id            bigserial PRIMARY KEY,
    resume_id     bigint       NOT NULL,
    project_name  varchar(128) NOT NULL,
    role_name     varchar(64)  NOT NULL DEFAULT '',
    start_ym      varchar(7)   NOT NULL,
    end_ym        varchar(7),
    description   text         NOT NULL DEFAULT '',
    sort          int          NOT NULL DEFAULT 0,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_project_resume ON boss_resume.resume_project (resume_id);

-- 3.6 技能标签
CREATE TABLE boss_resume.resume_skill (
    id         bigserial PRIMARY KEY,
    resume_id  bigint      NOT NULL,
    skill_name varchar(50) NOT NULL,
    level      smallint    NOT NULL DEFAULT 3,
    sort       int         NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_resume_skill ON boss_resume.resume_skill (resume_id, skill_name);

-- 3.7 附件简历
CREATE TABLE boss_resume.resume_attachment (
    id           bigserial PRIMARY KEY,
    resume_id    bigint       NOT NULL,
    user_id      bigint       NOT NULL,
    file_id      bigint       NOT NULL,
    file_name    varchar(255) NOT NULL,
    object_key   varchar(500) NOT NULL,
    file_type    varchar(16)  NOT NULL,
    file_size    int          NOT NULL,
    parse_status smallint     NOT NULL DEFAULT 0,
    parsed_text  text,
    is_default   smallint     NOT NULL DEFAULT 0,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    deleted      smallint     NOT NULL DEFAULT 0
);
CREATE INDEX idx_resume_attachment_resume ON boss_resume.resume_attachment (resume_id, deleted);
CREATE INDEX idx_resume_attachment_user   ON boss_resume.resume_attachment (user_id, deleted);

-- 3.8 简历被查看记录（用于计费去重与求职者"谁看过我"）
CREATE TABLE boss_resume.resume_view_log (
    id          bigserial PRIMARY KEY,
    resume_id   bigint      NOT NULL,
    user_id     bigint      NOT NULL,
    viewer_id   bigint      NOT NULL,
    company_id  bigint,
    job_id      bigint,
    view_type   smallint    NOT NULL DEFAULT 1,
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_view_billing ON boss_resume.resume_view_log (user_id, viewer_id, view_type, created_at DESC);
CREATE INDEX idx_resume_view_resume  ON boss_resume.resume_view_log (resume_id, created_at DESC);

-- 3.9 简历置顶使用记录（top_type: 1 置顶卡 2 会员权益次数）
CREATE TABLE boss_resume.resume_top_log (
    id          bigserial PRIMARY KEY,
    resume_id   bigint      NOT NULL,
    user_id     bigint      NOT NULL,
    top_type    smallint    NOT NULL DEFAULT 1,
    top_until   timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_top_billing ON boss_resume.resume_top_log (user_id, top_type, created_at DESC);

-- =====================================================================
-- 4. Schema: boss_application（投递 / 求职进展 / 面试 / 候选人）
-- =====================================================================

-- 4.1 求职进展（投递/沟通关系，同一职位同一求职者唯一）
CREATE TABLE boss_application.app_application (
    id                bigserial PRIMARY KEY,
    application_no    varchar(32)  NOT NULL,
    job_id            bigint       NOT NULL,
    company_id        bigint       NOT NULL,
    recruiter_id      bigint       NOT NULL,
    user_id           bigint       NOT NULL,
    resume_id         bigint,
    source            smallint     NOT NULL DEFAULT 1,
    status            smallint     NOT NULL DEFAULT 0,
    greeting          varchar(500) NOT NULL DEFAULT '',
    applied_at        timestamptz  NOT NULL DEFAULT now(),
    viewed_at         timestamptz,
    status_updated_at timestamptz  NOT NULL DEFAULT now(),
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_app_application_no ON boss_application.app_application (application_no);
CREATE UNIQUE INDEX uk_app_application_job_user ON boss_application.app_application (job_id, user_id);
CREATE INDEX idx_app_application_user   ON boss_application.app_application (user_id, status, applied_at DESC);
CREATE INDEX idx_app_application_recruiter ON boss_application.app_application (recruiter_id, company_id, status, applied_at DESC);

-- 4.2 状态流转日志
CREATE TABLE boss_application.app_status_log (
    id             bigserial PRIMARY KEY,
    application_id bigint      NOT NULL,
    from_status    smallint,
    to_status      smallint    NOT NULL,
    operator_id    bigint,
    operator_role  smallint    NOT NULL DEFAULT 1,
    remark         varchar(500),
    created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_app_status_log_app ON boss_application.app_status_log (application_id, created_at);

-- 4.3 面试邀请
CREATE TABLE boss_application.app_interview (
    id                 bigserial PRIMARY KEY,
    interview_no       varchar(32)  NOT NULL,
    application_id     bigint       NOT NULL,
    job_id             bigint       NOT NULL,
    company_id         bigint       NOT NULL,
    recruiter_id       bigint       NOT NULL,
    user_id            bigint       NOT NULL,
    interviewer_id     bigint,
    round              smallint     NOT NULL DEFAULT 1,
    interview_type     smallint     NOT NULL DEFAULT 1,
    start_time         timestamptz  NOT NULL,
    duration_min       smallint     NOT NULL DEFAULT 60,
    address            varchar(255),
    lng                numeric(10,6),
    lat                numeric(10,6),
    meeting_url        varchar(500),
    contact_name       varchar(64),
    contact_phone_cipher varchar(128),
    status             smallint     NOT NULL DEFAULT 0,
    decline_reason     varchar(255),
    reschedule_remark  varchar(255),
    reschedule_time    timestamptz,
    remark             varchar(500),
    remind_24h_at      timestamptz,
    remind_1h_at       timestamptz,
    created_at         timestamptz  NOT NULL DEFAULT now(),
    updated_at         timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_app_interview_no ON boss_application.app_interview (interview_no);
CREATE INDEX idx_app_interview_user      ON boss_application.app_interview (user_id, status, start_time);
CREATE INDEX idx_app_interview_recruiter ON boss_application.app_interview (recruiter_id, start_time);
CREATE INDEX idx_app_interview_app       ON boss_application.app_interview (application_id);

-- 4.4 面试反馈
CREATE TABLE boss_application.app_interview_feedback (
    id             bigserial PRIMARY KEY,
    interview_id   bigint       NOT NULL,
    interviewer_id bigint       NOT NULL,
    result         smallint     NOT NULL,
    rating         smallint,
    comment        varchar(1000) NOT NULL DEFAULT '',
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_app_interview_feedback ON boss_application.app_interview_feedback (interview_id, interviewer_id);

-- 4.5 候选人收藏（B 端）
CREATE TABLE boss_application.app_candidate_favorite (
    id           bigserial PRIMARY KEY,
    company_id   bigint       NOT NULL,
    recruiter_id bigint       NOT NULL,
    user_id      bigint       NOT NULL,
    job_id       bigint,
    note         varchar(500) NOT NULL DEFAULT '',
    tags         jsonb        NOT NULL DEFAULT '[]'::jsonb,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_app_cand_fav ON boss_application.app_candidate_favorite (recruiter_id, user_id);
CREATE INDEX idx_app_cand_fav_user ON boss_application.app_candidate_favorite (user_id);

-- =====================================================================
-- 5. Schema: boss_im（即时通讯）
-- =====================================================================

-- 5.1 会话（职位 + 求职者 + 招聘者 唯一）
CREATE TABLE boss_im.im_conversation (
    id                      bigserial PRIMARY KEY,
    conv_key                varchar(64)  NOT NULL,
    job_id                  bigint       NOT NULL,
    company_id              bigint       NOT NULL,
    recruiter_id            bigint       NOT NULL,
    user_id                 bigint       NOT NULL,
    source                  smallint     NOT NULL DEFAULT 1,
    last_msg_id             bigint,
    last_msg_type           smallint,
    last_msg_preview        varchar(255),
    last_msg_at             timestamptz,
    user_last_read_seq      bigint       NOT NULL DEFAULT 0,
    recruiter_last_read_seq bigint       NOT NULL DEFAULT 0,
    user_unread             int          NOT NULL DEFAULT 0,
    recruiter_unread        int          NOT NULL DEFAULT 0,
    contact_status          smallint     NOT NULL DEFAULT 0,
    status                  smallint     NOT NULL DEFAULT 0,
    created_at              timestamptz  NOT NULL DEFAULT now(),
    updated_at              timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_im_conv_key ON boss_im.im_conversation (conv_key);
CREATE INDEX idx_im_conv_user      ON boss_im.im_conversation (user_id, last_msg_at DESC);
CREATE INDEX idx_im_conv_recruiter ON boss_im.im_conversation (recruiter_id, last_msg_at DESC);

-- 5.2 消息表（按月范围分区，PK 必须包含分区键 created_at）
CREATE SEQUENCE boss_im.im_message_id_seq;
CREATE TABLE boss_im.im_message (
    id            bigint       NOT NULL DEFAULT nextval('boss_im.im_message_id_seq'),
    conv_id       bigint       NOT NULL,
    seq           bigint       NOT NULL,
    sender_id     bigint       NOT NULL,
    sender_role   smallint     NOT NULL,
    msg_type      smallint     NOT NULL,
    content       jsonb        NOT NULL DEFAULT '{}'::jsonb,
    client_msg_id varchar(64),
    status        smallint     NOT NULL DEFAULT 0,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE boss_im.im_message_202612 PARTITION OF boss_im.im_message FOR VALUES FROM ('2026-12-01 00:00:00+08') TO ('2027-01-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202701 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-01-01 00:00:00+08') TO ('2027-02-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202702 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-02-01 00:00:00+08') TO ('2027-03-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202703 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-03-01 00:00:00+08') TO ('2027-04-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202704 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-04-01 00:00:00+08') TO ('2027-05-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202705 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-05-01 00:00:00+08') TO ('2027-06-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202706 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-06-01 00:00:00+08') TO ('2027-07-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202707 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-07-01 00:00:00+08') TO ('2027-08-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202708 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-08-01 00:00:00+08') TO ('2027-09-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202709 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-09-01 00:00:00+08') TO ('2027-10-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202710 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-10-01 00:00:00+08') TO ('2027-11-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202711 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-11-01 00:00:00+08') TO ('2027-12-01 00:00:00+08');
CREATE TABLE boss_im.im_message_202712 PARTITION OF boss_im.im_message FOR VALUES FROM ('2027-12-01 00:00:00+08') TO ('2028-01-01 00:00:00+08');
CREATE TABLE boss_im.im_message_default PARTITION OF boss_im.im_message DEFAULT;

CREATE INDEX idx_im_message_conv_seq ON boss_im.im_message (conv_id, seq);
CREATE INDEX idx_im_message_conv_time ON boss_im.im_message (conv_id, created_at DESC);
CREATE INDEX idx_im_message_client_msg ON boss_im.im_message (conv_id, client_msg_id);

-- 5.3 联系方式交换申请
CREATE TABLE boss_im.im_contact_exchange (
    id             bigserial PRIMARY KEY,
    conv_id        bigint       NOT NULL,
    requester_id   bigint       NOT NULL,
    requester_role smallint     NOT NULL,
    phone_cipher   varchar(128),
    wechat_cipher  varchar(128),
    status         smallint     NOT NULL DEFAULT 1,
    remark         varchar(255),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    responded_at   timestamptz,
    expire_at      timestamptz  NOT NULL
);
CREATE INDEX idx_im_contact_conv ON boss_im.im_contact_exchange (conv_id, created_at DESC);

-- 5.4 用户拉黑
CREATE TABLE boss_im.im_user_block (
    id              bigserial PRIMARY KEY,
    user_id         bigint      NOT NULL,
    blocked_user_id bigint      NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_im_user_block ON boss_im.im_user_block (user_id, blocked_user_id);

-- =====================================================================
-- 6. Schema: boss_notification（通知 / 推送 / 短信）
-- =====================================================================

-- 6.1 站内信
CREATE TABLE boss_notification.ntc_notification (
    id         bigserial PRIMARY KEY,
    user_id    bigint        NOT NULL,
    user_role  smallint      NOT NULL DEFAULT 1,
    type       smallint      NOT NULL,
    title      varchar(100)  NOT NULL,
    content    varchar(1000) NOT NULL,
    biz_type   varchar(32),
    biz_id     varchar(64),
    extra      jsonb         NOT NULL DEFAULT '{}'::jsonb,
    is_read    smallint      NOT NULL DEFAULT 0,
    read_at    timestamptz,
    created_at timestamptz   NOT NULL DEFAULT now()
);
CREATE INDEX idx_ntc_notification_user ON boss_notification.ntc_notification (user_id, is_read, created_at DESC);

-- 6.2 推送设备
CREATE TABLE boss_notification.ntc_device (
    id           bigserial PRIMARY KEY,
    user_id      bigint       NOT NULL,
    user_role    smallint     NOT NULL DEFAULT 1,
    platform     varchar(16)  NOT NULL,
    push_channel varchar(16)  NOT NULL DEFAULT 'unipush',
    cid          varchar(128),
    device_id    varchar(128) NOT NULL,
    app_version  varchar(32),
    active_at    timestamptz  NOT NULL DEFAULT now(),
    created_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_ntc_device_user ON boss_notification.ntc_device (user_id, device_id);
CREATE INDEX idx_ntc_device_cid ON boss_notification.ntc_device (cid);

-- 6.3 消息模板
CREATE TABLE boss_notification.ntc_template (
    id             bigserial PRIMARY KEY,
    code           varchar(64)   NOT NULL,
    channel        smallint      NOT NULL,
    title_tpl      varchar(200),
    content_tpl    varchar(1000) NOT NULL,
    third_tpl_id   varchar(64),
    status         smallint      NOT NULL DEFAULT 0,
    remark         varchar(255),
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_ntc_template_code ON boss_notification.ntc_template (code);

-- 6.4 发送记录
CREATE TABLE boss_notification.ntc_send_record (
    id              bigserial PRIMARY KEY,
    template_code   varchar(64),
    channel         smallint     NOT NULL,
    user_id         bigint,
    target          varchar(128),
    title           varchar(200),
    content         varchar(1000),
    status          smallint     NOT NULL DEFAULT 0,
    provider_msg_id varchar(128),
    error_msg       varchar(255),
    biz_type        varchar(32),
    biz_id          varchar(64),
    retry_count     smallint     NOT NULL DEFAULT 0,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    sent_at         timestamptz
);
CREATE INDEX idx_ntc_send_user ON boss_notification.ntc_send_record (user_id, created_at DESC);
CREATE INDEX idx_ntc_send_tpl  ON boss_notification.ntc_send_record (template_code, created_at DESC);

-- =====================================================================
-- 7. Schema: boss_payment（商品 / 订单 / 会员 / 资产）
-- =====================================================================

-- 7.1 套餐商品
CREATE TABLE boss_payment.pay_package (
    id             bigserial PRIMARY KEY,
    code           varchar(64)   NOT NULL,
    name           varchar(100)  NOT NULL,
    user_type      smallint      NOT NULL,
    package_type   smallint      NOT NULL,
    price          int           NOT NULL,
    original_price int           NOT NULL DEFAULT 0,
    duration_days  int           NOT NULL DEFAULT 0,
    quantity       int           NOT NULL DEFAULT 0,
    grant_config   jsonb         NOT NULL DEFAULT '{}'::jsonb,
    icon           varchar(255),
    description    varchar(1000) NOT NULL DEFAULT '',
    sort           int           NOT NULL DEFAULT 0,
    status         smallint      NOT NULL DEFAULT 0,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    deleted        smallint      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_pay_package_code ON boss_payment.pay_package (code);

-- 7.2 订单
CREATE TABLE boss_payment.pay_order (
    id                bigserial PRIMARY KEY,
    order_no          varchar(32) NOT NULL,
    user_id           bigint      NOT NULL,
    user_role         smallint    NOT NULL DEFAULT 2,
    package_id        bigint      NOT NULL,
    package_snapshot  jsonb       NOT NULL,
    quantity          int         NOT NULL DEFAULT 1,
    original_amount   int         NOT NULL,
    discount_amount   int         NOT NULL DEFAULT 0,
    pay_amount        int         NOT NULL,
    pay_channel       smallint    NOT NULL,
    status            smallint    NOT NULL DEFAULT 0,
    pay_no            varchar(64),
    paid_at           timestamptz,
    expire_at         timestamptz NOT NULL,
    client_ip         varchar(64),
    idempotency_key   varchar(64),
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_pay_order_no ON boss_payment.pay_order (order_no);
CREATE UNIQUE INDEX uk_pay_order_idem ON boss_payment.pay_order (user_id, idempotency_key) WHERE idempotency_key IS NOT NULL;
CREATE INDEX idx_pay_order_user ON boss_payment.pay_order (user_id, created_at DESC);
CREATE INDEX idx_pay_order_status ON boss_payment.pay_order (status, expire_at);

-- 7.3 退款
CREATE TABLE boss_payment.pay_refund (
    id              bigserial PRIMARY KEY,
    refund_no       varchar(32) NOT NULL,
    order_id        bigint      NOT NULL,
    order_no        varchar(32) NOT NULL,
    user_id         bigint      NOT NULL,
    amount          int         NOT NULL,
    reason          varchar(255) NOT NULL DEFAULT '',
    status          smallint    NOT NULL DEFAULT 0,
    refund_channel  smallint    NOT NULL DEFAULT 1,
    third_refund_no varchar(64),
    operator_id     bigint,
    remark          varchar(500),
    created_at      timestamptz NOT NULL DEFAULT now(),
    refunded_at     timestamptz,
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_pay_refund_no ON boss_payment.pay_refund (refund_no);
CREATE INDEX idx_pay_refund_order ON boss_payment.pay_refund (order_id);

-- 7.4 会员资格
CREATE TABLE boss_payment.pay_membership (
    id         bigserial PRIMARY KEY,
    user_id    bigint      NOT NULL,
    user_role  smallint    NOT NULL DEFAULT 1,
    vip_level  smallint    NOT NULL DEFAULT 1,
    package_id bigint,
    order_id   bigint,
    start_at   timestamptz NOT NULL,
    end_at     timestamptz NOT NULL,
    status     smallint    NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_pay_membership_user ON boss_payment.pay_membership (user_id, user_role, status, end_at);

-- 7.5 用户资产（直豆 / 卡券）
CREATE TABLE boss_payment.pay_user_asset (
    id         bigserial PRIMARY KEY,
    user_id    bigint      NOT NULL,
    user_role  smallint    NOT NULL DEFAULT 2,
    asset_type smallint    NOT NULL,
    balance    int         NOT NULL DEFAULT 0,
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_pay_user_asset ON boss_payment.pay_user_asset (user_id, user_role, asset_type);

-- 7.6 资产流水
CREATE TABLE boss_payment.pay_asset_log (
    id            bigserial PRIMARY KEY,
    user_id       bigint      NOT NULL,
    user_role     smallint    NOT NULL,
    asset_type    smallint    NOT NULL,
    change_amount int         NOT NULL,
    balance_after int         NOT NULL,
    biz_type      varchar(32) NOT NULL,
    biz_id        varchar(64),
    remark        varchar(255) NOT NULL DEFAULT '',
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_pay_asset_log_user ON boss_payment.pay_asset_log (user_id, asset_type, created_at DESC);

-- =====================================================================
-- 8. Schema: boss_ops（管理后台 / 运营 / 风控 / 统计）
-- =====================================================================

-- 8.1 管理员
CREATE TABLE boss_ops.sys_admin (
    id            bigserial PRIMARY KEY,
    username      varchar(50)  NOT NULL,
    password      varchar(100) NOT NULL,
    nickname      varchar(50)  NOT NULL,
    avatar        varchar(500) NOT NULL DEFAULT '',
    phone_cipher  varchar(128),
    email         varchar(100),
    status        smallint     NOT NULL DEFAULT 0,
    last_login_at timestamptz,
    last_login_ip varchar(64),
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    deleted       smallint     NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_sys_admin_username ON boss_ops.sys_admin (username);

-- 8.2 角色
CREATE TABLE boss_ops.sys_role (
    id         bigserial PRIMARY KEY,
    role_code  varchar(50) NOT NULL,
    role_name  varchar(50) NOT NULL,
    data_scope smallint    NOT NULL DEFAULT 1,
    remark     varchar(255) NOT NULL DEFAULT '',
    status     smallint    NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_role_code ON boss_ops.sys_role (role_code);

-- 8.3 管理员-角色
CREATE TABLE boss_ops.sys_admin_role (
    id         bigserial PRIMARY KEY,
    admin_id   bigint      NOT NULL,
    role_id    bigint      NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_admin_role ON boss_ops.sys_admin_role (admin_id, role_id);

-- 8.4 菜单/权限
CREATE TABLE boss_ops.sys_menu (
    id         bigserial PRIMARY KEY,
    parent_id  bigint      NOT NULL DEFAULT 0,
    menu_type  smallint    NOT NULL DEFAULT 2,
    name       varchar(64) NOT NULL,
    path       varchar(200),
    component  varchar(200),
    perms      varchar(100),
    icon       varchar(64),
    sort       int         NOT NULL DEFAULT 0,
    visible    smallint    NOT NULL DEFAULT 0,
    status     smallint    NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_menu_parent ON boss_ops.sys_menu (parent_id);

-- 8.5 角色-菜单
CREATE TABLE boss_ops.sys_role_menu (
    id      bigserial PRIMARY KEY,
    role_id bigint NOT NULL,
    menu_id bigint NOT NULL
);
CREATE UNIQUE INDEX uk_sys_role_menu ON boss_ops.sys_role_menu (role_id, menu_id);

-- 8.6 字典类型
CREATE TABLE boss_ops.sys_dict_type (
    id         bigserial PRIMARY KEY,
    dict_type  varchar(64) NOT NULL,
    dict_name  varchar(64) NOT NULL,
    status     smallint    NOT NULL DEFAULT 0,
    remark     varchar(255) NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_dict_type ON boss_ops.sys_dict_type (dict_type);

-- 8.7 字典项
CREATE TABLE boss_ops.sys_dict_item (
    id         bigserial PRIMARY KEY,
    dict_type  varchar(64)  NOT NULL,
    dict_value varchar(64)  NOT NULL,
    dict_label varchar(100) NOT NULL,
    sort       int          NOT NULL DEFAULT 0,
    extra      jsonb        NOT NULL DEFAULT '{}'::jsonb,
    status     smallint     NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_dict_item ON boss_ops.sys_dict_item (dict_type, dict_value);

-- 8.8 系统参数
CREATE TABLE boss_ops.sys_config (
    id           bigserial PRIMARY KEY,
    config_key   varchar(100) NOT NULL,
    config_value text         NOT NULL,
    config_name  varchar(100) NOT NULL,
    remark       varchar(255) NOT NULL DEFAULT '',
    updated_by   bigint,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_config_key ON boss_ops.sys_config (config_key);

-- 8.9 行政区划
CREATE TABLE boss_ops.sys_region (
    code        varchar(12) PRIMARY KEY,
    parent_code varchar(12) NOT NULL DEFAULT '0',
    name        varchar(64) NOT NULL,
    level       smallint    NOT NULL,
    pinyin      varchar(64),
    lng         numeric(10,6),
    lat         numeric(10,6),
    hot         smallint    NOT NULL DEFAULT 0,
    status      smallint    NOT NULL DEFAULT 0
);
CREATE INDEX idx_sys_region_parent ON boss_ops.sys_region (parent_code);
CREATE INDEX idx_sys_region_level  ON boss_ops.sys_region (level);

-- 8.10 敏感词
CREATE TABLE boss_ops.sys_sensitive_word (
    id         bigserial PRIMARY KEY,
    word       varchar(100) NOT NULL,
    word_type  smallint     NOT NULL DEFAULT 1,
    action     smallint     NOT NULL DEFAULT 2,
    status     smallint     NOT NULL DEFAULT 0,
    remark     varchar(255) NOT NULL DEFAULT '',
    created_by bigint,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_sensitive_word ON boss_ops.sys_sensitive_word (word);

-- 8.11 举报工单
CREATE TABLE boss_ops.sys_report (
    id              bigserial PRIMARY KEY,
    report_no       varchar(32)  NOT NULL,
    reporter_id     bigint       NOT NULL,
    reporter_role   smallint     NOT NULL DEFAULT 1,
    target_type     smallint     NOT NULL,
    target_id       bigint       NOT NULL,
    target_owner_id bigint,
    reason_code     varchar(32)  NOT NULL,
    description     varchar(1000) NOT NULL DEFAULT '',
    evidence        jsonb        NOT NULL DEFAULT '[]'::jsonb,
    status          smallint     NOT NULL DEFAULT 0,
    handler_id      bigint,
    handle_action   varchar(32),
    handle_result   varchar(500),
    handled_at      timestamptz,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_report_no ON boss_ops.sys_report (report_no);
CREATE INDEX idx_sys_report_status ON boss_ops.sys_report (status, created_at);
CREATE INDEX idx_sys_report_target ON boss_ops.sys_report (target_type, target_id);

-- 8.12 处罚记录
CREATE TABLE boss_ops.sys_punishment (
    id                bigserial PRIMARY KEY,
    user_id           bigint       NOT NULL,
    user_role         smallint     NOT NULL DEFAULT 1,
    punish_type       smallint     NOT NULL,
    reason            varchar(500) NOT NULL,
    start_at          timestamptz  NOT NULL,
    end_at            timestamptz,
    related_report_id bigint,
    operator_id       bigint,
    status            smallint     NOT NULL DEFAULT 1,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    revoked_at        timestamptz
);
CREATE INDEX idx_sys_punishment_user ON boss_ops.sys_punishment (user_id, status);

-- 8.13 Banner / 推荐位
CREATE TABLE boss_ops.cms_banner (
    id         bigserial PRIMARY KEY,
    title      varchar(100) NOT NULL,
    position   varchar(32)  NOT NULL,
    image_url  varchar(500) NOT NULL,
    link_type  smallint     NOT NULL DEFAULT 0,
    link_value varchar(500),
    city_code  varchar(12),
    sort       int          NOT NULL DEFAULT 0,
    start_at   timestamptz,
    end_at     timestamptz,
    status     smallint     NOT NULL DEFAULT 0,
    created_by bigint,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_cms_banner_pos ON boss_ops.cms_banner (position, status, sort);

-- 8.14 文章/资讯
CREATE TABLE boss_ops.cms_article (
    id           bigserial PRIMARY KEY,
    title        varchar(200) NOT NULL,
    category     varchar(32)  NOT NULL DEFAULT 'news',
    cover_url    varchar(500) NOT NULL DEFAULT '',
    summary      varchar(500) NOT NULL DEFAULT '',
    content      text         NOT NULL,
    author       varchar(64)  NOT NULL DEFAULT '',
    status       smallint     NOT NULL DEFAULT 0,
    is_top       smallint     NOT NULL DEFAULT 0,
    view_count   int          NOT NULL DEFAULT 0,
    published_at timestamptz,
    created_by   bigint,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    deleted      smallint     NOT NULL DEFAULT 0
);
CREATE INDEX idx_cms_article_status ON boss_ops.cms_article (status, published_at DESC);

-- 8.15 热门搜索词
CREATE TABLE boss_ops.cms_hot_word (
    id         bigserial PRIMARY KEY,
    word       varchar(64) NOT NULL,
    sort       int         NOT NULL DEFAULT 0,
    status     smallint    NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_cms_hot_word ON boss_ops.cms_hot_word (word);

-- 8.16 常见问题
CREATE TABLE boss_ops.cms_faq (
    id         bigserial PRIMARY KEY,
    question   varchar(255) NOT NULL,
    answer     text         NOT NULL,
    category   varchar(32)  NOT NULL DEFAULT 'general',
    sort       int          NOT NULL DEFAULT 0,
    status     smallint     NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);

-- 8.17 意见反馈
CREATE TABLE boss_ops.sys_feedback (
    id         bigserial PRIMARY KEY,
    user_id    bigint        NOT NULL,
    user_role  smallint      NOT NULL DEFAULT 1,
    content    varchar(1000) NOT NULL,
    images     jsonb         NOT NULL DEFAULT '[]'::jsonb,
    contact    varchar(100)  NOT NULL DEFAULT '',
    status     smallint      NOT NULL DEFAULT 0,
    reply      varchar(1000),
    replied_by bigint,
    replied_at timestamptz,
    created_at timestamptz   NOT NULL DEFAULT now(),
    updated_at timestamptz   NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_feedback_status ON boss_ops.sys_feedback (status, created_at DESC);

-- 8.18 App 版本
CREATE TABLE boss_ops.sys_app_version (
    id            bigserial PRIMARY KEY,
    platform      varchar(16)  NOT NULL,
    version_name  varchar(20)  NOT NULL,
    version_code  int          NOT NULL,
    download_url  varchar(500) NOT NULL DEFAULT '',
    force_update  smallint     NOT NULL DEFAULT 0,
    release_note  text         NOT NULL DEFAULT '',
    status        smallint     NOT NULL DEFAULT 0,
    published_at  timestamptz,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_sys_app_version ON boss_ops.sys_app_version (platform, version_code);

-- 8.19 每日统计汇总（T+1，由 XXL-Job 生成）
CREATE TABLE boss_ops.sys_stat_daily (
    stat_date    date        NOT NULL,
    metric_key   varchar(64) NOT NULL,
    metric_value bigint      NOT NULL DEFAULT 0,
    updated_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (stat_date, metric_key)
);

-- 8.19.1 运营推送任务（落库 + 定时派发：status 0待发送 1已发送 2失败 3发送中 4已取消）
CREATE TABLE boss_ops.sys_push_task (
    id                 bigserial PRIMARY KEY,
    title              varchar(100)  NOT NULL,
    content            varchar(1000) NOT NULL,
    audience_type      varchar(16)   NOT NULL DEFAULT 'all',
    audience           jsonb         NOT NULL DEFAULT '{}'::jsonb,
    channels           jsonb         NOT NULL DEFAULT '[1, 2]'::jsonb,
    schedule_at        timestamptz,
    status             smallint      NOT NULL DEFAULT 0,
    broadcast_id       varchar(64),
    audience_count     int           NOT NULL DEFAULT 0,
    in_app_count       int           NOT NULL DEFAULT 0,
    push_count         int           NOT NULL DEFAULT 0,
    push_skipped_count int           NOT NULL DEFAULT 0,
    result             jsonb         NOT NULL DEFAULT '{}'::jsonb,
    error_msg          varchar(500),
    operator_id        bigint,
    sent_at            timestamptz,
    created_at         timestamptz   NOT NULL DEFAULT now(),
    updated_at         timestamptz   NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_push_task_due ON boss_ops.sys_push_task (status, schedule_at);

-- 8.20 后台操作日志
CREATE TABLE boss_ops.sys_operation_log (
    id          bigserial PRIMARY KEY,
    admin_id    bigint,
    admin_name  varchar(50),
    module      varchar(50),
    action      varchar(100),
    method      varchar(10),
    request_uri varchar(255),
    params      text,
    ip          varchar(64),
    ua          varchar(500),
    duration_ms int,
    status      smallint NOT NULL DEFAULT 1,
    error_msg   varchar(500),
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_operation_log_time  ON boss_ops.sys_operation_log (created_at DESC);
CREATE INDEX idx_sys_operation_log_admin ON boss_ops.sys_operation_log (admin_id, created_at DESC);

-- 8.21 后台登录日志
CREATE TABLE boss_ops.sys_login_log (
    id         bigserial PRIMARY KEY,
    admin_id   bigint,
    username   varchar(50),
    ip         varchar(64),
    ua         varchar(500),
    status     smallint NOT NULL DEFAULT 1,
    msg        varchar(200),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_sys_login_log_time ON boss_ops.sys_login_log (created_at DESC);

-- =====================================================================
-- 8.22 文件服务（boss-file）
-- =====================================================================
CREATE TABLE boss_file.file_info (
    id         bigserial PRIMARY KEY,
    file_key   varchar(255) NOT NULL,
    file_name  varchar(255) NOT NULL,
    file_ext   varchar(16)  NOT NULL DEFAULT '',
    mime_type  varchar(100) NOT NULL DEFAULT '',
    size_bytes bigint       NOT NULL DEFAULT 0,
    biz_type   varchar(32)  NOT NULL,
    bucket     varchar(16)  NOT NULL DEFAULT 'private',
    owner_id   bigint       NOT NULL,
    url        varchar(500) NOT NULL DEFAULT '',
    status     smallint     NOT NULL DEFAULT 0,
    deleted    smallint     NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uk_file_info_file_key ON boss_file.file_info (file_key);
CREATE INDEX idx_file_info_owner ON boss_file.file_info (owner_id, biz_type, created_at DESC);

-- =====================================================================
-- 9. updated_at 触发器（核心表）
-- =====================================================================
CREATE TRIGGER trg_u_user_updated      BEFORE UPDATE ON boss_user.u_user         FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_u_user_profile_upd  BEFORE UPDATE ON boss_user.u_user_profile FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_u_recruiter_updated BEFORE UPDATE ON boss_user.u_recruiter   FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_u_company_updated   BEFORE UPDATE ON boss_user.u_company     FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_job_updated         BEFORE UPDATE ON boss_job.job            FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_resume_updated      BEFORE UPDATE ON boss_resume.resume      FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_app_application_upd BEFORE UPDATE ON boss_application.app_application FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_app_interview_upd   BEFORE UPDATE ON boss_application.app_interview   FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_im_conv_updated     BEFORE UPDATE ON boss_im.im_conversation FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_pay_order_updated   BEFORE UPDATE ON boss_payment.pay_order  FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_pay_asset_updated   BEFORE UPDATE ON boss_payment.pay_user_asset FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_file_info_updated   BEFORE UPDATE ON boss_file.file_info     FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();
CREATE TRIGGER trg_sys_push_task_upd   BEFORE UPDATE ON boss_ops.sys_push_task  FOR EACH ROW EXECUTE FUNCTION public.boss_set_updated_at();

-- =====================================================================
-- 10. 表/字段语义补充说明（供开发对照）
-- =====================================================================
COMMENT ON TABLE boss_user.u_user IS '用户主表：求职者/招聘者共用；手机号密文+哈希；status 0正常 1冻结 2封禁 3注销中 4已注销';
COMMENT ON COLUMN boss_user.u_user.real_name_status IS '0未认证 1已认证 2认证失败';
COMMENT ON TABLE boss_user.u_user_profile IS '求职者资料；job_status 0离职随时到岗 1在职月内 2在职考虑机会 3在职暂不考虑';
COMMENT ON TABLE boss_user.u_recruiter IS '招聘者身份；verify_status 0未认证 1已认证；一个用户一条记录';
COMMENT ON TABLE boss_user.u_company IS '企业；verify_status 0草稿 1待审核 2通过 3驳回；status 0正常 1禁用';
COMMENT ON TABLE boss_user.u_company_member IS '企业成员；member_role 1企业管理员 2HR 3面试官；status 0正常 1移除';
COMMENT ON TABLE boss_user.u_company_audit IS '企业认证审核记录；status 1待审核 2通过 3驳回';
COMMENT ON TABLE boss_job.job IS '职位；status 0草稿 1待审核 2招聘中 3审核驳回 4已下线 5已关闭 6已过期';
COMMENT ON COLUMN boss_job.job.experience_code IS '经验字典：0不限/应届 1=1年以内 2=1-3年 3=3-5年 4=5-10年 5=10年以上';
COMMENT ON COLUMN boss_job.job.degree_code IS '学历字典：0不限 1初中 2高中/中专 3大专 4本科 5硕士 6博士';
COMMENT ON COLUMN boss_job.job.job_type IS '1全职 2兼职 3实习';
COMMENT ON TABLE boss_job.job_audit_log IS '职位审核与状态流水；action submit/approve/reject/online/offline/force_offline/close/expire';
COMMENT ON TABLE boss_resume.resume_attachment IS '附件简历；object_key 为对象存储 Key，访问需预签名；parse_status 0待解析 1成功 2失败';
COMMENT ON COLUMN boss_resume.resume_view_log.view_type IS '1微简历 2完整在线简历 3附件简历';
COMMENT ON TABLE boss_application.app_application IS '求职进展；status 0已投递 1已查看 2沟通中 3面试中 4已录用 5不合适 6已关闭 7已撤回；source 1主动投递 2推荐投递 3搜索沟通 4推荐沟通 5面试邀请';
COMMENT ON TABLE boss_application.app_interview IS '面试；status 0待确认 1已接受 2已拒绝 3改期申请中 4已取消 5已完成 6已爽约；interview_type 1现场 2视频 3电话';
COMMENT ON TABLE boss_application.app_interview_feedback IS '面试反馈；result 1通过 2待定 3不通过；rating 1-5';
COMMENT ON TABLE boss_im.im_conversation IS '会话；conv_key=sha256(jobId:userId:recruiterId)；contact_status 0未交换 1待同意 2已同意 3已拒绝 4已过期；status 0正常 1结束 2拉黑';
COMMENT ON TABLE boss_im.im_message IS '消息（按月分区）；sender_role 1求职者 2招聘者 3系统；msg_type 1文本 2图片 3附件简历 4职位卡片 5面试邀请 6联系方式 7系统通知 8表情；status 0正常 1撤回 2屏蔽';
COMMENT ON TABLE boss_im.im_contact_exchange IS '联系方式交换；requester_role 1求职者 2招聘者；status 1待同意 2同意 3拒绝 4过期 5取消';
COMMENT ON TABLE boss_notification.ntc_notification IS '站内信；type 1系统 2求职进展 3面试 4聊天 5审核 6支付 7运营';
COMMENT ON COLUMN boss_notification.ntc_template.channel IS '1站内信 2push 3短信';
COMMENT ON TABLE boss_payment.pay_package IS '商品；user_type 1求职者 2招聘者；package_type 1会员 2直豆充值 3道具 4组合套餐';
COMMENT ON TABLE boss_payment.pay_order IS '订单；status 0待支付 1已支付 2已取消 3已关闭 4已退款 5支付失败；pay_channel 1微信 2支付宝 3AppleIAP 4线下对公 5Mock';
COMMENT ON TABLE boss_payment.pay_membership IS '会员；status 1生效 2已过期 3退款终止';
COMMENT ON COLUMN boss_payment.pay_user_asset.asset_type IS '1直豆 2简历下载券 3置顶卡 4加急卡 5刷新卡';
COMMENT ON TABLE boss_ops.sys_report IS '举报工单；target_type 1职位 2公司 3用户 4聊天消息 5简历；status 0待处理 1处理中 2已处理 3已驳回';
COMMENT ON TABLE boss_ops.sys_punishment IS '处罚；punish_type 1警告 2限制功能 3禁言 4封禁；status 1生效 2解除 3过期';
COMMENT ON TABLE boss_ops.sys_sensitive_word IS '敏感词；word_type 1通用 2招聘违规 3色情 4广告 5自定义；action 1替换* 2拦截 3人工审核';
COMMENT ON TABLE boss_ops.sys_stat_daily IS 'T+1 指标汇总；metric_key 示例：user_new_seeker/user_new_recruiter/user_dau/job_new/job_online/chat_msg/application_new/interview_new/order_paid_amount';
COMMENT ON TABLE boss_ops.sys_config IS '系统参数；示例：limit.chat.apply.daily=20、job.free.refresh.daily=1、order.expire.minutes=30';
COMMENT ON TABLE boss_file.file_info IS '文件元数据；bucket public/private；biz_type avatar/company_logo/company_photo/banner/article_cover/chat_image/feedback/license/resume_attachment；status 0正常 1已删除';
