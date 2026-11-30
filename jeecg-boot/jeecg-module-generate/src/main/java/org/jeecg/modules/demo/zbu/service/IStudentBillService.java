package org.jeecg.modules.demo.zbu.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.jeecg.modules.demo.zbu.entity.StudentBill;
import org.jeecg.modules.demo.zbu.vo.StudentBillQuery;
import org.jeecg.modules.demo.zbu.vo.StudentBillRowVO;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @Description: 个人账单
 * @Author: jeecg-boot
 * @Date:   2026-01-25
 * @Version: V1.0
 */
public interface IStudentBillService extends IService<StudentBill> {

    IPage<StudentBillRowVO> pageBill(IPage<StudentBillRowVO> page, StudentBillQuery q);

    BigDecimal sumBillPrice(StudentBillQuery q);

    List<String> listBillIds(StudentBillQuery q);

    IPage<Map<String, Object>> pageSummary(IPage<Map<String, Object>> page, StudentBillQuery q);

    BigDecimal sumSummaryPrice(StudentBillQuery q);
}
