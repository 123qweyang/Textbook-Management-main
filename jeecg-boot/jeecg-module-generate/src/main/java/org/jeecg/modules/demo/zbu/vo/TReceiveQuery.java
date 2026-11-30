package org.jeecg.modules.demo.zbu.vo;

import java.util.List;
import java.util.regex.Pattern;

import lombok.Data;

/**
 * 领取表查询条件（分页接口与 ID 接口共用）
 *
 * <p>说明：sortColumn / sortOrder 会以 ${} 形式拼入 SQL，因此这里对 setter 做了白名单校验，
 * 控制器侧亦有一层前端列名到数据库列名的映射，双层防护杜绝注入。
 */
@Data
public class TReceiveQuery {

	/** 合法排序列：必须是「表别名.列名」形式 */
	private static final Pattern SAFE_COLUMN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*\\.[A-Za-z_][A-Za-z0-9_]*$");
	/** 合法排序方向 */
	private static final Pattern SAFE_ORDER = Pattern.compile("^(ASC|DESC)$");

	/** 学号（模糊，作用于 st.student_id） */
	private String studentNo;

	/** 学生姓名（模糊，作用于 st.student_name） */
	private String studentName;

	/** 学院（模糊，作用于 c.college_name，即 JOIN 派生值而非冗余字段） */
	private String collegeName;

	/** 专业（模糊，作用于 m.major_name） */
	private String majorName;

	/** 班级（模糊，作用于 cl.class_name） */
	private String className;

	/** ISBN（模糊，作用于 tb.isbn） */
	private String isbn;

	/** 教材名称（模糊，作用于 tb.textbook_name） */
	private String textbookName;

	/** 学年（精确，作用于 sub.subscription_year） */
	private String year;

	/** 学期（精确，作用于 sub.subscription_semester） */
	private String semester;

	/** 领取状态候选值（IN 列表，兼容字典码与中文） */
	private List<String> receiveStatusList;

	/** 学生主键集合过滤（辅导员端：限定管理班级的学生） */
	private List<String> studentIdIn;

	/** 学生主键精确匹配（学生端：仅看本人） */
	private String studentIdEquals;

	/** 排序数据库列（默认按领取时间倒序，与改造前行为一致） */
	private String sortColumn = "r.receive_time";

	/** 排序方向 ASC/DESC */
	private String sortOrder = "DESC";

	/** 白名单校验后赋值，非法值一律回退默认 */
	public void setSortColumn(String sortColumn) {
		if (sortColumn != null && SAFE_COLUMN.matcher(sortColumn).matches()) {
			this.sortColumn = sortColumn;
		}
	}

	/** 白名单校验后赋值，非法值一律回退默认 */
	public void setSortOrder(String sortOrder) {
		if (sortOrder != null) {
			String upper = sortOrder.trim().toUpperCase();
			if (SAFE_ORDER.matcher(upper).matches()) {
				this.sortOrder = upper;
			}
		}
	}
}
