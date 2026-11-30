<template>
  <div>
    <!--引用表格-->
   <BasicTable @register="registerTable" :rowSelection="rowSelection">
     <!--插槽:table标题-->
      <template #tableTitle>
          <a-button type="primary" v-auth="'zbu:t_textbook_selection:add'" @click="handleAdd" preIcon="ant-design:plus-outlined"> 新增</a-button>
          <a-button  type="primary" v-auth="'zbu:t_textbook_selection:exportXls'" preIcon="ant-design:export-outlined" @click="onExportXls"> 导出</a-button>
          <j-upload-button type="primary" v-auth="'zbu:t_textbook_selection:importExcel'" preIcon="ant-design:import-outlined" @click="onImportXls">导入</j-upload-button>

          <a-dropdown v-if="selectedRowKeys.length > 0">
              <template #overlay>
                <a-menu>
                  <a-menu-item key="1" @click="batchHandleDelete">
                    <Icon icon="ant-design:delete-outlined"></Icon>
                    删除
                  </a-menu-item>
                </a-menu>
              </template>
              <a-button v-auth="'zbu:t_textbook_selection:deleteBatch'">批量操作
                <Icon icon="mdi:chevron-down"></Icon>
              </a-button>
        </a-dropdown>
        <!-- 高级查询 -->
<!--        <super-query :config="superQueryConfig" @search="handleSuperQuery" />-->
      </template>
       <!--操作栏-->
      <template #action="{ record }">
        <TableAction :actions="getTableAction(record)" :dropDownActions="getDropDownAction(record)"/>
      </template>
      <!--字段回显插槽-->
      <template v-slot:bodyCell="{ column, record, index, text }">
        <template v-if="column.dataIndex === 'semester'">
          {{ record.semester === '1' ? '第一学期' : record.semester === '2' ? '第二学期' : record.semester }}
        </template>
        <template v-if="column.dataIndex === 'selectionStatus'">
          {{ record.selectionStatus === '1' ? '生效' : record.selectionStatus === '0' ? '失效' : record.selectionStatus }}
        </template>
      </template>
    </BasicTable>
    <!-- 表单区域 -->
    <TTextbookSelectionModal @register="registerModal" @success="handleSuccess"></TTextbookSelectionModal>
  </div>
</template>

<script lang="ts" name="zbu-tTextbookSelection" setup>
  import {ref, reactive, computed, unref} from 'vue';
  import {BasicTable, useTable, TableAction} from '/@/components/Table';
  import {useModal} from '/@/components/Modal';
  import { useListPage } from '/@/hooks/system/useListPage'
  import TTextbookSelectionModal from './components/TTextbookSelectionModal.vue'
  import {columns, searchFormSchema, superQuerySchema} from './TTextbookSelection.data';
  import {list, deleteOne, batchDelete, getImportUrl,getExportUrl, regenerateSubscription} from './TTextbookSelection.api';
  import { downloadFile } from '/@/utils/common/renderUtils';
  import { useUserStore } from '/@/store/modules/user';
  import { useMessage } from '/@/hooks/web/useMessage';
  import { getDateByPicker } from '/@/utils';
  //日期个性化选择
  const fieldPickers = reactive({
  });
  const queryParam = reactive<any>({});
  const checkedKeys = ref<Array<string | number>>([]);
  const userStore = useUserStore();
  const { createMessage } = useMessage();

  // 计算当前学年，默认查询时使用
  const now = new Date();
  const currentYear = now.getFullYear();
  const currentMonth = now.getMonth() + 1;
  const defaultSchoolYear = (currentMonth < 6) ? `${currentYear - 1}-${currentYear}` : `${currentYear}-${currentYear + 1}`;
  const isFirstQuery = ref(true);

  //注册model
  const [registerModal, {openModal}] = useModal();
  //注册table数据
  const { prefixCls,tableContext,onExportXls,onImportXls } = useListPage({
      tableProps:{
           title: '教材选用表',
           api: list,
           columns,
           canResize:true,
           formConfig: {
              //labelWidth: 120,
              schemas: searchFormSchema,
              autoSubmitOnEnter:true,
              showAdvancedButton:true,
              fieldMapToNumber: [
              ],
              fieldMapToTime: [
              ],
            },
           actionColumn: {
               width: 120,
               fixed:'right'
            },
            beforeFetch: (params) => {
              if (params && fieldPickers) {
                for (let key in fieldPickers) {
                  if (params[key]) {
                    params[key] = getDateByPicker(params[key], fieldPickers[key]);
                  }
                }
              }
              const merged = Object.assign({}, queryParam, params);
              // 仅首次加载时默认查询当前学年，之后尊重用户输入
              if (!merged.schoolYear && isFirstQuery.value) {
                merged.schoolYear = defaultSchoolYear;
              }
              isFirstQuery.value = false;
              Object.keys(queryParam).forEach(key => {
                if (!(key in merged)) delete queryParam[key];
              });
              Object.keys(merged).forEach(key => {
                queryParam[key] = merged[key];
              });
              loadAllKeys(merged);
              return merged;
            },
      },
       exportConfig: {
            name:"教材选用表",
            url: getExportUrl,
            params: queryParam,
          },
          importConfig: {
            url: getImportUrl,
            success: handleSuccess
          },
  })

  // 预加载全量ID，用于跨页全选
  const allTableKeys = ref<string[]>([]);
  const loadAllKeys = async (searchParams?: any) => {
    try {
      const res = await list({ ...(searchParams || queryParam), pageSize: 99999, pageNo: 1 });
      allTableKeys.value = (res?.records || []).map((r: any) => r.id).filter(Boolean);
    } catch (e) { /* ignore */ }
  };

  const [registerTable, {reload},{ rowSelection, selectedRowKeys }] = tableContext

  // 全选时选择当前筛选条件下的所有数据（同步，使用预加载ID）
  rowSelection.onSelectAll = (selected) => {
    if (selected && allTableKeys.value.length > 0) {
      selectedRowKeys.value = [...allTableKeys.value];
    } else {
      selectedRowKeys.value = [];
    }
  };

  // 高级查询配置
  const superQueryConfig = reactive(superQuerySchema);

  /**
   * 高级查询事件
   */
  function handleSuperQuery(params) {
    Object.keys(params).map((k) => {
      queryParam[k] = params[k];
    });
    reload();
  }
   /**
    * 新增事件
    */
  function handleAdd() {
     openModal(true, {
       isUpdate: false,
       showFooter: true,
     });
  }
   /**
    * 编辑事件
    */
  function handleEdit(record: Recordable) {
     openModal(true, {
       record,
       isUpdate: true,
       showFooter: true,
     });
   }
   /**
    * 详情
   */
  function handleDetail(record: Recordable) {
     openModal(true, {
       record,
       isUpdate: true,
       showFooter: false,
     });
   }
   /**
    * 删除事件
    */
  async function handleDelete(record) {
     await deleteOne({id: record.id}, handleSuccess);
   }
   /**
    * 批量删除事件
    */
  async function batchHandleDelete() {
     await batchDelete({ids: selectedRowKeys.value}, handleSuccess);
   }
   /**
    * 成功回调
    */
  function handleSuccess() {
      (selectedRowKeys.value = []) && reload();
   }
   /**
     * 补生成征订：为这条选用下的班级学生补建缺失的征订（幂等，已存在的不重复生成）
     */
   async function handleRegenerateSubscription(record) {
     // 后端把详细说明放在 result 里（defHttp 默认只返回 result），这里兼容字符串/对象两种返回
     const res: any = await regenerateSubscription({ids: record.id});
     const msg = typeof res === 'string' ? res : (res?.message || '补生成征订完成');
     createMessage.success(msg, 8);
     reload();
   }
   /**
      * 操作栏
      */
  function getTableAction(record){
       return [
         {
           label: '编辑',
           onClick: handleEdit.bind(null, record),
           auth: 'zbu:t_textbook_selection:edit'
         }
       ]
   }
     /**
        * 下拉操作栏
        */
  function getDropDownAction(record){
       return [
         {
           label: '详情',
           onClick: handleDetail.bind(null, record),
         }, {
           label: '补生成征订',
           popConfirm: {
             title: '将为该选用记录下班级的学生补建缺失的征订（已存在的不会重复生成），是否继续？',
             confirm: handleRegenerateSubscription.bind(null, record),
             placement: 'topLeft',
           },
           auth: 'zbu:t_textbook_selection:edit'
         }, {
           label: '删除',
           popConfirm: {
             title: '是否确认删除',
             confirm: handleDelete.bind(null, record),
             placement: 'topLeft',
           },
           auth: 'zbu:t_textbook_selection:delete'
         }
       ]
   }




</script>

<style lang="less" scoped>
  :deep(.ant-picker),:deep(.ant-input-number){
    width: 100%;
  }
</style>
