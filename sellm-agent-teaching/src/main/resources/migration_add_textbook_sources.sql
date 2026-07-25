-- 为 teaching_content 表增加 textbook_sources 字段
-- 用于存储教材来源 JSON 数组: [{source, content, score}]

ALTER TABLE teaching_content
ADD COLUMN textbook_sources TEXT COMMENT 'JSON:教材来源 [{source,content,score}]' AFTER source_id;
