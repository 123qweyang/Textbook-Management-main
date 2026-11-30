package org.jeecg.modules.demo.zbu.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 教材选用 → 征订生成结果统计
 *
 * <p>用于替代原来"生成 0 条也返回成功"的静默行为：调用方能拿到
 * 班级人数、实际新增条数、因重复跳过的人数以及跳过原因，从而在
 * 页面上给出明确提示（例如"该班级学生已存在同教材征订，未生成"）。</p>
 */
@Data
public class SubscriptionGenResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 班级下的有效学生数 */
    private int totalStudents;

    /** 本次实际新增的征订记录数 */
    private int created;

    /** 因"学生+教材+学年+学期"已存在征订而跳过的人数 */
    private int skippedExist;

    /** 补充说明（班级无学生、选用已失效等） */
    private String message = "";

    public static SubscriptionGenResult of(String message) {
        SubscriptionGenResult result = new SubscriptionGenResult();
        result.setMessage(message == null ? "" : message);
        return result;
    }

    /** 本次是否一条征订都没有新增 */
    public boolean createdNothing() {
        return created <= 0;
    }

    /**
     * 生成一句话摘要，直接拼进接口返回消息里给老师看
     */
    public String summary() {
        // 班级没有学生 / 选用已失效等"压根没处理学生"的情况，只回说明，避免出现"班级有效学生0人"的误导
        if (created <= 0 && totalStudents <= 0 && message != null && !message.isEmpty()) {
            return message;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("班级有效学生").append(totalStudents).append("人，新增征订").append(created).append("条");
        if (skippedExist > 0) {
            sb.append("，已有同教材同年度征订跳过").append(skippedExist).append("人");
        }
        if (message != null && !message.isEmpty()) {
            sb.append("；").append(message);
        }
        return sb.toString();
    }
}
