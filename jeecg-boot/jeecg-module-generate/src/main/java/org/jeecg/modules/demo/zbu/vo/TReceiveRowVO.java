package org.jeecg.modules.demo.zbu.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/**
 * 领取表列表行
 *
 * <p>字段名与前端 TReceiveList.vue 期望的驼峰名保持一致；学院/专业/班级/教材等均取自 JOIN 派生值，
 * 不使用 t_receive 上的冗余 college_name（两者有 809 行不一致，沿用派生值可保证筛选与展示一致）。
 */
@Data
public class TReceiveRowVO {

	/** 领取记录主键 */
	private String id;

	/** 领取人（t_student.id） */
	private String receiveOperator;

	/** 关联征订记录主键 */
	private String subscriptionId;

	/** 学号（t_student.student_id） */
	private String studentNo;

	/** 学生姓名 */
	private String studentName;

	/** 学院（t_college.college_name，JOIN 派生） */
	private String collegeName;

	/** 专业名称 */
	private String majorName;

	/** 班级名称 */
	private String className;

	/** 教材名称 */
	private String textbookName;

	/** ISBN */
	private String isbn;

	/** 征订学年 */
	private String subscriptionYear;

	/** 征订学期，出参前归一化为 第一学期/第二学期 */
	private String subscriptionSemester;

	/** 领取状态，出参前归一化为 已领取/未领取 */
	private String receiveStatus;

	/** 领取时间 */
	@JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
	private Date receiveTime;

	/** 领取备注 */
	private String receiveRemark;

	/** 创建时间 */
	@JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
	private Date createTime;

	/** 更新时间 */
	@JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
	private Date updateTime;
}
