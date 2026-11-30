-- =============================================================================
-- 修复脚本 03：重复征订【预览】（只读，不修改任何数据）
-- -----------------------------------------------------------------------------
-- 用途：看清楚 26计科1~5班《C程序设计（第六版）》的重复征订情况，
--       确认无误后再决定是否执行 04 清理脚本。
--
-- 背景：8-28 导入教材选用时，同一份 Excel 里同一班级出现了两次，
--       导入逻辑只查数据库、不查本批次已组装的数据，于是每个班生成了 2 条选用
--       （一条生效、一条失效），每条各生成 45 条征订 → 学生同一学年学期对同一本书
--       有 2 条征订（共 225 组重复）；账单是按"学生+教材名称+学年+学期"生成的，
--       不会重复（本次核对：84 名学生 84 条账单），所以清理征订不影响账单。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. 概况
-- -----------------------------------------------------------------------------
SELECT '1.概况' AS step,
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
          AND school_year = '2026-2027' AND semester = '1') AS selections,
       (SELECT COUNT(*) FROM t_textbook_selection
        WHERE textbook_id = '2068949086372667403'
          AND school_year = '2026-2027' AND semester = '1' AND selection_status = '0') AS inactive_selections;

-- -----------------------------------------------------------------------------
-- 2. 每个班的选用与征订分布（应看到 计科1~5班 各有 2 条选用 / 90 条征订）
-- -----------------------------------------------------------------------------
SELECT c.class_name,
       COUNT(DISTINCT sel.id) AS selections,
       COUNT(DISTINCT CASE WHEN sel.selection_status = '1' THEN sel.id END) AS active_selections,
       COUNT(s.id) AS subs,
       SUM(CASE WHEN s.subscribe_status = '1' THEN 1 ELSE 0 END) AS subscribed
FROM t_textbook_selection sel
LEFT JOIN t_class c ON c.id = sel.class_id
LEFT JOIN t_subscription s ON s.selection_id = sel.id
WHERE sel.textbook_id = '2068949086372667403'
  AND sel.school_year = '2026-2027' AND sel.semester = '1'
GROUP BY c.class_name
ORDER BY c.class_name;

-- -----------------------------------------------------------------------------
-- 3. 重复组明细（抽样 10 组，看每个学生两条征订的差异）
-- -----------------------------------------------------------------------------
SELECT g.student_id, st.student_id AS student_no, c.class_name,
       s.id AS sub_id, s.selection_id, sel.selection_status, s.subscribe_status, s.create_time
FROM (
    SELECT student_id FROM t_subscription
    WHERE textbook_id = '2068949086372667403'
      AND subscription_year = '2026-2027' AND subscription_semester = '1'
    GROUP BY student_id HAVING COUNT(*) > 1
    LIMIT 10
) g
JOIN t_subscription s ON s.student_id = g.student_id
    AND s.textbook_id = '2068949086372667403'
    AND s.subscription_year = '2026-2027' AND s.subscription_semester = '1'
JOIN t_textbook_selection sel ON sel.id = s.selection_id
LEFT JOIN t_student st ON st.id = s.student_id
LEFT JOIN t_class c ON c.id = st.class_id
ORDER BY g.student_id, s.create_time;

-- -----------------------------------------------------------------------------
-- 4. 清理影响面预估（保留规则：已征订优先 → 生效选用优先 → 创建时间早 → id 小）
--    期望：will_delete ≈ 225（每组删 1 条），receive_to_delete = will_delete（每条征订各 1 条领取记录）
-- -----------------------------------------------------------------------------
WITH ranked AS (
    SELECT s.id AS sub_id, s.subscribe_status, s.selection_id, s.student_id,
           ROW_NUMBER() OVER (
               PARTITION BY s.student_id, s.textbook_id, s.subscription_year, s.subscription_semester
               ORDER BY s.subscribe_status DESC, sel.selection_status DESC, s.create_time ASC, s.id ASC
           ) AS rn
    FROM t_subscription s
    JOIN t_textbook_selection sel ON sel.id = s.selection_id
    WHERE s.textbook_id = '2068949086372667403'
      AND s.subscription_year = '2026-2027' AND s.subscription_semester = '1'
)
SELECT '4.清理预估' AS step,
       SUM(CASE WHEN rn > 1 THEN 1 ELSE 0 END) AS will_delete,
       (SELECT COUNT(*) FROM t_receive r
        JOIN ranked x ON x.sub_id = r.subscription_id AND x.rn > 1) AS receive_to_delete,
       SUM(CASE WHEN rn = 1 AND s_status = '0' THEN 1 ELSE 0 END) AS kept_from_inactive_selection
FROM (SELECT r.*, sel.selection_status AS s_status FROM ranked r
      JOIN t_textbook_selection sel ON sel.id = r.selection_id) t;
