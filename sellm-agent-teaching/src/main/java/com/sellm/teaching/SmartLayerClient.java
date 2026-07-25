package com.sellm.teaching;

import com.sellm.teaching.dto.TeachingGenerateResponse;

/** 调 Python 智能层生成教案/课件文本。task=lesson_plan|courseware。 */
public interface SmartLayerClient {
    /**
     * @param task "lesson_plan" 或 "courseware"
     * @param iepContentOrPlan 已脱敏:lesson_plan 传 IEP 内容;courseware 传定稿教案文本
     */
    String generate(String task, String iepContentOrPlan, String disorderType, String scene, String mode);

    /**
     * 教学模块通用生成(教案/课件/案例/习题)。
     * @param contentType LESSON/COURSEWARE/CASE/EXERCISE
     * @param requirement 已脱敏的标题+要求文本
     * @param optionsJson 选项 JSON(残障类型/领域/形式/学科/题型/难度/学段/方向等)
     * @return 结构化响应(content + 可选 textbookSources)
     */
    TeachingGenerateResponse generateContent(String contentType, String requirement, String optionsJson);

    /**
     * 据要求 AIGC 出"提示词"(教师可编辑),供随后据提示词生成正文。
     * 默认复用 generateContent(stub/旧实现无需单独实现)。
     */
    default String generatePrompt(String contentType, String requirement, String optionsJson) {
        return generateContent(contentType, requirement, optionsJson).getContent();
    }

    /**
     * 基于已定稿教案正文生成 PPT 课件文本。默认复用 generateContent(type=COURSEWARE)。
     */
    default String generateCoursewareFromLesson(String lessonContent, String optionsJson) {
        return generateContent("COURSEWARE", lessonContent, optionsJson).getContent();
    }

    /**
     * 优化教师上传的初稿(保留原意,按修改意见完善结构/分层/排版/规范表述)。
     * 默认复用 generateContent(stub/旧实现无需单独实现)。
     * @param contentType LESSON/PLAN/...; @param draft 已脱敏的教师初稿正文; @param advice 已脱敏的修改意见(可空)
     */
    default String optimizeContent(String contentType, String draft, String advice, String optionsJson) {
        return generateContent(contentType, draft, optionsJson).getContent();
    }

    /**
     * 生成 VR 训练处方草案(social/生活技能场景)。入参已脱敏,不还原。
     * 默认复用 generateContent(type=VR_PRESCRIPTION),便于 stub/旧实现无需单独实现。
     * @param disorderType ASD/智力障碍; @param trainGoal 社交沟通/生活技能; @param sceneId 场景; @param anonProfile 脱敏画像(可空)
     */
    default String generateVrPrescription(String disorderType, String trainGoal, String sceneId, String anonProfile) {
        String req = "障碍类型:" + disorderType + ";训练目标:" + trainGoal
                + ";场景:" + (sceneId == null ? "" : sceneId)
                + ";画像:" + (anonProfile == null ? "" : anonProfile);
        return generateContent("VR_PRESCRIPTION", req, null).getContent();
    }
}
