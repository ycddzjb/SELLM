-- 机构
MERGE INTO organization (id, name, region) KEY(id) VALUES (1, '阳光小学', '南京');

-- ============================================================
-- 默认量表库:特殊教育康复常用评估量表(按 9 类障碍 × 4 种目的组织)
-- 说明:除 CARS 含演示题目/分段外,其余为目录头信息(名称/障碍/目的/月龄/成本/常模/简介),
--      供量表库检索与推荐筛选;实际施测的题目由超管在管理端补充(临床量表题目有版权,不预置)。
-- purpose: SCREENING筛查 / DIAGNOSIS诊断 / FUNCTIONAL功能评估 / EFFICACY疗效
-- ============================================================

-- ---------- ASD 孤独症谱系障碍 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('cars', 'CARS', 'v1', 'ASD', '儿童孤独症评定量表',
        'SCREENING,EFFICACY', 24, 144, 'MEDIUM', TRUE, '国内有修订常模,重测信度良好');
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (1, 'cars', 'q1', '与人交往', '社交', 1, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (2, 'cars', 'q2', '语言沟通', '沟通', 2, 4);
MERGE INTO score_band (id, scale_id, lower_bound, upper_bound, label, interpretation) KEY(id)
    VALUES (1, 'cars', 0, 3, '正常', '未见明显异常');
MERGE INTO score_band (id, scale_id, lower_bound, upper_bound, label, interpretation) KEY(id)
    VALUES (2, 'cars', 4, 7, '轻-中度', '建议进一步评估');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('mchat_rf', 'M-CHAT-R/F', 'v1', 'ASD', '改良婴幼儿孤独症筛查量表(修订版含随访)',
        'SCREENING', 16, 30, 'LOW', FALSE, '家长填答,高敏感度,阳性需随访确认');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('abc_autism', 'ABC', 'v1', 'ASD', '孤独症行为量表',
        'SCREENING', 18, 84, 'LOW', TRUE, '57 项行为筛查,国内应用广泛');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('scq', 'SCQ', 'v1', 'ASD', '社交沟通问卷',
        'SCREENING', 48, NULL, 'LOW', FALSE, '家长报告式筛查,40 项');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('ados2', 'ADOS-2', 'v1', 'ASD', '孤独症诊断观察量表(诊断金标准)',
        'DIAGNOSIS', 12, 216, 'HIGH', FALSE, '需专业培训施测,特异性高');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('adi_r', 'ADI-R', 'v1', 'ASD', '孤独症诊断访谈问卷(修订版)',
        'DIAGNOSIS', 24, NULL, 'HIGH', FALSE, '结构化家长访谈,与 ADOS-2 联用');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('srs2', 'SRS-2', 'v1', 'ASD', '社交反应量表(第二版)',
        'FUNCTIONAL,EFFICACY', 30, 216, 'LOW', FALSE, '量化社交障碍严重度,可追踪变化');
-- ---------- INTELLECTUAL 智力障碍 / DEVELOPMENTAL_DELAY 发育迟缓(智力与发育评估) ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('wisc4', 'WISC-IV', 'v1', 'INTELLECTUAL', '韦氏儿童智力量表(第四版)',
        'DIAGNOSIS', 72, 192, 'HIGH', TRUE, '国内有常模,智力诊断标准工具');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('wppsi4', 'WPPSI-IV', 'v1', 'INTELLECTUAL', '韦氏幼儿智力量表(第四版)',
        'DIAGNOSIS', 30, 88, 'HIGH', TRUE, '学龄前智力评估,国内有常模');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('gesell', '格塞尔发育诊断量表', 'v1', 'DEVELOPMENTAL_DELAY', 'Gesell 发育诊断量表',
        'DIAGNOSIS', 0, 72, 'HIGH', TRUE, '五大能区发育商,国内广泛使用');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('bayley4', 'Bayley-4', 'v1', 'DEVELOPMENTAL_DELAY', '贝利婴幼儿发展量表(第四版)',
        'DIAGNOSIS,FUNCTIONAL', 0, 42, 'HIGH', FALSE, '认知/语言/运动等多维发育评估');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('asq3', 'ASQ-3', 'v1', 'DEVELOPMENTAL_DELAY', '年龄与发育进程问卷(第三版)',
        'SCREENING', 1, 66, 'LOW', FALSE, '家长填答的发育筛查,高敏感度');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('ddst2', 'DDST-II', 'v1', 'DEVELOPMENTAL_DELAY', '丹佛发育筛查测验(第二版)',
        'SCREENING', 0, 72, 'LOW', TRUE, '经典发育筛查,国内有修订');

-- ---------- CEREBRAL_PALSY 脑瘫与运动功能 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('gmfcs', 'GMFCS', 'v1', 'CEREBRAL_PALSY', '粗大运动功能分级系统',
        'DIAGNOSIS,FUNCTIONAL', 0, 216, 'LOW', FALSE, '脑瘫粗大运动能力五级分级');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('gmfm88', 'GMFM-88', 'v1', 'CEREBRAL_PALSY', '粗大运动功能测量(88 项)',
        'FUNCTIONAL,EFFICACY', 0, 216, 'MEDIUM', FALSE, '对康复变化敏感,疗效追踪常用');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('pdms2', 'PDMS-2', 'v1', 'CEREBRAL_PALSY', 'Peabody 运动发育量表(第二版)',
        'FUNCTIONAL', 0, 72, 'MEDIUM', FALSE, '精细与粗大运动发育评估');

-- ---------- ADHD 注意缺陷多动障碍 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('snap4', 'SNAP-IV', 'v1', 'ADHD', 'SNAP-IV 父母与教师评定量表',
        'SCREENING,EFFICACY', 72, 216, 'LOW', TRUE, '注意力/多动冲动,可追踪用药疗效');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('conners3', 'Conners-3', 'v1', 'ADHD', 'Conners 儿童行为量表(第三版)',
        'SCREENING,DIAGNOSIS', 72, 216, 'MEDIUM', FALSE, '父母/教师/自评多来源');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('vanderbilt', 'Vanderbilt', 'v1', 'ADHD', 'Vanderbilt ADHD 评定量表',
        'SCREENING', 72, 144, 'LOW', FALSE, '含共病筛查条目,基层常用');
-- ---------- LANGUAGE 语言与言语 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('ppvt', 'PPVT', 'v1', 'LANGUAGE', '皮博迪图片词汇测验',
        'FUNCTIONAL', 30, 192, 'LOW', TRUE, '接受性词汇能力,国内有修订');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('celf5', 'CELF-5', 'v1', 'LANGUAGE', '临床语言基础评估(第五版)',
        'DIAGNOSIS,FUNCTIONAL', 60, 252, 'HIGH', FALSE, '语言障碍诊断与功能剖面');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('sst_lang', 'S-S 法', 'v1', 'LANGUAGE', '汉语版语言发育迟缓评价法(S-S)',
        'FUNCTIONAL,EFFICACY', 12, 84, 'MEDIUM', TRUE, '本土语言发育评估,指导训练');

-- ---------- SENSORY_INTEGRATION 感觉统合(行为与感觉统合) ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('sit_cn', '儿童感觉统合能力发展评定量表', 'v1', 'SENSORY_INTEGRATION', '感觉统合失调评定(家长问卷)',
        'SCREENING', 36, 144, 'LOW', TRUE, '国内常用感统筛查,家长填答');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('sp2', 'SP-2', 'v1', 'SENSORY_INTEGRATION', '感觉处理能力剖析量表(第二版)',
        'FUNCTIONAL', 0, 168, 'MEDIUM', FALSE, '感觉处理模式功能评估');

-- ---------- HEARING_VISION 听视障 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('cap', 'CAP', 'v1', 'HEARING_VISION', '听觉行为分级(人工耳蜗/助听后)',
        'FUNCTIONAL,EFFICACY', 0, 216, 'LOW', FALSE, '听觉能力分级,干预后疗效追踪');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('sir', 'SIR', 'v1', 'HEARING_VISION', '言语可懂度分级',
        'FUNCTIONAL,EFFICACY', 0, 216, 'LOW', FALSE, '言语清晰度分级,配合听觉康复');

-- ---------- ADAPTIVE_BEHAVIOR 适应行为与日常生活(跨障碍功能域) ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('abas3', 'ABAS-II', 'v1', 'ADAPTIVE_BEHAVIOR', '适应行为评定系统(跨障碍功能评估)',
        'FUNCTIONAL,EFFICACY', 0, 1068, 'MEDIUM', TRUE, '覆盖全年龄段,含本土常模');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('vineland3', 'Vineland-3', 'v1', 'ADAPTIVE_BEHAVIOR', '文兰适应行为量表(第三版)',
        'DIAGNOSIS,FUNCTIONAL', 0, 1068, 'HIGH', FALSE, '适应行为诊断金标准,访谈式');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('weefim', 'WeeFIM', 'v1', 'ADAPTIVE_BEHAVIOR', '儿童功能独立性评定',
        'FUNCTIONAL,EFFICACY', 6, 84, 'MEDIUM', FALSE, '日常生活自理能力,康复疗效追踪');

-- ---------- 经典功能/教育评估补充(ASD 干预与 IEP 制定核心) ----------
-- 注:PEP-3/VB-MAPP 官方题库有版权,此处仅预置其"公开的领域/维度框架"(领域名+概括内涵),不含任何官方题目;
--     "生成指标"据此框架由 AI 产原创评估题。占位 scale_item 仅承载领域名(dimension),供框架引导。
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('pep3', 'PEP-3', 'v1', 'ASD', '心理教育量表(第三版)',
        'FUNCTIONAL', 24, 84, 'MEDIUM', TRUE,
        'ASD发展与教育评估标杆,直接指导IEP。领域框架(公开领域,非官方题目)内涵参考:认知语言前期-前语言的认知与概念能力;语言表达-口语词汇与句子表达;语言理解-理解指令与词义;精细动作-抓握、手眼、手部操作;粗大动作-走跑跳、平衡与协调;视觉动作模仿-模仿动作及视觉-动作整合;情感表达-情绪表达与调节;社交互动-社交回应、共同注意与互动;行为特征-刻板/兴趣等特征性行为');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('vbmapp', 'VB-MAPP', 'v1', 'ASD', '语言行为里程碑评估与安置程序',
        'FUNCTIONAL,EFFICACY', 18, 96, 'MEDIUM', FALSE,
        '基于ABA/言语行为的里程碑评估。领域框架(公开里程碑领域,非官方题目)内涵参考:提要求(Mand)-用语言或动作请求想要的物品/活动;命名(Tact)-对看到或听到的事物命名;听者反应(Listener)-按指令做出相应反应;仿说(Echoic)-模仿他人发音;对话语言(Intraverbal)-回答问题与对话互动;模仿(Imitation)-模仿他人动作;视觉配对(Visual)-视觉辨别与配对;独立游戏(Play)-独立操作玩具/游戏;社交(Social)-与人互动的发起与回应');

-- PEP-3 领域框架占位题(dimension=公开领域名;stem 为占位,点"生成指标"由 AI 按各领域产原创题替换)
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (121, 'pep3', 'p1', '【认知语言前期】领域框架占位——点生成指标由AI产原创题', '认知语言前期', 1, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (122, 'pep3', 'p2', '【语言表达】领域框架占位——点生成指标由AI产原创题', '语言表达', 2, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (123, 'pep3', 'p3', '【语言理解】领域框架占位——点生成指标由AI产原创题', '语言理解', 3, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (124, 'pep3', 'p4', '【精细动作】领域框架占位——点生成指标由AI产原创题', '精细动作', 4, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (125, 'pep3', 'p5', '【粗大动作】领域框架占位——点生成指标由AI产原创题', '粗大动作', 5, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (126, 'pep3', 'p6', '【视觉动作模仿】领域框架占位——点生成指标由AI产原创题', '视觉动作模仿', 6, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (127, 'pep3', 'p7', '【情感表达】领域框架占位——点生成指标由AI产原创题', '情感表达', 7, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (128, 'pep3', 'p8', '【社交互动】领域框架占位——点生成指标由AI产原创题', '社交互动', 8, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (129, 'pep3', 'p9', '【行为特征】领域框架占位——点生成指标由AI产原创题', '行为特征', 9, 4);

-- VB-MAPP 领域框架占位题(dimension=公开里程碑领域名)
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (141, 'vbmapp', 'v1', '【提要求】领域框架占位——点生成指标由AI产原创题', '提要求', 1, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (142, 'vbmapp', 'v2', '【命名】领域框架占位——点生成指标由AI产原创题', '命名', 2, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (143, 'vbmapp', 'v3', '【听者反应】领域框架占位——点生成指标由AI产原创题', '听者反应', 3, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (144, 'vbmapp', 'v4', '【仿说】领域框架占位——点生成指标由AI产原创题', '仿说', 4, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (145, 'vbmapp', 'v5', '【对话语言】领域框架占位——点生成指标由AI产原创题', '对话语言', 5, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (146, 'vbmapp', 'v6', '【模仿】领域框架占位——点生成指标由AI产原创题', '模仿', 6, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (147, 'vbmapp', 'v7', '【视觉配对】领域框架占位——点生成指标由AI产原创题', '视觉配对', 7, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (148, 'vbmapp', 'v8', '【独立游戏】领域框架占位——点生成指标由AI产原创题', '独立游戏', 8, 4);
MERGE INTO scale_item (id, scale_id, item_id, stem, dimension, sort_order, max_score) KEY(id)
    VALUES (149, 'vbmapp', 'v9', '【社交】领域框架占位——点生成指标由AI产原创题', '社交', 9, 4);
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('ablls_r', 'ABLLS-R', 'v1', 'ASD', '基础语言与学习技能评估(修订版)',
        'FUNCTIONAL,EFFICACY', 24, 144, 'MEDIUM', FALSE, 'ABA 干预技能基线与教学目标制定,含任务分解');
-- ---------- 经典发育/适应行为评估补充 ----------
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('griffiths', 'Griffiths', 'v1', 'DEVELOPMENTAL_DELAY', '格里菲斯发育评估量表(中文版)',
        'DIAGNOSIS,FUNCTIONAL', 0, 72, 'HIGH', TRUE, '经典婴幼儿发展评估,六大能区,国内有修订常模');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('mullen', 'Mullen', 'v1', 'DEVELOPMENTAL_DELAY', '婴幼儿早期学习量表',
        'DIAGNOSIS,FUNCTIONAL', 0, 68, 'HIGH', FALSE, '早期认知/语言/运动发展评估,研究与临床常用');
MERGE INTO scale (scale_id, name, version, disorder_type, description,
        purpose, age_min_months, age_max_months, admin_cost, has_local_norm, psychometric_notes) KEY(scale_id)
    VALUES ('sm_social', 'S-M', 'v1', 'ADAPTIVE_BEHAVIOR', '婴儿-初中生社会生活能力量表',
        'SCREENING,FUNCTIONAL', 6, 180, 'LOW', TRUE, '国内有常模,适应行为/社会生活能力常用');

-- 知识库语料(category:SCALE_SYSTEM 量表体系 / IEP_CASE 个案 / POLICY_ETHICS 政策伦理)
-- 用固定 id 保证幂等(MERGE KEY(id))。供 RAG 召回拼诊断/IEP prompt。
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (1, 'kb-scale-001', 'SCALE_SYSTEM', 'CARS 儿童孤独症评定量表从人际关系、模仿、情感反应、躯体运用、与非生命物体关系、对环境变化适应、视觉反应、听觉反应、语言沟通等15个维度评定,每项1-4分,总分用于判定孤独症严重程度。', 'CARS 手册');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (2, 'kb-scale-002', 'SCALE_SYSTEM', '能力维度等级常分为:重度缺陷、中度缺陷、轻度缺陷、接近正常、正常。诊断应按动作、语言沟通、社会交往、认知理解、生活自理等维度分别给出能力等级与现存障碍。', '特殊教育评估规范');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (3, 'kb-scale-003', 'SCALE_SYSTEM', '精细动作评估常用指标:剥珠/穿珠正确率、抓握方式、手眼协调;社交评估常用指标:眼神接触频率与持续时间、共同注意、轮流互动应答率。', '康复评估指标库');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (4, 'kb-iep-001', 'IEP_CASE', '个案:7岁ASD儿童,精细动作中度缺陷(剥珠正确率40%)。IEP动作领域长期目标:提升手部精细控制;短期目标:8周内剥珠正确率达70%。训练方式:一对一桌面操作;频次:每日2次每次15分钟;步骤:示范-辅助-独立递减提示,从大珠到小珠分级。', 'IEP个案库');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (5, 'kb-iep-002', 'IEP_CASE', '个案:语言沟通轻度缺陷儿童。语言训练目标:扩展双词短语表达。训练方式:自然情境教学+图片交换;频次:每日嵌入3个生活场景;步骤:延迟满足诱发需求-示范目标语-即时强化。社交互动:用结构化游戏增加眼神接触与轮流。', 'IEP个案库');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (6, 'kb-iep-003', 'IEP_CASE', '生活自理训练个案:如厕/穿衣分步任务分析,采用前向链锁+视觉提示卡;认知培养:配对分类、因果理解,用实物与情境泛化。每阶段设可量化达标标准并定期复评。', 'IEP个案库');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (7, 'kb-policy-001', 'POLICY_ETHICS', '《特殊教育提升计划》强调融合教育、随班就读、个别化教育计划(IEP),保障残疾儿童受教育权,反对任何形式的歧视与隔离。干预须以儿童最大利益为本。', '特殊教育提升计划');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (8, 'kb-policy-002', 'POLICY_ETHICS', '康复干预伦理底线:严禁体罚、厌恶疗法、束缚、电击、禁食等伤害性手段;不得使用未经验证或有害的疗法;须取得监护人知情同意;保护儿童隐私与人格尊严;干预以正向行为支持为原则。', '康复伦理准则');
MERGE INTO knowledge_doc (id, doc_id, category, content, source) KEY(id) VALUES
 (9, 'kb-policy-003', 'POLICY_ETHICS', 'IEP制定须多学科团队与家长共同参与,目标具体可测可达成(SMART),定期评估调整;避免超出儿童能力的不合理目标,避免标签化与歧视性表述。', '个别化教育计划指南');

-- (LLM网关)示例模型(enabled=FALSE 默认不外联;后台启用并配 SELLM_MODELKEY_* 后才路由命中)
MERGE INTO model_registry (id, name, modality, tier, provider, base_url, model_id, api_key_ref, enabled, priority, cost_per_1k, avg_latency_ms, capability_json) KEY(id) VALUES
 (1, '通义千问-Max', 'TEXT', 'POWERFUL', 'openai-compatible', 'https://dashscope.aliyuncs.com/compatible-mode', 'qwen-max', 'QWEN', FALSE, 10, 0.0200, 3000, '{"max_tokens":8192,"stream":true}'),
 (2, '通义千问-Turbo', 'TEXT', 'FAST', 'openai-compatible', 'https://dashscope.aliyuncs.com/compatible-mode', 'qwen-turbo', 'QWEN', FALSE, 10, 0.0030, 1200, '{"max_tokens":8192,"stream":true}'),
 (3, '通义万相-文生图', 'IMAGE', 'STANDARD', 'wanx', 'https://dashscope.aliyuncs.com', 'wanx-v1', 'QWEN', FALSE, 10, 0.1000, 8000, '{"size":"1024*1024","async":true}');
