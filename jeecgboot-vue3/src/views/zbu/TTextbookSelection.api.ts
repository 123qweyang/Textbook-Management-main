import {defHttp} from '/@/utils/http/axios';
import { useMessage } from "/@/hooks/web/useMessage";

const { createConfirm } = useMessage();

enum Api {
  list = '/zbu/tTextbookSelection/list',
  save='/zbu/tTextbookSelection/add',
  edit='/zbu/tTextbookSelection/edit',
  deleteOne = '/zbu/tTextbookSelection/delete',
  deleteBatch = '/zbu/tTextbookSelection/deleteBatch',
  importExcel = '/zbu/tTextbookSelection/importExcel',
  exportXls = '/zbu/tTextbookSelection/exportXls',
  regenerateSubscription = '/zbu/tTextbookSelection/regenerateSubscription',
}
/**
 * 导出api
 * @param params
 */
export const getExportUrl = Api.exportXls;
/**
 * 导入api
 */
export const getImportUrl = Api.importExcel;
/**
 * 列表接口
 * @param params
 */
export const list = (params) =>
  defHttp.get({url: Api.list, params});

/**
 * 删除单个
 */
export const deleteOne = (params,handleSuccess) => {
  return defHttp.delete({url: Api.deleteOne, params}, {joinParamsToUrl: true}).then(() => {
    handleSuccess();
  });
}
/**
 * 批量删除
 * @param params
 */
export const batchDelete = (params, handleSuccess) => {
  createConfirm({
    iconType: 'warning',
    title: '确认删除',
    content: '是否删除选中数据',
    okText: '确认',
    cancelText: '取消',
    onOk: () => {
      return defHttp.post({url: Api.deleteBatch, data: params}).then(() => {
        handleSuccess();
      });
    }
  });
}
/**
 * 保存或者更新
 * @param params
 */
export const saveOrUpdate = (params, isUpdate) => {
  let url = isUpdate ? Api.edit : Api.save;
  return defHttp.post({url: url, params});
}

/**
 * 补生成征订记录（幂等：已存在的征订不会重复生成，只补建缺失的学生）
 * @param params { ids: '选用记录ID，多个用逗号分隔' }
 */
export const regenerateSubscription = (params) => {
  return defHttp.post({url: Api.regenerateSubscription, params}, {joinParamsToUrl: true});
}
