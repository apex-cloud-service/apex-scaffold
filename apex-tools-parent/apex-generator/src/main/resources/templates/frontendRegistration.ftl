================================================================
${tableComment}接入片段（VIEW_REGISTRY + 权限码 + 菜单）
================================================================
生成文件（apex-admin-web 工程）：
  src/api/${module}/${entityVar}.ts
  src/views/${module}/${entityVar}/schema.ts
  src/views/${module}/${entityVar}/index.vue

以下 3 项需人工登记（生成器不直接改既有文件）：

1. VIEW_REGISTRY（src/router/dynamic.ts）：
   '${module}/${entityVar}/index': () => import('@/views/${module}/${entityVar}/index.vue'),

2. 权限码（src/constants/permissions.ts）：
   ${module}: {
     ${entityVar}_list: '${module}:${entityVar}:list',
     ${entityVar}_query: '${module}:${entityVar}:query',
     ${entityVar}_add: '${module}:${entityVar}:add',
     ${entityVar}_edit: '${module}:${entityVar}:edit',
     ${entityVar}_remove: '${module}:${entityVar}:remove',
   },

3. 后端菜单（sys_menu）：
   - 目录（menuType=0）：path = /${module}
   - 菜单（menuType=1）：path = ${entityVar}，component = ${module}/${entityVar}/index
   - 按钮（menuType=2）：perms = ${module}:${entityVar}:list / query / add / edit / remove

后端路由前缀：/admin-api/v1/${module}/${entityVar}s
后端权限码（Handler @RequirePermission）：
  ${module}:${entityVar}:list / query / add / edit / remove
