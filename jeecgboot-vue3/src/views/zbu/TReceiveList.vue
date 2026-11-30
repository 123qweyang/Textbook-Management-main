﻿<template>
  <div>
    <BasicTable
      @register="registerTable"
      :rowSelection="rowSelection"
      :form-config="tableFormConfig"
    >
      <template #tableTitle>
        <!-- 所有角色都显示批量修改按钮（区分文字） -->
        <div class="batch-btn-container">
          <a-button
            type="primary"
            size="small"
            :loading="receiving"
            :disabled="receiving"
            @click="handleBatchUpdateReceiveStatus"
            v-if="!isAdmin && !isCounselor"
          >
            同意领取
          </a-button>
          <a-button
            type="primary"
            size="small"
            :loading="receiving"
            :disabled="receiving"
            @click="handleBatchUpdateReceiveStatus"
            v-if="(isAdmin || isCounselor) && selectedRowKeys.length > 0"
          >
            批量标记为已领取
          </a-button>
          <a-button
            type="primary"
            size="small"
            :loading="receiving"
            :disabled="receiving"
            @click="handleBatchUpdateReceiveStatusUn"
            v-if="(isAdmin || isCounselor) && selectedRowKeys.length > 0"
            style="margin-left: 8px"
          >
            批量标记为未领取
          </a-button>
        </div>

        <!-- 管理员/辅导员端：保留原有新增/导出/导入/批量操作 -->
        <template v-if="isAdmin || isCounselor">
          <template v-if="isAdmin">
            <a-button type="primary" v-auth="'zbu:t_receive:add'" @click="handleAdd" preIcon="ant-design:plus-outlined"> 新增</a-button>
          </template>


          <a-button  type="primary" v-auth="'zbu:t_receive:exportXls'" preIcon="ant-design:export-outlined" @click="onExportXls"> 导出</a-button>
          <!--          <j-upload-button type="primary" v-auth="'zbu:t_receive:importExcel'" preIcon="ant-design:import-outlined" @click="onImportXls">导入</j-upload-button>-->
          <a-dropdown v-if="selectedRowKeys.length > 0">
            <template #overlay>
              <a-menu>
                <a-menu-item key="1" @click="batchHandleDelete">
                  <Icon icon="ant-design:delete-outlined"></Icon>
                  删除
                </a-menu-item>
              </a-menu>
            </template>
            <a-button v-auth="'zbu:t_receive:deleteBatch'">批量操作
              <Icon icon="mdi:chevron-down"></Icon>
            </a-button>
          </a-dropdown>
        </template>
        <!--        <super-query v-if="isAdmin || isCounselor" :config="superQueryConfig" @search="handleSuperQuery" />-->
      </template>

      <!-- 学生端不渲染操作列的模板 -->
      <template #action="{ record }" v-if="!isStudent">
        <TableAction :actions="getTableAction(record)" :dropDownActions="getDropDownAction(record)"/>
      </template>

      <template v-slot:bodyCell="{ column, record, index, text }">
        <template v-if="column.dataIndex === 'studentNo'">
          {{ record.studentNo || '未知学号' }}
        </template>
        <template v-if="column.dataIndex === 'studentName'">
          {{ record.studentName || '未知姓名' }}
        </template>
        <template v-if="column.dataIndex === 'textbookName'">
          {{ record.textbookName || '未知教材' }}
        </template>
        <template v-if="column.dataIndex === 'receiveStatus'">
          {{ record.receiveStatus }}
        </template>
      </template>
    </BasicTable>

    <TReceiveModal
      @register="registerModal"
      @success="handleSuccess"
    ></TReceiveModal>
  </div>
</template>

<script lang="ts" name="zbu-tReceive" setup>
import {ref, reactive, computed, unref, onMounted} from 'vue';
import {BasicTable, useTable, TableAction} from '/@/components/Table';
import {useModal} from '/@/components/Modal';
import { useListPage } from '/@/hooks/system/useListPage'
import { defHttp } from '/@/utils/http/axios';
import TReceiveModal from './components/TReceiveModal.vue'
import {columns, searchFormSchema, superQuerySchema} from './TReceive.data';
import {
  deleteOne, batchDelete, getImportUrl, getExportUrl, getMyReceive, listIds,
  getStudentById, getSubscriptionById, getTextbookById, getMajorById, getCollegeById, getStudentByNo,
  batchUpdateReceiveStatus
} from './TReceive.api';
import { useUserStore } from '/@/store/modules/user';
//  关键修改：只保留JeecgBoot封装的useMessage，放弃所有antd原生导入
import { useMessage } from '/@/hooks/web/useMessage';
import { getDateByPicker } from '/@/utils';

type Recordable = { [key: string]: any };
const fieldPickers = reactive({});
const queryParam = reactive<any>({});
//  恢复JeecgBoot封装的createMessage
const { createMessage } = useMessage();

const [registerModal, {openModal}] = useModal();
const currentStudentId = ref("");
const currentStudentInfo = ref<Recordable>({});
const receiving = ref(false);

// ========== 核心：角色判断逻辑（不变） ==========
const userStore = useUserStore();
const userRoleType = computed(() => {
  const userInfo = userStore.getUserInfo || {};
  const roleCode = (userInfo.roleCode || "").toLowerCase().trim();
  const username = (userInfo.username || "").toLowerCase().trim();

  if (['admin', 'sysadmin'].includes(username) || roleCode.includes('admin')) {
    return 'admin';
  }
  if (roleCode.includes('counselor') || roleCode.includes('daoyuan')) {
    return 'counselor';
  }
  return 'student';
});

const isAdmin = computed(() => unref(userRoleType) === 'admin');
const isCounselor = computed(() => unref(userRoleType) === 'counselor');
const isStudent = computed(() => unref(userRoleType) === 'student');

// ========== 表单配置（不变） ==========
// 学生端仅显示学年、学期、教材、状态四个搜索框
const studentSchemaFields = ['subscriptionYear', 'subscriptionSemester', 'textbookName', 'receiveStatus'];
const tableFormConfig = computed(() => ({
  schemas: unref(isStudent)
    ? searchFormSchema.filter(s => studentSchemaFields.includes(s.field))
    : searchFormSchema,
  show: true, // 所有角色均可使用搜索框
  showAdvancedButton: unref(isAdmin) || unref(isCounselor),
  showSearchButton: true,
  showResetButton: true,
  autoSubmitOnEnter: true,
  submitButtonProps: { label: '查询' },
  resetButtonProps: { label: '重置' }
}));

// ========== 安全获取学生信息（不变） ==========
const getStudentInfoSafely = async (studentNo: string) => {
  try {
    if (!studentNo) return null;
    const res = await getStudentByNo(studentNo);
    return res?.success ? res.result : null;
  } catch (e) {
    console.debug("【非关键错误】按学号查询学生失败：", e.message);
    return null;
  }
};

// ========== 服务端分页/筛选/排序：数据由后端按当前查询条件返回，前端不再全量拉取或内存过滤 ==========
const lastQueryParams = ref<any>({});

const fetchTableData = async (params = {}) => {
  try {
    // BasicTable 会并入 pageNo/pageSize，此处原样透传给后端；筛选/排序同样由后端完成
    const requestParams = { ...params };
    lastQueryParams.value = { ...requestParams };

    const res = await getMyReceive(requestParams);
    const rawRecords = Array.isArray(res) ? res : (res?.records || []);
    const total = Array.isArray(res) ? res.length : Number(res?.total || 0);

    const formattedRecords: Recordable[] = rawRecords.map(item => ({
      ...item,
      id: item.id,
      subscriptionId: item.subscriptionId || item.subscription_id,
      receiveOperator: item.receiveOperator || item.receive_operator,
      studentNo: item.studentNo || '未知学号',
      studentName: item.studentName || '未知姓名',
      textbookName: item.textbookName || '未知教材',
      isbn: item.isbn || '',
      collegeName: item.collegeName || '未知学院',
      majorName: item.majorName || '未知专业',
      className: item.className || '',
      // 后端已归一化为 已领取/未领取，直接使用，不再自行推导
      receiveStatus: item.receiveStatus,
      receiveStatus_dictText: item.receiveStatus,
      key: item.id
    }));

    // 学生端：按学号取本人信息（不再从列表首行推断，分页后首行可能是任意记录）
    if (unref(isStudent)) {
      const userInfo = userStore.getUserInfo || {};
      const studentNo = userInfo.username || '';
      if (studentNo) {
        currentStudentId.value = studentNo;
        const studentInfo = await getStudentInfoSafely(studentNo);
        if (studentInfo) {
          currentStudentInfo.value = studentInfo;
          currentStudentId.value = studentInfo.id || studentInfo.studentId || studentNo;
        }
      }
    }

    return { records: formattedRecords, total };
  } catch (e) {
    console.error('【获取领取数据异常】：', e);
    createMessage.error('获取领取记录失败：' + (e.message || '网络异常'));
    return { records: [], total: 0 };
  }
};
// ========== 注册表格（不变） ==========
const { prefixCls, tableContext, onExportXls, onImportXls } = useListPage({
  tableProps:{
    title: '领取表',
    api: fetchTableData,
    columns,
    canResize:true,
    rowKey: 'id',
    formConfig: {
      schemas: unref(isStudent) ? searchFormSchema.filter(s => studentSchemaFields.includes(s.field)) : searchFormSchema,
      autoSubmitOnEnter:true,
      showAdvancedButton: unref(isAdmin) || unref(isCounselor),
      fieldMapToNumber: [],
      fieldMapToTime: [],
    },
    useSearchForm: true, // 所有角色均可使用搜索框
    actionColumn: unref(isAdmin) || unref(isCounselor) ? {
      width: 120,
      fixed:'right'
    } : undefined,
    beforeFetch: (params) => {
      if (params && fieldPickers) {
        for (let key in fieldPickers) {
          if (params[key]) {
            params[key] = getDateByPicker(params[key], fieldPickers[key]);
          }
        }
      }
      const mergedParams = Object.assign({}, queryParam, params);
      // 清理 queryParam 中已被用户清空的字段，然后同步当前值
      Object.keys(queryParam).forEach(key => {
        if (!(key in mergedParams)) delete queryParam[key];
      });
      Object.keys(mergedParams).forEach(key => {
        queryParam[key] = mergedParams[key];
      });
      return mergedParams;
    },
  },
  exportConfig: {
    name:"领取表",
    url: getExportUrl,
    params: queryParam,
    show: unref(isAdmin) || unref(isCounselor)
  },
  importConfig: {
    url: getImportUrl,
    success: handleSuccess,
    show: false // 隐藏导入
  },
});

const [registerTable, {reload}, { rowSelection, selectedRowKeys }] = tableContext;

// 跨页全选：点击时按当前筛选条件请求一次轻量 ID 列表（不再依赖前端持有的全量数据）
rowSelection.onSelectAll = async (selected) => {
  if (!selected) {
    selectedRowKeys.value = [];
    return;
  }
  try {
    const ids = await listIds({ ...lastQueryParams.value, pageNo: 1, pageSize: 1 });
    selectedRowKeys.value = Array.isArray(ids) ? ids : [];
  } catch (e) {
    selectedRowKeys.value = [];
    createMessage.error('获取全部领取记录ID失败，请重试');
  }
};
const superQueryConfig = reactive(superQuerySchema);

// ========== 批量修改领取状态 ==========
// 状态过滤已下移到后端（只更新「当前状态与目标状态相反」的记录），
// 前端不再调用 fetchTableData() 重新拉取全量数据来做预筛。
const handleBatchUpdateReceiveStatus = async () => {
  if (receiving.value) return;
  if (selectedRowKeys.value.length === 0) {
    createMessage.info('请先选中要修改的记录！');
    return;
  }
  receiving.value = true;
  try {
    const receiveIds = [...selectedRowKeys.value];
    const res = await batchUpdateReceiveStatus({
      ids: receiveIds,
      receiveStatus: '1',
      receiveOperator: userStore.getUserInfo.id
    });
    createMessage.success(res?.msg || `成功修改${receiveIds.length}条记录的领取状态！`);
    reload();
  } catch (e: any) {
    console.error('【批量标记为已领取失败】：', e);
    const errorMsg = e.msg || e.message || '';
    if (errorMsg.includes('无权限')) {
      createMessage.error('你没有权限修改该记录！');
    } else {
      createMessage.error(errorMsg || '领取状态修改失败，请重试！');
    }
  } finally {
    receiving.value = false;
  }
};

const handleBatchUpdateReceiveStatusUn = async () => {
  if (receiving.value) return;
  if (selectedRowKeys.value.length === 0) {
    createMessage.info('请先选中要修改的记录！');
    return;
  }
  receiving.value = true;
  try {
    const receiveIds = [...selectedRowKeys.value];
    const res = await batchUpdateReceiveStatus({
      ids: receiveIds,
      receiveStatus: '0',
      receiveOperator: userStore.getUserInfo.id
    });
    createMessage.success(res?.msg || `成功修改${receiveIds.length}条记录的领取状态！`);
    reload();
  } catch (e: any) {
    console.error('【批量标记为未领取失败】：', e);
    const errorMsg = e.msg || e.message || '';
    if (errorMsg.includes('无权限')) {
      createMessage.error('你没有权限修改该记录！');
    } else {
      createMessage.error(errorMsg || '领取状态修改失败，请重试！');
    }
  } finally {
    receiving.value = false;
  }
};
// ========== 工具函数（不变） ==========
function handleSuperQuery(params) {
  Object.keys(params).map((k) => {
    queryParam[k] = params[k];
  });
  reload();
}

function handleAdd() {
  openModal(true, {isUpdate: false, showFooter: true,});
}

function handleEdit(record: Recordable) {
  openModal(true, {record, isUpdate: true, showFooter: true,});
}

function handleDetail(record: Recordable) {
  openModal(true, {record, isUpdate: true, showFooter: false,});
}

async function handleDelete(record) {
  await deleteOne({id: record.id}, handleSuccess);
}

async function batchHandleDelete() {
  await batchDelete({ids: selectedRowKeys.value}, handleSuccess);
}

function handleSuccess() {
  selectedRowKeys.value = [];
  reload();
}

function getTableAction(record) {
  if (unref(isAdmin) || unref(isCounselor)) {
    return [{label: '编辑',onClick: handleEdit.bind(null, record),auth: 'zbu:t_receive:edit'}];
  } else {
    return [];
  }
}

function getDropDownAction(record) {
  if (unref(isAdmin) || unref(isCounselor)) {
    return [
      {label: '详情',onClick: handleDetail.bind(null, record),},
      {label: '删除',popConfirm: {title: '是否确认删除',confirm: handleDelete.bind(null, record),placement: 'topLeft',},auth: 'zbu:t_receive:delete'}
    ];
  } else {
    return [];
  }
}

// ========== 初始化（不变） ==========
onMounted(async () => {
  let waitCount = 0;
  while (!userStore.getUserInfo?.roleCode && waitCount < 10) {
    await new Promise(resolve => setTimeout(resolve, 100));
    waitCount++;
  }


  reload();
});
</script>

<style lang="less" scoped>
:deep(.ant-picker),:deep(.ant-input-number),:deep(.ant-select-selector),:deep(.ant-input){width: 100%;}
:deep(.ant-table-actions .ant-btn-primary) {padding: 0 8px;margin-right: 4px;}
.batch-btn-container {display: flex;justify-content: flex-start;width: 100%;padding-left: 8px;margin-right: 12px;}
:deep(.ant-table-title) {display: flex;justify-content: flex-start;align-items: center;padding: 16px 24px !important;}
:deep(.ant-form-item-control-input-content) {display: flex;gap: 8px;}

:deep(.ant-select) {
  width: 130px !important; /* 固定下拉框宽度（可自行调整数值） */
  min-width: 130px !important;
  flex: none !important; /* 禁止弹性收缩 */
}
:deep(.ant-select-selector) {
  width: 100% !important;
  min-width: 130px !important;
  white-space: nowrap; /* 禁止文字换行 */
}

.hide-search-form :deep(.ant-table-form-container) {
  display: none !important;
}
</style>
