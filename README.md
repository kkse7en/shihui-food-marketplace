# 拾惠 · 余量食品优惠预订与到店自提

面包房、果蔬店和熟食店把当天仍可出售的食品以优惠价发布。顾客在线预订，在约定时段凭取货码到店付款、领取。

| 角色 | 主要功能 |
| --- | --- |
| 顾客端 | 按分类、价格和取货时段筛选，收藏、预订、查看取货码 |
| 商家端 | 申请入驻，发布商品、改价和调整库存，接单并核销 |
| 管理员端 | 审核商家入驻，增改删商品分类，查看平台订单概况 |

**一笔订单怎么完成**　商家发布余量 → 顾客预订并锁定库存 → 商家收到消息并接单 → 顾客凭码到店 → 商家核销

## 顾客端 · 今日好食

![顾客端今日好食，展示食品分类、价格筛选和商品卡片](docs/images/catalog.png)

[查看顾客订单里的取货码、门店地址和取货时段](docs/images/pickup.png)

## 商家端 · 小店工作台

![商家端小店工作台，显示在售余量和待确认订单](docs/images/merchant.png)

[查看商家收到的新订单消息](docs/images/merchant-message.png)

## 管理员端 · 平台管理

![管理员端平台管理，显示待审核的商家申请与审核操作](docs/images/admin.png)

## 本地运行

项目使用 Vue 3、TypeScript 和 React 登录页，后端使用 Spring Boot，业务数据保存在 MySQL 8，页面通过 SSE 接收更新。

Windows 环境需要 Node.js 22.12+、JDK 17+、MySQL 8 和 PowerShell 7。在仓库根目录执行以下命令，再打开 Vite 输出的地址。

```powershell
./backend/mvnw.cmd -f backend/pom.xml package
pwsh -File scripts/start-local.ps1
npm ci
npm run dev
```

空库启用示例数据后，可在三个独立浏览器会话中分别登录 `customer`、`merchant` 和 `admin`。本地脚本生成的演示密码保存在 `.local/db-env.ps1`。示例商品过期后，可从商家端发布新的余量。

[登录页截图](docs/images/login.png) · [数据库与账号配置](docs/后端与数据库.md) · [测试与三端验收](docs/选题与验收.md)
