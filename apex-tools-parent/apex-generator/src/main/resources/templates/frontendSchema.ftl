/**
 * ${tableComment}页面 schema（由 apex-generator 生成）
 * ------------------------------------------------------------------
 * 标准列表页的声明式描述：列 / 搜索 / 表单 / 行操作 / API 适配。
 * 页面 index.vue 只保留 <ProPage :schema="renderSchema" />，不写模板样板。
 *
 * 分页口径：渲染器内部固定产出 pageNum / pageSize，后端 /page 端点同口径，
 * 无需 mapPageParams 换算。
 */
import type { PageSchema, RenderableSchema } from '@/components/pro/schema'
import {
  create${entityName},
  delete${entityName},
  list${entityName},
  update${entityName},
  type ${entityName}Item,
  type ${entityName}Payload,
} from '@/api/${module}/${entityVar}'

/** 表单载荷与 API Payload 对齐 */
export type ${entityName}Form = ${entityName}Payload

/** 页面 schema */
export const schema: PageSchema<${entityName}Item, ${entityName}Form> = {
  key: '${module}-${entityVar}',
  title: '${tableComment}',
  paginated: true,
  columns: [
    { prop: 'id', label: 'ID', width: 90 },
<#list fields as field>
    {
      prop: '${field.name}',
      label: '${field.comment}',
<#if field.tsType == 'number'>
      width: 120,
<#elseif field.dateType>
      width: 170,
      format: 'datetime',
<#else>
      minWidth: 140,
      showOverflowTooltip: true,
</#if>
    },
</#list>
  ],
  /** 搜索项：按需在字段上补充 search（例如首个字符串字段），默认不渲染搜索区 */
  search: [],
  form: [
<#list formFields as field>
    {
      prop: '${field.name}',
      label: '${field.comment}',
<#if field.tsType == 'number'>
      control: 'number',
<#elseif field.tsType == 'boolean'>
      control: 'switch',
<#elseif field.dateType>
      control: 'datetime',
<#else>
      control: 'input',
      placeholder: '请输入${field.comment}',
</#if>
<#if field.required>
      rules: [{ required: true, message: '请输入${field.comment}', trigger: 'blur' }],
</#if>
    },
</#list>
  ],
  rowActions: [
    { key: 'edit', label: '编辑', type: 'primary', permission: '${module}:${entityVar}:edit' },
    { key: 'delete', label: '删除', type: 'danger', permission: '${module}:${entityVar}:remove' },
  ],
  toolbar: [
    { key: 'create', label: '新增', type: 'success', permission: '${module}:${entityVar}:add', icon: 'Plus' },
    { key: 'refresh', label: '刷新', type: 'primary', icon: 'Refresh' },
  ],
  api: {
    page: async (params) => {
      const data = await list${entityName}({
        pageNum: Number(params.pageNum),
        pageSize: Number(params.pageSize),
      })
      return { list: data.list ?? [], total: data.total ?? 0 }
    },
    create: (payload) => create${entityName}(payload),
    update: (id, payload) => update${entityName}(Number(id), payload),
    remove: (id) => delete${entityName}(Number(id)),
  },
  messages: {
    create: '创建成功',
    update: '更新成功',
    remove: '删除成功',
  },
  errorMessages: {
    load: '加载${tableComment}失败',
    create: '创建${tableComment}失败',
    update: '更新${tableComment}失败',
    remove: '删除${tableComment}失败',
  },
}

/** 传给 ProPage 的渲染契约（页面内保留强类型 schema） */
export const renderSchema = schema as unknown as RenderableSchema
