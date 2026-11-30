package org.jeecg.modules.demo.zbu.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/** 个人账单列表行（字段名与前端 StudentBillList.vue 期望一致） */
@Data
public class StudentBillRowVO {
    private String id;
    private String studentNo;
    private String studentName;
    private String className;
    private String collegeName;
    private String majorName;
    private String subscriptionYear;
    private String subscriptionSemester;
    private String textbookName;
    private String isbn;
    private BigDecimal price;
    private BigDecimal discountPrice;
    private String subscribeStatus;
    private String receiveStatus;
    private String remark;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;
}
