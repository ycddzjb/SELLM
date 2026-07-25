CREATE TABLE IF NOT EXISTS lesson_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    child_id BIGINT,
    class_id BIGINT,
    source_iep_id BIGINT,
    scene VARCHAR(16),
    mode VARCHAR(16),
    disorder_type VARCHAR(32),
    ai_draft TEXT,
    content TEXT,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS courseware (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    lesson_plan_id BIGINT NOT NULL,
    disorder_type VARCHAR(32),
    ai_draft TEXT,
    content TEXT,
    storage_key VARCHAR(255),
    format VARCHAR(16),
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- 教学模块统一内容表(训练方案/教案/课件/习题四类,content_type 区分;options 存 JSON 选项)
CREATE TABLE IF NOT EXISTS teaching_content (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    content_type VARCHAR(16) NOT NULL,   -- PLAN/LESSON/COURSEWARE/EXERCISE
    title VARCHAR(255),
    options TEXT,                        -- JSON:残障类型/领域/形式/学科/题型/难度/学段/方向等
    ai_draft TEXT,
    content TEXT,
    status VARCHAR(16) NOT NULL,         -- DRAFT/FINALIZED
    source_id BIGINT,                    -- 课件关联来源教案 id(可空)
    textbook_sources TEXT,               -- JSON:教材来源 [{source,content,score}]
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- VR 交互训练:处方(教师配置,AI 产草案人工定稿)
CREATE TABLE IF NOT EXISTS vr_prescription (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    child_id BIGINT NOT NULL,
    disorder_type VARCHAR(32) NOT NULL,       -- ASD/智力障碍
    train_goal VARCHAR(64) NOT NULL,          -- 社交沟通/生活技能
    scene_id VARCHAR(64),                     -- VR 场景标识(对接内容端)
    session_plan TEXT,                        -- JSON:次数/单次时长上限
    sensory_params TEXT,                      -- JSON:亮度/音量/运动强度
    ai_draft TEXT,                            -- AI 处方草案原文
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT', -- DRAFT/FINAL/RUNNING/DONE
    created_by BIGINT NOT NULL,               -- 行级权限
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- VR 交互训练:训练记录(VR 终端回传;observation 为 PII 敏感,加密落库)
CREATE TABLE IF NOT EXISTS vr_session_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    prescription_id BIGINT NOT NULL,
    duration_sec INT DEFAULT 0,
    completion TEXT,                          -- JSON:完成度/正确率
    discomfort_flag TINYINT NOT NULL DEFAULT 0, -- 不适熔断标记
    observation TEXT,                         -- 情绪/行为观测(加密后密文)
    raw_data TEXT,                            -- JSON 原始回传
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
