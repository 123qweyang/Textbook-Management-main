package org.jeecg.modules.demo.zbu.service.impl;

import java.util.List;

import org.jeecg.modules.demo.zbu.entity.TReceive;
import org.jeecg.modules.demo.zbu.mapper.TReceiveMapper;
import org.jeecg.modules.demo.zbu.service.ITReceiveService;
import org.jeecg.modules.demo.zbu.vo.TReceiveQuery;
import org.jeecg.modules.demo.zbu.vo.TReceiveRowVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 领取表
 * @Author: jeecg-boot
 * @Date:   2026-01-23
 * @Version: V1.0
 */
@Service
public class TReceiveServiceImpl extends ServiceImpl<TReceiveMapper, TReceive> implements ITReceiveService {

	@Autowired
	private TReceiveMapper tReceiveMapper;

	@Override
	public IPage<TReceiveRowVO> pageReceive(IPage<TReceiveRowVO> page, TReceiveQuery q) {
		return tReceiveMapper.selectReceivePage(page, q);
	}

	@Override
	public List<String> listReceiveIds(TReceiveQuery q) {
		return tReceiveMapper.selectReceiveIds(q);
	}

	@Override
	public long countReceive(TReceiveQuery q) {
		Long total = tReceiveMapper.selectReceiveCount(q);
		return total == null ? 0L : total;
	}
}
