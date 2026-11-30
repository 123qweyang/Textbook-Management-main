package org.jeecg.modules.demo.zbu.controller;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.subject.Subject;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.system.vo.LoginUser;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.demo.zbu.entity.*;
import org.jeecg.modules.demo.zbu.service.*;
import org.jeecg.modules.demo.zbu.vo.TReceiveQuery;
import org.jeecg.modules.demo.zbu.vo.TReceiveRowVO;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;

import org.jeecg.modules.system.entity.SysRole;
import org.jeecg.modules.system.entity.SysUser;
import org.jeecg.modules.system.entity.SysUserRole;
import org.jeecg.modules.system.service.ISysRoleService;
import org.jeecg.modules.system.service.ISysUserRoleService;
import org.jeecg.modules.system.service.ISysUserService;
import org.jeecgframework.poi.excel.ExcelImportUtil;
import org.jeecgframework.poi.excel.def.NormalExcelConstants;
import org.jeecgframework.poi.excel.entity.ExportParams;
import org.jeecgframework.poi.excel.entity.enmus.ExcelType;
import org.jeecgframework.poi.excel.entity.ImportParams;
import org.jeecgframework.poi.excel.view.JeecgEntityExcelView;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.modules.demo.zbu.vo.ImportErrorExportUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;
import com.alibaba.fastjson.JSON;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.jeecg.modules.demo.zbu.controller.StudentAllBillSummaryController;

/**
 * @Description: 领取表
 * @Author: jeecg-boot
 * @Date: 2026-01-23
 * @Version: V1.0
 */
@Tag(name = "领取表")
@RestController
@RequestMapping("/zbu/tReceive")
@Slf4j
public class TReceiveController extends JeecgController<TReceive, ITReceiveService> {
	@Autowired
	private ITReceiveService tReceiveService;
	@Autowired
	private ITStudentService tStudentService;
	@Autowired
	private IStudentBillService studentBillService;
	@Autowired
	private ITSubscriptionService tSubscriptionService;
	@Autowired
	private ITMajorService tMajorService;
	@Autowired
	private ITTextbookService tTextbookService;
	@Autowired
	private ISysUserService sysUserService;
	@Autowired
	private ISysRoleService sysRoleService;
	@Autowired
	private ISysUserRoleService sysUserRoleService;
	@Autowired
	private ITCounselorService tCounselorService;
	@Autowired
	private ITClassService tClassService;
	@Autowired
	private ITCollegeService tCollegeService;
	@Autowired
	private StudentAllBillSummaryController studentAllBillSummaryController;
	@Value("${jeecg.path.upload}")
	private String uploadPath;

	// 角色编码常量
	private static final String ADMIN_ROLE_CODE = "admin";
	private static final String COUNSELOR_ROLE_CODE = "counselor";
	private static final String STUDENT_ROLE_CODE = "student";

	// 操作人级锁，防止同一操作人并发同步账单导致重复创建
	private final ConcurrentHashMap<String, Object> billSyncLocks = new ConcurrentHashMap<>();

	/**
	 * 添加
	 *
	 * @param tReceive
	 * @return
	 */
	@AutoLog(value = "领取表-添加")
	@Operation(summary = "领取表-添加")
	@RequiresPermissions("zbu:t_receive:add")
	@PostMapping(value = "/add")
	public Result<String> add(@RequestBody TReceive tReceive) {
		if ("1".equals(tReceive.getReceiveStatus())) {
			tReceive.setReceiveTime(new Date());
		}
		tReceiveService.save(tReceive);

		return Result.OK("添加成功！");
	}

	/**
	 * 编辑
	 *
	 * @param tReceive
	 * @return
	 */
	@AutoLog(value = "领取表-编辑")
	@Operation(summary = "领取表-编辑")
	@RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
	@Transactional(rollbackFor = Exception.class)
	public Result<String> edit(@RequestBody TReceive tReceive) {
		try {
			TReceive existingReceive = tReceiveService.getById(tReceive.getId());
			if (existingReceive == null) {
				return Result.error("未找到对应的领取记录！");
			}
			String oldStatus = existingReceive.getReceiveStatus();
			String newStatus = tReceive.getReceiveStatus();

			// 如果改为已领取，设置领取时间
			if ("1".equals(newStatus)) {
				tReceive.setReceiveTime(new Date());
			}
			tReceiveService.updateById(tReceive);

			// 如果改为未领取，删除对应的账单
			if ("0".equals(newStatus) && !"0".equals(oldStatus)) {
				deleteStudentBillForReceive(tReceive);
			}

			// 如果从非已领取改为已领取，创建账单记录
			if ("1".equals(newStatus) && !"1".equals(oldStatus)) {
				createStudentBillForReceive(tReceive);
			}

			return Result.OK("编辑成功！");
		} catch (Exception e) {
			log.error("编辑领取记录失败", e);
			throw new RuntimeException("编辑失败：" + e.getMessage());
		}
	}

	/**
	 * 为已领取的记录创建个人账单
	 */
	private void createStudentBillForReceive(TReceive receive) {
		try {
			String subscriptionId = receive.getSubscriptionId();
			if (oConvertUtils.isEmpty(subscriptionId)) {
				log.warn("【创建账单失败】领取记录ID={} 的subscriptionId为空", receive.getId());
				return;
			}

			TSubscription subscription = tSubscriptionService.getById(subscriptionId);
			if (subscription == null) {
				log.warn("【创建账单失败】征订ID={} 不存在", subscriptionId);
				return;
			}

			// 获取学号
			String studentNo = subscription.getStudentId();
			TStudent student = tStudentService.getById(studentNo);
			if (student != null) {
				studentNo = student.getStudentId();
			}

			// 获取教材信息
			TTextbook textbook = tTextbookService.getById(subscription.getTextbookId());
			String textbookName = textbook != null ? textbook.getTextbookName() : "未知教材";

			// 检查账单是否已存在
			QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
			billWrapper.eq("student_id", studentNo)
					.eq("subscription_year", subscription.getSubscriptionYear())
					.eq("subscription_semester", subscription.getSubscriptionSemester())
					.eq("textbook_name", textbookName);

			StudentBill existingBill = studentBillService.getOne(billWrapper);
			if (existingBill != null) {
				// 账单已存在，更新领取状态为已领取
				StudentBill billUpdate = new StudentBill();
				billUpdate.setId(existingBill.getId());
				billUpdate.setReceiveStatus("1");
				billUpdate.setUpdateTime(new Date());
				boolean updateSuccess = studentBillService.updateById(billUpdate);
				if (updateSuccess) {
					log.info("【更新账单成功】领取记录ID={} → 账单（学号={}，教材={}）状态改为已领取",
							receive.getId(), studentNo, textbookName);
				}
				return;
			}

			// 创建新账单
			// 从学生当前信息获取专业和班级
					TStudent billStudent = tStudentService.lambdaQuery()
							.eq(TStudent::getStudentId, studentNo).one();
					TMajor major = billStudent != null
							? tMajorService.getById(billStudent.getMajorId()) : null;
					String className = "";
					if (billStudent != null && oConvertUtils.isNotEmpty(billStudent.getClassId())) {
						TClass tClass = tClassService.getById(billStudent.getClassId());
						if (tClass != null) className = tClass.getClassName();
					}
			BigDecimal price = textbook != null && textbook.getPrice() != null ? textbook.getPrice() : BigDecimal.ZERO;
			BigDecimal discount = textbook != null && textbook.getDiscount() != null ? textbook.getDiscount() : new BigDecimal("1");
			BigDecimal discountPrice = price.multiply(discount).setScale(2, java.math.RoundingMode.HALF_UP);

			StudentBill newBill = new StudentBill();
			newBill.setStudentId(studentNo);
			newBill.setMajorName(major != null ? major.getMajorName() : "");
			newBill.setSubscriptionYear(subscription.getSubscriptionYear());
			newBill.setSubscriptionSemester(subscription.getSubscriptionSemester());
			newBill.setTextbookName(textbookName);
				newBill.setIsbn(textbook.getIsbn() != null ? textbook.getIsbn() : "");
			newBill.setClassName(className);
			String collegeName = "";
				if (major != null) {
					TCollege college = tCollegeService.getById(major.getCollegeId());
					if (college != null) collegeName = college.getCollegeName();
				}
				newBill.setCollegeName(collegeName);
			newBill.setPrice(price);
			newBill.setDiscountPrice(discountPrice);
			newBill.setSubscribeStatus(subscription.getSubscribeStatus());
			newBill.setReceiveStatus("1");
			newBill.setRemark("");
			newBill.setCreateTime(new Date());
			newBill.setUpdateTime(new Date());

			boolean createSuccess = studentBillService.save(newBill);
			if (createSuccess) {
				log.info("【创建账单成功】领取记录ID={} → 账单（学号={}，教材={}）创建成功",
						receive.getId(), studentNo, textbookName);
			}
		} catch (Exception e) {
			log.error("【创建账单异常】领取记录ID={}", receive.getId(), e);
		}
	}

	/**
	 * 通过id删除
	 *
	 * @param id
	 * @return
	 */
	@AutoLog(value = "领取表-通过id删除")
	@Operation(summary = "领取表-通过id删除")
	@RequiresPermissions("zbu:t_receive:delete")
	@DeleteMapping(value = "/delete")
	public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
		tReceiveService.removeById(id);
		return Result.OK("删除成功!");
	}

	/**
	 * 批量删除
	 *
	 * @param ids
	 * @return
	 */
	@AutoLog(value = "领取表-批量删除")
	@Operation(summary = "领取表-批量删除")
	@RequiresPermissions("zbu:t_receive:deleteBatch")
	@DeleteMapping(value = "/deleteBatch")
	public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
		this.tReceiveService.removeByIds(Arrays.asList(ids.split(",")));
		return Result.OK("批量删除成功!");
	}

	/**
	 * 通过id查询
	 *
	 * @param id
	 * @return
	 */
	// @AutoLog(value = "领取表-通过id查询")
	@Operation(summary = "领取表-通过id查询")
	@GetMapping(value = "/queryById")
	public Result<TReceive> queryById(@RequestParam(name = "id", required = true) String id) {
		TReceive tReceive = tReceiveService.getById(id);
		if (tReceive == null) {
			return Result.error("未找到对应数据");
		}
		return Result.OK(tReceive);
	}

	/**
	 * 导出excel
	 *
	 * @param request
	 * @param tReceive
	 */
	@RequiresPermissions("zbu:t_receive:exportXls")
	@RequestMapping(value = "/exportXls")
	public void exportXls(HttpServletRequest request, HttpServletResponse response) {
		LoginUser loginUser = (LoginUser) SecurityUtils.getSubject().getPrincipal();
		if (loginUser == null) {
			writeJson(response, "用户未登录，请先登录！");
			return;
		}
		String exporter = oConvertUtils.isNotEmpty(loginUser.getRealname()) ? loginUser.getRealname() : "未知";
		long startTime = System.currentTimeMillis();

		// 1. 筛选条件与列表页共用同一套构造（参数名一致），全部 #{} 参数绑定，无注入
		boolean[] roles = resolveRoles(loginUser);
		TReceiveQuery q = buildQuery(request);
		if (applyRoleFilter(loginUser, q, roles[0], roles[1])) {
			writeJson(response, "没有符合条件的数据可导出");
			return;
		}

		long totalCount = tReceiveService.countReceive(q);
		log.info("导出领取表：共 {} 条，导出人：{}", totalCount, exporter);
		if (totalCount == 0) {
			writeJson(response, "没有符合条件的数据可导出");
			return;
		}

		// 2. 流式导出（按页批量取数，避免一次性把全部记录载入内存）
		int batchSize = 5000;
		try {
			String fileName = java.net.URLEncoder.encode("领取表_" + exporter + "_"
					+ new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date()), "UTF-8") + ".xlsx";
			response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
			response.setCharacterEncoding("UTF-8");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");

			org.apache.poi.xssf.streaming.SXSSFWorkbook wb = new org.apache.poi.xssf.streaming.SXSSFWorkbook(100);
			org.apache.poi.ss.usermodel.Sheet sheet = wb.createSheet("领取表");
			String[] headers = { "学号", "学生姓名", "教材名称", "领取状态", "征订学年", "征订学期", "领取时间", "领取备注", "学院" };
			org.apache.poi.ss.usermodel.Row hr = sheet.createRow(0);
			org.apache.poi.ss.usermodel.CellStyle hs = wb.createCellStyle();
			org.apache.poi.ss.usermodel.Font hf = wb.createFont();
			hf.setBold(true);
			hs.setFont(hf);
			for (int i = 0; i < headers.length; i++) {
				org.apache.poi.ss.usermodel.Cell c = hr.createCell(i);
				c.setCellValue(headers[i]);
				c.setCellStyle(hs);
			}

			java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
			int rowIdx = 1;
			long pages = (totalCount + batchSize - 1) / batchSize;
			for (long pageNo = 1; pageNo <= pages; pageNo++) {
				Page<TReceiveRowVO> p = new Page<>(pageNo, batchSize);
				// 关闭自动 COUNT，避免每批次都多跑一次计数查询
				p.setSearchCount(false);
				List<TReceiveRowVO> rows = tReceiveService.pageReceive(p, q).getRecords();
				if (rows.isEmpty()) {
					break;
				}
				normalizeForDisplay(rows);
				for (TReceiveRowVO row : rows) {
					org.apache.poi.ss.usermodel.Row er = sheet.createRow(rowIdx++);
					er.createCell(0).setCellValue(str(row.getStudentNo()));
					er.createCell(1).setCellValue(str(row.getStudentName()));
					er.createCell(2).setCellValue(str(row.getTextbookName()));
					er.createCell(3).setCellValue(str(row.getReceiveStatus()));
					er.createCell(4).setCellValue(str(row.getSubscriptionYear()));
					er.createCell(5).setCellValue(str(row.getSubscriptionSemester()));
					er.createCell(6).setCellValue(row.getReceiveTime() != null ? sdf.format(row.getReceiveTime()) : "");
					er.createCell(7).setCellValue(str(row.getReceiveRemark()));
					er.createCell(8).setCellValue(str(row.getCollegeName()));
				}
				log.info("领取表导出进度：{}/{}", rowIdx - 1, totalCount);
			}
			((org.apache.poi.xssf.streaming.SXSSFSheet) sheet).trackAllColumnsForAutoSizing();
			for (int i = 0; i < headers.length; i++) {
				sheet.autoSizeColumn(i);
				sheet.setColumnWidth(i, Math.min(sheet.getColumnWidth(i), 6000));
			}
			wb.write(response.getOutputStream());
			wb.dispose();
			wb.close();
			log.info("领取表导出完成：{} 条，耗时 {} 秒", totalCount, (System.currentTimeMillis() - startTime) / 1000.0);
		} catch (Exception e) {
			log.error("导出领取表失败", e);
			writeJson(response, "导出失败：" + e.getMessage());
		}
	}

	/**
	 * 通过excel导入数据
	 * @param request
	 * @param response
	 * @return
	 */
	@RequiresPermissions("zbu:t_receive:importExcel")
	@RequestMapping(value = "/importExcel", method = RequestMethod.POST)
	public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
		MultipartHttpServletRequest multipartRequest = (MultipartHttpServletRequest) request;
		Map<String, MultipartFile> fileMap = multipartRequest.getFileMap();
		for (Map.Entry<String, MultipartFile> entity : fileMap.entrySet()) {
			MultipartFile file = entity.getValue();
			ImportParams params = new ImportParams();
			params.setTitleRows(2);
			params.setHeadRows(1);
			params.setNeedSave(true);
			try {
				List<TReceive> list = ExcelImportUtil.importExcel(file.getInputStream(), TReceive.class, params);
				long start = System.currentTimeMillis();
				service.saveBatch(list);
				log.info("消耗时间" + (System.currentTimeMillis() - start) + "毫秒");
				return Result.ok("文件导入成功！数据行数：" + list.size());
			} catch (Exception e) {
				String msg = e.getMessage();
				log.error(msg, e);
				List<String> failMsgList = new ArrayList<>();
				if (msg != null && msg.indexOf("Duplicate entry") >= 0) {
					failMsgList.add("存在重复数据：" + msg);
				} else {
					failMsgList.add("导入异常：" + msg);
				}
				return ImportErrorExportUtil.buildErrorResult(failMsgList, "导入完成！成功导入0条有效数据", uploadPath, "领取表");
			} finally {
				try { file.getInputStream().close(); } catch (IOException e) { e.printStackTrace(); }
			}
		}
		return Result.error("文件导入失败！");
	}

	/**
	 * 通过学号查询学生信息
	 *
	 * @param studentNo 学生学号
	 * @return
	 */
	// @AutoLog(value = "领取表-通过学号查询学生信息")
	@Operation(summary = "领取表-通过学号查询学生信息")
	@GetMapping(value = "/getStudentByNo")
	public Result<TStudent> getStudentByNo(@RequestParam(name = "studentNo", required = true) String studentNo) {
		// 构造查询条件：根据学号查询学生表
		QueryWrapper<TStudent> queryWrapper = new QueryWrapper<>();
		queryWrapper.eq("student_id", studentNo);
		TStudent student = tStudentService.getOne(queryWrapper);

		if (student == null) {
			return Result.error("未找到学号为【" + studentNo + "】的学生信息");
		}
		return Result.OK(student);
	}

	/**
	 * 原有按ID查学生的接口
	 *
	 * @param id 学生表ID
	 * @return
	 */
	// @AutoLog(value = "领取表-通过ID查询学生信息")
	@Operation(summary = "领取表-通过ID查询学生信息")
	@GetMapping(value = "/getStudentById")
	public Result<TStudent> getStudentById(@RequestParam(name = "id", required = true) String id) {
		TStudent student = tStudentService.getById(id);
		if (student == null) {
			return Result.error("未找到ID为【" + id + "】的学生信息");
		}
		return Result.OK(student);
	}

	/**
	 * 批量修改领取状态（学生端仅改自己的，管理员改所有）
	 */
	@Transactional(rollbackFor = Exception.class)
	@AutoLog(value = "领取表-批量修改领取状态")
	@PostMapping("/batchUpdateReceiveStatus")
	public Result<String> batchUpdateReceiveStatus(@RequestBody Map<String, Object> params) {
		try {
			// 1. 获取当前登录用户及角色
			LoginUser loginUser = (LoginUser) SecurityUtils.getSubject().getPrincipal();
			if (loginUser == null) {
				return Result.error("用户未登录，请先登录！");
			}
			String username = loginUser.getUsername();
			SysUser currentUser = sysUserService.getUserByName(username);
			String userRoleType = getUserRoleType(currentUser.getId());

			// 2. 获取参数
			List<String> ids = (List<String>) params.get("ids");
			String receiveStatus = (String) params.get("receiveStatus");
			String receiveOperator = (String) params.get("receiveOperator");

			// 3. 参数校验
			if (ids == null || ids.isEmpty()) {
				return Result.error("暂无需要修改的领取记录！");
			}
			if (oConvertUtils.isEmpty(receiveStatus)) {
				return Result.error("领取状态不能为空！");
			}
			// 非管理员/辅导员必须传receiveOperator（学生仅能修改自己）
			if (!ADMIN_ROLE_CODE.equals(userRoleType) && !COUNSELOR_ROLE_CODE.equals(userRoleType)) {
				if (oConvertUtils.isEmpty(receiveOperator)) {
					return Result.error("缺少学生标识，无权限修改他人记录！");
				}
			}

			// 4. 构建更新条件（按角色过滤）
			QueryWrapper<TReceive> updateWrapper = new QueryWrapper<>();
			updateWrapper.in("id", ids);
			// 仅更新「当前状态与目标状态相反」的记录：
			// 前端改为服务端分页后，无法再依赖全量数据预筛状态，必须在此限定，
			// 否则已领取的记录会被重复更新（receive_time 被刷新并重复触发账单同步）。
			if ("1".equals(receiveStatus)) {
				// 目标：已领取 -> 只更新当前为未领取的记录（兼容字典码 '0' 与中文）
				updateWrapper.in("receive_status", Arrays.asList("0", "未领取"));
			} else if ("0".equals(receiveStatus)) {
				// 目标：未领取 -> 只更新当前为已领取的记录（兼容字典码 '1' 与中文）
				updateWrapper.in("receive_status", Arrays.asList("1", "已领取"));
			}
			// 学生仅能修改自己的记录
			if (STUDENT_ROLE_CODE.equals(userRoleType)) {
				TStudent student = tStudentService.lambdaQuery()
						.eq(TStudent::getUserId, currentUser.getId())
						.one();
				if (student != null) {
					updateWrapper.eq("receive_operator", student.getId());
				} else {
					return Result.error("未查询到当前学生信息，无法修改！");
				}
			}

			// 5. 学生端：校验学年学期，仅允许操作当前学年当前学期的数据
			if (STUDENT_ROLE_CODE.equals(userRoleType)) {
				Calendar cal = Calendar.getInstance();
				int year = cal.get(Calendar.YEAR);
				int month = cal.get(Calendar.MONTH) + 1;
				String currentSchoolYear;
				String currentSemester;
				if (month >= 6 && month <= 11) {
					currentSchoolYear = year + "-" + (year + 1);
					currentSemester = "1";
				} else if (month == 12) {
					currentSchoolYear = year + "-" + (year + 1);
					currentSemester = "2";
				} else {
					currentSchoolYear = (year - 1) + "-" + year;
					currentSemester = "2";
				}
				// 查询领取记录关联的征订信息，获取学年学期
				QueryWrapper<TReceive> receiveQueryForCheck = new QueryWrapper<>();
				receiveQueryForCheck.in("id", ids);
				List<TReceive> receiveCheckList = tReceiveService.list(receiveQueryForCheck);
				List<String> subscriptionIds = receiveCheckList.stream()
						.map(TReceive::getSubscriptionId)
						.filter(id -> oConvertUtils.isNotEmpty(id))
						.collect(Collectors.toList());
				if (!subscriptionIds.isEmpty()) {
					QueryWrapper<TSubscription> subCheckWrapper = new QueryWrapper<>();
					subCheckWrapper.in("id", subscriptionIds);
					List<TSubscription> subCheckList = tSubscriptionService.list(subCheckWrapper);
					for (TSubscription sub : subCheckList) {
						boolean yearMatch = currentSchoolYear.equals(sub.getSubscriptionYear());
						boolean semesterMatch = currentSemester.equals(sub.getSubscriptionSemester());
						if (!yearMatch || !semesterMatch) {
							log.warn("学生{}尝试操作非当前学年学期数据，领取记录关联征订ID={}，学年={}，学期={}，期望学年={}，期望学期={}",
									receiveOperator, sub.getId(), sub.getSubscriptionYear(), sub.getSubscriptionSemester(),
									currentSchoolYear, currentSemester);
							return Result.error("仅允许操作当前学年（" + currentSchoolYear + "）第" + currentSemester + "学期的数据，无法操作其他学年学期的领取记录！");
						}
					}
				}
			}

			// 6. 构造更新对象
			TReceive updateReceive = new TReceive();
			updateReceive.setReceiveStatus(receiveStatus);
			if ("1".equals(receiveStatus)) {
				updateReceive.setReceiveTime(new Date());
			}

			// 6. 执行更新
			boolean receiveUpdateSuccess = tReceiveService.update(updateReceive, updateWrapper);
			if (!receiveUpdateSuccess) {
				return Result.error("领取表状态修改失败：无匹配的领取记录！");
			}

			// 7. 同步更新个人账单（同步保护，防止并发重复创建账单）
			if (receiveUpdateSuccess) {
				String lockKey = oConvertUtils.isNotEmpty(receiveOperator) ? receiveOperator : loginUser.getId();
				Object lock = billSyncLocks.computeIfAbsent(lockKey, k -> new Object());
				synchronized (lock) {
				String billReceiveStatus = receiveStatus;

				QueryWrapper<TReceive> receiveQuery = new QueryWrapper<>();
				receiveQuery.in("id", ids);
				List<TReceive> receiveList = tReceiveService.list(receiveQuery);
				if (receiveList.isEmpty()) {
					log.warn("【同步账单失败】未查询到领取记录（ids={}）", ids);
					return Result.OK("领取表状态修改成功，但未同步到账单（无匹配领取记录）！");
				}

				int billUpdateCount = 0;
				int billCreateCount = 0;
				int billDeleteCount = 0;
				for (TReceive receive : receiveList) {
					String subscriptionId = receive.getSubscriptionId();
					if (oConvertUtils.isEmpty(subscriptionId)) {
						log.warn("【同步账单失败】领取记录ID={} 的subscriptionId为空", receive.getId());
						continue;
					}

					TSubscription subscription = tSubscriptionService.getById(subscriptionId);
					if (subscription == null) {
						log.warn("【同步账单失败】征订ID={} 不存在", subscriptionId);
						continue;
					}

					String studentNo = subscription.getStudentId();
					TStudent student = tStudentService.getById(studentNo);
					if (student != null) {
						studentNo = student.getStudentId();
					}

					TTextbook textbook = tTextbookService.getById(subscription.getTextbookId());
					String textbookName = textbook != null ? textbook.getTextbookName() : "未知教材";

					QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
					billWrapper.eq("student_id", studentNo)
							.eq("subscription_year", subscription.getSubscriptionYear())
							.eq("subscription_semester", subscription.getSubscriptionSemester())
							.eq("textbook_name", textbookName);

					StudentBill existingBill = studentBillService.getOne(billWrapper);

					if ("0".equals(receiveStatus) && existingBill != null) {
						boolean deleteSuccess = studentBillService.removeById(existingBill.getId());
				// Update summary after bill deletion
				studentAllBillSummaryController.incrementSummary(existingBill, true);
						if (deleteSuccess) {
							billDeleteCount++;
							log.info("【删除账单成功】领取记录ID={} → 账单（学号={}，教材={}）已删除",
									receive.getId(), studentNo, textbookName);
						}
					} else if (existingBill != null) {
						StudentBill billUpdate = new StudentBill();
						billUpdate.setId(existingBill.getId());
						billUpdate.setReceiveStatus(billReceiveStatus);
						billUpdate.setUpdateTime(new Date());
						boolean singleBillSuccess = studentBillService.updateById(billUpdate);
						if (singleBillSuccess) {
							billUpdateCount++;
							log.info("【同步账单成功】领取记录ID={} → 账单（学号={}，教材={}）状态改为{}",
									receive.getId(), studentNo, textbookName, billReceiveStatus);
						}
					} else if ("1".equals(receiveStatus) && textbook != null) {
						// 从学生当前信息获取专业和班级
					TStudent billStudent = tStudentService.lambdaQuery()
							.eq(TStudent::getStudentId, studentNo).one();
					TMajor major = billStudent != null
							? tMajorService.getById(billStudent.getMajorId()) : null;
					String className = "";
					if (billStudent != null && oConvertUtils.isNotEmpty(billStudent.getClassId())) {
						TClass tClass = tClassService.getById(billStudent.getClassId());
						if (tClass != null) className = tClass.getClassName();
					}
						BigDecimal price = textbook.getPrice() != null ? textbook.getPrice() : BigDecimal.ZERO;
						BigDecimal discount = textbook.getDiscount() != null ? textbook.getDiscount()
								: new BigDecimal("1");
						BigDecimal discountPrice = price.multiply(discount).setScale(2, java.math.RoundingMode.HALF_UP);

						StudentBill newBill = new StudentBill();
						newBill.setStudentId(studentNo);
						newBill.setMajorName(major != null ? major.getMajorName() : "");
						newBill.setSubscriptionYear(subscription.getSubscriptionYear());
						newBill.setSubscriptionSemester(subscription.getSubscriptionSemester());
						newBill.setTextbookName(textbookName);
					newBill.setIsbn(textbook.getIsbn() != null ? textbook.getIsbn() : "");
			newBill.setClassName(className);
			String collegeName = "";
				if (major != null) {
					TCollege college = tCollegeService.getById(major.getCollegeId());
					if (college != null) collegeName = college.getCollegeName();
				}
				newBill.setCollegeName(collegeName);
						newBill.setPrice(price);
						newBill.setDiscountPrice(discountPrice);
						newBill.setSubscribeStatus(subscription.getSubscribeStatus());
						newBill.setReceiveStatus(billReceiveStatus);
						newBill.setRemark("");
						newBill.setCreateTime(new Date());
						newBill.setUpdateTime(new Date());

						boolean createSuccess = studentBillService.save(newBill);
						if (createSuccess) {
							billCreateCount++;
							log.info("【创建账单成功】领取记录ID={} → 账单（学号={}，教材={}）创建成功",
									receive.getId(), studentNo, textbookName);
						}
					}
				}
				log.info("同步个人账单结果：更新{}条，创建{}条，删除{}条，领取状态改为{}", billUpdateCount, billCreateCount, billDeleteCount, billReceiveStatus);
				} // synchronized
			}

			return Result.OK("领取表状态修改成功（已同步个人账单）！");
		} catch (Exception e) {
			log.error("批量修改领取状态失败", e);
			return Result.error("修改失败：" + e.getMessage());
		}
	}

	private void deleteStudentBillForReceive(TReceive receive) {
		try {
			String subscriptionId = receive.getSubscriptionId();
			if (oConvertUtils.isEmpty(subscriptionId)) {
				log.warn("【删除账单失败】领取记录ID={} 的subscriptionId为空", receive.getId());
				return;
			}

			TSubscription subscription = tSubscriptionService.getById(subscriptionId);
			if (subscription == null) {
				log.warn("【删除账单失败】征订ID={} 不存在", subscriptionId);
				return;
			}

			String studentNo = subscription.getStudentId();
			TStudent student = tStudentService.getById(studentNo);
			if (student != null) {
				studentNo = student.getStudentId();
			}

			TTextbook textbook = tTextbookService.getById(subscription.getTextbookId());
			String textbookName = textbook != null ? textbook.getTextbookName() : "未知教材";

			QueryWrapper<StudentBill> billWrapper = new QueryWrapper<>();
			billWrapper.eq("student_id", studentNo)
					.eq("subscription_year", subscription.getSubscriptionYear())
					.eq("subscription_semester", subscription.getSubscriptionSemester())
					.eq("textbook_name", textbookName);

			StudentBill existingBill = studentBillService.getOne(billWrapper);
			if (existingBill != null) {
				boolean deleteSuccess = studentBillService.removeById(existingBill.getId());
				if (deleteSuccess) {
					log.info("【删除账单成功】领取记录ID={} → 账单（学号={}，教材={}）已删除",
							receive.getId(), studentNo, textbookName);
				}
			}
		} catch (Exception e) {
			log.error("【删除账单异常】领取记录ID={}", receive.getId(), e);
		}
	}

	private String getUserRoleType(String userId) {
		// 1. 查询用户关联的角色
		QueryWrapper<SysUserRole> userRoleWrapper = new QueryWrapper<>();
		userRoleWrapper.eq("user_id", userId);
		List<SysUserRole> userRoleList = sysUserRoleService.list(userRoleWrapper);
		if (userRoleList.isEmpty()) {
			return "";
		}

		// 2. 提取角色编码
		List<String> roleIds = userRoleList.stream()
				.map(SysUserRole::getRoleId)
				.collect(Collectors.toList());
		List<SysRole> roleList = sysRoleService.listByIds(roleIds);

		// 3. 判断角色优先级：管理员 > 辅导员 > 学生
		for (SysRole role : roleList) {
			if (ADMIN_ROLE_CODE.equals(role.getRoleCode())) {
				return ADMIN_ROLE_CODE;
			}
			if (COUNSELOR_ROLE_CODE.equals(role.getRoleCode())) {
				return COUNSELOR_ROLE_CODE;
			}
			if (STUDENT_ROLE_CODE.equals(role.getRoleCode())) {
				return STUDENT_ROLE_CODE;
			}
		}
		return "";
	}

	/** 排序字段白名单：前端 column -> 数据库列（防注入） */
	private static final Map<String, String> SORT_COLUMN_MAP = Map.ofEntries(
			Map.entry("studentNo", "st.student_id"),
			Map.entry("studentName", "st.student_name"),
			Map.entry("collegeName", "c.college_name"),
			Map.entry("majorName", "m.major_name"),
			Map.entry("className", "cl.class_name"),
			Map.entry("textbookName", "tb.textbook_name"),
			Map.entry("isbn", "tb.isbn"),
			Map.entry("subscriptionYear", "sub.subscription_year"),
			Map.entry("subscriptionSemester", "sub.subscription_semester"),
			Map.entry("receiveStatus", "r.receive_status"),
			Map.entry("receiveTime", "r.receive_time"),
			Map.entry("createTime", "r.create_time"));

	/**
	 * 状态值归一化：把「字典码 or 中文」统一成候选值集合，兼容存量双格式。
	 * 例：已领取 -> ["1","已领取"]；未领取 -> ["0","未领取"]。
	 */
	private List<String> normalizeStatus(String val, String yesText, String noText) {
		if (oConvertUtils.isEmpty(val)) {
			return null;
		}
		String v = val.trim();
		if ("1".equals(v) || yesText.equals(v)) {
			return Arrays.asList("1", yesText);
		}
		if ("0".equals(v) || noText.equals(v)) {
			return Arrays.asList("0", noText);
		}
		return Collections.singletonList(v);
	}

	/** 组装查询条件（分页接口、ID 接口、导出共用） */
	private TReceiveQuery buildQuery(HttpServletRequest req) {
		TReceiveQuery q = new TReceiveQuery();
		q.setStudentNo(req.getParameter("studentNo"));
		q.setStudentName(req.getParameter("studentName"));
		q.setCollegeName(req.getParameter("collegeName"));
		q.setMajorName(req.getParameter("majorName"));
		q.setClassName(req.getParameter("className"));
		q.setIsbn(req.getParameter("isbn"));
		q.setTextbookName(req.getParameter("textbookName"));
		q.setYear(req.getParameter("subscriptionYear"));
		q.setSemester(req.getParameter("subscriptionSemester"));
		q.setReceiveStatusList(normalizeStatus(req.getParameter("receiveStatus"), "已领取", "未领取"));
		String column = req.getParameter("column");
		q.setSortColumn(SORT_COLUMN_MAP.getOrDefault(column, "r.receive_time"));
		q.setSortOrder("asc".equalsIgnoreCase(req.getParameter("order")) ? "ASC" : "DESC");
		return q;
	}

	/** 解析角色（兼容多角色逗号分隔；管理员用户名兜底）。返回 [isAdmin, isCounselor] */
	private boolean[] resolveRoles(LoginUser loginUser) {
		boolean isAdmin = false;
		boolean isCounselor = false;
		String roleCodeStr = loginUser.getRoleCode();
		if (roleCodeStr != null && !roleCodeStr.isEmpty()) {
			for (String code : roleCodeStr.split(",")) {
				String c = code.trim();
				if ("admin".equals(c)) {
					isAdmin = true;
					break;
				}
				if ("counselor".equals(c)) {
					isCounselor = true;
				}
			}
		}
		if (!isAdmin && "admin".equals(loginUser.getUsername())) {
			isAdmin = true;
		}
		return new boolean[] { isAdmin, isCounselor };
	}

	/**
	 * 角色数据范围限定（全部作用于基表 r.receive_operator，不引入 JOIN）。
	 *
	 * @return true 表示该角色可见数据为空集，调用方应直接返回空结果
	 */
	private boolean applyRoleFilter(LoginUser loginUser, TReceiveQuery q, boolean isAdmin, boolean isCounselor) {
		if (isAdmin) {
			return false;
		}
		if (isCounselor) {
			TCounselor counselor = tCounselorService
					.getOne(new QueryWrapper<TCounselor>().eq("user_id", loginUser.getId()));
			if (counselor == null) {
				return true;
			}
			List<String> classIds = tClassService
					.list(new QueryWrapper<TClass>().eq("counselor_id", counselor.getId()))
					.stream().map(TClass::getId).collect(Collectors.toList());
			if (classIds.isEmpty()) {
				return true;
			}
			List<String> studentIds = tStudentService
					.list(new QueryWrapper<TStudent>().in("class_id", classIds))
					.stream().map(TStudent::getId).collect(Collectors.toList());
			if (studentIds.isEmpty()) {
				return true;
			}
			q.setStudentIdIn(studentIds);
			return false;
		}
		// 学生：仅看本人
		TStudent student = tStudentService
				.getOne(new QueryWrapper<TStudent>().eq("student_id", loginUser.getUsername()));
		if (student == null) {
			return true;
		}
		q.setStudentIdEquals(student.getId());
		return false;
	}

	/** 构建分页结果（与改造前 getMyReceive 的返回结构保持一致） */
	private Result<Map<String, Object>> mapResult(List<TReceiveRowVO> records, long total, int pageNo, int pageSize) {
		Map<String, Object> result = new HashMap<>();
		result.put("records", records);
		result.put("total", total);
		result.put("pageNo", pageNo);
		result.put("pageSize", pageSize);
		return Result.OK(result);
	}

	/** 状态与学期的展示归一化（保持改造前的展示口径） */
	private void normalizeForDisplay(List<TReceiveRowVO> records) {
		for (TReceiveRowVO r : records) {
			String s = r.getReceiveStatus();
			r.setReceiveStatus(("1".equals(s) || "已领取".equals(s)) ? "已领取" : "未领取");
			String sem = r.getSubscriptionSemester();
			if (sem != null) {
				String t = sem.trim();
				if ("1".equals(t) || "一".equals(t) || "第一学期".equals(t)) {
					r.setSubscriptionSemester("第一学期");
				} else if ("2".equals(t) || "二".equals(t) || "第二学期".equals(t)) {
					r.setSubscriptionSemester("第二学期");
				}
			}
		}
	}

	@AutoLog(value = "领取表-获取我的领取记录")
	@Operation(summary = "获取当前登录用户的领取记录", description = "管理员查所有、辅导员查管理班级、学生查自己；服务端分页/筛选/排序")
	@GetMapping(value = "/getMyReceive")
	public Result<Map<String, Object>> getMyReceive(
			@RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
			@RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
			HttpServletRequest request) {
		try {
			// 1. 获取当前登录用户
			Subject subject = SecurityUtils.getSubject();
			if (subject == null || !subject.isAuthenticated()) {
				log.warn("用户未登录，无法获取领取记录");
				return Result.error("用户未登录，无法获取领取记录");
			}
			LoginUser loginUser = (LoginUser) subject.getPrincipal();
			if (loginUser == null) {
				log.warn("未获取到当前登录用户信息");
				return Result.error("未获取到当前登录用户信息");
			}

			boolean[] roles = resolveRoles(loginUser);
			boolean isAdmin = roles[0];
			boolean isCounselor = roles[1];

			// 2. 组装筛选条件 + 角色数据范围（筛选全部下推 SQL，不再拉全量后内存过滤）
			TReceiveQuery q = buildQuery(request);
			if (applyRoleFilter(loginUser, q, isAdmin, isCounselor)) {
				return mapResult(Collections.<TReceiveRowVO>emptyList(), 0L, pageNo, pageSize);
			}

			// 3. 分页查询
			Page<TReceiveRowVO> page = new Page<>(pageNo, pageSize);
			IPage<TReceiveRowVO> pageList = tReceiveService.pageReceive(page, q);
			normalizeForDisplay(pageList.getRecords());

			log.info("【领取表查询】用户：{}，角色：{}，总数：{}，当前页：{}", loginUser.getUsername(),
					isAdmin ? "管理员" : (isCounselor ? "辅导员" : "学生"), pageList.getTotal(), pageNo);
			return mapResult(pageList.getRecords(), pageList.getTotal(), pageNo, pageSize);
		} catch (Exception e) {
			log.error("获取领取记录失败", e);
			return Result.error("获取失败：" + e.getMessage());
		}
	}

	/**
	 * 当前筛选条件下的全部领取记录 ID（跨页全选，轻量）
	 */
	@Operation(summary = "领取表-当前条件全部ID（跨页全选）")
	@GetMapping(value = "/listIds")
	public Result<List<String>> queryListIds(HttpServletRequest request) {
		LoginUser loginUser = (LoginUser) SecurityUtils.getSubject().getPrincipal();
		if (loginUser == null) {
			return Result.error("用户未登录，请先登录！");
		}
		try {
			boolean[] roles = resolveRoles(loginUser);
			TReceiveQuery q = buildQuery(request);
			if (applyRoleFilter(loginUser, q, roles[0], roles[1])) {
				return Result.OK(Collections.<String>emptyList());
			}
			return Result.OK(tReceiveService.listReceiveIds(q));
		} catch (Exception e) {
			log.error("获取领取记录ID列表失败", e);
			return Result.error("获取失败：" + e.getMessage());
		}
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

}
