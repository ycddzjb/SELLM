"""教学训练 Agent。
教学(新):task=plan/lesson/courseware/exercise,带 requirement + options
  (残障类型多选/学段/学期/学科/场景/形式/题型等)。
训练(旧IEP,保留兜底):task=lesson_plan/courseware,基于 IEP/教案。
mock LLM 默认不外联;Python 只见脱敏文本,不还原。"""
import logging
from typing import List
from app.adapters.llm import get_llm_for
from app.routing.model_router import get_router
from app.routing.model_registry_client import invoke_and_report
from app.rag.pipeline import retrieve

logger = logging.getLogger(__name__)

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

# ── 培智学校生活语文课标(2016)学段目标:低/中/高年级五领域,供 prompt 注入课标依据 ──
_PEIZHI_YUWEN_STANDARD = {
    "低年级": (
        "低年级段(1~3年级)课标目标:\n"
        "倾听与说话:注意倾听;听懂常用词语/简单句子并适当回应;能模仿运用生活常用语言;"
        "用简短语言表达个人基本需求;能作简单自我介绍;学说普通话。\n"
        "识字与写字:关注汉字、萌发识字兴趣;区别图形与汉字;认读生活常用汉字10~50个;"
        "掌握握笔姿势、认识笔画;能用铅笔描写或抄写常用汉字;按从左到右格式书写(多认少写)。\n"
        "阅读:以正确姿势看书;从图片找出熟悉的人物与情景;知道文字与画面对应;"
        "阅读简单图画了解大意;认识句号逗号问号感叹号;用普通话朗读简单句;诵读诗歌5~10首。\n"
        "综合性学习:熟悉班级环境与同伴交谈获取信息;参加班级学校活动,养成良好语言行为习惯。"
    ),
    "中年级": (
        "中年级段(4~6年级)课标目标:\n"
        "倾听与说话:认真倾听不插话;听懂问询/简单故事;从语气语调理解情绪;使用礼貌用语;"
        "用一句或几句话表达需求;能作自我介绍;简单讲述生活中的事;能简单转述;用普通话交谈;能简单提问。\n"
        "识字与写字:认识常用偏旁部首;累计认读常用汉字50~300个;书写常用词语;"
        "累计会写常用汉字50~100个;能修改错字;养成良好书写习惯与写字姿势(先认后写、多认少写)。\n"
        "阅读:阅读环境常用符号信息;阅读图为主文为辅的图书了解大意;把握事件顺序;"
        "阅读图文短文/一段话获取信息;初步阅读叙事短文了解时地人事;用普通话正确连贯朗读一段话;背诵诗文10~20篇。\n"
        "写话与习作(起步):用图文卡或词语组成一句话;仿写一句话;使用句号;按从左到右顺序写句子;对写话有兴趣。\n"
        "综合性学习:就感兴趣内容提问;参与讲故事/课本剧/朗诵等语言活动;熟悉社区环境认识常见标识。"
    ),
    "高年级": (
        "高年级段(7~9年级)课标目标:\n"
        "倾听与说话:耐心认真倾听并理解意思;听懂生活话题/任务分工操作步骤;能用语言求助;"
        "能向他人介绍自己;简单转述别人说话主要内容;会使用电话沟通;依情境使用恰当语言;养成不懂就问、文明友善交流习惯。\n"
        "识字与写字:掌握常用偏旁部首;累计认读常用汉字100~500个;用硬笔书写;"
        "累计会写常用汉字100~300个;养成良好书写习惯、字迹清楚端正。\n"
        "阅读:用目录页码题目找资料;借助关键词句说出课文主要内容;阅读叙事短文理解重点词句;"
        "阅读简单应用文(通知/公告/说明书)理解主要信息;阅读非连续性文本(时刻表/购物清单)获取信息;"
        "正确朗读课文;背诵诗文18~50篇。\n"
        "写话与习作:乐于书面表达;仿写一段话;根据生活情境图写几句话;借助观察想象写一段话;"
        "能写简单应用文(贺卡/简历/收条/短信);用文字记录个人生活信息。\n"
        "综合性学习:参与社区生活并用图文语言展示经验;参与语言/文化活动;运用语文知识解决生活简单问题。"
    ),
}

# 年级(前端"一年级"~"九年级")→ 课标学段
def _peizhi_stage_key(stage: str) -> str:
    s = stage or ""
    for g in ("一", "二", "三"):
        if g in s:
            return "低年级"
    for g in ("四", "五", "六"):
        if g in s:
            return "中年级"
    for g in ("七", "八", "九"):
        if g in s:
            return "高年级"
    return ""


def _is_peizhi_yuwen(opts: dict) -> bool:
    """命中"培智教育 × 生活语文"→ 走专属教案 builder。"""
    set_ = opts.get("specialEduType", "") or ""
    subject = opts.get("subject", "") or ""
    return ("培智" in set_) and ("生活语文" in subject)


async def _retrieve_textbook_context(requirement: str, opts: dict, top_k: int = 3) -> tuple[str, list[dict]]:
    """从教材库检索相关内容,返回(上下文文本, 原始docs列表)。"""
    # 构建检索查询:结合主题、学段、学科
    stage = opts.get("stage", "")
    subject = opts.get("subject", "")
    query_parts = [requirement]
    if stage:
        query_parts.insert(0, stage)
    if subject and subject != "生活语文":  # 生活语文已在库中,避免重复
        query_parts.insert(0, subject)
    query = " ".join(query_parts)

    # 召回教材内容
    docs = await retrieve(query, category="TEXTBOOK", top_k=top_k)
    if not docs:
        return "", []

    # 组装上下文
    context_lines = ["【参考教材内容】"]
    for i, doc in enumerate(docs, 1):
        source = doc.get("source", "")
        content = doc.get("content", "")
        if source and content:
            context_lines.append(f"{i}. {source}")
            context_lines.append(f"   {content[:200]}...")  # 截取前200字

    return "\n".join(context_lines), docs


def _format_class_profile(profile: dict) -> str:
    """把前端透传的脱敏班级学情快照转为可读文本块(供 prompt 注入)。无有效数据返回空串。
    快照结构:{composition:{total,severe,moderate,mild,other}, students:[{disorderType,disorderLevel,dimensions,...}]}
    均为脱敏聚合,不含明文姓名。"""
    if not isinstance(profile, dict):
        return ""
    comp = profile.get("composition") or {}
    students = profile.get("students") or []
    total = comp.get("total") or 0
    if not total and not students:
        return ""
    lines = ["【本班真实学情(脱敏,据班级花名册)】"]
    lines.append(
        f"班级人数构成:共{total}人(重度{comp.get('severe',0)}/中度{comp.get('moderate',0)}/"
        f"轻度{comp.get('mild',0)}/其它未分级{comp.get('other',0)})。"
    )
    # 逐生脱敏画像(障碍类型/等级 + 诊断维度摘要),供 A/B/C 分层依据真实水平而非凭空虚构
    shown = 0
    for s in students:
        if not isinstance(s, dict):
            continue
        ref = s.get("subjectRef", "")
        dt = s.get("disorderType", "") or ""
        dl = s.get("disorderLevel", "") or ""
        dims = s.get("dimensions", "") or ""
        base = s.get("baselineSummary", "") or ""
        parts = [p for p in [dt, dl] if p]
        line = f"- {ref} {('/'.join(parts))}".rstrip()
        if base:
            line += f";基线:{base}"
        if dims:
            line += f";能力维度:{dims[:200]}"
        lines.append(line)
        shown += 1
    if shown == 0 and total:
        lines.append("(仅有人数构成,无个体画像数据)")
    return "\n".join(lines) + "\n"


def _peizhi_shyw_lesson_prompt(requirement: str, opts: dict, textbook_context: str = "") -> str:
    """培智学校 × 生活语文 专属教案 builder:紧扣教材、语文本位、集体课堂多课时、五段式分层。"""
    stage = opts.get("stage", "")
    semester = opts.get("semester", "")
    klass = opts.get("classComposition", "")
    try:
        total_lessons = int(opts.get("totalLessons") or 1)
    except (TypeError, ValueError):
        total_lessons = 1
    total_lessons = max(1, min(6, total_lessons))

    ctx = (f"教学学段:{stage};学期:{semester};全部课时:{total_lessons}课时;"
           f"班级构成:{klass}。\n")
    # 真实班级学情快照(前端据花名册透传,脱敏聚合);有则注入并要求学情分析据此编写
    profile_block = _format_class_profile(opts.get("classProfile"))
    profile_block = f"\n{profile_block}" if profile_block else ""
    rag_block = f"\n{textbook_context}\n" if textbook_context else ""
    std = _PEIZHI_YUWEN_STANDARD.get(_peizhi_stage_key(stage), "")
    std_block = f"\n【本学段课标目标(编写目标时须对齐)】\n{std}\n" if std else ""
    rag_note = ("务必优先依据上方【参考教材内容】的课文原文、生字词编写:教材分析要摘录课文与生字词,"
                "教学目标、重难点、教学过程都要紧扣该课教材内容;严禁脱离教材另编课文。") if textbook_context else \
               ("未检索到教材原文时,请依据课题与年级,按培智生活语文教材的典型体例合理拟定课文与生字词,"
                "并在教材分析中说明。")
    head = (
        f"你是培智学校生活语文资深备课教师,精通《培智学校义务教育生活语文课程标准(2016)》。"
        f"请围绕课题「{requirement}」设计一份【面向集体课堂、覆盖全部 {total_lessons} 个课时】的完整生活语文教案。\n"
        f"{ctx}{profile_block}{rag_block}{std_block}\n"
        f"{rag_note}\n\n"
        f"【设计理念(务必贯彻)】\n"
        f"1. 语文教育本位:突出语文的工具性与实践性,不做成功能训练/康复脚本;生活情境服务于语言操练。\n"
        f"2. 听说先行、读写跟进、多认少写:先听懂再说出、先认读后书写,会认的字不强求会写。\n"
        f"3. 学情围绕\"要教什么\":分析学生就本课内容\"已经会什么/不会什么/主要困难/需要什么支持\","
        f"不以障碍程度或智商代替教学学情。\n"
        f"4. 分层是\"同一核心内容的差异化参与和表达方式\"(A/B/C 三层),不是让不同学生做难度不同的另一套任务;"
        f"支持策略按\"学生困难→需要的支持→选择的资源\"配置,少而有效。\n"
        f"5. 形成\"学情分析—教学设计—课堂观察—学习评价—更新学情\"闭环。\n\n"
    )
    body = (
        f"【必须按以下十个板块依序输出,标题用【】包裹】\n"
        f"一、【教材分析与课时安排】:①课文内容(摘自教材)②生字/词语/重点句式 ③本课在单元/册的地位与前后联系 "
        f"④课标依据(对齐上方学段目标)⑤课型判断(课文/语文小天地/口语交际/写话与习作)与 {total_lessons} 个课时的"
        f"课时序列规划(如课文:我会听→我会读→我会说→我会认·我会写→我会连),每课时标注听说读写指标。\n"
        f"二、【学情分析(分层)】:围绕本课\"要教什么\",写已有基础/学习困难;再按 A/B/C 三层给出各层就本课内容的"
        f"实际水平与支持需求(依本课实际水平分层,非按障碍程度)。"
        f"{'若上方提供了【本班真实学情】,务必据其人数构成与各生画像编写分层与支持需求,勿凭空虚构学生。' if profile_block else ''}\n"
        f"三、【教学目标(分层)】:先总体目标(围绕听/说/读/写/沟通),再 A/B/C 三层目标,体现同一核心内容下"
        f"差异化的参与与表达方式;可含 * 选择性目标。\n"
        f"四、【教学重点与教学难点】:分别列重点、难点;并按\"困难→支持策略→资源配置\"说明重难点突破。\n"
        f"五、【教学准备】:按\"少而有效\"列核心教具/情境材料/辅助工具/评价工具,并说明各自服务于什么学习需要。\n"
        f"六、【分课时教学过程】:对第1至第{total_lessons}课时逐一展开,每课时先写\"教学主线(共性内容)\"与听说读写"
        f"指标,再用五段式:情境导入→新授内容→课堂练习→课堂总结→作业布置;每个环节在共性主线后标注 A/B/C 三层"
        f"差异化参与方式与教师支持策略(逐级递减:肢体辅助→动作提示→口语提示→独立),作业分层布置。\n"
        f"七、【板书设计】:用文字描述板书布局(课题/生字区/词语区/句子区/图示区/分层目标提示)。\n"
        f"八、【评价方式(分层)】:分层评价标准与具体指标(如认读正确率、主动表达次数、朗读流畅度),"
        f"配课堂观察记录要点;以真实学习证据判断目标达成,坚持生活导向。\n"
        f"九、【教学法建议】:结合本课列适用的情境教学/多感官/任务分析/游戏/示范模仿等方法与行为支持策略。\n"
        f"十、【教学反思与后续调整】:预留目标达成、支持有效性、学情更新与下一课衔接的反思框架,形成闭环。\n\n"
        f"{_FORMAT_RULE}"
    )
    return head + body


def _teaching_prompt(task: str, requirement: str, opts: dict, textbook_context: str = "") -> str:
    """教学模块生成 prompt(训练方案/教案/课件/习题)。"""
    subject = opts.get("subject", "")      # 教学学科
    scene = opts.get("scene", "")          # 教学场景
    stage = opts.get("stage", "")          # 教学学段
    semester = opts.get("semester", "")    # 学期(春/秋)
    set_ = opts.get("specialEduType", "")  # 特教类型
    sched = opts.get("schedule", "")       # 课程安排
    klass = opts.get("classComposition", "")  # 班级构成(总/重/中/轻/正常)
    who = set_ or "特殊"
    ctx = (f"特教类型:{set_};教学学段:{stage};学期:{semester};教学学科:{subject};课程安排:{sched};"
           f"教学场景:{scene};班级构成:{klass}。")

    # 如果有教材上下文,插入到 ctx 后
    if textbook_context:
        ctx += f"\n\n{textbook_context}\n"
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
        # 按"特教类型×学科"分派:培智×生活语文走专属 builder,其它组合走通用逻辑
        if _is_peizhi_yuwen(opts):
            return _peizhi_shyw_lesson_prompt(requirement, opts, textbook_context)
        rag_note = "请优先参考上方【参考教材内容】编写教案,确保教学目标、重难点、教学过程与教材紧密结合。" if textbook_context else ""
        return (f"你是特殊教育备课专家。请面向「{who}」生成一份完整的分层教学教案。{ctx}要求:{requirement}\n"
                f"{rag_note}\n"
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
           f"学期:{opts.get('semester','')};教学学科:{opts.get('subject','')};课程安排:{opts.get('schedule','')};"
           f"教学场景:{opts.get('scene','')};班级构成:{opts.get('classComposition','')}。")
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

        # 如果启用教材 RAG 且任务是教案,先召回教材内容
        textbook_context = ""
        textbook_sources = []
        # 培智×生活语文教案:无条件强制召回教材(不依赖前端 useTextbookRag),top_k 提高至 5
        force_rag = task == "lesson" and _is_peizhi_yuwen(opts)
        if task == "lesson" and (opts.get("useTextbookRag") or force_rag):
            top_k = 5 if force_rag else 3
            textbook_context, textbook_sources = await _retrieve_textbook_context(req, opts, top_k=top_k)
            logger.info(f"[RAG结果] 召回 {len(textbook_sources)} 条教材 (force={force_rag})")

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
            prompt = _teaching_prompt(task, req, opts, textbook_context)
        content = await invoke_and_report(llm, prompt, picked)

        # 返回时附带教材来源
        result = {"content": content, "model": _model}
        if textbook_sources:
            result["textbookSources"] = [
                {
                    "source": doc.get("source", ""),
                    "content": doc.get("content", "")[:300],  # 前300字预览
                    "score": doc.get("score", 0.0)
                }
                for doc in textbook_sources
            ]
        return result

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

