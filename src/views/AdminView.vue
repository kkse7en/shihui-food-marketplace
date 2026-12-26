<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { addCategory, deleteCategory, guestRole, marketplace, pushToast, reviewApplication, updateCategory } from '../store/marketplace'
import AppIcon from '../icons/AppIcon.vue'
import AccessGate from '../components/AccessGate.vue'
import { formatDateTime } from '../utils/format'
import type { MerchantApplication, CategoryId, FoodCategory } from '../types'

const applicationNotes = reactive<Record<string, string>>({})
const showAddCategory = ref(false)
const newCategory = reactive({ name: '', description: '' })
const editingCategoryId = ref<CategoryId | null>(null)
const categoryDraft = reactive({ name: '', description: '' })
const demo = computed(() => guestRole.value === 'ADMIN')
const demoCategories = ref<FoodCategory[]>([
  { id: 'bakery', name: '面包烘焙', description: '当日出炉的面包与点心' },
  { id: 'fruit', name: '水果', description: '当季鲜果' },
  { id: 'deli', name: '熟食', description: '到店自提的熟食' },
])
const demoApplications = ref<MerchantApplication[]>([{
  id: 'demo-bakery', revision: 1, shopName: '麦香面包房', contactName: '周店长', phone: '138 0000 0000',
  categoryId: 'bakery', address: '示例路 18 号', status: 'pending', note: '', submittedAt: new Date().toISOString(),
}])
const categories = computed(() => demo.value ? demoCategories.value : marketplace.categories)
const applications = computed(() => demo.value ? demoApplications.value : marketplace.applications)
const waitingOrders = computed(() => marketplace.dashboard?.pending ?? 0)
const activeOffers = computed(() => marketplace.dashboard?.active ?? 0)
const pendingOnly = ref(false)
const visibleApplications = computed(() => applications.value
  .filter(item => !pendingOnly.value || item.status === 'pending')
  .sort((a, b) => Number(b.status === 'pending') - Number(a.status === 'pending')))
function applicationStatusLabel(status: string) { return status === 'pending' ? '等待审核' : status === 'revision' ? '待补充资料' : '已通过' }

function reviewKey(application: MerchantApplication) {
  return application.id + '-' + application.revision
}

async function approve(application: MerchantApplication) {
  await review(application, 'approved', '入驻申请已通过，可以开始发布今日余量。')
}

async function requestRevision(application: MerchantApplication) {
  await review(application, 'revision', '请补充门店经营信息后重新提交。')
}

async function review(application: MerchantApplication, status: 'approved' | 'revision', fallbackNote: string) {
  const note = applicationNotes[reviewKey(application)]?.trim() || fallbackNote
  if (demo.value) {
    Object.assign(application, { status, note })
    pushToast('审核结果已更新')
    return
  }
  await reviewApplication(application.id, application.revision, status, note)
}

async function addNewCategory() {
  const id = `custom-${Date.now()}`
  if (demo.value) {
    demoCategories.value.push({ id, ...newCategory })
    pushToast('新分类已添加')
  }
  if (demo.value || await addCategory(newCategory.name, id, newCategory.description)) {
    newCategory.name = ''
    newCategory.description = ''
    showAddCategory.value = false
  }
}

function startCategoryEdit(category: FoodCategory) {
  editingCategoryId.value = category.id
  Object.assign(categoryDraft, { name: category.name, description: category.description })
}

async function saveCategory(id: CategoryId) {
  if (demo.value) {
    const category = demoCategories.value.find(item => item.id === id)
    if (category) Object.assign(category, categoryDraft)
    editingCategoryId.value = null
    pushToast('分类信息已更新')
    return
  }
  if (await updateCategory(id, categoryDraft)) editingCategoryId.value = null
}

function categoryIsUsed(id: CategoryId) {
  const category = categories.value.find(item => item.id === id)
  return !!category?.offerCount || !!category?.applicationCount || applications.value.some(a => a.categoryId === id)
}

function removeCategory(category: FoodCategory) {
  if (categoryIsUsed(category.id) || !window.confirm(`删除“${category.name}”分类？`)) return
  if (demo.value) {
    demoCategories.value = demoCategories.value.filter(item => item.id !== category.id)
    pushToast('分类已删除')
  } else void deleteCategory(category.id)
}
</script>

<template>
  <AccessGate v-if="!demo && marketplace.user?.role !== 'ADMIN'" admin />
  <div v-else class="page-shell admin-page">
    <section class="page-masthead admin-masthead">
      <div>
        <h1><span class="marker-word">平台管理</span><span class="masthead-dot">.</span></h1>
      </div>
      <span class="masthead-badge"><AppIcon name="shieldCheck" :size="15" />{{ demo ? '游客预览 · 不保存' : '管理员视图' }}</span>
    </section>

    <div class="admin-metrics">
      <div><span>商家申请</span><strong>{{ applications.length.toString().padStart(2, '0') }}</strong></div>
      <div><span>待商家确认</span><strong>{{ waitingOrders.toString().padStart(2, '0') }}</strong></div>
      <div><span>当前在售商品</span><strong>{{ activeOffers.toString().padStart(2, '0') }}</strong></div>
      <div><span>商品分类</span><strong>{{ categories.length.toString().padStart(2, '0') }}</strong></div>
    </div>

    <section class="admin-section" aria-labelledby="applications-heading">
      <header class="section-heading seller-section-heading"><div><h2 id="applications-heading">入驻审核</h2></div><label class="cart-select"><input type="checkbox" v-model="pendingOnly" />只看待审核</label></header>
      <article v-for="application in visibleApplications" :key="reviewKey(application)" class="application-review-card" v-reveal>
        <div class="review-card-main">
          <div class="review-shop-mark">{{ application.shopName.slice(0, 1) }}</div>
          <div class="review-shop-info"><div><h3>{{ application.shopName }}</h3><span class="status-label" :class="`status-${application.status}`"><i />{{ applicationStatusLabel(application.status) }}</span></div><p>{{ categories.find((item) => item.id === application.categoryId)?.name ?? '其他经营' }} · {{ application.address }}</p><p>联系人 {{ application.contactName }}<template v-if="application.phone"> · {{ application.phone }}</template></p><small>{{ formatDateTime(application.submittedAt) }} 提交</small></div>
        </div>
        <p v-if="application.note" class="review-note" :class="`review-note-${application.status}`"><AppIcon v-if="application.status === 'approved'" name="confirm" :size="15" /><AppIcon v-else name="alert" :size="15" /> {{ application.note }}</p>
        <div v-if="application.status === 'pending'" class="review-actions">
          <label class="field-label">审核备注<input v-model.trim="applicationNotes[reviewKey(application)]" maxlength="100" placeholder="补充说明或待修改项" /></label>
          <div><button class="text-action danger-action" type="button" @click="requestRevision(application)" :disabled="marketplace.busy">要求补充</button><button class="button button-primary" type="button" @click="approve(application)" :disabled="marketplace.busy"><AppIcon name="confirm" :size="15" /> 通过申请</button></div>
        </div>
        <div v-else-if="application.status === 'approved'" class="review-approved"><AppIcon name="confirm" :size="15" /> 已审核通过，商家工作台已开放。</div>
      </article>
      <div v-if="!visibleApplications.length" class="admin-empty-inline"><AppIcon name="clipboardCheck" :size="21" /><span>暂时没有待审核的商家申请。</span></div>
    </section>

    <section class="admin-section category-admin-section" aria-labelledby="categories-heading">
      <header class="section-heading seller-section-heading"><div><h2 id="categories-heading">商品分类管理</h2></div><button class="button button-ink" type="button" @click="showAddCategory = !showAddCategory"><AppIcon name="plus" :size="16" replay /> 新增分类</button></header>
      <form v-if="showAddCategory" class="category-create-form" @submit.prevent="addNewCategory">
        <label class="field-label">分类名称<input v-model.trim="newCategory.name" required maxlength="18" placeholder="例如：谷物主食" /></label>
        <label class="field-label">简短说明<input v-model.trim="newCategory.description" maxlength="30" placeholder="在列表中显示的一句话" /></label>
        <button class="button button-primary" type="submit" :disabled="marketplace.busy"><AppIcon name="confirm" :size="15" /> 添加分类</button>
      </form>
      <div class="category-admin-list">
        <article v-for="(category, index) in categories" :key="category.id" class="category-admin-row" v-reveal>
          <span class="category-order">{{ (index + 1).toString().padStart(2, '0') }}</span>
          <template v-if="editingCategoryId !== category.id">
            <div class="category-admin-name"><strong>{{ category.name }}</strong><span>{{ category.description }}</span></div>
            <span class="category-usage"><AppIcon name="folder" :size="14" /> {{ category.offerCount ?? 0 }} 件商品</span>
            <div class="category-admin-actions"><button class="icon-action" type="button" @click="startCategoryEdit(category)">编辑</button><button class="icon-action icon-action-danger" type="button" :disabled="categoryIsUsed(category.id)" :title="categoryIsUsed(category.id) ? '商品或商家申请正在使用这个分类' : '删除分类'" :aria-label="`删除${category.name}分类`" @click="removeCategory(category)"><AppIcon name="trash" :size="15" replay /></button></div>
          </template>
          <form v-else class="category-edit-form" @submit.prevent="saveCategory(category.id)">
            <label class="sr-only" :for="`category-name-${index}`">分类名称</label><input :id="`category-name-${index}`" v-model.trim="categoryDraft.name" required maxlength="18" />
            <label class="sr-only" :for="`category-desc-${index}`">分类说明</label><input :id="`category-desc-${index}`" v-model.trim="categoryDraft.description" required maxlength="30" />
            <button class="icon-action" type="submit" :disabled="marketplace.busy" aria-label="保存分类"><AppIcon name="confirm" :size="16" /></button><button class="icon-action" type="button" aria-label="取消编辑" @click="editingCategoryId = null"><AppIcon name="close" :size="16" replay /></button>
          </form>
        </article>
      </div>
    </section>
  </div>
</template>
