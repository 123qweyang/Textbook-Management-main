package org.jeecg.modules.demo.zbu.service;

import java.util.List;

import org.jeecg.modules.demo.zbu.entity.TReceive;
import org.jeecg.modules.demo.zbu.vo.TReceiveQuery;
import org.jeecg.modules.demo.zbu.vo.TReceiveRowVO;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @Description: 领取表
 * @Author: jeecg-boot
 * @Date:   2026-01-23
 * @Version: V1.0
 */
public interface ITReceiveService extends IService<TReceive> {

	/** 分页查询领取记录（服务端分页/筛选/排序） */
	IPage<TReceiveRowVO> pageReceive(IPage<TReceiveRowVO> page, TReceiveQuery q);

	/** 当前筛选条件下的全部领取记录主键（跨页全选） */
	List<String> listReceiveIds(TReceiveQuery q);

	/** 当前筛选条件下的总记录数 */
	long countReceive(TReceiveQuery q);
}
