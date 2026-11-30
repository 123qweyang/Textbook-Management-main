-- =============================================================================
-- 修复脚本 01：补建《工程管理概论》缺失的征订记录（本次故障的直接数据修复）
-- -----------------------------------------------------------------------------
-- 背景：
--   2026-09-16 09:24:10 在 26工程1班 新增教材选用时误选了《土木工程制图（第六版）》，
--   系统按"学生 + 教材 + 学年 + 学期"去重，而该班 60 名学生当时已有土木工程制图的征订
--   （2026-08-28 由另一条选用生成），于是本次新增生成 0 条征订且不报错；
--   09:25:15 教师把教材改成正确的《工程管理概论》，但旧的编辑逻辑只级联"已存在的"征订，
--   一条都没有时会直接 return，永远不会补建 → 该条选用生效、班级 60 人，却一直没有征订记录。
--
-- 目标数据：
--   选用记录 2100032965337739265（26工程1班 / 2026-2027 / 第一学期 / 生效）
--   教材     2099664432422514689（《工程管理概论》（第四版），ISBN 9787112314300）
--
-- 说明：
--   1) 脚本幂等，可重复执行；只补"班级里还没有该教材该学年学期征订"的学生；
--   2) 补出来的是"未征订(0)"状态，学生登录后在"我的征订"里确认后才生成账单；
--   3) 请在服务器上先执行步骤 1 记录现场，再执行步骤 2，最后执行步骤 3 验证。
--
-- 执行前务必备份（示例，按服务器实际账号/库名调整）：
--   mysqldump -h127.0.0.1 -uroot -p --single-transaction --default-character-set=utf8mb4 \
--     jeecg-boot t_subscription t_textbook_selection > ~/bak_before_fix_$(date +%F_%H%M).sql
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 步骤 1：执行前检查
--   期望：目标选用 1 条；班级有效学生 60；该选用下已有征订 0；待补建 60
-- -----------------------------------------------------------------------------
SELECT '1.目标选用记录' AS step,
       sel.id, sel.class_id, c.class_name, sel.textbook_id, t.textbook_name, t.isbn,
       sel.school_year, sel.semester, sel.selection_status
FROM t_textbook_selection sel
LEFT JOIN t_class c ON c.id = sel.class_id
LEFT JOIN t_textbook t ON t.id = sel.textbook_id
WHERE sel.id = '2100032965337739265';

SELECT '2.班级有效学生数' AS step, COUNT(*) AS student_count
FROM t_student
WHERE class_id = '2093157654578962475' AND status = '1';

SELECT '3.该选用下已有征订数' AS step, COUNT(*) AS sub_count
FROM t_subscription
WHERE selection_id = '2100032965337739265';

SELECT '4.待补建条数' AS step, COUNT(*) AS will_insert
FROM t_student s
JOIN t_textbook_selection sel ON sel.id = '2100032965337739265'
WHERE s.class_id = sel.class_id
  AND s.status = '1'
  AND NOT EXISTS (
      SELECT 1 FROM t_subscription x
      WHERE x.student_id = s.id
        AND x.textbook_id = sel.textbook_id
        AND x.subscription_year = sel.school_year
        AND x.subscription_semester = sel.semester);

-- -----------------------------------------------------------------------------
-- 步骤 2：补建征订（未征订状态）
--   重复执行时，NOT EXISTS 会让影响行数变成 0，不会产生重复数据
-- -----------------------------------------------------------------------------
INSERT INTO t_subscription
    (id, student_id, textbook_id, selection_id, major_id,
     subscription_year, subscription_semester, subscribe_status, remark, create_time, update_time)
SELECT REPLACE(UUID(), '-', ''), s.id, sel.textbook_id, sel.id, sel.major_id,
       sel.school_year, sel.semester, '0', '', NOW(), NOW()
FROM t_student s
JOIN t_textbook_selection sel ON sel.id = '2100032965337739265'
WHERE s.class_id = sel.class_id
  AND s.status = '1'
  AND NOT EXISTS (
      SELECT 1 FROM t_subscription x
      WHERE x.student_id = s.id
        AND x.textbook_id = sel.textbook_id
        AND x.subscription_year = sel.school_year
        AND x.subscription_semester = sel.semester);

-- -----------------------------------------------------------------------------
-- 步骤 3：执行后验证
--   期望：sub_count = 60（其中 subscribed_count 为学生已确认的数量，正常是 0）
-- -----------------------------------------------------------------------------
SELECT '5.修复后该选用下的征订数' AS step,
       COUNT(*) AS sub_count,
       SUM(CASE WHEN subscribe_status = '1' THEN 1 ELSE 0 END) AS subscribed_count
FROM t_subscription
WHERE selection_id = '2100032965337739265';

-- -----------------------------------------------------------------------------
-- 步骤 4（巡检用）：2026-2027 学年所有"生效但没有任何征订"的选用
--   正常情况只会剩下"班级里还没有学生"的空班；若有学生却 0 征订，说明是同类问题，
--   可以在页面用【补生成征订】按钮或调用接口补建。
-- -----------------------------------------------------------------------------
SELECT sel.id, c.class_name, t.textbook_name, sel.school_year, sel.semester, sel.create_time,
       (SELECT COUNT(*) FROM t_student s WHERE s.class_id = sel.class_id AND s.status = '1') AS students,
       (SELECT COUNT(*) FROM t_subscription sub WHERE sub.selection_id = sel.id) AS subs
FROM t_textbook_selection sel
LEFT JOIN t_class c ON c.id = sel.class_id
LEFT JOIN t_textbook t ON t.id = sel.textbook_id
WHERE sel.selection_status = '1'
  AND sel.school_year = '2026-2027'
  AND NOT EXISTS (SELECT 1 FROM t_subscription sub WHERE sub.selection_id = sel.id)
ORDER BY sel.class_id, sel.create_time;
