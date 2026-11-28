# user（系统管理后台）

基于 Spring Boot 3.3.5 + MyBatis-Plus 3.5.7 的系统管理后台，对接 MySQL `bankand` 库的多租户账号权限表。

## 技术栈

- Spring Boot 3.3.5 + Java 17
- MyBatis-Plus 3.5.7（显式引入 mybatis-spring 3.0.3 以兼容 Spring 6）
- MySQL 8.0.46（47.92.80.247:3306/bankand）

## 数据源配置

`src/main/resources/application.yml`，默认连接服务器 MySQL，可用环境变量覆盖：

| 配置项 | 默认值 |
|---|---|
| 端口 | `8081`（环境变量 `SERVER_PORT`） |
| MySQL 地址 | `47.92.80.247:3306/bankand` |
| 账号 | `zbroot` / `tongKAN123!789` |

## 核心功能

- **登录认证**：`POST /api/auth/login`（tenant + username + password），返回角色、菜单、权限
- **租户管理**：`/api/tenant/**`
- **账号管理**：`/api/account/**`（新增、重置密码、启停）
- **角色管理**：`/api/role/**`（分配菜单、分配权限、给用户分配角色）
- **权限管理**：`/api/permission/**`
- **菜单管理**：`/api/menu/**`（租户菜单授权）
- **用户信息**：`/api/user/**`
- **岗位管理**：`/api/post/**`
- **数据字典**：`/api/dict/**`（类型、明细、按租户一次取全部）

密码算法与现有系统一致：`sha256(tenant:username:password)`。

## 运行

```bash
mvn spring-boot:run
```

## 主要接口示例

```bash
# 租户列表（登录页用）
curl http://localhost:8081/api/auth/tenants

# 登录（初始账号 T-001/admin/123456）
curl -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"tenant":"T-001","username":"admin","password":"123456"}'

# 角色列表
curl 'http://localhost:8081/api/role/list?tenantId=T-001'

# 给角色分配菜单
curl -X POST http://localhost:8081/api/role/assign-menus \
  -H 'Content-Type: application/json' \
  -d '{"roleId":1,"menuIds":[1,2,3]}'

# 查询某租户全部字典
curl 'http://localhost:8081/api/dict/all?tenantId=T-001'
```
