# user（系统管理后台）

基于 Spring Boot 3.3.5 + MyBatis-Plus 3.5.7 的系统管理后台，对接 MySQL `bankand` 库的多租户账号权限表。覆盖全部 14 张表的增删改查与授权关系。

## 技术栈

- Spring Boot 3.3.5 + Java 17
- MyBatis-Plus 3.5.7（显式引入 mybatis-spring 3.0.3 以兼容 Spring 6）
- springdoc OpenAPI（Swagger UI）
- MySQL 8.0

## 配置

`src/main/resources/application.yml`。敏感凭据全部通过环境变量注入，**仓库中不含明文密码**：

| 环境变量 | 说明 | 默认值 |
|---|---|---|
| `DB_URL` | MySQL JDBC 地址 | `jdbc:mysql://47.92.80.247:3306/bankand...` |
| `DB_USER` | 数据库账号 | `zbroot` |
| `DB_PASSWORD` | 数据库密码 | **必填，无默认值** |
| `SERVER_PORT` | 服务端口 | `8081` |

启动示例：

```bash
DB_PASSWORD=你的密码 mvn spring-boot:run
```

Swagger：`http://localhost:8081/swagger-ui/index.html`

## API 清单（对照 14 张表）

### 主表（标准 CRUD：分页列表 / 单查 / 新增 / 修改 / 删除）

| 表 | 接口前缀 | 说明 |
|---|---|---|
| `sys_tenant` | `/api/tenant` | 租户管理 |
| `sys_user` | `/api/user` | 用户信息 |
| `sys_account` | `/api/account` | 账号（含 create / reset-password / status） |
| `sys_post` | `/api/post` | 岗位 |
| `sys_menu` | `/api/menu` | 菜单（含 available / grant） |
| `sys_permission` | `/api/permission` | 权限 |
| `sys_role` | `/api/role` | 角色（含 assign-menus / assign-permissions / assign-user / grants） |

通用 CRUD：`GET /list?page=1&size=10`、`GET /{id}`、`POST`、`PUT`、`DELETE /{id}`。

### 字典表

| 表 | 接口 | 说明 |
|---|---|---|
| `sys_dict_type` | `/api/dict/types`、`/type/{id}`、`POST /type`、`DELETE /type/{id}` | 类型（删除级联明细） |
| `sys_dict_item` | `/api/dict/items`、`/item/{id}`、`POST /item`、`DELETE /item/{id}` | 明细 |
| — | `/api/dict/all?tenantId=T-001` | 按租户一次取全部分组字典 |

### 关联表（通用：list / exists / add / batch-add / delete + 按维度查询 + 覆盖式 assign）

| 表 | 接口前缀 | 维度查询 | 覆盖式分配 |
|---|---|---|---|
| `sys_user_post` | `/api/user-post` | `GET /posts-of-user?userId=` | `POST /assign?userId=` + body `List<Long>` |
| `sys_user_role` | `/api/user-role` | `GET /roles-of-user?userId=` | `POST /assign?userId=` |
| `sys_role_menu` | `/api/role-menu` | `GET /menus-of-role?roleId=` | `POST /assign?roleId=` |
| `sys_role_permission` | `/api/role-permission` | `GET /permissions-of-role?roleId=` | `POST /assign?roleId=` |
| `sys_tenant_menu` | `/api/tenant-menu` | `GET /menus-of-tenant?tenantId=` | `POST /assign?tenantId=` |

关联表通用接口示例：

```bash
GET    /api/user-post/list?user_id=1
GET    /api/user-post/exists?user_id=1&post_id=2
POST   /api/user-post/add                 # body {"userId":1,"postId":2}
POST   /api/user-post/batch-add           # body [{"userId":1,"postId":2},...]
DELETE /api/user-post/delete?user_id=1&post_id=2   # 必须带条件
```

### 认证

| 接口 | 说明 |
|---|---|
| `POST /api/auth/login` | 登录，返回 tenant/角色/菜单/权限 |
| `GET /api/auth/tenants` | 启用租户列表 |
| `POST /api/auth/password` | 修改密码 |

密码算法：`sha256(tenant:username:password)`。

## 接口示例

```bash
# 登录（初始账号 T-001/admin/123456）
curl -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"tenant":"T-001","username":"admin","password":"123456"}'

# 给用户分配岗位
curl -X POST 'http://localhost:8081/api/user-post/assign?userId=1' \
  -H 'Content-Type: application/json' -d '[1,2,3]'
```
