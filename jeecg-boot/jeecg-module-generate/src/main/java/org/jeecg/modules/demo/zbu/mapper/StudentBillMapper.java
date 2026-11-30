package org.jeecg.modules.demo.zbu.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import org.jeecg.modules.demo.zbu.entity.StudentBill;
import org.jeecg.modules.demo.zbu.vo.StudentBillQuery;
import org.jeecg.modules.demo.zbu.vo.StudentBillRowVO;

/**
 * @Description: 个人账单
 * @Author: jeecg-boot
 * @Date: 2026-01-25
 * @Version: V1.0
 */
public interface StudentBillMapper extends BaseMapper<StudentBill> {

    /** 个人账单分页（单次 JOIN，无 N+1） */
    IPage<StudentBillRowVO> selectBillPage(IPage<StudentBillRowVO> page, @Param("q") StudentBillQuery q);

    /** 当前过滤条件下折后金额合计（总计行） */
    BigDecimal selectBillTotalPrice(@Param("q") StudentBillQuery q);

    /** 当前过滤条件下的账单 id 列表（跨页全选，轻量） */
    List<String> selectBillIds(@Param("q") StudentBillQuery q);

    /** 账单汇总分页（视图 v_student_bill_summary） */
    IPage<Map<String, Object>> selectSummaryPage(IPage<Map<String, Object>> page, @Param("q") StudentBillQuery q);

    /** 账单汇总折后金额合计 */
    BigDecimal selectSummaryTotalPrice(@Param("q") StudentBillQuery q);
}
