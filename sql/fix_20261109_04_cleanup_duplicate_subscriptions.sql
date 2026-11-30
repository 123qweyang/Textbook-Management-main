-- =============================================================================
-- 修复脚本 04：（可选）清理 26计科1~5班《C程序设计（第六版）》的重复征订
-- -----------------------------------------------------------------------------
-- 请先执行 03 预览脚本确认数字（期望 682 条征订 / 225 组重复 / 16 条选用，
-- 其中 计科1~5班 每班 90 条征订、2 条选用），再执行本脚本。
--
-- 处理规则（按"每个学生 + 每本教材 + 每学年 + 每学期只保留 1 条"）：
--   1) 每组保留：已征订优先 → 选用生效优先 → 创建时间早 → id 小；
--   2) 删除其余重复征订，并同步删除它们各自的领取记录（本系统每条征订都有 1 条领取记录）；
--   3) 保留下来的、原先挂在"失效选用"上的征订，改挂到同班同书同学年学期的"生效选用"上；
--   4) 删除已经没有征订的 5 条失效选用记录；
--   5) 输出前后对比。
--
-- 不动的数据：
--   * student_bill（个人账单）：账单按"学生+教材名称+学年+学期"生成，没有重复（已核对 84 名学生 84 条账单），
--     合并征订不会影响账单；
--   * 其它教材、其它班级的任何征订/选用/领取记录。
--
-- 影响范围：只处理 textbook_id = 2068949086372667403（《C程序设计（第六版）》）
--           school_year = 2026-2027、semester = 1 的数据。
-- 执行前备份：
--   mysqldump -h127.0.0.1 -uroot -p --single-transaction --default-character-set=utf8mb4 \
--     jeecg-boot t_subscription t_textbook_selection t_receive > ~/bak_c_prog_$(date +%F_%H%M).sql
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 步骤 0：处理前概况（与 03 预览脚本一致，便于前后对照）
-- -----------------------------------------------------------------------------
SELECT '0.清理前' AS step,
       (SELECT COUNT(*) FROM t_subscription
        WHERE textbook_id = '2068949086372667403'
          AND subscription_year = '2026-2027' AND subscription_semester = '1') AS subs,
       (SELECT COUNT(*) FROM (
            SELECT student_id FROM t_subscription
            WHERE textbook_id = '2068949086372667403'
              AND subscription_year = '2026-2027' AND subscription_semester = '1'
            GROUP BY student_id HAVING COUNT(*) > 1) t) AS dup_groups,
       (SELECT COUNT(*) FROM t_textbook_selection
        WHERE textbook_id = '2068949086372667403'
          AND school_year = '2026-2027' AND semester = '1') AS selections;

-- -----------------------------------------------------------------------------
-- 步骤 1：装临时表 + 计算保留项 / 待删除项
-- -----------------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_subs;
CREATE TEMPORARY TABLE tmp_c_prog_subs AS
SELECT s.id AS sub_id, s.selection_id, s.student_id, s.textbook_id,
       s.subscription_year, s.subscription_semester, s.subscribe_status, s.create_time,
       sel.selection_status
FROM t_subscription s
JOIN t_textbook_selection sel ON sel.id = s.selection_id
WHERE s.textbook_id = '2068949086372667403'
  AND s.subscription_year = '2026-2027'
  AND s.subscription_semester = '1';

DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_keep;
CREATE TEMPORARY TABLE tmp_c_prog_keep AS
SELECT sub_id FROM (
    SELECT sub_id,
           ROW_NUMBER() OVER (
               PARTITION BY student_id, textbook_id, subscription_year, subscription_semester
               ORDER BY subscribe_status DESC, selection_status DESC, create_time ASC, sub_id ASC
           ) AS rn
    FROM tmp_c_prog_subs
) t
WHERE t.rn = 1;

DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_delete;
CREATE TEMPORARY TABLE tmp_c_prog_delete AS
SELECT d.sub_id
FROM tmp_c_prog_subs d
LEFT JOIN tmp_c_prog_keep k ON k.sub_id = d.sub_id
WHERE k.sub_id IS NULL;

SELECT '1.待删除的重复征订数' AS step, COUNT(*) AS will_delete FROM tmp_c_prog_delete;

-- -----------------------------------------------------------------------------
-- 步骤 2：先删领取记录，再删征订记录
-- -----------------------------------------------------------------------------
DELETE r FROM t_receive r
JOIN tmp_c_prog_delete d ON d.sub_id = r.subscription_id;

DELETE s FROM t_subscription s
JOIN tmp_c_prog_delete d ON d.sub_id = s.id;

-- -----------------------------------------------------------------------------
-- 步骤 3：保留项从"失效选用"改挂到"生效选用"
-- -----------------------------------------------------------------------------
UPDATE t_subscription s
JOIN tmp_c_prog_subs d ON d.sub_id = s.id
JOIN tmp_c_prog_keep k ON k.sub_id = d.sub_id
JOIN t_textbook_selection oldsel ON oldsel.id = s.selection_id AND oldsel.selection_status = '0'
JOIN t_textbook_selection newsel
     ON newsel.class_id = oldsel.class_id
    AND newsel.textbook_id = oldsel.textbook_id
    AND newsel.school_year = oldsel.school_year
    AND newsel.semester = oldsel.semester
    AND newsel.selection_status = '1'
    AND newsel.id <> oldsel.id
SET s.selection_id = newsel.id,
    s.update_time = NOW();

-- -----------------------------------------------------------------------------
-- 步骤 4：删除已经没有征订的重复（失效）选用
-- -----------------------------------------------------------------------------
DELETE sel FROM t_textbook_selection sel
WHERE sel.textbook_id = '2068949086372667403'
  AND sel.school_year = '2026-2027'
  AND sel.semester = '1'
  AND sel.selection_status = '0'
  AND NOT EXISTS (SELECT 1 FROM t_subscription s WHERE s.selection_id = sel.id);

-- -----------------------------------------------------------------------------
-- 步骤 5：清理后验证
--   期望：subs=457 / dup_groups=0 / selections=11
--   说明：这本书共有 10 个班选用，其中 计科1~5班 各有 2 条选用、90 条征订（重复），
--         大数据1~3班、应用专1/2班 各 1 条选用、45~49 条征订（正常），
--         所以清理后总数 = 225（计科）+ 232（其它班）= 457，重复组归零，选用 16→11。
-- -----------------------------------------------------------------------------
SELECT '5.清理后' AS step,
       (SELECT COUNT(*) FROM t_subscription
        WHERE textbook_id = '2068949086372667403'
          AND subscription_year = '2026-2027' AND subscription_semester = '1') AS subs,
       (SELECT COUNT(*) FROM (
            SELECT student_id FROM t_subscription
            WHERE textbook_id = '2068949086372667403'
              AND subscription_year = '2026-2027' AND subscription_semester = '1'
            GROUP BY student_id HAVING COUNT(*) > 1) t) AS dup_groups,
       (SELECT COUNT(*) FROM t_textbook_selection
        WHERE textbook_id = '2068949086372667403'
          AND school_year = '2026-2027' AND semester = '1') AS selections;

SELECT c.class_name, COUNT(*) AS subs,
       SUM(CASE WHEN s.subscribe_status = '1' THEN 1 ELSE 0 END) AS subscribed
FROM t_subscription s
LEFT JOIN t_textbook_selection sel ON sel.id = s.selection_id
LEFT JOIN t_class c ON c.id = sel.class_id
WHERE s.textbook_id = '2068949086372667403'
  AND s.subscription_year = '2026-2027'
  AND s.subscription_semester = '1'
GROUP BY c.class_name
ORDER BY c.class_name;

DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_delete;
DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_keep;
DROP TEMPORARY TABLE IF EXISTS tmp_c_prog_subs;
