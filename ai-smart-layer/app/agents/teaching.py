"""教学训练 Agent。
教学(新):task=plan/lesson/courseware/exercise,带 requirement + options
  (残障类型多选/学段/学科/领域/场景/形式/题型等)。
训练(旧IEP,保留兜底):task=lesson_plan/courseware,基于 IEP/教案。
mock LLM 默认不外联;Python 只见脱敏文本,不还原。"""
from app.adapters.llm import get_llm_for
from app.routing.model_router import get_router
from app.routing.model_registry_client import invoke_and_report

_DISORDER = {
    "ASD": "孤独症", "DEVELOPMENTAL_DELAY": "发育迟缓", "INTELLECTUAL": "智力障碍",
    "LANGUAGE": "语言障碍", "SENSORY_INTEGRATION": "感统失调", "CEREBRAL_PALSY": "脑瘫",
    "ADHD": "注意缺陷多动障碍", "HEARING_VISION": "听视障",
}


def _disorder_label(code: str) -> str:
    return _DISORDER.get(code, code or "特殊")


def _disorders_text(opts: dict) -> str:
    """残障类型:新版 disorderTypes 为数组(label 或 code),兼容旧 disorderType 单值。"""
    vals = opts.get("disorderTypes")
    if isinstance(vals, list) and vals:
        return "、".join(_disorder_label(v) for v in vals)
    return _disorder_label(opts.get("disorderType", ""))


_LAYERED_SKELETON = (
    "【分层教学骨架范例(提炼自优秀教案,务必遵循)】\n"
    "1. 学情分析(必备):障碍特征与功能水平、优势能力与兴趣、挑战领域与支持需求;"
    "并按障碍程度分组说明(如 A组轻度/B组中度/C组重度,各组现有能力与差异)。\n"
    "2. 分层教学目标:同一主题对 A/B/C 组分别设可量化(SMART)目标,体现能力梯度。\n"
    "3. 分层学具与情境准备:各组适配的教具/提示卡/结构化情境。\n"
    "4. 教学过程(分步):每环节标注对不同层级的差异化任务与逐级递减的辅助(语言/视觉/肢体提示)。\n"
    "5. 分层评价:各组达标标准与数据化评估方式。\n"
)

# 输出格式约束:纯文本,禁用 markdown/html,适配 Word 排版
_FORMAT_RULE = (
    "【输出格式要求(严格遵守)】\n"
    "- 输出纯文本,严禁使用 Markdown 或 HTML 标记:不要出现 #、*、**、`、---、表格竖线 | 等符号。\n"
    "- 一级标题用中文方括号【】包裹(如【学情分析】);其下要点用 一、二、三 或 1. 2. 3. 编号;"
    "更细层级用 (1)(2) 或 · 圆点。\n"
    "- 段落之间用空行分隔,层次分明,便于直接导出为 Word 文档。\n"
)


def _teaching_prompt(task: str, requirement: str, opts: dict) -> str:
    """教学模块生成 prompt(训练方案/教案/课件/习题)。"""
    field = opts.get("field", "")          # 教学领域
    subject = opts.get("subject", "")      # 教学学科
    scene = opts.get("scene", "")          # 教学场景
    stage = opts.get("stage", "")          # 教学学段
    set_ = opts.get("specialEduType", "")  # 特教类型
    sched = opts.get("schedule", "")       # 课程安排
    klass = opts.get("classComposition", "")  # 班级构成(总/重/中/轻/正常)
    who = set_ or "特殊"
    ctx = (f"特教类型:{set_};教学学段:{stage};教学学科:{subject};课程安排:{sched};"
           f"教学领域:{field};教学场景:{scene};班级构成:{klass}。")
    if task == "plan":
        disorders = "、".join(opts.get("disorderTypes") or []) or "特殊儿童"
        levels = "、".join(opts.get("disorderLevels") or []) or ""
        dims = "、".join(opts.get("dimensions") or []) or ""
        t_scene = opts.get("trainingScene", "")
        t_cycle = opts.get("trainingCycle", "")
        t_count = opts.get("trainingCount", "")
        baseline = opts.get("baseline", "")
        t_ctx = (f"残障类型:{disorders};残障等级:{levels};学生学段:{stage};场景:{t_scene};"
                 f"周期:{t_cycle};本周期训练周次数:{t_count};维度:{dims};"
                 f"基线数据:{baseline or '(未填,请据主题给出合理基线观察建议)'}。")
        # 按周期粒度分流:学年/学期→IEP教育计划(宏观蓝图);季度/月份→IEP训练计划(专项密集干预)
        if t_cycle in ("学年", "学期"):
            return (
                f"你是特殊教育个别化教育计划(IEP)专家(特教教师视角)。请为【单个学生】设计一份"
                f"IEP 教育计划——「教什么、学什么」的整体教育宏观蓝图。{t_ctx}主题/方向:{requirement}\n"
                f"【定位】面向学业、生活、社交、沟通、运动等综合领域的整体教育规划,周期以学期/学年为单位,"
                f"由特教教师主导;强调领域均衡、长期发展目标与教育资源安排,不是专项康复脚本。\n"
                f"【必须包含以下板块,按序输出】\n"
                f"一、【学生整体发展现状】:各领域(学业/生活/社交/沟通/运动等)当前水平与优势需求。\n"
                f"二、【教育总目标】:学年/学期的长期总目标(方向性、可评估)。\n"
                f"三、【各领域学期目标】:逐领域(学业/生活/社交/沟通/运动等)列可评估的学期目标。\n"
                f"四、【教学策略】:达成各领域目标的教学方法、分层支持与差异化策略。\n"
                f"五、【教育安排与资源支撑】:课程/课时安排、支持性服务、家校协作、环境调整与资源保障。\n"
                f"六、【评估与调整机制】:阶段性评估方式、目标达成检核与调整节奏。\n"
                f"{_FORMAT_RULE}")
        return (
            f"你是特殊教育个别化训练计划专家(康复师/治疗师视角),精通密集行为干预/ABA。"
            f"请为【单个学生】设计一份 IEP 训练计划——「补哪项、练哪项」的专项康复脚本。{t_ctx}训练主题:{requirement}\n"
            f"【定位】针对某一具体技能缺陷(如构音、运动、感统、行为)做高频、数据驱动的密集干预,"
            f"周期以周/月为单位,由康复师/治疗师主导。\n"
            f"【核心理念(务必贯彻)】面向单个学生的微技能密集干预;把主题拆为可计数最小行为单元;"
            f"高频回合试次(SD-反应-后果);逐次数据记录;行为塑造(塑造/链锁/提示渐褪/强化);"
            f"剔除情感态度、拓展延伸类目标,只保留可观测可测量的行为目标。\n"
            f"【必须包含以下板块,按序输出】\n"
            f"一、【基本情况】:训练对象基本情况、训练周期(共几周/每周几次/每次多少分钟)、主导人员。\n"
            f"二、【评估基线】:训练前基线数据(双轨迹线起点,结合上方基线数据)。\n"
            f"三、【双轨训练目标】:两条轨道各给目标内容与可量化评估标准(如连续3次≥80%)。\n"
            f"四、【核心概念与任务分解】:目标微技能拆解为可计数最小行为单元、每周任务分解。\n"
            f"五、【提示层级】:提示类型与由多到少的渐褪梯度。\n"
            f"六、【强化方案】:强化物、强化程式与频率。\n"
            f"七、【每次训练详细流程】:单次训练的回合试次设计(SD-反应-后果)、试次数与流程步骤。\n"
            f"八、【逐次数据记录表】:每试次可勾记的数据表(正确/提示/错误)设计。\n"
            f"九、【评估追踪】:进度监测与达标判定方式。\n"
            f"十、【调整计划】:据数据的下阶段调整建议。\n"
            f"十一、【泛化设计】:跨场景/人物/材料的泛化安排。\n"
            f"{_FORMAT_RULE}")
    if task == "lesson":
        return (f"你是特殊教育备课专家。请面向「{who}」生成一份完整的分层教学教案。{ctx}要求:{requirement}\n"
                f"{_LAYERED_SKELETON}"
                f"请按【学情分析】【教学目标(分层)】【重难点】【教学准备(分层学具)】"
                f"【教学过程(分步,标注各层差异化任务与辅助)】【评价方式(分层)】结构输出,务必包含学情分析。\n"
                f"{_FORMAT_RULE}")
    if task == "courseware":
        return (f"你是特殊教育课件设计专家。请面向「{who}」生成教学课件内容。{ctx}要求:{requirement}\n"
                f"请按课件页面组织,每页给【标题】+【要点】+【配图建议】,适配该特教类型的认知特点。\n"
                f"{_FORMAT_RULE}")
    if task == "exercise":
        d = _disorders_text(opts)
        qtype = opts.get("questionType", "")   # 题型
        level = opts.get("difficulty", "")     # 难度
        ex_stage = opts.get("stage", "")       # 学段
        direction = opts.get("direction", "")  # 出题方向
        return (f"你是特殊教育训练题设计专家。请为{d}儿童生成训练题。"
                f"题型:{qtype};难度:{level};学段:{ex_stage};出题方向:{direction}。要求:{requirement}\n"
                f"请逐题给【题干】【答案】【解析】,语言简明、贴合该障碍类型;"
                f"如适合图文,请在题干后用文字标注【配图建议:...】以便图文适配。")
    return f"请基于以下要求生成特殊教育教学内容:{requirement}"


def _prompt_designer(task: str, requirement: str, opts: dict) -> str:
    """AIGC 出"提示词":据所选背景信息汇总,产一段高质量提示词(供教师编辑后再生成正文)。"""
    if task == "plan":
        # 训练方案:微技能密集干预理念(不用分层教学骨架)
        disorders = "、".join(opts.get("disorderTypes") or []) or "特殊儿童"
        levels = "、".join(opts.get("disorderLevels") or []) or ""
        dims = "、".join(opts.get("dimensions") or []) or ""
        ctx = (f"残障类型:{disorders};残障等级:{levels};学生学段:{opts.get('stage','')};"
               f"训练场景:{opts.get('trainingScene','')};训练周期:{opts.get('trainingCycle','')};"
               f"训练次数:{opts.get('trainingCount','')};训练维度:{dims}。")
        return (f"你是特殊教育个别化训练提示词工程师。请基于以下背景,为生成「面向单个学生的微技能密集干预训练方案」"
                f"撰写一段结构清晰的中文提示词(prompt)。{ctx}训练主题:{requirement}\n"
                f"提示词须体现:微技能分解、高频回合试次(SD-反应-后果)、逐试次数据记录、行为塑造(提示渐褪/强化),"
                f"剔除情感/拓展目标,只保留可观测可测量的行为目标。请只输出可直接使用的提示词正文。")
    ctx = (f"特教类型:{opts.get('specialEduType','')};教学学段:{opts.get('stage','')};"
           f"教学学科:{opts.get('subject','')};课程安排:{opts.get('schedule','')};"
           f"教学领域:{opts.get('field','')};教学场景:{opts.get('scene','')};"
           f"班级构成:{opts.get('classComposition','')}。")
    kind = {"lesson": "教案", "courseware": "课件"}.get(task, "教学内容")
    extra = _LAYERED_SKELETON if task == "lesson" else ""
    return (f"你是特殊教育教学提示词工程师。请基于以下背景信息,为生成「{kind}」撰写一段结构清晰、"
            f"要素完整的中文提示词(prompt),供后续直接喂给大模型生成正文。{ctx}背景:{requirement}\n"
            f"{extra}"
            f"请只输出可直接使用的提示词正文,须包含学情分析、分层教学目标、对象特点、内容要点与输出格式要求。")


def _courseware_from_lesson(lesson_content: str, opts: dict) -> str:
    set_ = opts.get("specialEduType", "") or "特殊"
    sub = f"{set_} | {opts.get('stage','')} | {opts.get('schedule','40分钟')}"
    return (
        "你是特殊教育课件设计专家。请基于以下已定稿教案,生成一份配套 PPT 课件的结构化内容,"
        "采用温暖友好、结构清晰、高对比的设计理念,适配该特教类型授课特点。\n"
        f"封面副标题参考:{sub}\n"
        f"教案正文:\n{lesson_content}\n\n"
        "请严格只输出如下 JSON(不要任何额外说明、不要 markdown 代码块):\n"
        '{"title":"课题名称","slides":[\n'
        '  {"type":"cover","title":"课题名称","subtitle":"特教类型 | 学段 | 课时"},\n'
        '  {"type":"section","heading":"学情分析","points":["A组(能力较强):...","B组(中等):...","C组(需支持):..."]},\n'
        '  {"type":"section","heading":"教学目标","points":["A组:...","B组:...","C组:..."]},\n'
        '  {"type":"section","heading":"重难点","points":["..."]},\n'
        '  {"type":"section","heading":"教学准备","points":["..."]},\n'
        '  {"type":"section","heading":"教学过程·第一阶段 情境导入","points":["..."]},\n'
        '  {"type":"section","heading":"教学过程·第二阶段 探究学习","points":["..."]},\n'
        '  {"type":"section","heading":"教学过程·第三阶段 分层练习","points":["A组:...","B组:...","C组:..."]},\n'
        '  {"type":"section","heading":"教学过程·第四阶段 总结评价","points":["..."]},\n'
        '  {"type":"section","heading":"分层评价","points":["A组达标标准:...","B组:...","C组:..."]}\n'
        "]}\n"
        "要求:每页 points 简洁(每条不超过40字);凡按能力分层处,要点以「A组」「B组」「C组」开头并标注具体辅助梯度与支持策略;"
        "内容须与教案主题吻合、贴合该特教类型认知特点。"
    )


def _vr_prescription_prompt(requirement: str) -> str:
    """VR 交互训练处方 prompt。入参已脱敏(不含姓名/身份)。ASD 默认感觉友好参数(低亮度/低音量/低运动)。"""
    return (
        "你是特殊教育 VR 交互训练处方专家,面向孤独症(社交沟通)与智力障碍(生活技能)儿童。"
        f"请基于以下已脱敏信息设计一份 VR 训练处方草案。{requirement}\n"
        "【安全约束(务必遵守)】单次时长 ≤10-15 分钟并内建休息;孤独症默认低亮度、低音量、无突发刺激以防感觉超载;"
        "可检测晕动/情绪崩溃即中止(不适熔断)。\n"
        "【必须包含】一、训练目标(可观测);二、VR 场景与任务分解(可重复演练);三、节次计划"
        "(次数/每次时长上限);四、感觉友好参数(亮度/音量/运动强度);五、成人监督与数据观测建议。\n"
        "输出纯文本,层次分明,便于教师编辑定稿。"
    )


async def invoke_teaching(payload: dict) -> dict:
    task = payload.get("task", "lesson_plan")
    # 路由:教学类→TEXT/STANDARD,选不到回退 mock
    picked = await get_router().route(task_type="teaching", modality="TEXT")
    llm = get_llm_for(picked)
    _model = (picked or {}).get("name", "mock")

    # 课件:基于已定稿教案正文生成(无状态草稿)
    if task == "courseware_from_lesson":
        opts = payload.get("options") or {}
        prompt = _courseware_from_lesson(payload.get("lessonContent", ""), opts)
        content = await invoke_and_report(llm, prompt, picked)
        return {"content": content, "model": _model}

    # VR 交互训练处方(带 requirement)
    if task == "vr_prescription":
        prompt = _vr_prescription_prompt(payload.get("requirement", ""))
        content = await invoke_and_report(llm, prompt, picked)
        return {"content": content, "model": _model}

    # 教学模块(新):带 requirement + options
    if task in ("plan", "lesson", "courseware", "exercise") and "requirement" in payload:
        opts = payload.get("options") or {}
        req = payload.get("requirement", "")
        # mode=prompt:出"提示词";mode=optimize:优化教师初稿;否则生成正文
        if payload.get("mode") == "prompt":
            prompt = _prompt_designer(task, req, opts)
        elif payload.get("mode") == "optimize":
            kind = {"plan": "训练方案", "lesson": "教案", "courseware": "课件", "exercise": "习题"}.get(task, "教学内容")
            advice = payload.get("advice", "")
            advice_line = f"教师修改意见(请重点采纳):{advice}\n" if advice else ""
            prompt = (
                f"你是特殊教育备课专家。请在保留教师原意的基础上,优化润色并规范排版以下{kind}初稿"
                f"(完善结构、分层目标、可操作步骤、规范表述、清晰排版)。\n"
                f"{advice_line}"
                f"初稿:\n{req}\n优化稿:"
            )
        else:
            prompt = _teaching_prompt(task, req, opts)
        content = await invoke_and_report(llm, prompt, picked)
        return {"content": content, "model": _model}

    # 训练模块(旧):基于 IEP/教案
    disorder = payload.get("disorderType", "")
    scene = payload.get("scene", "")
    mode = payload.get("mode", "")
    if task == "optimize_lesson":
        # 教师初稿优化:保留原意,优化结构/分层/可操作性/规范表述(初稿经 iepContent 字段承载)
        source = payload.get("iepContent", "")
        prompt = (
            f"你是特殊教育备课专家。请在保留教师原意的基础上,优化润色以下教案初稿"
            f"(完善结构、分层目标、可操作步骤、规范表述;面向 {disorder} 儿童,场景 {scene},{mode}),"
            f"输出完整优化稿。\n教案初稿:\n{source}\n优化稿:"
        )
    elif task == "courseware":
        source = payload.get("lessonPlanContent", "")
        prompt = (
            f"你是特殊教育课件设计助手。基于以下教案,为 {disorder} 儿童设计适配课件大纲"
            f"(场景 {scene},{mode})。教案:\n{source}\n课件大纲:"
        )
    else:
        source = payload.get("iepContent", "")
        prompt = (
            f"你是特殊教育备课助手。基于以下 IEP,为 {disorder} 儿童设计分层教案"
            f"(场景 {scene},{mode})。IEP:\n{source}\n分层教案:"
        )
    content = await invoke_and_report(llm, prompt, picked)
    return {"content": content, "model": _model}

