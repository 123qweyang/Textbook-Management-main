package org.jeecg.modules.demo.zbu.controller;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.common.system.query.QueryRuleEnum;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.demo.zbu.entity.*;
import org.jeecg.modules.demo.zbu.service.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;

import org.jeecgframework.poi.excel.ExcelImportUtil;
import org.jeecgframework.poi.excel.def.NormalExcelConstants;
import org.jeecgframework.poi.excel.entity.ExportParams;
import org.jeecgframework.poi.excel.entity.ImportParams;
import org.jeecgframework.poi.excel.entity.enmus.ExcelType;
import org.apache.shiro.SecurityUtils;
import org.jeecg.common.system.vo.LoginUser;
import org.jeecgframework.poi.excel.view.JeecgEntityExcelView;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.modules.demo.zbu.vo.ImportErrorExportUtil;
import org.jeecg.modules.demo.zbu.vo.SubscriptionGenResult;
import org.jeecg.modules.demo.zbu.util.SemesterUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.apache.shiro.authz.annotation.RequiresPermissions;

/**
 * @Description: 教材选用表
 * @Author: jeecg-boot
 * @Date: 2026-01-19
 * @Version: V1.0
 */
@Tag(name = "教材选用表")
@RestController
@RequestMapping("/zbu/tTextbookSelection")
@Slf4j
public class TTextbookSelectionController extends JeecgController<TTextbookSelection, ITTextbookSelectionService> {
	@Autowired
	private ITTextbookSelectionService tTextbookSelectionService;
	@Autowired
	private ITStudentService tStudentService;
	@Autowired
	private ITSubscriptionService tSubscriptionService;
	@Autowired
	private ITMajorService tMajorService;
	@Autowired
	private ITClassService tClassService;
	@Autowired
	private ITTextbookService tTextbookService;
	@Autowired
	private ITReceiveService tReceiveService;
	@Autowired
	private IStudentBillService tStudentBillService;
	@Autowired
	private StudentAllBillSummaryController studentAllBillSummaryController;
	@Autowired
	private JdbcTemplate jdbcTemplate;
	@Value("${jeecg.path.upload}")
	private String uploadPath;

	/**
	 * 分页列表查询
	 *
	 * @param tTextbookSelection
	 * @param pageNo
	 * @param pageSize
	 * @param req
	 * @return
	 */
	@Operation(summary = "教材选用表-分页列表查询")
	@GetMapping(value = "/list")
	public Result<?> queryPageList(TTextbookSelection tTextbookSelection,
								   @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
								   @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
								   HttpServletRequest req) {

		// 构建基础SQL（使用视图）
		String baseSql = "SELECT * FROM v_textbook_selection_with_isbn WHERE 1=1";
		String countSql = "SELECT COUNT(*) FROM v_textbook_selection_with_isbn WHERE 1=1";

		// 添加查询条件
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getMajorId())) {
			baseSql += " AND majorId = '" + tTextbookSelection.getMajorId() + "'";
			countSql += " AND majorId = '" + tTextbookSelection.getMajorId() + "'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getMajorName())) {
			baseSql += " AND majorName LIKE '%" + tTextbookSelection.getMajorName() + "%'";
			countSql += " AND majorName LIKE '%" + tTextbookSelection.getMajorName() + "%'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getClassId())) {
			baseSql += " AND classId = '" + tTextbookSelection.getClassId() + "'";
			countSql += " AND classId = '" + tTextbookSelection.getClassId() + "'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getClassName())) {
			baseSql += " AND className LIKE '%" + tTextbookSelection.getClassName() + "%'";
			countSql += " AND className LIKE '%" + tTextbookSelection.getClassName() + "%'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getTextbookId())) {
			baseSql += " AND textbookId = '" + tTextbookSelection.getTextbookId() + "'";
			countSql += " AND textbookId = '" + tTextbookSelection.getTextbookId() + "'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getTextbookName())) {
			baseSql += " AND textbookName LIKE '%" + tTextbookSelection.getTextbookName() + "%'";
			countSql += " AND textbookName LIKE '%" + tTextbookSelection.getTextbookName() + "%'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getIsbn())) {
			baseSql += " AND isbn LIKE '%" + tTextbookSelection.getIsbn() + "%'";
			countSql += " AND isbn LIKE '%" + tTextbookSelection.getIsbn() + "%'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getSchoolYear())) {
			baseSql += " AND schoolYear = '" + tTextbookSelection.getSchoolYear() + "'";
			countSql += " AND schoolYear = '" + tTextbookSelection.getSchoolYear() + "'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getSemester())) {
			baseSql += " AND semester LIKE '%" + tTextbookSelection.getSemester() + "%'";
			countSql += " AND semester LIKE '%" + tTextbookSelection.getSemester() + "%'";
		}
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getSelectionStatus())) {
			baseSql += " AND selectionStatus LIKE '%" + tTextbookSelection.getSelectionStatus() + "%'";
			countSql += " AND selectionStatus LIKE '%" + tTextbookSelection.getSelectionStatus() + "%'";
		}

		// 添加排序（支持动态排序）
		String column = req.getParameter("column");
		String order = req.getParameter("order");
		if (oConvertUtils.isNotEmpty(column) && oConvertUtils.isNotEmpty(order)) {
			// 白名单校验，防止SQL注入
			Set<String> allowedColumns = new HashSet<>(Arrays.asList(
					"majorId", "majorName", "classId", "className",
					"textbookId", "textbookName", "isbn", "schoolYear",
					"semester", "selectionStatus", "createTime", "updateTime",
					"id", "quantity", "price", "totalPrice"));
			if (allowedColumns.contains(column)) {
				// 只允许asc或desc
				String orderUpper = order.toUpperCase();
				if ("ASC".equals(orderUpper) || "DESC".equals(orderUpper)) {
					baseSql += " ORDER BY " + column + " " + orderUpper;
				} else {
					baseSql += " ORDER BY createTime DESC";
				}
			} else {
				baseSql += " ORDER BY createTime DESC";
			}
		} else {
			baseSql += " ORDER BY createTime DESC";
		}

		// 添加分页
		int offset = (pageNo - 1) * pageSize;
		baseSql += " LIMIT " + offset + ", " + pageSize;

		log.info("【教材选用列表】执行SQL：{}", baseSql);

		// 执行查询
		List<Map<String, Object>> records = jdbcTemplate.queryForList(baseSql);

			// 列表不再手动转换中文，由前端 dictCode 自动翻译，避免编辑时脏写回数据库

		// 获取总数
		int total = jdbcTemplate.queryForObject(countSql, Integer.class);

		// 构建分页结果
		Map<String, Object> result = new HashMap<>();
		result.put("records", records);
		result.put("total", total);
		result.put("size", pageSize);
		result.put("current", pageNo);
		result.put("pages", (total + pageSize - 1) / pageSize);

		log.info("【教材选用列表】查询结果总数：{}", total);
		return Result.OK(result);
	}

	/**
	 * 添加
	 *
	 * @param tTextbookSelection
	 * @return
	 */
	@AutoLog(value = "教材选用表-添加")
	@Operation(summary = "教材选用表-添加")
	@RequiresPermissions("zbu:t_textbook_selection:add")
	@PostMapping(value = "/add")
	@Transactional(rollbackFor = Exception.class)
	public Result<String> add(@RequestBody TTextbookSelection tTextbookSelection) {
		// 0. 默认值兜底（与导入保持一致：学期统一为字典码，未传生效状态默认生效）
		if (oConvertUtils.isEmpty(tTextbookSelection.getSelectionStatus())) {
			tTextbookSelection.setSelectionStatus("1");
		}
		if (oConvertUtils.isEmpty(tTextbookSelection.getSemester())) {
			tTextbookSelection.setSemester("1");
		} else {
			tTextbookSelection.setSemester(SemesterUtil.normalizeCode(tTextbookSelection.getSemester()));
		}

		// 0.1 重复选用校验：同一班级 + 同一教材 + 同一学年 + 同一学期只能有一条选用记录
		//     （历史上重复导入产生过"一条生效一条失效"，导致学生出现重复征订，这里从入口拦住）
		if (oConvertUtils.isNotEmpty(tTextbookSelection.getClassId())
				&& oConvertUtils.isNotEmpty(tTextbookSelection.getTextbookId())) {
			QueryWrapper<TTextbookSelection> dupWrapper = new QueryWrapper<>();
			dupWrapper.eq("class_id", tTextbookSelection.getClassId())
					.eq("textbook_id", tTextbookSelection.getTextbookId())
					.eq("school_year", tTextbookSelection.getSchoolYear())
					.eq("semester", tTextbookSelection.getSemester());
			long dupCount = tTextbookSelectionService.count(dupWrapper);
			if (dupCount > 0) {
				TTextbook dupTextbook = tTextbookService.getById(tTextbookSelection.getTextbookId());
				String dupTextbookName = dupTextbook != null ? dupTextbook.getTextbookName()
						: tTextbookSelection.getTextbookId();
				log.warn("【教材选用新增】重复选用被拦截：班级={}，教材={}，{}学年{}",
						tTextbookSelection.getClassId(), dupTextbookName,
						tTextbookSelection.getSchoolYear(), SemesterUtil.toLabel(tTextbookSelection.getSemester()));
				return Result.error("添加失败：该班级在" + tTextbookSelection.getSchoolYear() + "学年"
						+ SemesterUtil.toLabel(tTextbookSelection.getSemester()) + "已选用教材《" + dupTextbookName
						+ "》，请勿重复添加；若教材信息有变动，请直接编辑已有记录。");
			}
		}

		// 1. 保存教材选用记录
		tTextbookSelectionService.save(tTextbookSelection);
		log.info("新增教材选用记录成功，ID：{}", tTextbookSelection.getId());

		// 2. 自动生成征订记录（返回生成结果，0 条时在提示里说清楚原因，不再静默成功）
		SubscriptionGenResult genResult;
		try {
			genResult = generateSubscriptionFromSelection(tTextbookSelection.getId());
			studentAllBillSummaryController.autoSummarySubscriptionData();
			log.info("新增教材选用后，触发总账单重新汇总；征订生成结果：{}", genResult.summary());
		} catch (Exception e) {
			log.error("生成征订记录失败", e);
			throw new RuntimeException("新增教材选用成功，但生成征订记录失败：" + e.getMessage());
		}

		if (genResult.createdNothing()) {
			log.warn("【教材选用新增】未新增任何征订记录，选用ID={}，{}", tTextbookSelection.getId(), genResult.summary());
		}
		return Result.OK("添加成功！" + genResult.summary());
	}

	/**
	 * 编辑
	 *
	 * @param tTextbookSelection
	 * @return
	 */
	@AutoLog(value = "教材选用表-编辑")
	@Operation(summary = "教材选用表-编辑")
	@RequiresPermissions("zbu:t_textbook_selection:edit")
	@RequestMapping(value = "/edit", method = { RequestMethod.PUT, RequestMethod.POST })
	@Transactional(rollbackFor = Exception.class)
	public Result<String> edit(@RequestBody TTextbookSelection tTextbookSelection) {
		try {
			// 1. 获取修改前的教材选用记录（旧数据）
			String selectionId = tTextbookSelection.getId();
			TTextbookSelection oldSelection = tTextbookSelectionService.getById(selectionId);
			if (oldSelection == null) {
				return Result.error("未找到待编辑的教材选用记录，ID：" + selectionId);
			}

			// 1.1 合并"新值优先、缺省取旧值"：编辑请求只带部分字段时，避免把 null 当成"改成了 null"
			if (oConvertUtils.isNotEmpty(tTextbookSelection.getSemester())) {
				tTextbookSelection.setSemester(SemesterUtil.normalizeCode(tTextbookSelection.getSemester()));
			}
			String effClassId = firstNonEmpty(tTextbookSelection.getClassId(), oldSelection.getClassId());
			String effMajorId = firstNonEmpty(tTextbookSelection.getMajorId(), oldSelection.getMajorId());
			String effTextbookId = firstNonEmpty(tTextbookSelection.getTextbookId(), oldSelection.getTextbookId());
			String effSchoolYear = firstNonEmpty(tTextbookSelection.getSchoolYear(), oldSelection.getSchoolYear());
			String effSemester = SemesterUtil.normalizeCode(
					firstNonEmpty(tTextbookSelection.getSemester(), oldSelection.getSemester()));
			String effStatus = firstNonEmpty(tTextbookSelection.getSelectionStatus(), oldSelection.getSelectionStatus());
			String oldSemester = SemesterUtil.normalizeCode(oldSelection.getSemester());

			// 1.2 教材必须存在（否则后续级联取不到教材名称）
			TTextbook newTextbook = tTextbookService.getById(effTextbookId);
			if (newTextbook == null) {
				return Result.error("当前选择的教材ID不存在(若您重新导入了教材记录，也要重新导入教材选用记录)");
			}

			// 1.3 改成与该班级已有选用重复的教材时直接拒绝，
			//     避免"一个班同一本书两条选用 → 学生两条征订"的重复数据
			QueryWrapper<TTextbookSelection> dupWrapper = new QueryWrapper<>();
			dupWrapper.eq("class_id", effClassId)
					.eq("textbook_id", effTextbookId)
					.eq("school_year", effSchoolYear)
					.eq("semester", effSemester)
					.ne("id", selectionId);
			if (tTextbookSelectionService.count(dupWrapper) > 0) {
				return Result.error("编辑失败：该班级在" + effSchoolYear + "学年"
						+ SemesterUtil.toLabel(effSemester) + "已选用教材《" + newTextbook.getTextbookName()
						+ "》，请直接编辑那条记录，不要在另一条选用上改成同一本教材。");
			}

			// 1.4 先取出该选用下已有的征订记录（级联、补建、"改班级"校验都要用）
			QueryWrapper<TSubscription> subWrapper = new QueryWrapper<>();
			subWrapper.eq("selection_id", selectionId);
			List<TSubscription> subList = tSubscriptionService.list(subWrapper);
			List<String> subIdList = subList.stream().map(TSubscription::getId).collect(Collectors.toList());

			// 1.5 已经生成过征订的选用不允许直接改班级（否则旧班级学生的征订会挂到新班级的选用下）
			if (!Objects.equals(effClassId, oldSelection.getClassId()) && !subList.isEmpty()) {
				return Result.error("编辑失败：该选用已生成" + subList.size()
						+ "条征订记录，不能直接修改班级；请删除该选用后重新添加。");
			}

			// 2. 先保存教材选用主记录的修改
			boolean isUpdateSuccess = tTextbookSelectionService.updateById(tTextbookSelection);
			if (!isUpdateSuccess) {
				return Result.error("教材选用记录编辑失败");
			}
			log.info("编辑教材选用记录成功，ID：{}", selectionId);
			if (subList.isEmpty()) {
				// 历史缺陷说明：教师"选错教材→再改正"时原教材的征订被去重跳过，本条选用下 0 条征订，
				// 这里不能直接 return，必须继续往下走征订补建流程。
				log.info("教材选用记录{}无关联的征订记录，跳过级联修改，进入征订补建流程", selectionId);
			}

			// 教材/学年/学期的变化会改变征订的唯一键（学生+教材+学年+学期），需要特殊处理
			boolean keyChanged = !Objects.equals(effTextbookId, oldSelection.getTextbookId())
					|| !Objects.equals(effSchoolYear, oldSelection.getSchoolYear())
					|| !Objects.equals(effSemester, oldSemester);
			boolean statusChanged = !Objects.equals(effStatus, oldSelection.getSelectionStatus());
			boolean majorChanged = !Objects.equals(effMajorId, oldSelection.getMajorId());

			// 公共数据只查一次，避免在征订/账单循环里反复查库
			TMajor newMajor = tMajorService.getById(effMajorId);
			TTextbook oldTextbook = tTextbookService.getById(oldSelection.getTextbookId());
			String oldTextbookName = oldTextbook != null ? oldTextbook.getTextbookName() : null;
			String newTextbookName = newTextbook != null ? newTextbook.getTextbookName() : "";
			String newMajorName = newMajor != null ? newMajor.getMajorName() : "";
			BigDecimal newPrice = newTextbook != null && newTextbook.getPrice() != null
					? newTextbook.getPrice() : BigDecimal.ZERO;
			BigDecimal newDiscount = newTextbook != null && newTextbook.getDiscount() != null
					? newTextbook.getDiscount() : new BigDecimal("1");
			BigDecimal newDiscountPrice = newPrice.multiply(newDiscount).setScale(2, BigDecimal.ROUND_HALF_UP);
			String newSubscribeStatus = "1".equals(effStatus) ? "1" : "0";

			// 领取记录只查一次（后面级联更新和"是否可安全删重复记录"判断都要用）
			List<TReceive> receiveList = subIdList.isEmpty() ? new ArrayList<>()
					: tReceiveService.list(new QueryWrapper<TReceive>().in("subscription_id", subIdList));
			Set<String> receivedSubIds = receiveList.stream().map(TReceive::getSubscriptionId).collect(Collectors.toSet());

			// 教材/学年/学期变化时，先查这些学生在新键下是否已有征订（来自其它选用记录），用于合并重复
			Map<String, TSubscription> occupiedByStudent = new HashMap<>();
			if (keyChanged && !subList.isEmpty()) {
				List<String> studentIds = subList.stream().map(TSubscription::getStudentId).distinct()
						.collect(Collectors.toList());
				for (List<String> batch : partition(studentIds, 1000)) {
					List<TSubscription> occupiedList = tSubscriptionService.list(new LambdaQueryWrapper<TSubscription>()
							.in(TSubscription::getStudentId, batch)
							.eq(TSubscription::getTextbookId, effTextbookId)
							.eq(TSubscription::getSubscriptionYear, effSchoolYear)
							.eq(TSubscription::getSubscriptionSemester, effSemester));
					for (TSubscription occupied : occupiedList) {
						if (!Objects.equals(selectionId, occupied.getSelectionId())) {
							occupiedByStudent.putIfAbsent(occupied.getStudentId(), occupied);
						}
					}
				}
			}

			// ========== 第一步：级联修改征订记录 ==========
			List<TSubscription> updateSubList = new ArrayList<>();
			List<String> removeSubIds = new ArrayList<>(); // 与新键下已有征订重复、且尚未征订的旧记录
			for (TSubscription sub : subList) {
				// 教材/学年/学期变化后，如果该学生在新键下已有另一条征订：
				//   - 尚未征订且未领取 → 删除本条（避免一人同书同年度出现两条征订）
				//   - 已征订/已领取 → 保留原样并告警（涉及学生已确认的数据，不自动合并）
				if (keyChanged && occupiedByStudent.containsKey(sub.getStudentId())) {
					if (!"1".equals(sub.getSubscribeStatus()) && !receivedSubIds.contains(sub.getId())) {
						removeSubIds.add(sub.getId());
						log.warn("征订记录{}（学生{}）在新教材/学年/学期下已有征订，删除重复的未征订记录",
								sub.getId(), sub.getStudentId());
					} else {
						log.warn("征订记录{}（学生{}）在新教材/学年/学期下已有征订，但已征订/已领取，保留请人工核对",
								sub.getId(), sub.getStudentId());
					}
					continue;
				}

				boolean needUpdateSub = false;
				TSubscription updateSub = new TSubscription();
				updateSub.setId(sub.getId()); // 征订记录ID

				// 对比并更新：专业ID
				if (majorChanged) {
					updateSub.setMajorId(effMajorId);
					needUpdateSub = true;
				}
				// 对比并更新：教材ID
				if (!Objects.equals(effTextbookId, oldSelection.getTextbookId())) {
					updateSub.setTextbookId(effTextbookId);
					needUpdateSub = true;
				}
				// 对比并更新：征订学年
				if (!Objects.equals(effSchoolYear, oldSelection.getSchoolYear())) {
					updateSub.setSubscriptionYear(effSchoolYear);
					needUpdateSub = true;
				}
				// 对比并更新：征订学期
				if (!Objects.equals(effSemester, oldSemester)) {
					updateSub.setSubscriptionSemester(effSemester);
					needUpdateSub = true;
				}
				// 生效状态关联征订状态（生效→已征订，失效→未征订）
				if (statusChanged) {
					updateSub.setSubscribeStatus(newSubscribeStatus);
					needUpdateSub = true;
				}

				// 有需要更新的字段才加入批量更新列表
				if (needUpdateSub) {
					updateSub.setUpdateTime(new Date()); // 更新时间
					updateSubList.add(updateSub);
				}
			}
			// 批量更新征订记录
			if (!updateSubList.isEmpty()) {
				tSubscriptionService.updateBatchById(updateSubList);
				log.info("级联修改{}条征订记录", updateSubList.size());
			}
			// 删除重复的未征订记录（未征订 ⇒ 不会有领取/账单，删除安全）
			if (!removeSubIds.isEmpty()) {
				tSubscriptionService.removeByIds(removeSubIds);
				log.info("删除{}条与新键重复的未征订记录", removeSubIds.size());
				subList = subList.stream().filter(s -> !removeSubIds.contains(s.getId())).collect(Collectors.toList());
				subIdList = subList.stream().map(TSubscription::getId).collect(Collectors.toList());
				List<String> remainingSubIds = subIdList;
				receiveList = receiveList.stream()
						.filter(r -> remainingSubIds.contains(r.getSubscriptionId())).collect(Collectors.toList());
			}

			// ========== 第二步：级联修改个人账单记录 ==========
			// 只有教材/学年/学期/专业/生效状态发生变化时才需要同步账单（价格、折扣都来自教材）
			List<StudentBill> updateBillList = new ArrayList<>();
			boolean needSyncBill = keyChanged || statusChanged || majorChanged;
			if (needSyncBill && oldTextbookName != null && !subList.isEmpty()) {
				// 账单表的 student_id 存的是"业务学号"，而征订表存的是学生主键，这里批量翻译一次
				Map<String, String> studentNoMap = new HashMap<>();
				List<String> subStudentIds = subList.stream().map(TSubscription::getStudentId)
						.distinct().collect(Collectors.toList());
				for (TStudent student : tStudentService.listByIds(subStudentIds)) {
					if (student != null && oConvertUtils.isNotEmpty(student.getStudentId())) {
						studentNoMap.put(student.getId(), student.getStudentId());
					}
				}
				List<StudentBill> billList = new ArrayList<>();
				if (!studentNoMap.isEmpty()) {
					QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
					billWrapper.in("student_id", new ArrayList<>(studentNoMap.values()))
							.eq("subscription_year", oldSelection.getSchoolYear()) // 先按旧学年查
							.eq("subscription_semester", oldSelection.getSemester()) // 先按旧学期查
							.eq("textbook_name", oldTextbookName); // 按旧教材名称查
					billList = tStudentBillService.list(billWrapper);
				}
				log.info("编辑教材选用：按旧学年/学期/教材名称匹配到{}条个人账单待同步", billList.size());

				for (StudentBill bill : billList) {
					boolean needUpdateBill = false;
					StudentBill updateBill = new StudentBill();
					updateBill.setId(bill.getId()); // 账单ID

					// 对比并更新：专业名称
					if (!Objects.equals(newMajorName, bill.getMajorName())) {
						updateBill.setMajorName(newMajorName);
						needUpdateBill = true;
					}
					// 对比并更新：教材名称
					if (!Objects.equals(newTextbookName, bill.getTextbookName())) {
						updateBill.setTextbookName(newTextbookName);
						needUpdateBill = true;
					}
					// 对比并更新：征订学年
					if (!Objects.equals(effSchoolYear, bill.getSubscriptionYear())) {
						updateBill.setSubscriptionYear(effSchoolYear);
						needUpdateBill = true;
					}
					// 对比并更新：征订学期
					if (!Objects.equals(effSemester, bill.getSubscriptionSemester())) {
						updateBill.setSubscriptionSemester(effSemester);
						needUpdateBill = true;
					}
					// 对比并更新：教材定价
					if (!Objects.equals(newPrice, bill.getPrice())) {
						updateBill.setPrice(newPrice);
						needUpdateBill = true;
					}
					// 对比并更新：折扣后费用
					if (!Objects.equals(newDiscountPrice, bill.getDiscountPrice())) {
						updateBill.setDiscountPrice(newDiscountPrice);
						needUpdateBill = true;
					}
					// 对比并更新：征订状态（生效→已征订，失效→未征订）
					if (!Objects.equals(newSubscribeStatus, bill.getSubscribeStatus())) {
						updateBill.setSubscribeStatus(newSubscribeStatus);
						needUpdateBill = true;
					}

					// 有需要更新的字段才加入批量更新列表
					if (needUpdateBill) {
						updateBill.setUpdateTime(new Date()); // 更新时间
						updateBillList.add(updateBill);
					}
				}
			}
			// 批量更新个人账单记录
			if (!updateBillList.isEmpty()) {
				tStudentBillService.updateBatchById(updateBillList);
				log.info("级联修改{}条个人账单记录", updateBillList.size());
			}

			// ========== 第三步：级联修改领取记录（可选，根据业务调整） ==========
			List<TReceive> updateReceiveList = new ArrayList<>();
			for (TReceive receive : receiveList) {
				boolean needUpdateReceive = false;
				TReceive updateReceive = new TReceive();
				updateReceive.setId(receive.getId()); // 领取记录ID

				// 生效状态关联领取状态（生效→未领取，失效→回退为未领取）
				if (statusChanged) {
					String newReceiveStatus = "0";
					updateReceive.setReceiveStatus(newReceiveStatus);
					needUpdateReceive = true;
				}

				if (needUpdateReceive) {
					updateReceive.setUpdateTime(new Date()); // 更新时间
					updateReceiveList.add(updateReceive);
				}
			}
			// 批量更新领取记录
			if (!updateReceiveList.isEmpty()) {
				tReceiveService.updateBatchById(updateReceiveList);
				log.info("级联修改{}条领取记录", updateReceiveList.size());
			}

			// ========== 第四步：补建缺失的征订记录 ==========
			// 典型场景：教师新增时选错教材（老教材已有征订被去重跳过）→ 改成正确教材；
			// 或班级后来新增了学生。这里按最新选用信息幂等补建，已存在的不会再重复生成。
			SubscriptionGenResult genResult = null;
			if ("1".equals(effStatus)) {
				genResult = generateSubscriptionFromSelection(selectionId);
				log.info("编辑教材选用后补建征订：{}", genResult.summary());
			} else {
				log.info("教材选用记录{}为失效状态，跳过征订补建", selectionId);
			}

			studentAllBillSummaryController.autoSummarySubscriptionData();
			log.info("编辑教材选用后，触发总账单重新汇总");

			StringBuilder resultMsg = new StringBuilder("编辑成功！");
			resultMsg.append(subList.isEmpty() ? "原无关联的征订记录"
					: "已级联更新关联征订" + subList.size() + "条");
			if (genResult != null) {
				resultMsg.append("；").append(genResult.summary());
			}
			return Result.OK(resultMsg.toString());
		} catch (Exception e) {
			log.error("编辑教材选用记录失败", e);
			throw new RuntimeException("编辑失败：" + e.getMessage());
		}
	}

	/**
	 * 补生成征订记录（幂等）：已存在的征订不会重复生成，只补建缺失的学生
	 *
	 * <p>用于修复历史问题数据：教师新增选用时选错教材（老教材已有征订被去重跳过），
	 * 随后改成正确教材，但编辑逻辑不会补建征订，导致该条选用下 0 条征订。</p>
	 *
	 * @param ids 教材选用记录ID，多个用英文逗号分隔
	 */
	@AutoLog(value = "教材选用表-补生成征订记录")
	@Operation(summary = "教材选用表-补生成征订记录")
	@RequiresPermissions("zbu:t_textbook_selection:edit")
	@PostMapping(value = "/regenerateSubscription")
	@Transactional(rollbackFor = Exception.class)
	public Result<?> regenerateSubscription(@RequestParam(name = "ids", required = true) String ids) {
		try {
			List<String> idList = Arrays.stream(ids.split(","))
					.map(String::trim).filter(oConvertUtils::isNotEmpty).distinct().collect(Collectors.toList());
			if (idList.isEmpty()) {
				return Result.error("请选择要补生成征订的教材选用记录");
			}

			int totalCreated = 0;
			List<String> details = new ArrayList<>();
			for (String id : idList) {
				TTextbookSelection selection = tTextbookSelectionService.getById(id);
				if (selection == null) {
					details.add("选用" + id + "：记录不存在，跳过");
					continue;
				}
				TTextbook textbook = oConvertUtils.isNotEmpty(selection.getTextbookId())
						? tTextbookService.getById(selection.getTextbookId()) : null;
				String label = textbook != null ? textbook.getTextbookName() : id;
				SubscriptionGenResult genResult = generateSubscriptionFromSelection(id);
				totalCreated += genResult.getCreated();
				details.add(label + "：" + genResult.summary());
				log.info("【补生成征订】选用ID={}，{}", id, genResult.summary());
			}

			if (totalCreated > 0) {
				studentAllBillSummaryController.autoSummarySubscriptionData();
				log.info("补生成征订后，触发总账单重新汇总");
			}
			return Result.OK("补生成完成：共新增征订" + totalCreated + "条。" + String.join("；", details));
		} catch (Exception e) {
			log.error("补生成征订记录失败", e);
			throw new RuntimeException("补生成征订记录失败：" + e.getMessage());
		}
	}

	/**
	 * 通过id删除
	 *
	 * @param id
	 * @return
	 */
	@AutoLog(value = "教材选用表-通过id删除")
	@Operation(summary = "教材选用表-通过id删除")
	@RequiresPermissions("zbu:t_textbook_selection:delete")
	@DeleteMapping(value = "/delete")
	@Transactional(rollbackFor = Exception.class)
	public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
		try {
			// 1. 查询关联的征订记录
			QueryWrapper<TSubscription> subWrapper = new QueryWrapper<>();
			subWrapper.eq("selection_id", id);
			List<TSubscription> subList = tSubscriptionService.list(subWrapper);
			if (!subList.isEmpty()) {
				List<String> subIdList = subList.stream().map(TSubscription::getId).collect(Collectors.toList());

				// ========== 核心修复：批量处理个人账单删除 ==========
				List<StudentBill> billList = new ArrayList<>();
				for (TSubscription sub : subList) {
					// 修复1：通过征订表的studentId（学生主键）查询学生，获取业务学号
					TStudent student = tStudentService.getById(sub.getStudentId());
					if (student == null) {
						log.warn("征订记录{}的学生主键ID{}不存在，跳过该账单删除", sub.getId(), sub.getStudentId());
						continue;
					}
					String studentNo = student.getStudentId(); // 业务学号（账单表存储的是这个）
					if (oConvertUtils.isEmpty(studentNo)) {
						log.warn("征订记录{}的学生主键ID{}无业务学号，跳过该账单删除", sub.getId(), sub.getStudentId());
						continue;
					}

					// 修复2：查询教材名称（增加空指针防护）
					String textbookName = "";
					TTextbook textbook = tTextbookService.getById(sub.getTextbookId());
					if (textbook != null) {
						textbookName = textbook.getTextbookName();
					}
					if (oConvertUtils.isEmpty(textbookName)) {
						log.warn("征订记录{}的教材ID{}未查询到教材名称，跳过该账单删除", sub.getId(), sub.getTextbookId());
						continue;
					}

					// 修复3：账单查询条件（业务学号 + 学年 + 学期 + 教材名称）
					// 兼容新旧学年/学期：用征订表的最新学年/学期，而非旧的选用记录
					QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
					billWrapper.eq("student_id", studentNo) // 关键：用业务学号匹配
							.eq("subscription_year", sub.getSubscriptionYear())
							.eq("subscription_semester", sub.getSubscriptionSemester())
							.eq("textbook_name", textbookName);

					// 打印查询条件（方便排查）
					log.info("【账单删除】查询条件：studentNo={}, 学年={}, 学期={}, 教材={}",
							studentNo, sub.getSubscriptionYear(), sub.getSubscriptionSemester(), textbookName);

					List<StudentBill> subBillList = tStudentBillService.list(billWrapper);
					log.info("征订记录{}匹配到{}条个人账单记录（业务学号：{}，教材名称：{}）",
							sub.getId(), subBillList.size(), studentNo, textbookName);
					billList.addAll(subBillList);
				}

				// 1.3 删除账单记录（有匹配到才删）
				if (!billList.isEmpty()) {
					List<String> billIdList = billList.stream().map(StudentBill::getId).collect(Collectors.toList());
					boolean isBillDelSuccess = tStudentBillService.removeByIds(billIdList);
					log.info("级联删除{}条个人账单记录，删除结果：{}", billIdList.size(), isBillDelSuccess);
				} else {
					log.info("未匹配到关联的个人账单记录，跳过账单删除");
				}

				// 2. 删除关联的领取记录
				QueryWrapper<TReceive> receiveWrapper = new QueryWrapper<>();
				receiveWrapper.in("subscription_id", subIdList);
				long receiveDelCount = tReceiveService.count(receiveWrapper);
				if (receiveDelCount > 0) {
					tReceiveService.remove(receiveWrapper);
					log.info("级联删除{}条领取记录", receiveDelCount);
				}

				// 3. 删除关联的征订记录
				boolean isSubDelSuccess = tSubscriptionService.removeByIds(subIdList);
				log.info("级联删除{}条征订记录，删除结果：{}", subIdList.size(), isSubDelSuccess);
			}

			// 4. 删除教材选用主记录
			boolean isSelectionDelSuccess = tTextbookSelectionService.removeById(id);
			log.info("删除教材选用记录{}，删除结果：{}", id, isSelectionDelSuccess);

			TTextbookSelection delSelection = tTextbookSelectionService.getById(id);
			if (delSelection != null) {
				studentAllBillSummaryController.batchIncrementSummary(
						tMajorService.getById(delSelection.getMajorId()).getMajorName(),
						delSelection.getSchoolYear(),
						delSelection.getSemester());
				log.info("删除教材选用后，触发【增量汇总】总账单（而非全量）");
			}

			return Result.OK("删除成功！已级联删除关联的征订/领取/账单记录（如有）");
		} catch (Exception e) {
			log.error("删除教材选用记录失败", e);
			throw new RuntimeException("删除失败：" + e.getMessage());
		}
	}

	/**
	 * 批量删除
	 *
	 * @param ids
	 * @return
	 */
	@AutoLog(value = "教材选用表-批量删除")
	@Operation(summary = "教材选用表-批量删除")
	@RequiresPermissions("zbu:t_textbook_selection:deleteBatch")
	@DeleteMapping(value = "/deleteBatch")
	@Transactional(rollbackFor = Exception.class)
	public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
		try {
			List<String> selectionIdList = Arrays.asList(ids.split(","));
			if (selectionIdList.isEmpty()) {
				return Result.error("删除失败：未选择有效记录");
			}

			// 1. 查询关联的征订记录
			QueryWrapper<TSubscription> subWrapper = new QueryWrapper<>();
			subWrapper.in("selection_id", selectionIdList);
			List<TSubscription> subList = tSubscriptionService.list(subWrapper);
			if (!subList.isEmpty()) {
				List<String> subIdList = subList.stream().map(TSubscription::getId).collect(Collectors.toList());

				// ========== 核心修复：批量处理个人账单删除 ==========
				List<StudentBill> billList = new ArrayList<>();
				for (TSubscription sub : subList) {
					// 修复1：获取学生业务学号
					TStudent student = tStudentService.getById(sub.getStudentId());
					if (student == null || oConvertUtils.isEmpty(student.getStudentId())) {
						log.warn("征订记录{}的学生ID{}无业务学号，跳过账单删除", sub.getId(), sub.getStudentId());
						continue;
					}
					String studentNo = student.getStudentId();

					// 修复2：安全获取教材名称
					String textbookName = "";
					TTextbook textbook = tTextbookService.getById(sub.getTextbookId());
					if (textbook != null) {
						textbookName = textbook.getTextbookName();
					}
					if (oConvertUtils.isEmpty(textbookName)) {
						log.warn("征订记录{}的教材ID{}无名称，跳过账单删除", sub.getId(), sub.getTextbookId());
						continue;
					}

					// 修复3：精准查询账单（业务学号 + 征订表的学年/学期 + 教材名称）
					QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
					billWrapper.eq("student_id", studentNo)
							.eq("subscription_year", sub.getSubscriptionYear())
							.eq("subscription_semester", sub.getSubscriptionSemester())
							.eq("textbook_name", textbookName);

					List<StudentBill> subBillList = tStudentBillService.list(billWrapper);
					log.info("征订记录{}匹配到{}条账单（业务学号：{}，教材：{}）",
							sub.getId(), subBillList.size(), studentNo, textbookName);
					billList.addAll(subBillList);
				}

				// 删除账单
				if (!billList.isEmpty()) {
					List<String> billIdList = billList.stream().map(StudentBill::getId).collect(Collectors.toList());
					boolean isBillDelSuccess = tStudentBillService.removeByIds(billIdList);
					log.info("批量级联删除{}条个人账单记录，删除结果：{}", billIdList.size(), isBillDelSuccess);
				} else {
					log.info("未匹配到关联的个人账单记录，跳过账单删除");
				}

				// 2. 删除领取记录
				QueryWrapper<TReceive> receiveWrapper = new QueryWrapper<>();
				receiveWrapper.in("subscription_id", subIdList);
				long receiveDelCount = tReceiveService.count(receiveWrapper);
				if (receiveDelCount > 0) {
					tReceiveService.remove(receiveWrapper);
					log.info("批量级联删除{}条领取记录", receiveDelCount);
				}

				// 3. 删除征订记录
				boolean isSubDelSuccess = tSubscriptionService.removeByIds(subIdList);
				log.info("批量级联删除{}条征订记录，删除结果：{}", subIdList.size(), isSubDelSuccess);
			}

			// 4. 批量删除教材选用主记录
			boolean isSelectionDelSuccess = this.tTextbookSelectionService.removeByIds(selectionIdList);
			log.info("批量删除{}条教材选用记录，删除结果：{}", selectionIdList.size(), isSelectionDelSuccess);

			if (!selectionIdList.isEmpty()) {
				TTextbookSelection firstDel = tTextbookSelectionService.getById(selectionIdList.get(0));
				if (firstDel != null) {
					studentAllBillSummaryController.batchIncrementSummary(
							tMajorService.getById(firstDel.getMajorId()).getMajorName(),
							firstDel.getSchoolYear(),
							firstDel.getSemester());
					log.info("批量删除教材选用后，触发【增量汇总】总账单（而非全量）");
				}
			}

			return Result.OK("批量删除成功！已级联删除关联的征订/领取/账单记录（如有）");
		} catch (Exception e) {
			log.error("批量删除教材选用记录失败", e);
			throw new RuntimeException("批量删除失败：" + e.getMessage());
		}
	}

	/**
	 * 教材选用表批量删除（POST请求，支持大数据量）
	 *
	 * @param requestBody 请求体，格式为 {"ids":["id1","id2",...]} 或 "id1,id2,id3"
	 * @return
	 */
	@AutoLog(value = "教材选用表-批量删除")
	@Operation(summary = "教材选用表-批量删除")
	@RequiresPermissions("zbu:t_textbook_selection:deleteBatch")
	@PostMapping(value = "/deleteBatch")
	@Transactional(rollbackFor = Exception.class)
	public Result<String> deleteBatchPost(@RequestBody String requestBody) {
		try {
			if (oConvertUtils.isEmpty(requestBody)) {
				return Result.error("删除参数不能为空");
			}

			List<String> selectionIdList = new ArrayList<>();

			// 尝试解析 JSON 数组格式 {"ids":["id1","id2",...]}
			if (requestBody.contains("[")) {
				try {
					int startIdx = requestBody.indexOf("[");
					int endIdx = requestBody.indexOf("]");
					if (startIdx >= 0 && endIdx > startIdx) {
						String idsArray = requestBody.substring(startIdx + 1, endIdx);
						String[] ids = idsArray.replace("\"", "").replace(" ", "").split(",");
						for (String id : ids) {
							if (oConvertUtils.isNotEmpty(id)) {
								selectionIdList.add(id);
							}
						}
					}
				} catch (Exception e) {
					log.warn("解析JSON格式失败，尝试按逗号分割：{}", requestBody);
				}
			}

			// 如果不是 JSON 格式，按逗号分割
			if (selectionIdList.isEmpty()) {
				String[] ids = requestBody.replace("\"", "").replace(" ", "").split(",");
				for (String id : ids) {
					if (oConvertUtils.isNotEmpty(id)) {
						selectionIdList.add(id);
					}
				}
			}

			if (selectionIdList.isEmpty()) {
				return Result.error("删除失败：未选择有效记录");
			}

			log.info("教材选用表批量删除，IDs数量：{}", selectionIdList.size());

			// 1. 查询关联的征订记录
			QueryWrapper<TSubscription> subWrapper = new QueryWrapper<>();
			subWrapper.in("selection_id", selectionIdList);
			List<TSubscription> subList = tSubscriptionService.list(subWrapper);
			if (!subList.isEmpty()) {
				List<String> subIdList = subList.stream().map(TSubscription::getId).collect(Collectors.toList());

				// 批量处理个人账单删除
				List<StudentBill> billList = new ArrayList<>();
				for (TSubscription sub : subList) {
					TStudent student = tStudentService.getById(sub.getStudentId());
					if (student == null || oConvertUtils.isEmpty(student.getStudentId())) {
						log.warn("征订记录{}的学生ID{}无业务学号，跳过账单删除", sub.getId(), sub.getStudentId());
						continue;
					}
					String studentNo = student.getStudentId();

					String textbookName = "";
					TTextbook textbook = tTextbookService.getById(sub.getTextbookId());
					if (textbook != null) {
						textbookName = textbook.getTextbookName();
					}
					if (oConvertUtils.isEmpty(textbookName)) {
						log.warn("征订记录{}的教材ID{}无名称，跳过账单删除", sub.getId(), sub.getTextbookId());
						continue;
					}

					QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
					billWrapper.eq("student_id", studentNo)
							.eq("subscription_year", sub.getSubscriptionYear())
							.eq("subscription_semester", sub.getSubscriptionSemester())
							.eq("textbook_name", textbookName);

					List<StudentBill> subBillList = tStudentBillService.list(billWrapper);
					log.info("征订记录{}匹配到{}条账单（业务学号：{}，教材：{}）",
							sub.getId(), subBillList.size(), studentNo, textbookName);
					billList.addAll(subBillList);
				}

				if (!billList.isEmpty()) {
					List<String> billIdList = billList.stream().map(StudentBill::getId).collect(Collectors.toList());
					boolean isBillDelSuccess = tStudentBillService.removeByIds(billIdList);
					log.info("批量级联删除{}条个人账单记录，删除结果：{}", billIdList.size(), isBillDelSuccess);
				} else {
					log.info("未匹配到关联的个人账单记录，跳过账单删除");
				}

				QueryWrapper<TReceive> receiveWrapper = new QueryWrapper<>();
				receiveWrapper.in("subscription_id", subIdList);
				long receiveDelCount = tReceiveService.count(receiveWrapper);
				if (receiveDelCount > 0) {
					tReceiveService.remove(receiveWrapper);
					log.info("批量级联删除{}条领取记录", receiveDelCount);
				}

				boolean isSubDelSuccess = tSubscriptionService.removeByIds(subIdList);
				log.info("批量级联删除{}条征订记录，删除结果：{}", subIdList.size(), isSubDelSuccess);
			}

			boolean isSelectionDelSuccess = this.tTextbookSelectionService.removeByIds(selectionIdList);
			log.info("批量删除{}条教材选用记录，删除结果：{}", selectionIdList.size(), isSelectionDelSuccess);

			if (!selectionIdList.isEmpty()) {
				TTextbookSelection firstDel = tTextbookSelectionService.getById(selectionIdList.get(0));
				if (firstDel != null) {
					studentAllBillSummaryController.batchIncrementSummary(
							tMajorService.getById(firstDel.getMajorId()).getMajorName(),
							firstDel.getSchoolYear(),
							firstDel.getSemester());
					log.info("批量删除教材选用后，触发【增量汇总】总账单（而非全量）");
				}
			}

			return Result.OK("批量删除成功！已级联删除关联的征订/领取/账单记录（如有）");
		} catch (Exception e) {
			log.error("批量删除教材选用记录失败", e);
			throw new RuntimeException("批量删除失败：" + e.getMessage());
		}
	}

	/**
	 * 通过id查询
	 *
	 * @param id
	 * @return
	 */
	// @AutoLog(value = "教材选用表-通过id查询")
	@Operation(summary = "教材选用表-通过id查询")
	@GetMapping(value = "/queryById")
	public Result<TTextbookSelection> queryById(@RequestParam(name = "id", required = true) String id) {
		TTextbookSelection tTextbookSelection = tTextbookSelectionService.getById(id);
		if (tTextbookSelection == null) {
			return Result.error("未找到对应数据");
		}
		return Result.OK(tTextbookSelection);
	}

	/**
	 * 导出excel
	 *
	 * @param request
	 * @param tTextbookSelection
	 */
	@RequiresPermissions("zbu:t_textbook_selection:exportXls")
	@RequestMapping(value = "/exportXls")
		public void exportXls(HttpServletRequest request, HttpServletResponse response) {
			LoginUser sysUser = (LoginUser) SecurityUtils.getSubject().getPrincipal();
			String exporter = (sysUser != null) ? sysUser.getRealname() : "未知";
			long startTime = System.currentTimeMillis();

			// 1. 构建筛选 SQL（视图已 JOIN 好所有关联字段，无 N+1）
			StringBuilder sql = new StringBuilder("SELECT * FROM v_textbook_selection_with_isbn WHERE 1=1");
			addParamEq(request, sql, "majorId", "majorId");
			addParamLike(request, sql, "majorName", "majorName");
			addParamEq(request, sql, "classId", "classId");
			addParamLike(request, sql, "className", "className");
			addParamEq(request, sql, "textbookId", "textbookId");
			addParamLike(request, sql, "textbookName", "textbookName");
			addParamLike(request, sql, "isbn", "isbn");
			addParamEq(request, sql, "schoolYear", "schoolYear");
			addParamLike(request, sql, "semester", "semester");
			addParamLike(request, sql, "selectionStatus", "selectionStatus");

			long totalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_textbook_selection_with_isbn WHERE 1=1"
				+ sql.toString().substring(sql.indexOf("WHERE 1=1") + 9), Long.class);
			log.info("导出教材选用表：共 {} 条，导出人：{}", totalCount, exporter);
			if (totalCount == 0) { writeJson(response, "没有符合条件的数据可导出"); return; }

			// 2. 流式导出
			try {
				String fileName = java.net.URLEncoder.encode("教材选用表_" + exporter + "_" + new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date()), "UTF-8") + ".xlsx";
				response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
				response.setCharacterEncoding("UTF-8");
				response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");

				org.apache.poi.xssf.streaming.SXSSFWorkbook wb = new org.apache.poi.xssf.streaming.SXSSFWorkbook(100);
				org.apache.poi.ss.usermodel.Sheet sheet = wb.createSheet("教材选用表");
				String[] headers = {"专业","班级","教材","ISBN","学年","学期","选用状态","备注"};
				org.apache.poi.ss.usermodel.Row hr = sheet.createRow(0);
				org.apache.poi.ss.usermodel.CellStyle hs = wb.createCellStyle();
				org.apache.poi.ss.usermodel.Font hf = wb.createFont(); hf.setBold(true); hs.setFont(hf);
				for (int i = 0; i < headers.length; i++) { org.apache.poi.ss.usermodel.Cell c = hr.createCell(i); c.setCellValue(headers[i]); c.setCellStyle(hs); }

				int batchSize = 5000, rowIdx = 1;
				for (int off = 0; off < totalCount; off += batchSize) {
					for (Map<String, Object> row : jdbcTemplate.queryForList(sql.toString() + " ORDER BY createTime DESC LIMIT " + batchSize + " OFFSET " + off)) {
						org.apache.poi.ss.usermodel.Row er = sheet.createRow(rowIdx++);
						er.createCell(0).setCellValue(str(row.get("majorName")));
						er.createCell(1).setCellValue(str(row.get("className")));
						er.createCell(2).setCellValue(str(row.get("textbookName")));
						er.createCell(3).setCellValue(str(row.get("isbn")));
					er.createCell(4).setCellValue(str(row.get("schoolYear")));
					// 学期归一化为中文标签（第一学期/第二学期）
				String sem = SemesterUtil.toLabel(str(row.get("semester")));
					er.createCell(5).setCellValue(sem);
					String selStatus = str(row.get("selectionStatus"));
					if ("1".equals(selStatus) || "启用".equals(selStatus)) selStatus = "生效";
					else if ("0".equals(selStatus) || "停用".equals(selStatus) || "未生效".equals(selStatus)) selStatus = "失效";
					er.createCell(6).setCellValue(selStatus);
						er.createCell(7).setCellValue(str(row.get("remark")));
					}
					log.info("教材选用表导出进度：{}/{}", rowIdx-1, totalCount);
				}
				((org.apache.poi.xssf.streaming.SXSSFSheet)sheet).trackAllColumnsForAutoSizing();
				for (int i = 0; i < headers.length; i++) { sheet.autoSizeColumn(i); sheet.setColumnWidth(i, Math.min(sheet.getColumnWidth(i), 6000)); }
				wb.write(response.getOutputStream()); wb.dispose(); wb.close();
				log.info("教材选用表导出完成：{} 条，耗时 {} 秒", totalCount, (System.currentTimeMillis()-startTime)/1000.0);
			} catch (Exception e) { log.error("导出教材选用表失败", e); writeJson(response, "导出失败：" + e.getMessage()); }
		}

	/**
	 * 通过excel导入数据
	 * @param request
	 * @param response
	 * @return
	 */
	@RequiresPermissions("zbu:t_textbook_selection:importExcel")
	@RequestMapping(value = "/importExcel", method = RequestMethod.POST)
	@Transactional(rollbackFor = Exception.class)
	public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
		try {
			MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
			Map<String, MultipartFile> fileMap = multipartRequest.getFileMap();

			for (Map.Entry<String, MultipartFile> entity : fileMap.entrySet()) {
				MultipartFile file = entity.getValue();
				ImportParams params = new ImportParams();
				params.setTitleRows(2); // 2行标题行（第1、2行）
				params.setHeadRows(1); // 1行表头行（第3行）
				params.setNeedSave(false);

				// 1. 读取Excel数据
				List<TTextbookSelection> list = ExcelImportUtil.importExcel(
						file.getInputStream(), TTextbookSelection.class, params);
				// 调试日志：打印读取到的总行数
				log.info("读取到Excel数据总行数：{}", list.size());

				// 打印每行数据的majorId字段内容
				for (int i = 0; i < list.size(); i++) {
					TTextbookSelection s = list.get(i);
					log.info("第{}行 majorId原始值=[{}], textbookId=[{}], schoolYear=[{}]",
							i + 1, s.getMajorId(), s.getTextbookId(), s.getSchoolYear());
				}

				// 2. 手动解析文本→ID + 校验必填
				List<TTextbookSelection> validList = new ArrayList<>();
				List<String> errorMsgList = new ArrayList<>();
				// 存储原始的专业/班级输入内容，使用行索引作为key（因为修改selection字段会改变hashCode导致Map找不到）
				Map<Integer, String> rawMajorInputMap = new HashMap<>();
				// 存储原始的班级输入（Excel有独立班级列时使用）
				Map<Integer, String> rawClassInputMap = new HashMap<>();
				// 存储原始的备注内容（remark被临时用作行号存储，需要提前保存原始值）
					Map<Integer, String> originalRemarkMap = new HashMap<>();

				for (int i = 0; i < list.size(); i++) {
					TTextbookSelection selection = list.get(i);
					// 关键修正：行号计算（2标题+1表头 + i+1 = i+4）
					int rowNum = i + 4;
					boolean isValid = true;

					// ===== 专业解析（支持分号分隔的多个专业/班级） =====
					String majorContent = selection.getMajorId();
					log.info("第{}行 处理专业字段,原始值=[{}], isEmpty={}", rowNum, majorContent,
							oConvertUtils.isEmpty(majorContent));
					if (oConvertUtils.isEmpty(majorContent)) {
						errorMsgList.add("第" + rowNum + "行，专业字段不能为空，请检查。");
						isValid = false;
					} else {
						// 保存原始输入内容，使用行索引作为key
						rawMajorInputMap.put(rowNum, normalizePunctuation(majorContent.trim()));
						selection.setMajorId(""); // 临时设置为空
					}

						// ===== 班级解析（Excel有独立班级列时保存原始输入） =====
						String classContent = selection.getClassId();
						if (!oConvertUtils.isEmpty(classContent)) {
							rawClassInputMap.put(rowNum, normalizePunctuation(classContent.trim()));
							selection.setClassId(""); // 临时设置为空，后续双路径处理
						}
					// ===== 教材解析（兼容ID/名称） =====
					String textbookContent = selection.getTextbookId();
					String textbookIsbn = null;
					if (oConvertUtils.isEmpty(textbookContent)) {
						errorMsgList.add("第" + rowNum + "行，教材字段不能为空，请检查。");
						isValid = false;
					} else {
						if (textbookContent.matches("^\\d{16,}$")) {
							selection.setTextbookId(textbookContent.trim());
							QueryWrapper<TTextbook> textbookIdWrapper = new QueryWrapper<>();
							textbookIdWrapper.eq("id", textbookContent.trim());
							TTextbook textbook = tTextbookService.getOne(textbookIdWrapper);
							if (textbook == null) {
								errorMsgList.add("第" + rowNum + "行，教材ID「" + textbookContent + "」不存在，请检查");
								isValid = false;
							} else if (!"1".equals(textbook.getStatus())) {
								errorMsgList.add("第" + rowNum + "行，教材「" + textbook.getTextbookName() + "」的启用状态为停用，无法导入");
								isValid = false;
							} else {
								textbookIsbn = textbook.getIsbn();
							}
						} else {
							QueryWrapper<TTextbook> textbookWrapper = new QueryWrapper<>();
							textbookWrapper.eq("textbook_name", textbookContent.trim());
							TTextbook textbook = tTextbookService.getOne(textbookWrapper);
							if (textbook == null) {
								errorMsgList.add("第" + rowNum + "行，教材名称「" + textbookContent + "」不存在，请检查。");
								isValid = false;
							} else if (!"1".equals(textbook.getStatus())) {
								errorMsgList.add("第" + rowNum + "行，教材「" + textbook.getTextbookName() + "」的启用状态为停用，无法导入");
								isValid = false;
							} else {
								selection.setTextbookId(textbook.getId());
								textbookIsbn = textbook.getIsbn();
							}
						}
					}

					// ===== 补充默认值 =====
					if (isValid) {
						if (oConvertUtils.isEmpty(selection.getSchoolYear())) {
							selection.setSchoolYear("");
						}
				if (oConvertUtils.isEmpty(selection.getSemester())) {
						selection.setSemester("1"); // 默认第一学期
					} else {
						// 统一学期格式为字典码（兼容导入Excel中的"1/一/第一学期"等文本写法）
						selection.setSemester(SemesterUtil.normalizeCode(selection.getSemester()));
					}
					if (oConvertUtils.isEmpty(selection.getSelectionStatus())) {
						selection.setSelectionStatus("1"); // 默认生效
					} else {
						// 统一生效状态为字典码（兼容导入Excel中的文本写法）
						String status = selection.getSelectionStatus().trim();
						if ("生效".equals(status) || "启用".equals(status)) {
							selection.setSelectionStatus("1");
						} else if ("失效".equals(status) || "停用".equals(status) || "未生效".equals(status)) {
							selection.setSelectionStatus("0");
						}
					}
						selection.setCreateTime(new Date());
						selection.setUpdateTime(new Date());
						// 将行号附加到selection上，用于后续查找原始输入
					// 保存原始备注值，remark将被临时用作行号存储
						originalRemarkMap.put(rowNum, selection.getRemark());
						selection.setRemark(rowNum + ""); // 临时用remark存储行号
						validList.add(selection);
					}
				}

				// 3. 如果有错误，记录警告但不阻止导入（只要还有有效数据）
				if (!errorMsgList.isEmpty()) {
					log.warn("导入时发现{}处错误，将跳过这些记录", errorMsgList.size());
				}

				if (validList.isEmpty()) {
					return Result.error("未检测到有效数据，请检查Excel内容。\n错误信息：\n" + String.join("\n", errorMsgList));
				}

				// 4. 保存数据 + 生成征订记录（根据专业/班级自动拆分）
				List<TTextbookSelection> finalSaveList = new ArrayList<>();
				List<String> skipMsgList = new ArrayList<>(); // 记录跳过的行及原因
				// 本批次已组装的"学年+学期+教材+专业+班级"键，用于拦住同一份 Excel 里的重复行
				Set<String> batchKeys = new HashSet<>();

				// 为每个有效记录查找对应的原始专业输入（通过remark中存储的行号）
				for (int idx = 0; idx < validList.size(); idx++) {
					TTextbookSelection selection = validList.get(idx);
					// 从remark中获取行号（之前临时存储的）
					Integer rowNum = Integer.parseInt(selection.getRemark());
					String rawMajorContent = rawMajorInputMap.getOrDefault(rowNum, "");
					String rawClassContent = rawClassInputMap.getOrDefault(rowNum, "");
					log.info("开始处理第{}行原始专业输入：{}，原始班级输入：{}", rowNum, rawMajorContent, rawClassContent);

					// 解析专业/班级（支持分号、顿号等多种分隔符）
					// 双路径：有独立班级列 → 直接查班级；否则 → 从专业字段解析拆分
					List<TClass> matchedClasses;
					if (!oConvertUtils.isEmpty(rawClassContent)) {
						TClass clazz = findClassByIdOrName(rawClassContent);
						if (clazz == null) {
							String skipMsg = "第" + rowNum + "行，班级「" + rawClassContent + "」不存在，请检查。";
							skipMsgList.add(skipMsg);
							log.warn(skipMsg);
							continue;
						}
						matchedClasses = Collections.singletonList(clazz);
					} else {
						matchedClasses = parseMajorAndClassContent(rawMajorContent, rowNum);
					}

					if (matchedClasses.isEmpty()) {
						String skipMsg = "第" + rowNum + "行，专业/班级「" + rawMajorContent + "」不存在，请检查。";
						skipMsgList.add(skipMsg);
						log.warn(skipMsg);
						continue;
					}

					// 去重
					matchedClasses = matchedClasses.stream().distinct().collect(Collectors.toList());

					// 为每个班级创建一条教材选用记录
					for (TClass clazz : matchedClasses) {
						TTextbookSelection newSelection = new TTextbookSelection();
						newSelection.setMajorId(clazz.getMajorId());
						newSelection.setClassId(clazz.getId());
						newSelection.setTextbookId(selection.getTextbookId());
						newSelection.setSchoolYear(selection.getSchoolYear());
						newSelection.setSemester(selection.getSemester());
						newSelection.setSelectionStatus(selection.getSelectionStatus());
						newSelection.setRemark(originalRemarkMap.getOrDefault(rowNum, ""));
						newSelection.setCreateTime(new Date());
						newSelection.setUpdateTime(new Date());

						// 查重：学年+学期+教材+专业+班级（数据库 + 本批次已组装数据，避免同一份Excel里的重复行）
						String batchKey = newSelection.getSchoolYear() + "|" + newSelection.getSemester() + "|"
								+ newSelection.getTextbookId() + "|" + newSelection.getMajorId() + "|"
								+ newSelection.getClassId();
						QueryWrapper<TTextbookSelection> dupWrapper = new QueryWrapper<>();
						dupWrapper.eq("school_year", newSelection.getSchoolYear())
								.eq("semester", newSelection.getSemester())
								.eq("textbook_id", newSelection.getTextbookId())
								.eq("major_id", newSelection.getMajorId())
								.eq("class_id", newSelection.getClassId());
						long dupCount = batchKeys.contains(batchKey) ? 0 : tTextbookSelectionService.count(dupWrapper);
						if (!batchKeys.contains(batchKey) && dupCount == 0) {
							batchKeys.add(batchKey);
							finalSaveList.add(newSelection);
						} else {
							String dupTextbookName = selection.getTextbookId();
							try {
								TTextbook tb = tTextbookService.getById(selection.getTextbookId());
								if (tb != null) dupTextbookName = tb.getTextbookName();
							} catch (Exception ignored) {}
							String semesterLabel = "1".equals(selection.getSemester()) ? "第一学期" :
									"2".equals(selection.getSemester()) ? "第二学期" : selection.getSemester();
							String dupMsg = "第" + rowNum + "行，教材「" + dupTextbookName + "」在班级「"
									+ clazz.getClassName() + "」的" + selection.getSchoolYear()
									+ "学年" + semesterLabel
									+ (dupCount > 0 ? "记录已存在" : "记录与Excel中的前序行重复")
									+ "，跳过导入。";
							skipMsgList.add(dupMsg);
							log.info(dupMsg);
						}
					}
				}


				// 构建返回信息 - 提前合并错误列表
				List<String> allFailMsgList = new ArrayList<>();
				if (!errorMsgList.isEmpty()) {
					allFailMsgList.addAll(errorMsgList);
				}
				if (!skipMsgList.isEmpty()) {
					allFailMsgList.addAll(skipMsgList);
				}
				String successMsg = "导入成功！共导入" + finalSaveList.size() + "条教材选用记录（已按专业自动拆分班级）";

				if (!finalSaveList.isEmpty()) {
					tTextbookSelectionService.saveBatch(finalSaveList);
					for (TTextbookSelection selection : finalSaveList) {
						generateSubscriptionFromSelection(selection.getId());
						StudentBill dummyBill = new StudentBill();
						dummyBill.setMajorName(tMajorService.getById(selection.getMajorId()).getMajorName());
						dummyBill.setSubscriptionYear(selection.getSchoolYear());
						dummyBill.setSubscriptionSemester(selection.getSemester());
						studentAllBillSummaryController.incrementSummary(dummyBill, false);
					}
	
					log.info("导入教材选用后，触发总账单重新汇总");
			}

				return ImportErrorExportUtil.buildErrorResult(allFailMsgList, successMsg, uploadPath, "教材选用表");
			}
		} catch (Exception e) {
			log.error("Excel导入失败", e);
			List<String> failMsgList = new ArrayList<>(); failMsgList.add("导入异常：" + e.getMessage()); return ImportErrorExportUtil.buildErrorResult(failMsgList, "导入完成！成功导入0条有效数据", uploadPath, "教材选用表");
		}
		return Result.error("导入失败！");
	}

	/**
	 * 根据班级名称查找班级
	 */
	/**
	 * 全角标点转半角，避免因括号等符号全半角不一致导致重复数据
	 */
	private String normalizePunctuation(String s) {
		if (s == null) return null;
		return s.replace('（', '(')
			.replace('）', ')')
			.replace('，', ',')
			.replace('；', ';')
			.replace('：', ':')
			.replace('、', ',')
			.replace('－', '-')
			.replace('．', '.');
	}

	/**
	 * 通过班级ID或名称查找班级（双路径导入路径A）
	 */
	private TClass findClassByIdOrName(String s) {
		s = normalizePunctuation(s);
		TClass clazz = tClassService.getById(s);
		if (clazz != null) return clazz;
		return findClassByName(s);
	}

	private TClass findClassByName(String className) {
		className = normalizePunctuation(className);
		QueryWrapper<TClass> classWrapper = new QueryWrapper<>();
		classWrapper.eq("class_name", className.trim());
		return tClassService.getOne(classWrapper);
	}

	/**
	 * 解析专业/班级内容（支持分号、顿号等多种分隔符）
	 * @param content 原始内容
	 * @param rowNum 行号（用于日志）
	 * @return 匹配到的班级列表
	 */
	private List<TClass> parseMajorAndClassContent(String content, int rowNum) {
		List<TClass> result = new ArrayList<>();
		log.info("第{}行：开始解析专业/班级内容：{}", rowNum, content);

		// 第一步：按分号分割（处理独立组）
		String[] segments = content.split("[;；]+");

		for (String segment : segments) {
			segment = segment.trim();
			if (segment.isEmpty()) continue;

			// 第二步：先尝试将整个段作为班级模式解析（支持 "24计科1、2、3班" 等）
			List<TClass> segmentClasses = tryExpandClassNumbers(segment);

			if (!segmentClasses.isEmpty()) {
				// 成功解析出班级
				result.addAll(segmentClasses);
			} else {
				// 没匹配到班级模式，尝试按顿号/逗号分割（处理 "24工商、24财管、24营销" 等）
				String[] subItems = segment.split("[、,，]+");

				if (subItems.length > 1) {
					// 有多个子项，分别处理每个
					for (String subItem : subItems) {
						subItem = subItem.trim();
						if (subItem.isEmpty()) continue;
						List<TClass> subClasses = resolveClassOrMajor(subItem, rowNum);
						result.addAll(subClasses);
					}
				} else {
					// 单个项，直接解析
					List<TClass> subClasses = resolveClassOrMajor(segment, rowNum);
					result.addAll(subClasses);
				}
			}
		}

		// 去重
		result = result.stream().distinct().collect(Collectors.toList());
		log.info("第{}行：解析完成，共匹配{}个班级", rowNum, result.size());

		return result;
	}

	/**
	 * 解析单个专业/班级项
	 */
	private List<TClass> resolveClassOrMajor(String item, int rowNum) {
		List<TClass> result = new ArrayList<>();

		// 尝试1：匹配 "前缀+班号列表+班" 模式，如 "24计科1、2、3班"
		List<TClass> expanded = tryExpandClassNumbers(item);
		if (!expanded.isEmpty()) {
			result.addAll(expanded);
			return result;
		}

		// 尝试2：直接作为班级名称匹配
		TClass directClass = findClassByName(item);
		if (directClass != null) {
			result.add(directClass);
			return result;
		}

		// 尝试3：作为专业名称精确匹配
		QueryWrapper<TMajor> majorWrapper = new QueryWrapper<>();
		majorWrapper.eq("major_name", item);
		TMajor major = tMajorService.getOne(majorWrapper);
		if (major != null) {
			QueryWrapper<TClass> classWrapper = new QueryWrapper<>();
			classWrapper.eq("major_id", major.getId());
			List<TClass> majorClasses = tClassService.list(classWrapper);
			result.addAll(majorClasses);
			log.info("第{}行：专业「{}」下找到{}个班级", rowNum, item, majorClasses.size());
			return result;
		}

		// 尝试4：模糊匹配专业名称
		List<TClass> fuzzyClasses = tryFuzzyMatchMajor(item);
		result.addAll(fuzzyClasses);

		// 尝试5：按ID查找（兼容导出的旧数据或直接填ID的情况，ID通常15位以上）
			if (result.isEmpty() && item.matches("\\d{15,}")) {
				TMajor majorById = tMajorService.getById(item);
				if (majorById != null) {
					QueryWrapper<TClass> classWrapper = new QueryWrapper<>();
					classWrapper.eq("major_id", majorById.getId());
					List<TClass> majorClasses = tClassService.list(classWrapper);
					result.addAll(majorClasses);
					log.info("第{}行：按专业ID「{}」匹配到专业「{}」，找到{}个班级", rowNum, item, majorById.getMajorName(), majorClasses.size());
				}
				if (result.isEmpty()) {
					TClass classById = tClassService.getById(item);
					if (classById != null) {
						result.add(classById);
						log.info("第{}行：按班级ID「{}」匹配到班级「{}」", rowNum, item, classById.getClassName());
					}
				}
			}

		return result;
	}

	/**
	 * 尝试展开班号列表模式
	 * 支持格式：
	 * - "24计科1、2、3班"
	 * - "24计科专升本1、2、3班"
	 * - "24计科1,2,3,4班"
	 */
	private List<TClass> tryExpandClassNumbers(String segment) {
		List<TClass> result = new ArrayList<>();

		// 匹配模式：前缀文字+数字分隔列表+可选"班"字
		// 例如：24计科1、2、3班 → prefix="24计科", numbers=[1,2,3], suffix="班"
		java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
				"^(.+?)(\\d+(?:[、,，]\\d+)+)(班)?$"
		);
		java.util.regex.Matcher matcher = pattern.matcher(segment);

		if (!matcher.find()) {
			return result;
		}

		String prefix = matcher.group(1);  // 例如："24计科" 或 "24计科专升本"
		String numbersStr = matcher.group(2);  // 例如："1、2、3"
		String suffix = matcher.group(3) != null ? matcher.group(3) : "班";  // "班" 或空

		// 解析班号列表
		String[] numberParts = numbersStr.split("[、,，]+");

		for (String numPart : numberParts) {
			numPart = numPart.trim();
			if (numPart.isEmpty()) continue;

			// 构造完整班级名称
			String className = prefix + numPart + suffix;
			TClass clazz = findClassByName(className);
			if (clazz != null) {
				result.add(clazz);
				log.debug("匹配到班级：{}", className);
			} else {
				log.debug("未找到班级：{}", className);
			}
		}

		return result;
	}

	/**
	 * 尝试模糊匹配专业名称
	 * 例如："24计科" 可能匹配 "24计算机科学与技术"
	 */
	private List<TClass> tryFuzzyMatchMajor(String segment) {
		List<TClass> result = new ArrayList<>();

		// 提取专业部分（去掉年级前缀）
		String majorPart = segment.replaceFirst("^\\d+", "");

		if (majorPart.isEmpty()) {
			return result;
		}

		// 查询所有专业，尝试模糊匹配
		QueryWrapper<TMajor> majorWrapper = new QueryWrapper<>();
		majorWrapper.like("major_name", majorPart);
		List<TMajor> matchedMajors = tMajorService.list(majorWrapper);

		for (TMajor major : matchedMajors) {
			// 构造完整的专业名称（带年级）
			String fullMajorName = segment;

			// 尝试直接匹配完整专业名称
			QueryWrapper<TClass> classWrapper = new QueryWrapper<>();
			classWrapper.eq("major_id", major.getId());
			List<TClass> classes = tClassService.list(classWrapper);
			result.addAll(classes);
			log.info("模糊匹配专业「{}」→「{}」，找到{}个班级", segment, major.getMajorName(), classes.size());
		}

		return result;
	}

	/**
	 * 根据教材选用记录ID，为对应班级的所有学生生成征订记录+领取记录+个人账单记录
	 *
	 * @param selectionId 教材选用记录ID
	 */
	private SubscriptionGenResult generateSubscriptionFromSelection(String selectionId) {
		// 1. 查询教材选用记录详情
		TTextbookSelection selection = tTextbookSelectionService.getById(selectionId);
		if (selection == null) {
			throw new RuntimeException("教材选用记录不存在，ID：" + selectionId);
		}

		// 校验关键字段
		if (oConvertUtils.isEmpty(selection.getClassId())) {
			throw new RuntimeException("教材选用记录" + selectionId + "未设置班级，无法生成征订记录");
		}
		if (oConvertUtils.isEmpty(selection.getTextbookId())) {
			throw new RuntimeException("教材选用记录" + selectionId + "未设置教材，无法生成征订记录");
		}
		if (oConvertUtils.isEmpty(selection.getMajorId())) {
			throw new RuntimeException("教材选用记录" + selectionId + "未设置专业，无法生成征订记录");
		}

		// 1.1 只有"生效"的选用才生成征订，失效选用不应产生学生端可见的征订记录
		if (!"1".equals(selection.getSelectionStatus())) {
			log.info("教材选用记录{}为失效状态，不生成征订记录", selectionId);
			return SubscriptionGenResult.of("该教材选用记录为失效状态，未生成征订记录");
		}

		// 2. 查询该班级下的所有有效学生
		QueryWrapper<TStudent> studentWrapper = new QueryWrapper<>();
		studentWrapper.eq("class_id", selection.getClassId());
		studentWrapper.eq("status", "1"); // 只查询状态为启用的学生
		List<TStudent> studentList = tStudentService.list(studentWrapper);
		SubscriptionGenResult result = new SubscriptionGenResult();
		result.setTotalStudents(studentList.size());
		if (studentList.isEmpty()) {
			log.warn("班级{}下无有效学生，跳过征订生成", selection.getClassId());
			result.setMessage("该班级下暂无有效学生，未生成征订记录");
			return result;
		}

		String year = selection.getSchoolYear();
		String semester = SemesterUtil.normalizeCode(selection.getSemester());

		// 3. 一次性查出这些学生已存在的征订（学生+教材+学年+学期），替代原来逐学生 count 查询
		Set<String> existingStudentIds = new HashSet<>();
		int existFromThisSelection = 0; // 已存在且就属于本条选用的
		int existFromOtherSelection = 0; // 已存在但属于其它选用记录的（同班同书重复选用）
		List<String> studentIds = studentList.stream().map(TStudent::getId).collect(Collectors.toList());
		for (List<String> batch : partition(studentIds, 1000)) {
			List<TSubscription> existSubs = tSubscriptionService.list(new LambdaQueryWrapper<TSubscription>()
					.in(TSubscription::getStudentId, batch)
					.eq(TSubscription::getTextbookId, selection.getTextbookId())
					.eq(TSubscription::getSubscriptionYear, year)
					.eq(TSubscription::getSubscriptionSemester, semester));
			for (TSubscription existSub : existSubs) {
				existingStudentIds.add(existSub.getStudentId());
				if (Objects.equals(selectionId, existSub.getSelectionId())) {
					existFromThisSelection++;
				} else {
					existFromOtherSelection++;
				}
			}
		}

		// 4. 组装待插入的征订记录（同一批内也去重）
		Date now = new Date();
		List<TSubscription> subscriptionList = new ArrayList<>();
		for (TStudent student : studentList) {
			if (existingStudentIds.contains(student.getId())) {
				result.setSkippedExist(result.getSkippedExist() + 1);
				log.debug("学生{}已存在该教材{}学年第{}学期的征订记录，跳过", student.getStudentId(), year, semester);
				continue;
			}
			existingStudentIds.add(student.getId());

			TSubscription subscription = new TSubscription();
			subscription.setStudentId(student.getId()); // 征订表仍存学生主键ID（无需改）
			subscription.setTextbookId(selection.getTextbookId()); // 教材ID
			subscription.setSelectionId(selectionId); // 教材选用记录ID
			subscription.setMajorId(selection.getMajorId()); // 专业ID
			subscription.setSubscriptionYear(year); // 征订学年
			subscription.setSubscriptionSemester(semester); // 征订学期
			subscription.setSubscribeStatus("0"); // 征订状态：未征订
			subscription.setRemark(""); // 备注
			subscription.setCreateTime(now); // 创建时间
			subscription.setUpdateTime(now); // 更新时间
			subscriptionList.add(subscription);
		}

		// 5. 批量保存征订记录（领取记录和个人账单在学生同意征订后创建）
		if (!subscriptionList.isEmpty()) {
			tSubscriptionService.saveBatch(subscriptionList);
			log.info("为班级{}生成{}条征订记录（跳过已存在{}人）",
					selection.getClassId(), subscriptionList.size(), result.getSkippedExist());
		} else {
			log.warn("班级{}的{}名学生均已存在该教材（ID={}）{}学年第{}学期的征订记录，本次新增0条",
					selection.getClassId(), result.getTotalStudents(), selection.getTextbookId(), year, semester);
		}
		result.setCreated(subscriptionList.size());
		if (result.getCreated() == 0) {
			if (existFromOtherSelection > 0) {
				result.setMessage("该班级已有" + existFromOtherSelection
						+ "条同教材同年度征订（来自另一条教材选用记录），本次未新增，请检查是否存在重复选用");
			} else if (existFromThisSelection > 0) {
				result.setMessage("该选用的征订记录已全部生成，无需补建");
			}
		}
		return result;
	}

	private void addParamEq(HttpServletRequest request, StringBuilder sql, String param, String col) {
		String val = request.getParameter(param);
		if (oConvertUtils.isNotEmpty(val)) sql.append(" AND ").append(col).append(" = '").append(val).append("'");
	}

	private void addParamLike(HttpServletRequest request, StringBuilder sql, String param, String col) {
		String val = request.getParameter(param);
		if (oConvertUtils.isNotEmpty(val)) sql.append(" AND ").append(col).append(" LIKE '%").append(val.trim()).append("%'");
	}

	private void writeJson(HttpServletResponse response, String msg) {
		try {
			response.setContentType("application/json;charset=UTF-8");
			response.getWriter().write("{\"success\":false,\"message\":\"" + msg + "\"}");
		} catch (Exception ignored) {}
	}

	private String str(Object obj) {
		return obj == null ? "" : obj.toString();
	}

	/**
	 * 取第一个非空字符串（编辑接口的"新值优先、缺省取旧值"合并用）
	 */
	private String firstNonEmpty(String first, String second) {
		return oConvertUtils.isNotEmpty(first) ? first : second;
	}

	/**
	 * 列表分片，避免 IN 子句参数过多
	 */
	private List<List<String>> partition(List<String> source, int size) {
		List<List<String>> result = new ArrayList<>();
		if (source == null || source.isEmpty() || size <= 0) {
			return result;
		}
		for (int i = 0; i < source.size(); i += size) {
			result.add(source.subList(i, Math.min(i + size, source.size())));
		}
		return result;
	}

}
