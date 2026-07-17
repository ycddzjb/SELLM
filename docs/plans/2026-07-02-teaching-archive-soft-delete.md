# 教学档案软删除 + 角色化删除权限

## 需求
教师/康复师删除教学档案 = 软删除(打标记,从其视图消失);超管端能看到带软删标记的档案,仍可查看/导出/删除;只有超管可硬删除(永久)。

## 现状(已探明)
- 教学档案 = sellm-agent-teaching 的 `teaching_content` 表(contentType=LESSON/COURSEWARE 且 status=FINALIZED),前端 TeachingArchiveView.vue 走 `/api/teaching/contents` + `/all`。
- **软删主体已实现**:teacher 删→softDelete(deleted=1),超管删→hardDelete(物理);deleted 列已存在;查询过滤 deleted=0。
- **康复师 = TEACHER 角色**(Role 枚举注释明确),无需新角色码。
- **缺口/bug**:
  1. 超管 `/all`(findAllByType)也带 `AND deleted=0`,软删档案对超管不可见 → 需求"超管仍可查看"无法满足。
  2. `AppService.hardDelete` 用 `findById`(过滤 deleted=0)做存在性校验 → **超管无法硬删已软删的档案**(报 NOT_FOUND)。
  3. `deleted` 未暴露到 ContentResponse/resultMap → 前端无法打软删标记。

## 设计
- 超管 `/all` 列表**包含软删档案**(不过滤 deleted),每条带 `deleted` 标记;活跃在前、已删在后。teacher 的 `/`(findByOwnerAndType)与 `/{id}`(findById)**保持过滤 deleted=0**(教师视图仍干净、软删即消失)。
- 超管硬删要能作用于已软删档案:新增 `findByIdAny`(不过滤 deleted)供 hardDelete 存在性校验。
- 删除语义不变:超管 DELETE=硬删(永久),teacher DELETE=软删。康复师复用 TEACHER。
- 前端:超管视图对 `deleted=1` 的行显示"已删除"标签,删除按钮文案区分(超管=永久删除、教师=删除)。

## 变更清单

### 后端 sellm-agent-teaching
1. `TeachingContent.java`:加 `Integer deleted` 字段 + getter/setter。
2. `mybatis/TeachingContentMapper.xml`:
   - `contentMap` 加 `<result column="deleted" property="deleted"/>`。
   - 三个 SELECT 列清单都加 `deleted` 列(findById/findByOwnerAndType/findAllByType)。
   - `findById`、`findByOwnerAndType` 保留 `AND deleted = 0`。
   - `findAllByType`:**去掉 `AND deleted = 0`**,`ORDER BY deleted ASC, id DESC`。
   - 新增 `findByIdAny`(SELECT ... WHERE id=#{id},无 deleted 过滤)。
3. `TeachingContentMapper.java`:加 `findByIdAny` 方法。
4. `TeachingContentRepository.java`:fromRow 映射 `deleted`(Number→Integer,null 兜底 0);加 `findByIdAny`。
5. `TeachingContentAppService.java`:`hardDelete` 改用 `repo.findByIdAny(id)` 做存在性校验(可硬删软删档案)。
6. `dto/ContentResponse.java`:加 `deleted` 字段 + of() 赋值 + getter。

### 前端 TeachingArchiveView.vue
7. 表格加"状态"列:超管视角对 `row.deleted === 1` 显示红色"已删除"标签,否则"已归档"。
8. load():超管的 `/all` 现在含软删档案,保留 `status==='FINALIZED'` 过滤;软删档案照常可查看/导出。
9. onDelete():按角色区分确认文案——超管"永久删除,不可恢复";教师"删除(将从你的列表移除)"。
10. (可选)超管视图排序:活跃在前、已删在后(后端已排,前端 sort 兜底即可)。

### 测试 sellm-agent-teaching
11. 新增 `TeachingContentSoftDeleteTest`(或扩现有):
    - 教师软删自己 content 后,本人 `/` 列表不含、`/{id}` 404。
    - 软删后超管 `/all` **仍能看到**该档案且 `deleted=1`。
    - 超管对已软删档案硬删成功(修复 bug 的回归)。
    - 教师删他人 403(行级)。

### 收尾
12. reactor 构建:`backend/mvnw -f pom.xml -pl sellm-agent-teaching -am test` 全绿。
13. 重打包 teaching jar + 重启 agent-teaching(带 SELLM_NACOS_ENABLED=true + dev profile),等重注册。
14. 前端 build 绿;经网关 8888 端到端验证(教师软删→超管可见带标记→超管硬删)。
15. 追加 dev_workspace/.claude/CLAUDE_CHANGES.md。

## 待确认(执行时)
- dev H2 库:teaching_content 的 deleted 列已存在(schema.sql),无需 ALTER;仅代码层暴露。
- agent-teaching 当前在跑(8081),需重打包→停→重启(和之前 assessment/aids 同款流程,期间教学模块短暂下线)。

## 风险
- 低。改动集中在 teaching_content 读写与响应,不涉及别的表/服务。
- findAllByType 去掉 deleted 过滤只影响超管 `/all`(教师视图不变);现有 lesson-plans 姊妹端点不动。
- 语义:超管删除是永久硬删,前端加明确二次确认文案避免误删。
