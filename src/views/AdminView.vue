<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ArrowRight, Check, CircleAlert, ClipboardCheck, FolderOpen, Plus, ShieldCheck, Store, Trash2, X } from 'lucide-vue-next'
import { addCategory, deleteCategory, marketplace, reviewApplication, updateCategory } from '../store/marketplace'
import type { CategoryId, FoodCategory } from '../types'

const applicationNote = ref('')
const showAddCategory = ref(false)
const newCategory = reactive({ name: '', description: '' })
const editingCategoryId = ref<CategoryId | null>(null)
const categoryDraft = reactive({ name: '', description: '' })
const waitingOrders = computed(() => marketplace.orders.filter((order) => order.status === 'pending').length)
const activeOffers = computed(() => marketplace.offers.filter((offer) => offer.status === 'active').length)
const applicationStatusLabel = computed(() => marketplace.application?.status === 'pending' ? '等待审核' : marketplace.application?.status === 'revision' ? '待补充资料' : marketplace.application?.status === 'approved' ? '已通过' : '暂无申请')

function approve() {
  reviewApplication('approved', '入驻申请已通过，可以开始发布今日余量。')
}

function requestRevision() {
  reviewApplication('revision', applicationNote.value.trim() || '请补充门店经营信息后重新提交。')
}

function addNewCategory() {
  const id = `custom-${Date.now()}`
  if (addCategory(newCategory.name, id, newCategory.description)) {
    newCategory.name = ''
    newCategory.description = ''
    showAddCategory.value = false
  }
}

function startCategoryEdit(category: FoodCategory) {
  editingCategoryId.value = category.id
  Object.assign(categoryDraft, { name: category.name, description: category.description })
}

function saveCategory(id: CategoryId) {
  if (updateCategory(id, categoryDraft)) editingCategoryId.value = null
}

function categoryIsUsed(id: CategoryId) {
  return marketplace.offers.some((offer) => offer.categoryId === id)
}

function removeCategory(category: FoodCategory) {
  if (categoryIsUsed(category.id)) return
  if (window.confirm(`删除“${category.name}”分类？`)) deleteCategory(category.id)
}
</script>

<template>
  <div class="page-shell admin-page">
    <section class="page-masthead admin-masthead">
      <div>
        <span class="eyebrow"><span class="eyebrow-mark"><ShieldCheck :size="15" /></span> PLATFORM DESK</span>
        <h1>平台管理<span class="masthead-dot">.</span></h1>
        <p>商家申请、商品分类与订单概况。</p>
      </div>
      <RouterLink class="quiet-link" to="/seller">商家工作台 <ArrowRight :size="14" /></RouterLink>
    </section>

    <div class="admin-metrics">
      <div><span>商家申请</span><strong>{{ marketplace.application ? '01' : '00' }}</strong><small>{{ applicationStatusLabel }}</small></div>
      <div><span>待商家确认</span><strong>{{ waitingOrders.toString().padStart(2, '0') }}</strong><small>订单状态更新</small></div>
      <div><span>当前在售商品</span><strong>{{ activeOffers.toString().padStart(2, '0') }}</strong><small>余量批次</small></div>
      <div><span>商品分类</span><strong>{{ marketplace.categories.length.toString().padStart(2, '0') }}</strong><small>用户端同步展示</small></div>
    </div>

    <section class="admin-section" aria-labelledby="applications-heading">
      <header class="section-heading seller-section-heading"><div><span class="section-kicker">SHOP REVIEW</span><h2 id="applications-heading">入驻审核</h2></div><span class="admin-section-count"><Store :size="15" /> {{ marketplace.application ? '1 条申请' : '暂无申请' }}</span></header>
      <article v-if="marketplace.application" class="application-review-card">
        <div class="review-card-main">
          <div class="review-shop-mark">{{ marketplace.application.shopName.slice(0, 1) }}</div>
          <div class="review-shop-info"><div><h3>{{ marketplace.application.shopName }}</h3><span class="status-label" :class="`status-${marketplace.application.status}`"><i />{{ applicationStatusLabel }}</span></div><p>{{ marketplace.categories.find((item) => item.id === marketplace.application?.categoryId)?.name ?? '其他经营' }} · {{ marketplace.application.address }}</p><p>联系人 {{ marketplace.application.contactName }} · {{ marketplace.application.phone }}</p><small>申请编号 {{ marketplace.application.id }} · {{ marketplace.application.submittedAt }} 提交</small></div>
        </div>
        <p v-if="marketplace.application.note" class="review-note"><CircleAlert :size="15" /> {{ marketplace.application.note }}</p>
        <div v-if="marketplace.application.status !== 'approved'" class="review-actions">
          <label class="field-label">审核备注<input v-model.trim="applicationNote" maxlength="100" placeholder="补充说明或待修改项" /></label>
          <div><button class="text-action danger-action" type="button" @click="requestRevision">要求补充</button><button class="button button-primary" type="button" @click="approve"><Check :size="15" /> 通过申请</button></div>
        </div>
        <div v-else class="review-approved"><Check :size="15" /> 已审核通过，商家工作台已开放。</div>
      </article>
      <div v-else class="admin-empty-inline"><ClipboardCheck :size="21" /><span>暂时没有待审核的商家申请。</span><RouterLink to="/seller">前往商家端提交演示申请 <ArrowRight :size="13" /></RouterLink></div>
    </section>

    <section class="admin-section category-admin-section" aria-labelledby="categories-heading">
      <header class="section-heading seller-section-heading"><div><span class="section-kicker">MARKET CATEGORIES</span><h2 id="categories-heading">商品分类管理</h2></div><button class="button button-ink" type="button" @click="showAddCategory = !showAddCategory"><Plus :size="16" /> 新增分类</button></header>
      <form v-if="showAddCategory" class="category-create-form" @submit.prevent="addNewCategory">
        <label class="field-label">分类名称<input v-model.trim="newCategory.name" required maxlength="18" placeholder="例如：谷物主食" /></label>
        <label class="field-label">简短说明<input v-model.trim="newCategory.description" maxlength="30" placeholder="在列表中显示的一句话" /></label>
        <button class="button button-primary" type="submit"><Check :size="15" /> 添加分类</button>
      </form>
      <div class="category-admin-list">
        <article v-for="(category, index) in marketplace.categories" :key="category.id" class="category-admin-row">
          <span class="category-order">{{ (index + 1).toString().padStart(2, '0') }}</span>
          <template v-if="editingCategoryId !== category.id">
            <div class="category-admin-name"><strong>{{ category.name }}</strong><span>{{ category.description }}</span></div>
            <span class="category-usage"><FolderOpen :size="14" /> {{ marketplace.offers.filter((offer) => offer.categoryId === category.id).length }} 件商品</span>
            <div class="category-admin-actions"><button class="icon-action" type="button" @click="startCategoryEdit(category)">编辑</button><button class="icon-action icon-action-danger" type="button" :disabled="categoryIsUsed(category.id)" :title="categoryIsUsed(category.id) ? '分类下还有商品，不能删除' : '删除分类'" :aria-label="`删除${category.name}分类`" @click="removeCategory(category)"><Trash2 :size="15" /></button></div>
          </template>
          <form v-else class="category-edit-form" @submit.prevent="saveCategory(category.id)">
            <label class="sr-only" :for="`category-name-${index}`">分类名称</label><input :id="`category-name-${index}`" v-model.trim="categoryDraft.name" required maxlength="18" />
            <label class="sr-only" :for="`category-desc-${index}`">分类说明</label><input :id="`category-desc-${index}`" v-model.trim="categoryDraft.description" required maxlength="30" />
            <button class="icon-action" type="submit" aria-label="保存分类"><Check :size="16" /></button><button class="icon-action" type="button" aria-label="取消编辑" @click="editingCategoryId = null"><X :size="16" /></button>
          </form>
        </article>
      </div>
    </section>

    <div class="prototype-note"><CircleAlert :size="14" /> 管理操作仅在当前浏览器演示。正式环境需增加管理员登录、权限校验与审核日志。</div>
  </div>
</template>
