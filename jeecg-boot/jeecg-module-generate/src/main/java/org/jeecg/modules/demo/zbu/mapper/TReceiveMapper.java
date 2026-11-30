package org.jeecg.modules.demo.zbu.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.jeecg.modules.demo.zbu.entity.TReceive;
import org.jeecg.modules.demo.zbu.vo.TReceiveQuery;
import org.jeecg.modules.demo.zbu.vo.TReceiveRowVO;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;

/**
 * @Description: 领取表
 * @Author: jeecg-boot
 * @Date:   2026-01-23
 * @Version: V1.0
 */
public interface TReceiveMapper extends BaseMapper<TReceive> {

	/** 领取表分页查询（单次 JOIN，无 N+1） */
	IPage<TReceiveRowVO> selectReceivePage(IPage<TReceiveRowVO> page, @Param("q") TReceiveQuery q);

	/** 当前筛选条件下的领取记录主键列表（跨页全选，轻量；返回顺序无意义） */
	List<String> selectReceiveIds(@Param("q") TReceiveQuery q);

	/** 当前筛选条件下的总数（仅 JOIN 活跃筛选条件所需表，无筛选时不产生任何 JOIN） */
	Long selectReceiveCount(@Param("q") TReceiveQuery q);
}
