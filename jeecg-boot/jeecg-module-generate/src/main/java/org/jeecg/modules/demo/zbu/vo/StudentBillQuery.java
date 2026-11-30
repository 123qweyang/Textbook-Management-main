package org.jeecg.modules.demo.zbu.vo;

import lombok.Data;
import java.util.List;

/** 个人账单查询条件（列表页与汇总页共用） */
@Data
public class StudentBillQuery {
    /** 学号（模糊） */
    private String studentNo;
    /** 学生姓名（模糊，需 JOIN t_student） */
    private String studentName;
    /** 学院（模糊，作用于 sb.college_name） */
    private String collegeName;
    /** 专业（模糊，作用于 sb.major_name） */
    private String majorName;
    /** 班级（模糊，作用于 sb.class_name） */
    private String className;
    /** 学年（列表=subscriptionYear / 汇总=schoolYear，精确） */
    private String year;
    /** 学期（精确） */
    private String semester;
    /** 教材名称（模糊） */
    private String textbookName;
    /** ISBN（模糊） */
    private String isbn;
    /** 征订状态候选值（IN 列表，兼容字典码与中文） */
    private List<String> subscribeStatusList;
    /** 领取状态候选值（IN 列表，兼容字典码与中文） */
    private List<String> receiveStatusList;
    /** 学号精确匹配（学生端自助视图：强制 student_id = 登录用户名） */
    private String studentIdEquals;
    /** 学号集合过滤（辅导员端：限定管理班级的学生学号） */
    private List<String> studentIdIn;
    /** 排序数据库列（已在服务端白名单校验，禁止外部直接传入） */
    private String sortColumn = "sb.create_time";
    /** 排序方向 ASC/DESC（已白名单校验） */
    private String sortOrder = "DESC";
}
