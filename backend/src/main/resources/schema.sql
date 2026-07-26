-- ASD 助手持久化建表脚本(H2 与 MySQL 8 兼容子集)
-- 各持久化任务在此追加 CREATE TABLE。使用 IF NOT EXISTS 保证可重复执行。

-- (Task 5 追加 child 表)
CREATE TABLE IF NOT EXISTS child (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    name_enc     VARCHAR(512) NOT NULL,
    disorder_type VARCHAR(64) NOT NULL,
    org_id       BIGINT,
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (Task 7 追加 child.guardian_user_id 列:关联家长账号,行级权限用)
ALTER TABLE child ADD COLUMN IF NOT EXISTS guardian_user_id BIGINT;
-- (阶段 C:审核通过建档案时儿童姓名可能暂缺,放开 name_enc 非空约束)
ALTER TABLE child ALTER COLUMN name_enc DROP NOT NULL;
ALTER TABLE child ALTER COLUMN disorder_type DROP NOT NULL;
-- (阶段 D 批一:儿童档案扩展字段,非 PII 概要文本明文存)
ALTER TABLE child ADD COLUMN IF NOT EXISTS baseline_summary VARCHAR(1024);
ALTER TABLE child ADD COLUMN IF NOT EXISTS annual_iep_summary VARCHAR(1024);
ALTER TABLE child ADD COLUMN IF NOT EXISTS monthly_goal VARCHAR(1024);
ALTER TABLE child ADD COLUMN IF NOT EXISTS reassess_date DATE;
ALTER TABLE child ADD COLUMN IF NOT EXISTS iep_due_date DATE;
ALTER TABLE child ADD COLUMN IF NOT EXISTS intervention_progress VARCHAR(128);
-- (训练方案:残障等级 + 上次评估基线;供训练方案按学生ID自动带出)
ALTER TABLE child ADD COLUMN IF NOT EXISTS disorder_level VARCHAR(64);
ALTER TABLE child ADD COLUMN IF NOT EXISTS last_assessment_baseline VARCHAR(2048);
-- (儿童档案:季度干预目标,介于年度IEP目标与月度目标之间)
ALTER TABLE child ADD COLUMN IF NOT EXISTS quarterly_goal VARCHAR(1024);

-- (阶段 D 批一:儿童成长记录,单表 + log_type 区分课堂追踪/家校沟通/阶段复盘)
CREATE TABLE IF NOT EXISTS child_log (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id       BIGINT NOT NULL,
    log_type       VARCHAR(32) NOT NULL,
    content        VARCHAR(2048),
    author_user_id BIGINT,
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (阶段 E:家长家庭 IEP,家长设目标→大模型按最新定稿报告出家庭训练计划)
CREATE TABLE IF NOT EXISTS family_iep (
    id                BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id          BIGINT NOT NULL,
    parent_user_id    BIGINT NOT NULL,
    parent_goal       VARCHAR(1024),
    draft             TEXT,
    finalized_content TEXT,
    status            VARCHAR(16) NOT NULL,
    created_at        TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (阶段 F:评估媒体,多模态素材上传记录;对象本体存对象存储,库里只存 object_key)
CREATE TABLE IF NOT EXISTS evaluation_media (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id         BIGINT NOT NULL,
    scale_id         VARCHAR(64),
    media_type       VARCHAR(16) NOT NULL,   -- IMAGE / VIDEO / NOTE
    object_key       VARCHAR(256),           -- 对象存储 key;NOTE 类型可空
    note_text        VARCHAR(2048),
    uploader_user_id BIGINT,
    status           VARCHAR(16) NOT NULL,   -- UPLOADED / ANALYZED
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (Task 6 追加 knowledge_doc 表)
CREATE TABLE IF NOT EXISTS knowledge_doc (
    id        BIGINT PRIMARY KEY AUTO_INCREMENT,
    doc_id    VARCHAR(64)  NOT NULL,
    category  VARCHAR(32),            -- SCALE_SYSTEM / IEP_CASE / POLICY_ETHICS;空兼容旧数据
    content   VARCHAR(4000) NOT NULL,
    source    VARCHAR(256),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (Task 7 追加 scale / scale_item / score_band 表)
CREATE TABLE IF NOT EXISTS scale (
    scale_id  VARCHAR(64) PRIMARY KEY,
    name      VARCHAR(128) NOT NULL,
    version   VARCHAR(32)  NOT NULL
);

CREATE TABLE IF NOT EXISTS scale_item (
    id        BIGINT PRIMARY KEY AUTO_INCREMENT,
    scale_id  VARCHAR(64) NOT NULL,
    item_id   VARCHAR(64) NOT NULL,
    stem      VARCHAR(512) NOT NULL,
    dimension VARCHAR(128)
);

CREATE TABLE IF NOT EXISTS score_band (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    scale_id       VARCHAR(64) NOT NULL,
    lower_bound    DOUBLE NOT NULL,
    upper_bound    DOUBLE NOT NULL,
    label          VARCHAR(128) NOT NULL,
    interpretation VARCHAR(512)
);

-- (阶段 B 追加 scale/scale_item 字段:量表品类/简介、题目排序/每题最高分)
ALTER TABLE scale ADD COLUMN IF NOT EXISTS disorder_type VARCHAR(32);
ALTER TABLE scale ADD COLUMN IF NOT EXISTS description VARCHAR(512);
ALTER TABLE scale_item ADD COLUMN IF NOT EXISTS sort_order INT DEFAULT 0;
ALTER TABLE scale_item ADD COLUMN IF NOT EXISTS max_score DOUBLE DEFAULT 4;

-- (阶段 量表方法学对齐 追加 scale 选表维度:评估目的/适用月龄区间/施测成本/本土常模/信效度说明)
ALTER TABLE scale ADD COLUMN IF NOT EXISTS purpose VARCHAR(64);            -- AssessmentPurpose CSV(可多值)
ALTER TABLE scale ADD COLUMN IF NOT EXISTS age_min_months INT;            -- 适用最小月龄(含),null=不限
ALTER TABLE scale ADD COLUMN IF NOT EXISTS age_max_months INT;            -- 适用最大月龄(含),null=不限
ALTER TABLE scale ADD COLUMN IF NOT EXISTS admin_cost VARCHAR(8);         -- 施测成本 LOW/MEDIUM/HIGH,可空
ALTER TABLE scale ADD COLUMN IF NOT EXISTS has_local_norm BOOLEAN;        -- 是否有本土常模,可空
ALTER TABLE scale ADD COLUMN IF NOT EXISTS psychometric_notes VARCHAR(1024); -- 信效度/常模说明自由文本

-- (题目批次化)每次AI生成一批题目追加入库,按批次施测;score_band/assessment 同带批次以隔离计分与记录本次测哪批。batch 默认1兼容存量。
ALTER TABLE scale_item ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;
ALTER TABLE score_band ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;

-- (Task 3 追加 organization 表)
CREATE TABLE IF NOT EXISTS organization (
    id      BIGINT PRIMARY KEY AUTO_INCREMENT,
    name    VARCHAR(128) NOT NULL,
    region  VARCHAR(128)
);
-- (计划六 Task 2 追加 organization 字段:障碍类型多选/省/市)
ALTER TABLE organization ADD COLUMN IF NOT EXISTS disorder_types VARCHAR(256);
ALTER TABLE organization ADD COLUMN IF NOT EXISTS province VARCHAR(64);
ALTER TABLE organization ADD COLUMN IF NOT EXISTS city VARCHAR(64);
-- 机构软删(置 1 即停用,列表默认过滤)
ALTER TABLE organization ADD COLUMN IF NOT EXISTS deleted TINYINT DEFAULT 0;

-- (Task 3 追加 app_user 表,表名 app_user 避开 SQL 保留字 user)
CREATE TABLE IF NOT EXISTS app_user (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    org_id        BIGINT,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (计划五 Task 1 追加 app_user.status 列:账号状态 ACTIVE/PENDING/REJECTED,登录校验用)
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';

-- (P9 微信登录:绑定微信 openid,家长端 code2session 静默登录用;唯一,可空)
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS wx_openid VARCHAR(64);
CREATE UNIQUE INDEX IF NOT EXISTS idx_app_user_wx_openid ON app_user (wx_openid);

-- (计划六 Task 4 追加 class_room 表:班级,表名用 class_room 避开 SQL 保留字 class)
CREATE TABLE IF NOT EXISTS class_room (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    name           VARCHAR(128) NOT NULL,
    org_id         BIGINT NOT NULL,
    disorder_types VARCHAR(256),
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (计划六 Task 5 追加 teacher_class 关联表:老师多对多绑定班级)
CREATE TABLE IF NOT EXISTS teacher_class (
    teacher_user_id BIGINT NOT NULL,
    class_id        BIGINT NOT NULL,
    PRIMARY KEY (teacher_user_id, class_id)
);

-- (教案自动学情 P1.1:任课安排。teacher_class 只表达归属,此表加学科+学期粒度:
--  "某教师本学年某学期教某班某学科",供教案生成据教师+学科+学期自动解析所教班级)
CREATE TABLE IF NOT EXISTS teaching_assignment (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    teacher_user_id BIGINT NOT NULL,
    class_id        BIGINT NOT NULL,
    subject         VARCHAR(64) NOT NULL,   -- 学科(如 生活语文)
    school_year     VARCHAR(16),            -- 学年(如 2026)
    semester        VARCHAR(8),             -- 学期(上/下)
    org_id          BIGINT NOT NULL,        -- 冗余机构,行级权限用
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (教案自动学情 P1.2:班级花名册。child 无 class_id,此表建立班级↔学生归属,
--  带学年/学期以支持学生跨学期换班的历史)
CREATE TABLE IF NOT EXISTS class_student (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    class_id     BIGINT NOT NULL,
    child_id     BIGINT NOT NULL,
    school_year  VARCHAR(16),
    semester     VARCHAR(8),
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (阶段 C 追加 parent_profile 表:家长扩展信息 + 待建儿童暂存,姓名加密)
CREATE TABLE IF NOT EXISTS parent_profile (
    user_id              BIGINT PRIMARY KEY,
    name_enc             VARCHAR(512),
    relationship         VARCHAR(32),
    assigned_teacher_id  BIGINT,
    child_name_enc       VARCHAR(512),
    child_disorder_type  VARCHAR(64),
    class_id             BIGINT,
    child_id             BIGINT,
    created_at           TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (Task 8 追加 assessment 表:评估记录落库)
CREATE TABLE IF NOT EXISTS assessment (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id     BIGINT NOT NULL,
    scale_id     VARCHAR(64) NOT NULL,
    total_score  DOUBLE NOT NULL,
    band_label   VARCHAR(128) NOT NULL,
    interpretation VARCHAR(512),
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (题目批次化)assessment 记录本次测评所用的题目批次
ALTER TABLE assessment ADD COLUMN IF NOT EXISTS batch INT DEFAULT 1;

-- (Task 9 追加 report 表:报告记录落库)
CREATE TABLE IF NOT EXISTS report (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    assessment_id BIGINT NOT NULL,
    child_id      BIGINT NOT NULL,
    draft         TEXT NOT NULL,
    finalized_content TEXT,
    status        VARCHAR(16) NOT NULL,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (Task 10 追加 iep 表:IEP 记录落库)
-- 阶段(诊断+IEP)变更:report_id 改可空(新链路基于诊断),加 diagnosis_id;二者至少一个非空。
-- 二期(训练对比评估):加 cycle_id 记录来源训练周期(据阶段评估优化生成的新版 IEP)。
CREATE TABLE IF NOT EXISTS iep (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    report_id     BIGINT,
    diagnosis_id  BIGINT,
    cycle_id      BIGINT,
    child_id      BIGINT NOT NULL,
    draft         TEXT NOT NULL,
    finalized_content TEXT,
    status        VARCHAR(16) NOT NULL,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (阶段二 打通评估-IEP)IEP 基线来源的量表评估 id
ALTER TABLE iep ADD COLUMN IF NOT EXISTS baseline_assessment_id BIGINT;

-- 诊断记录(多模态诊断):聚合多模态识别 + 结构化训练表现 + 量表知识库 → 结构化维度 + 报告草案。
-- AI 只产 DRAFT,人工定稿 FINALIZED。dimensions 存 JSON(各维度能力等级/现存障碍/能力缺陷)。
CREATE TABLE IF NOT EXISTS diagnosis (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id        BIGINT NOT NULL,
    owner_id        BIGINT NOT NULL,
    scale_id        VARCHAR(64),            -- 关联量表(维度分析锚点,可空)
    input_summary   TEXT,                   -- 结构化训练表现输入(JSON:剥珠正确率/眼神互动等)
    dimensions      TEXT,                   -- AI 产结构化维度(JSON:能力等级/现存障碍/能力缺陷)
    draft           TEXT,                   -- 诊断报告草案(叙述)
    finalized_content TEXT,
    status          VARCHAR(16) NOT NULL,   -- DRAFT / FINALIZED
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (阶段二 打通评估-诊断)诊断生成时所用的量表评估 id,供事后反查基线来源
ALTER TABLE diagnosis ADD COLUMN IF NOT EXISTS assessment_id BIGINT;

-- 诊断关联的多模态素材:按 media_type 分流识别,transcript 存 ASR/视频识别结果文本。
CREATE TABLE IF NOT EXISTS diagnosis_media (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    diagnosis_id    BIGINT NOT NULL,
    media_type      VARCHAR(16) NOT NULL,   -- TEXT / IMAGE / VIDEO / AUDIO
    object_key      VARCHAR(256),           -- 对象存储 key;纯文本可空
    transcript      TEXT,                   -- 识别结果(ASR 转写/视频理解/图片描述)
    note_text       VARCHAR(2048),
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ── 二期:训练对比评估 ──
-- 训练周期/阶段:串起「诊断→IEP→训练数据→阶段评估」;一个 child 多个周期,seq 递增。
CREATE TABLE IF NOT EXISTS training_cycle (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    child_id     BIGINT NOT NULL,
    owner_id     BIGINT NOT NULL,
    diagnosis_id BIGINT,
    iep_id       BIGINT,
    seq          INT NOT NULL,            -- 第几阶段(从1递增)
    title        VARCHAR(255),
    status       VARCHAR(16) NOT NULL,    -- ACTIVE / CLOSED
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 训练数据:多模态训练记录 + 教师录入/采纳的指标得分。
CREATE TABLE IF NOT EXISTS training_record (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    cycle_id    BIGINT NOT NULL,
    media_type  VARCHAR(16) NOT NULL,     -- TEXT / IMAGE / VIDEO / AUDIO
    object_key  VARCHAR(256),
    transcript  TEXT,                     -- 多模态识别结果
    note_text   VARCHAR(2048),
    scores      TEXT,                     -- JSON:[{item,score,maxScore}] 指标得分
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 阶段评估报告:量化 delta(本周期 vs 上一周期)+ AI 叙述(提升/未达标/适配性建议)。
CREATE TABLE IF NOT EXISTS stage_eval (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    cycle_id        BIGINT NOT NULL,
    child_id        BIGINT NOT NULL,
    scores_summary  TEXT,                 -- JSON:本期各指标得分汇总
    delta_summary   TEXT,                 -- JSON:对比上一周期 delta/达标判定
    draft           TEXT,                 -- AI 叙述草案
    finalized_content TEXT,
    status          VARCHAR(16) NOT NULL, -- DRAFT / FINALIZED
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
-- (训练双基线)阶段评估区分期初基线/期末:BASELINE(期初) / OUTCOME(期末,默认兼容存量)
ALTER TABLE stage_eval ADD COLUMN IF NOT EXISTS phase VARCHAR(16) DEFAULT 'OUTCOME';
-- (阶段二 打通评估-追踪)阶段评估关联的量表评估 id
ALTER TABLE stage_eval ADD COLUMN IF NOT EXISTS assessment_id BIGINT;

-- (LLM网关阶段一)模型注册表:模型清单从配置搬到可后台运维的表,运行时动态路由 + 热更。
-- 密钥永不入库:api_key_ref 存别名,真实 key 走 env(SELLM_MODELKEY_<REF>)/密钥管理。
CREATE TABLE IF NOT EXISTS model_registry (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    name            VARCHAR(128) NOT NULL,           -- 展示名,如 "通义千问-Max"
    modality        VARCHAR(32)  NOT NULL,           -- TEXT|IMAGE|VIDEO|AUDIO|ASR|EMBEDDING|VISION
    tier            VARCHAR(16)  NOT NULL,           -- FAST|STANDARD|POWERFUL
    provider        VARCHAR(32)  NOT NULL,           -- openai-compatible|wanx|...(决定适配器)
    base_url        VARCHAR(512),                    -- 出网地址(非密钥)
    model_id        VARCHAR(128),                    -- 厂商模型标识,如 qwen-max / wanx-v1
    api_key_ref     VARCHAR(128),                    -- 密钥别名,⚠️绝不存明文
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    priority        INT NOT NULL DEFAULT 100,        -- 同(modality,tier)多候选排序,小优先
    cost_per_1k     DECIMAL(10,4),                   -- 成本(便宜优先策略)
    avg_latency_ms  INT,                             -- 观测延迟(快模型策略)
    capability_json VARCHAR(2048),                   -- max_tokens/流式/视觉/分辨率等
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- (LLM网关 T3.3)模型调用统计:smart-layer 调用后上报,后台展示 + 反哺路由(fast 策略用 avg latency)。
CREATE TABLE IF NOT EXISTS model_usage (
    model_id          BIGINT PRIMARY KEY,           -- 关联 model_registry.id
    calls             BIGINT NOT NULL DEFAULT 0,
    successes         BIGINT NOT NULL DEFAULT 0,
    total_latency_ms  BIGINT NOT NULL DEFAULT 0,
    last_used_at      TIMESTAMP
);
