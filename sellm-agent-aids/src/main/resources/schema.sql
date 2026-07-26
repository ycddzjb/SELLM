CREATE TABLE IF NOT EXISTS teaching_aid (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    disorder_types TEXT,
    category VARCHAR(128),
    usage_guide TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS generated_asset (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    type VARCHAR(32) NOT NULL,
    prompt TEXT,
    storage_key VARCHAR(512),
    task_id VARCHAR(64),
    status VARCHAR(16) NOT NULL,
    error TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- 教具素材补充列:教具主题内容(供列表单独展示 + 拼进生成 prompt)
ALTER TABLE generated_asset ADD COLUMN IF NOT EXISTS subject VARCHAR(512);

-- 教具补充列:适用场景(自由文本)/成本情况(LOW/MEDIUM/HIGH)。用 ADD COLUMN IF NOT EXISTS 幂等加列(dev H2 文件库旧表也生效)
ALTER TABLE teaching_aid ADD COLUMN IF NOT EXISTS scenario TEXT;
ALTER TABLE teaching_aid ADD COLUMN IF NOT EXISTS cost_level VARCHAR(16);

-- 教具推荐种子(MERGE 幂等;dev/test 每次启动执行)。disorder_types 用 DisorderType 合法码(JSON 数组)。
-- cost_level: LOW/MEDIUM/HIGH。scenario: 适用场景自由文本。
MERGE INTO teaching_aid (id, name, disorder_types, category, usage_guide, scenario, cost_level) KEY (id) VALUES
    (1, '视觉时间表卡片', '["ASD","ADHD"]', '视觉支持', '用图卡呈现一日流程,降低对转换的焦虑,增强可预期性。', '课堂常规、活动转换、如厕/进食流程提示', 'LOW'),
    (2, '情绪温度计', '["ASD","ADAPTIVE_BEHAVIOR"]', '情绪管理', '将情绪强度可视化为 1-5 级,帮助识别与表达情绪状态。', '情绪识别课、冲突后复盘、一对一辅导', 'LOW'),
    (3, '沙盘游戏组件', '["ASD","INTELLECTUAL"]', '游戏治疗', '通过沙盘自由摆放进行非语言表达与投射,用于情绪与社交干预。', '心理辅导室、游戏治疗、社交小组', 'HIGH'),
    (4, '感统训练平衡板', '["SENSORY_INTEGRATION","ADHD","CEREBRAL_PALSY"]', '感觉统合', '用于前庭觉与本体觉训练,改善注意力与身体协调。', '感统训练室、粗大运动课、课间调节', 'MEDIUM'),
    (5, 'PECS 图片交换卡', '["ASD","LANGUAGE"]', '沟通辅助', '图片交换沟通系统,支持无口语/低口语儿童发起请求与表达需求。', '一对一沟通训练、日常需求表达、课堂应答', 'LOW'),
    (6, '数字配对操作板', '["INTELLECTUAL","ADHD","DEVELOPMENTAL_DELAY"]', '认知训练', '通过实物配对建立数量与符号对应,适合早期数概念教学。', '数学个训、认知课、桌面操作活动', 'LOW'),
    -- ASD / 社交沟通
    (7, '社交故事绘本', '["ASD","ADAPTIVE_BEHAVIOR"]', '社交支持', '用第一人称短故事讲解社交情境与预期行为,降低情境焦虑。', '社交技能课、新情境预告、行为引导', 'LOW'),
    (8, '结构化教学工作系统盒(TEACCH)', '["ASD","INTELLECTUAL"]', '结构化教学', '以从左到右、完成即放入的工作盒建立独立完成任务的流程。', '个训工作站、独立作业训练、IEP 技能泛化', 'MEDIUM'),
    (9, '视觉提示卡/首先-然后板', '["ASD","ADHD"]', '视觉支持', '"先做X再做Y"的两步可视化,提高指令遵从与任务启动。', '任务过渡、指令理解、行为契约', 'LOW'),
    -- 语言与言语
    (10, '构音训练镜与压舌板', '["LANGUAGE","HEARING_VISION"]', '言语训练', '借助镜面反馈与口部触觉提示进行构音位置训练。', '言语治疗室、构音个训、发音矫正', 'LOW'),
    (11, '沟通图卡板(AAC 低技术)', '["LANGUAGE","ASD","CEREBRAL_PALSY"]', '沟通辅助', '主题式图卡沟通板,支持指认表达,替代/辅助口语沟通。', '日常沟通、课堂表达、无口语儿童', 'LOW'),
    (12, '语音输出沟通仪(AAC 高技术)', '["LANGUAGE","CEREBRAL_PALSY"]', '沟通辅助', '按键触发语音输出的高技术 AAC,支持复杂需求表达。', '重度沟通障碍、融合课堂、家庭沟通', 'HIGH'),
    -- 智力/发育
    (13, '生活技能情境教具(仿真钱币/餐具)', '["INTELLECTUAL","DEVELOPMENTAL_DELAY","ADAPTIVE_BEHAVIOR"]', '生活自理', '用仿真实物演练购物、进餐等生活技能,促进适应行为泛化。', '生活适应课、社区实践预备、IEP 自理目标', 'LOW'),
    (14, '分类排序操作教具', '["INTELLECTUAL","DEVELOPMENTAL_DELAY"]', '认知训练', '按颜色/形状/大小分类排序,建立分类概念与精细操作。', '认知个训、桌面活动、早期干预', 'LOW'),
    -- ADHD / 注意力与自我调节
    (15, '计时器/番茄钟', '["ADHD","ASD"]', '自我管理', '可视化剩余时间,帮助任务分段与时间管理,减少拖延。', '作业时段、任务分段、课堂计时', 'LOW'),
    (16, '坐垫/摇摆脚踏(动觉座椅)', '["ADHD","SENSORY_INTEGRATION"]', '感觉调节', '提供可控动觉输入,帮助多动儿童在座位上保持专注。', '课堂就座、长时间桌面活动', 'MEDIUM'),
    (17, '专注力训练桌游卡组', '["ADHD","INTELLECTUAL"]', '注意力训练', '通过规则游戏训练持续注意、抑制控制与轮流等待。', '小组训练、课间活动、注意力个训', 'LOW'),
    -- 感觉统合
    (18, '触觉刷与压力背心', '["SENSORY_INTEGRATION","ASD"]', '感觉调节', '提供深压觉输入,帮助感觉防御或寻求儿童调节唤醒水平。', '感统训练、情绪唤醒调节、课前准备', 'MEDIUM'),
    (19, '大龙球', '["SENSORY_INTEGRATION","CEREBRAL_PALSY"]', '感觉统合', '用于前庭觉刺激、核心稳定与姿势控制训练。', '感统训练室、运动康复、粗大运动课', 'MEDIUM'),
    -- 脑瘫与运动功能
    (20, '姿势矫正椅/站立架', '["CEREBRAL_PALSY"]', '姿势支持', '维持正确坐姿/站姿,支持躯干控制与上肢功能发挥。', '课堂就座、进食、书写活动', 'HIGH'),
    (21, '抓握辅助握笔器', '["CEREBRAL_PALSY","DEVELOPMENTAL_DELAY"]', '精细动作', '改善握笔姿势与力度控制,支持书写与手部精细操作。', '书写课、精细动作训练、美工活动', 'LOW'),
    -- 听视障
    (22, '盲文点字板与触觉图册', '["HEARING_VISION"]', '视障支持', '通过点字与触觉图形支持视障儿童的读写与概念学习。', '视障读写课、盲文教学、触觉认知', 'MEDIUM'),
    (23, 'FM 无线调频听觉辅助系统', '["HEARING_VISION","LANGUAGE"]', '听觉支持', '将教师语音直传至助听设备,改善嘈杂环境下的言语可懂度。', '融合课堂、听觉康复、集体教学', 'HIGH'),
    -- 适应行为 / 跨障碍
    (24, '代币奖励板', '["ADAPTIVE_BEHAVIOR","ASD","ADHD"]', '行为支持', '以代币积累兑换强化物,建立目标行为的正向强化系统。', '行为管理、课堂常规、IEP 行为目标', 'LOW');
