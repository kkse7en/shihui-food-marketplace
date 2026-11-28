# 拾惠 · 余量食品优惠购与到店自提平台

商家发布当日可售余量，顾客按分类、价格和取货时段预订，到店付款领取。包含用户端、商家端和平台管理端。

## 技术与功能

- 前端：Vue 3、TypeScript、Vite；登录页使用 React，与主站共用一套 CSS 令牌，适配手机与电脑。
- 后端：Spring Boot、Spring Security、Spring JDBC。
- 数据库：MySQL 8，Flyway 管理表结构迁移。
- 用户端：注册登录、分类与价格筛选、搜索排序、独立收藏清单、购物袋、预订、取消、取货码和消息。
- 商家端：入驻申请、补充资料、余量发布与编辑、上下架、删除、接单、拒单、取货核销。
- 管理端：入驻审核、审核记录、分类增改删和订单概况。
- 跨端同步：业务消息持久化，SSE 通知刷新；断线重连及查询兜底。

订单、商品、账号、审核记录及消息保存在数据库中。商品支持六类食品插画，示例门店与商品用于本地演示。

## 本地启动

环境：Node.js 22.12+、JDK 17+、MySQL 8；Windows 启动脚本需要 PowerShell 7。

在仓库根目录执行：

```powershell
./backend/mvnw.cmd -f backend/pom.xml package
pwsh -File scripts/start-local.ps1
npm ci
npm run dev
```

打开终端显示的 HTTP 地址。脚本创建独立的本地 MySQL 实例（3307）并启动后端（8080），不改动已有的系统 MySQL 服务。连接自有数据库、配置变量及其他启动方式见 [后端与数据库](docs/后端与数据库.md)。

网站从登录页进入，顾客与商家可分别注册；管理员仅使用预设账号，不能公开注册。不同角色请使用不同浏览器或独立浏览器会话登录。

本地空库启用示例数据时，演示账号为顾客 `customer`、商家 `merchant` 和管理员 `admin`，密码由 `DEMO_PASSWORD` 配置。本地脚本为新实例随机生成演示密码，保存在被 Git 忽略的 `.local/db-env.ps1`，不会覆盖已有账号。新建非演示数据库可通过 `APP_ADMIN_USERNAME`、`APP_ADMIN_PASSWORD`、`APP_ADMIN_NAME` 初始化管理员；已有管理员不会被这些变量重置。

示例余量绑定初始化日期，过期后不再可订。需要演示时，商家可发布新的余量并设置有效取货日期与时段。

## 验证

```powershell
npm run build
./backend/mvnw.cmd -f backend/pom.xml test
```

后端集成测试覆盖角色登录与注册限制、权限、CRUD、审核、库存并发、重复下单、事务回滚、历史快照、核销和逾期。MySQL 测试与三端操作步骤见项目文档。GitHub Actions 执行前端构建与后端测试。

订单采用到店付款。商品筛选和排序在浏览器中执行。

## 项目文档

- [项目方案](docs/项目方案.md)
- [后端与数据库](docs/后端与数据库.md)
- [项目要求与验收](docs/选题与验收.md)
- [开发流程](docs/开发流程.md)
- [开发记录](docs/开发记录.md)
