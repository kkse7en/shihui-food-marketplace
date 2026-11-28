# 拾惠 · 奶油纸设计系统 (Cream Paper)

> 独立升级副本：`D:\AI设计（suibian）\shihui-v2`。原项目 `C:\Users\y8702\Desktop\UML` 未做任何源码改动（仅启动其 MySQL 与后端 jar）。
> 技术栈：Vue 3.5 + Vite 8 + TypeScript；登录页为 React 19 经 `createRoot` 挂载，样式走与主站同一套 CSS 令牌（不使用 Tailwind）。
> 视觉方向：奶油纸底 → 米黄层 → 纯白卡 → 亮叶强调 → 中性近黑文字。旧的「糖果渐变 / 果冻光晕」与「深墨大色块」两代方向都已废弃。

---

## 1. 设计原则

1. **明度分四级，不靠黑色块。** 页面底是奶油纸（`--paper #faf6ee`），凹陷面 / 输入底压深一层（`--paper-2`），页头与气泡再深一层（`--paper-3`），卡片回到纯白（`--surface`）。四级明度一摆出来，画面自然立体——不需要任何近黑大色块去"压住"页面。
2. **主色是亮叶，是"面"不是"点"。** `--leaf #8ed462` 出现在主按钮底、页头徽标、指标首格、选中态上，面积足够大，但它永远配墨字（`--leaf-ink #141414`，≈9:1）。深叶 `--leaf-deep #2f5c1a` 只做浅底上的绿字与焦点环。
3. **不用渐变。** 全站零 `linear-gradient` / `radial-gradient`。质感靠三件实体东西：1px 实线描边、`inset 0 1px 0 rgba(255,255,255,…)` 高光线、真实投影（`--shadow-1..3`，全部为墨色低透明）。
4. **没有玻璃，只有纸。** 全站 `backdrop-filter` 计数为 0：顶部导航、底部 dock、液态分段控件、抽屉、弹窗、toast 一律是实心纸面（`--surface` / `--paper-2`）+ 1px 描边 + 投影。浮起靠投影，不靠磨砂。
5. **动效是手感，不是表演。** 交互响应 160–260ms；位移曲线一律减速（`--ease-out` / `--ease-spring` 均无回弹过冲）；只有关键确认动作允许一次轻微缩放。
6. **圆角连续。** 卡片 18–24px，浮层 32–40px，控件胶囊。不存在 4–8px 的"网页直角"。
7. **一个屏幕一个主角。** 首页是英雄区（左侧标题 + 右侧三张插画卡，每张卡独立悬浮），订单是液态标签，登录是身份选择器；其余内容退到次要层级。

---

## 2. 颜色

### 四级明度层（页面之所以立体的全部原因）

| Token | 值 | 用途 |
| --- | --- | --- |
| `--paper` | `#faf6ee` | 页面底 —— 奶油纸 |
| `--paper-2` | `#f7f0e2` | 凹陷面、缩略图底、输入底、次级按钮底 |
| `--paper-3` | `#f1e6d0` | 页头面板默认层、气泡层 |
| `--surface` | `#ffffff` | 卡片 —— 纯白，压在奶油纸上才浮得起来 |
| `--surface-raised` | `#ffffff` | 浮起的卡片 / 弹窗 |

### 文字与线

| Token | 值 | 用途 |
| --- | --- | --- |
| `--ink` | `#141414` | 主文字、标题、亮叶上的字 |
| `--ink-soft` | `#3d3d3d` | 次级文字 |
| `--ink-3` | `#57534b` | 暖灰三级文字（与奶油纸同色温） |
| `--muted` | `#6e6a61` | 说明文字 |
| `--muted-2` | `#6b675e` | 输入占位符（白卡上 ≥ 4.5:1） |
| `--line` | `rgba(20,20,20,.10)` | 1px 结构线 |
| `--line-strong` | `rgba(20,20,20,.20)` | 强调分隔、输入框 |

### 主色 · 叶

| Token | 值 | 用途 |
| --- | --- | --- |
| `--leaf` | `#8ed462` | 主色面：主按钮底、选中块、页头徽标、指标首格 |
| `--leaf-ink` | `#141414` | 亮叶上的字（≈9:1） |
| `--leaf-deep` | `#2f5c1a` | 浅底上的绿字、焦点环、描边 |
| `--leaf-deep-ink` | `#1b3a0d` | 深一档的绿字 |
| `--leaf-soft` | `#dcefca` | 叶的低饱和底（浅绿胶囊） |

### 语汇墨（只做浅底上的字，不做色块）

`--ink-warm #4a3b2c`（待处理 / 修改意见）、`--ink-cool #26383f`（已通过 / 取货信息）、`--ink-slate #2a2e36`（平台管理）。

### 插画印色（`--art-*`，全站插画共用的一套受限调色板）

| 族 | 三档 | 用途 |
| --- | --- | --- |
| `--art-paper` | `#fbfaf5` | 插画纸面（碗、盘、卡面留白） |
| `--art-line` / `--art-line-soft` | `#3b4230` / `#bdb6a0` | 主描边 / 软描边 |
| `--art-sand-1/2/3` | `#f5ecda` / `#e4cfa7` / `#c9a86e` | 面团、面包、麦色 |
| `--art-leaf-1/2/3` | `#e6f1d8` / `#b7d996` / `#7fa958` | 绿：叶子本体、包装带、托盘、碗身、杯身 |
| `--art-clay-1/2/3` | `#f4dfd3` / `#d99b7c` / `#b06a49` | 果实、肉酱、烘焙上色 |
| `--art-slate-1/2/3` | `#e0e6e4` / `#b1c0be` / `#7e9290` | 冷食器皿的备用档 |

规则：绿色**只长在形体里**（叶片、包装、容器、果实本身），不允许在任意主体上额外贴一片独立绿叶做点缀。

### 品类淡彩（小面积底唯一来源）

| Token | 值 | 对应 |
| --- | --- | --- |
| `--tint-fruit` | `#f4e2d2` | 水果 / 警示浅底 |
| `--tint-vegetable` | `#e3efd7` | 蔬菜 / 空状态插画座 |
| `--tint-bakery` | `#f1e8d2` | 烘焙 / 待处理状态 |
| `--tint-deli` | `#e0e7e3` | 熟食 / 已完成状态 |
| `--tint-mint` | `var(--leaf-soft)` | 主色淡底 |
| `--tint-butter` | `#f4ecd0` | 奶油（未读消息底） |
| `--tint-lilac` | `#ecebe4` | 中性暖纸 |

> 这些变量必须在 `:root` 中全部定义。任何 `var(--tint-*)` 未定义都会让整块面板变透明——这是本项目最容易被忽略的回归点。

### 页面面板

`.site-frame` 注入两组令牌：`--page-accent / --page-tint / --page-ink / --page-focus`（按钮、焦点环、徽标）与 `--page-panel / --page-panel-ink / --page-panel-soft / --page-panel-line`（页头面板）。

`--page-panel` 全站只有一个值 `var(--paper-3)` `#f1e6d0`（麦黄奶油层），`--page-accent` 全站统一为 `--leaf`。今日好食 / 收藏 / 订单 / 工作台 / 平台管理是同一套纸，页面身份只由内容与 `--ink-*` 语汇承担，不靠换底色。

### 登录页角色色

`AuthView` 的 `.auth-page` 注入 `--role-accent / --role-ink / --role-tint / --role-glow`，三档身份**共用同一抹绿**：

- `--role-accent: var(--leaf-deep)` / `--role-ink: var(--leaf-deep-ink)` / `--role-tint: var(--leaf-soft)` / `--role-glow: 44 90 23`

角色差异只体现在文案、图标与标识色相上，颜色不再分叉。登录按钮三档一律 `var(--leaf)` 亮叶底 + `var(--leaf-ink)` 墨字，与全站 `.button-primary` 完全同款。

---

## 3. 字体

| 角色 | Token | 字体 |
| --- | --- | --- |
| UI / 正文 / 控件 | `--font-ui` | `Noto Sans SC Variable` → PingFang SC → Microsoft YaHei |
| 中文标题 | `--font-serif` | `Noto Serif SC Variable` → Songti SC → STSong |
| 数字 / 拉丁展示 | `--font-display` | `Fraunces Variable` → `Noto Serif SC Variable` → Songti SC |

尺度：`--text-2xs .6875rem` / `xs .75` / `sm .8125` / `md .875` / `base 1` / `lg 1.0625` / `xl 1.1875` / `2xl 1.375` / `3xl 1.75` / `4xl 2.25`；流式档 `--text-hero / h1 / h2 / h3`。
标题字重 750，字距 `-.022em` 到 `-.04em`；正文 450；说明文字 12–13px、`--muted`。
中文标题不使用全大写 / 宽字距；数字（价格、计数、指标）用 `--font-display` + `font-variant-numeric: tabular-nums`。

---

## 4. 间距与形状

- 页面栅格：`--content-width 1180px`，边距 `--gutter clamp(16px, 4vw, 32px)`。
- 垂直节奏：区块 48–72px，卡片内 16–20px，行内 8–12px。
- 圆角：`--r-xs 10` / `sm 14` / `md 18` / `lg 24` / `xl 32` / `2xl 40` / `pill 999`。
- 阴影：`--shadow-1`（贴地）、`--shadow-2`（卡片悬浮）、`--shadow-3`（弹窗）。阴影颜色一律为墨色低透明度，禁止彩色投影。

---

## 5. 动效

| Token | 值 | 用途 |
| --- | --- | --- |
| `--ease-spring` | `cubic-bezier(.22, 1, .3, 1)` | 位移 / 缩放（强减速，无过冲） |
| `--ease-out` | `cubic-bezier(.16, 1, .3, 1)` | 淡入、位移 |
| `--ease-soft` | `cubic-bezier(.4, 0, .2, 1)` | 颜色、背景过渡 |
| `--t-fast` | 160ms | hover / active |
| `--t-mid` | 260ms | 展开、切换 |
| `--t-slow` | 560ms | 入场编排 |

规则：

- hover 只改 `transform` / `background-color` / `box-shadow`，不改布局属性。
- 卡片 hover 位移 ≤ 3px；按下缩放 `.97`–`.98`；不允许“跳一下”的回弹。
- 入场使用一次 `opacity + translateY(12px) + blur(6px)` 去模糊，`data-reveal` 配合 IntersectionObserver，`prefers-reduced-motion` 下全部关闭。
- 持续动画只保留三处：分类插画的叶子摆动 / 热气 / 火苗，以及未读圆点脉冲。

### 5.1 图标

全站图标来自 `src/icons/index.ts` 的 line-md 登记表（官方件 + 手写补齐件），一律通过 `AppIcon` 渲染，**禁止再引入第二套图标库**。

- 图标是「挂载即自绘」的 SMIL 动画；`src/icons/motion.ts` 在挂载时把 svg 时间轴归零，因此弹层、路由切换里晚出现的图标也会重新画一遍。`prefers-reduced-motion` 下直接 `setCurrentTime(2)` 定格为完成态。
- 尺寸由调用处给（14–36px），描边用 `:stroke` 覆写；line-md 没有 `stroke-width` prop，`resolveIcon` 按 (图标, 描边) 缓存改写结果。
- 微交互只做语义化的那几件：方向箭头沿自身方向轻推 2–3px、铃铛摆动、加号放大 / 减号缩小（`src/styles/icons.css`）。
- 模板里不允许再写 `→ ↗ ←` 这类字形箭头代替图标。

---

## 6. 核心组件

### 6.1 液态分段标签 `LiquidTabs.vue`

- 结构：`.liquid-tabs`（实心浅纸槽）→ `.liquid-tabs-track`（`role=tablist`）→ `.liquid-indicator` + `.liquid-tab`。
- 槽：`var(--paper-2)` 浅奶油底 + `--r-pill`；没有玻璃、没有高光条。
- 指示器：一枚纯白胶囊（`var(--surface)` + `--shadow-1`），靠投影从纸槽里抬起来。
- **几何由脚本写死**：`measure()` 把统一格宽写进 `--tab-w`，指示器宽度只读它；位移只用 `transform`。拖拽全程零重排，只有合成。
- 拖拽：`pointerdown` 记录起点，移动 ≥8px 判定轴向（`|dy| > |dx|*1.2` 判为纵向滚动并放弃）；指示器在小数格位之间插值，两格之间横向胀开 `scaleX(1 + |pos-round(pos)|*0.34)` 制造"液体被拉着走"的手感；松手吸附到最近标签并切换。
- 两端阻尼 `0.32`：拖过首尾时位移被压扁，不会甩出去。
- 指针被系统收回时 `releasePointerCapture` 会抛 `NotFoundError`，必须 try/catch 吞掉，否则组件卡在 dragging 态。
- `suppressClick` 抑制拖拽结束瞬间的误点击；拖拽中标签不高亮（`.is-dragging .liquid-tab:hover` 透明底）。
- 键盘：`←/→/↑/↓/Home/End` 移动焦点并切换；`ResizeObserver` + `resize` + `document.fonts.ready` 重新测量。
- `stretch` 让标签等分槽宽（订单页用），否则按内容宽度取最宽格统一。

### 6.1b 手势导航 `useDragSwitch`

顶部导航、底部 dock、品类胶囊条都是"相邻标签"：同一套 8px 阈值 / 轴向优先 / 两端阻尼，松手按落点切换。用法见 `App.vue` 的 `navDrag` / `dockDrag` 与 `HomeView.vue` 的 `chipDrag`。

### 6.3 插画规则（统一视觉）

- 所有商品图 **只使用 `OfferArtwork.vue` 的手绘插画**，不再混用真实照片。`OfferArtwork` 仅接收 `id / name / categoryId`，按 id 的 FNV-1a 哈希取模 3 渲染 3 个变体之一。
- 画风：同一套 2.4px 圆头描边、`--art-line` 墨线、平涂色块（`--art-*` 印色令牌）、极简软线细节。没有渐变、没有写实阴影。
- **绿色长在形体里**：叶子、包装带、托盘、篮沿、碗身、杯身环、果实表皮。禁止在任意主体上额外贴一片独立绿叶当装饰。
- 底：`.offer-artwork` 是 `var(--paper-2)` 平涂底，插画居中，无噪点、无内阴影。
- 分类、英雄区、购物袋缩略图全部复用同一套插画组件，保证尺寸缩放后线条比例一致。
- 动画（`food-leaf` 叶摆 / `food-steam` 热气 / `food-flame` 火苗）默认 `animation-play-state: paused`，只有指针进入对应卡片（`.offer-card:hover` / `.hero-card:hover`）才 `running`。

### 6.4 英雄区

- 底色 `var(--page-panel, var(--paper-3))`（首页即 `#f1e6d0` 麦黄奶油），`--ink` 文字，1px `--page-panel-line` 描边 + `--shadow-1`，`--r-xl` 圆角。
- 左列是标题与两个按钮；右列 `.hero-stage` 是 2×2 网格：左侧大卡（水果）跨两行，右上（烘焙）与右下（蔬菜）各占一格。
- 三张卡是纯白（`--surface`）+ 1px 极淡描边 + 柔和投影，压在奶油块上才浮得起来。
- **三张卡各自独立悬浮**：`.hero-card-a/b/c:hover` 各自 `translateY(-6px)` 并加深投影，没有整块联动（`.hero-stage:hover` 无规则）。同一时刻只有指针所在那张在动。

### 6.5 页面报头 `.page-masthead`

订单 / 商家 / 管理共用一套：`min-height 160px`、`padding 28px 32px`、`--r-xl`、`background: var(--page-panel)`、`color: var(--ink)`、`--shadow-1`；收藏页用 `.favorites-masthead`（`min-height 164px`、`padding 28px 32px`）同款纸面。
全站 `--page-panel` 只有一个值（`--paper-3`），页头明度与色温统一，不按页换色。
报头内 `.marker-word` 的 `--marker-color` 统一为 `var(--leaf)`，字色 `--leaf-ink`——浅色页头上绿色马克笔依旧清晰，不需要反色处理。

### 6.6 按钮

- `.button-primary`：底 `--leaf`、字 `--leaf-ink`，内 1px 高光 + 内 1px 暗边 + 叶色低透明投影；hover 混入 16% `--leaf-deep`。**不使用流光 / 渐变。** 全站主按钮只有这一种颜色，不随页面变。
- `.button-ink`：`--paper-2` 浅奶油底 + 墨字，用于次级强操作（如"新增分类"）。它不再是墨色块。
- `.button-paper`：纯白底 + `--line-strong` 描边 + `--shadow-1`，用于页头等有底色的区域；没有玻璃。
- `.icon-button`：透明底 + hover 纸面，按下缩放 `.94`。
- 所有按钮必须有 `:hover`、`:focus-visible`（`--page-focus` 2px 环）、`:active`、`:disabled` 四态。

### 6.7 导航

- 桌面：顶部导航是一条纯白实心条（`--surface` + `--shadow-1`，sticky `top: 12px`），当前项以 `--page-tint`（`--leaf-soft`）纸片 + `--page-ink` 文字标示。
- 移动：底部悬浮纯白 dock（`--surface` + `--line` 描边 + `--shadow-3`）；条目 `justify-content: center` 且 `max-width: 132px`，两项（商家 / 管理）时也保持居中，不允许出现拉满全宽的黑色大胶囊。
- 移动端页面底部统一预留 `calc(88px + env(safe-area-inset-bottom))`，防止内容被导航遮挡。

### 6.8 指标行 `.merchant-metrics` / `.admin-metrics`

每组指标的第一格穿主色（`--leaf` 底 + `--leaf-ink` 字），其余格是纯白卡（`--surface` + `inset` 高光 + `--shadow-1`）。
于是"奶油页头 → 亮叶体块 → 白卡"三级依次出现，主色从"页头里的一句话"变成"页面上的一个体块"，立体感由此成立。
网格：商家 3 列、管理 4 列；≤880px 两列、≤370px 单列。

---

## 7. 高亮 / 马克笔规范

`src/styles/marks.css` 中的 `.marker-word`：

```css
padding: 0 .08em;
position: relative; isolation: isolate;
/* ::before */
inset: .16em 0 .05em;
border-radius: .42em;
background: var(--marker-color);
transform: rotate(-.7deg);
z-index: -1;
```

- 左右仅留 `0.08em`，上下内缩，因此**不会盖住相邻文字**；`z-index: -1` + `isolation: isolate` 保证只在本行背后。
- 允许的 `--marker-color`：`--leaf`（页头、标题强调）及其页面覆写；禁止使用高饱和纯色或渐变。
- 斜线删除用 `.sketch-strike`，不新增第二套标记样式。

---

## 8. 可访问性

- 所有可交互元素有可见 `:focus-visible` 环（2px `--page-focus`，offset 2px）。
- 图标按钮必须有 `aria-label`；分段控件使用 `role=tablist/tab` + `aria-selected` + 方向键。
- 文本对比：正文 `--ink` 在奶油纸 / 白卡上 ≥ 15:1，`--ink-3` ≥ 7:1；亮叶上的 `--leaf-ink` ≈ 9:1；`--muted` 仅用于 ≥12px 辅助信息（≥ 4.6:1）。
- `prefers-reduced-motion: reduce` 时关闭入场、持续动画与指示器过渡；`useReveal` 直接 `revealAll()`，且 `style.css` 有 `html.reveal-ready [data-reveal]` 的 CSS 兜底，即使 JS 未执行内容也不会消失。

---

## 9. 禁止清单

- ❌ **任何渐变背景**（`linear-gradient` / `radial-gradient` / `conic-gradient`），包括按钮、插画、遮罩。
  > 唯一例外：`.category-chips` 用 `mask-image` 做左右边缘淡出，提示横向可滑动。它是遮罩不是背景，不产生任何可见色彩过渡。
- ❌ **`backdrop-filter` / 玻璃拟态**：浮层靠投影抬起来，不靠磨砂。
- ❌ **大面积近黑色块**：页头、卡片、面板、按钮底一律不用 `--ink` 或任何深色；深色只做文字与 1px 描边。
- ❌ 多色渐变按钮、糖果高光、彩色投影、彩虹反光。
- ❌ 卡片使用 4–8px 直角；同一屏出现三种以上强调色。
- ❌ 真实照片与手绘插画混排。
- ❌ 在插画主体上额外贴一片独立绿叶做点缀——绿色只长在形体里。
- ❌ 回弹过冲的缓动（`cubic-bezier` 的 y 控制点 > 1）。
- ❌ 未定义的 `var(--tint-*)`。
- ❌ 在组件里写死主色而绕过 `--page-accent` / `--role-accent` / `--leaf`。

---

## 10. 文件地图

| 文件 | 职责 |
| --- | --- |
| `src/style.css` | 令牌、壳层、导航、按钮、弹窗、页面转场、响应式 |
| `src/styles/storefront.css` | 首页英雄区、分类、商品卡、液态标签、报头、商家 / 管理页 |
| `src/styles/marks.css` | 马克笔高亮、斜线删除 |
| `src/styles/auth.css` | 登录页壳层、表单、身份选择器 |
| `src/components/LiquidTabs.vue` | 液态分段控件（可拖拽） |
| `src/components/OfferArtwork.vue` | 统一手绘商品插画（6 品类 × 3 变体 + 通用包装袋兜底） |
| `src/components/OfferCard.vue` / `CategoryIllustration.vue` / `HeroIllustration.vue` | 列表卡、分类插画、英雄区三卡拼块 |
| `src/components/OfferDetailsDialog.vue` / `CartDrawer.vue` / `NotificationDialog.vue` / `AccessGate.vue` | 详情弹窗、购物袋抽屉、消息弹窗、权限门 |
| `src/composables/useDragSwitch.ts` | 相邻标签横滑切换（导航 / dock / 品类条） |
| `src/composables/useReveal.ts` | `data-reveal` 入场编排 + IntersectionObserver |
| `src/composables/useDialog.ts` | 弹层焦点管理、Esc 关闭、滚动锁 |
| `src/views/AuthView.vue` + `src/auth/LoginPage.tsx` | Vue 挂载壳 + React 登录页 |
| `src/icons/index.ts` | 图标登记表：line-md 自绘图标 + 手写补齐件，按名字索引 |
| `src/icons/AppIcon.vue` | Vue 端唯一图标入口（渲染裸 `<svg>`，尺寸 / 描边 / 重放） |
| `src/icons/motion.ts` | 挂载时归零 SMIL 时间轴；`prefers-reduced-motion` 下直接定格 |
| `src/styles/icons.css` | 图标微交互：方向轻推、铃铛摆动、加减缩放 |
