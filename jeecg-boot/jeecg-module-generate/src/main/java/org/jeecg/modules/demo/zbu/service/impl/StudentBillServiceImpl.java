package org.jeecg.modules.demo.zbu.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.jeecg.modules.demo.zbu.entity.StudentBill;
import org.jeecg.modules.demo.zbu.mapper.StudentBillMapper;
import org.jeecg.modules.demo.zbu.service.IStudentBillService;
import org.jeecg.modules.demo.zbu.vo.StudentBillQuery;
import org.jeecg.modules.demo.zbu.vo.StudentBillRowVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 个人账单
 * @Author: jeecg-boot
 * @Date:   2026-01-25
 * @Version: V1.0
 */
@Service
public class StudentBillServiceImpl extends ServiceImpl<StudentBillMapper, StudentBill> implements IStudentBillService {

    @Autowired
    private StudentBillMapper studentBillMapper;

    @Override
    public IPage<StudentBillRowVO> pageBill(IPage<StudentBillRowVO> page, StudentBillQuery q) {
        return studentBillMapper.selectBillPage(page, q);
    }

    @Override
    public BigDecimal sumBillPrice(StudentBillQuery q) {
        BigDecimal v = studentBillMapper.selectBillTotalPrice(q);
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    public List<String> listBillIds(StudentBillQuery q) {
        return studentBillMapper.selectBillIds(q);
    }

    @Override
    public IPage<Map<String, Object>> pageSummary(IPage<Map<String, Object>> page, StudentBillQuery q) {
        return studentBillMapper.selectSummaryPage(page, q);
    }

    @Override
    public BigDecimal sumSummaryPrice(StudentBillQuery q) {
        BigDecimal v = studentBillMapper.selectSummaryTotalPrice(q);
        return v == null ? BigDecimal.ZERO : v;
    }
}
