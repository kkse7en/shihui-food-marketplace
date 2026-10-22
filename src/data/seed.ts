import type { FoodCategory, FoodOffer } from '../types'

export const categories: FoodCategory[] = [
  { id: 'fruit', name: '时令水果', description: '今天刚刚好' },
  { id: 'vegetable', name: '新鲜蔬菜', description: '好好吃饭' },
  { id: 'bakery', name: '面包烘焙', description: '刚出炉的香' },
  { id: 'dessert', name: '甜点时光', description: '甜一点没关系' },
  { id: 'deli', name: '熟食轻食', description: '今晚不用做饭' },
  { id: 'drink', name: '饮品乳品', description: '补充好心情' },
]

const photo = (id: string, width = 720) =>
  `https://images.unsplash.com/${id}?auto=format&fit=crop&w=${width}&q=82`

export const seedOffers: FoodOffer[] = [
  {
    id: 'offer-apple-box', name: '脆甜苹果分享盒', categoryId: 'fruit', description: '当季脆甜苹果，约 1.2 kg / 盒。轻微表皮斑点，不影响口感。', unit: '1.2 kg / 盒', price: 12.8, originalPrice: 29.8, stock: 5,
    storeName: '果然今天', address: '文三路 214 号', distance: '650m', pickupStart: '18:30', pickupEnd: '20:30', image: photo('photo-1568702846914-96b305d2aaeb'), featured: true, cutoffLabel: '20:30 前取', status: 'active',
  },
  {
    id: 'offer-bread-set', name: '今日烘焙小满袋', categoryId: 'bakery', description: '面包师手作 3 件组合：可颂、餐包与当日面包各一。', unit: '3 件 / 袋', price: 15.9, originalPrice: 36, stock: 3,
    storeName: '早麦面包房', address: '教工路 88 号', distance: '820m', pickupStart: '19:00', pickupEnd: '20:30', image: photo('photo-1509440159596-0249088772ff'), featured: true, surprise: true, cutoffLabel: '余量 3 份', status: 'active',
  },
  {
    id: 'offer-tomatoes', name: '自然熟番茄小篮', categoryId: 'vegetable', description: '约 800 g / 篮。大小不一，适合煮汤、炒蛋或做沙拉。', unit: '800 g / 篮', price: 9.9, originalPrice: 21.8, stock: 7,
    storeName: '田边小铺', address: '莫干山路 31 号', distance: '1.1km', pickupStart: '17:30', pickupEnd: '20:00', image: photo('photo-1592924357228-91a4daadcfea'), cutoffLabel: '17:30 起取', status: 'active',
  },
  {
    id: 'offer-cake', name: '巴斯克芝士蛋糕', categoryId: 'dessert', description: '6 英寸切块装，表面烘烤色泽较深，口感细腻。', unit: '2 块 / 盒', price: 18, originalPrice: 38, stock: 4,
    storeName: '慢慢甜点', address: '学院路 104 号', distance: '1.3km', pickupStart: '18:00', pickupEnd: '21:00', image: photo('photo-1578985545062-69928b1d9587'), featured: true, cutoffLabel: '今日上新', status: 'active',
  },
  {
    id: 'offer-salad', name: '轻食蔬菜能量碗', categoryId: 'deli', description: '生菜、烤南瓜、鹰嘴豆与手作油醋汁，独立装盒。', unit: '1 份', price: 16.9, originalPrice: 32, stock: 6,
    storeName: '绿勺沙拉', address: '黄姑山路 50 号', distance: '1.5km', pickupStart: '18:00', pickupEnd: '20:00', image: photo('photo-1512621776951-a57141f2eefd'), cutoffLabel: '今日现做', status: 'active',
  },
  {
    id: 'offer-strawberry', name: '小份草莓酸奶杯', categoryId: 'dessert', description: '新鲜草莓与原味酸奶，建议取回后冷藏并尽快食用。', unit: '2 杯', price: 13.5, originalPrice: 28, stock: 2,
    storeName: '一口日光', address: '万塘路 120 号', distance: '1.8km', pickupStart: '19:00', pickupEnd: '21:00', image: photo('photo-1498557850523-fd3d118b962e'), cutoffLabel: '仅剩 2 份', status: 'active',
  },
  {
    id: 'offer-pasta', name: '番茄肉酱意面', categoryId: 'deli', description: '当日制作，酱汁与面条分装，到家简单加热即可。', unit: '1 份', price: 19.9, originalPrice: 35, stock: 4,
    storeName: '巷口厨房', address: '保俶路 61 号', distance: '2.0km', pickupStart: '18:30', pickupEnd: '20:30', image: photo('photo-1473093295043-cdd812d0e601'), cutoffLabel: '晚餐好选择', status: 'active',
  },
  {
    id: 'offer-carrots', name: '根茎蔬菜暖心包', categoryId: 'vegetable', description: '胡萝卜、土豆与洋葱约 1 kg / 袋，适合一锅炖菜。', unit: '1 kg / 袋', price: 11.9, originalPrice: 24, stock: 8,
    storeName: '田边小铺', address: '莫干山路 31 号', distance: '1.1km', pickupStart: '17:30', pickupEnd: '20:00', image: photo('photo-1598170845058-32b9d6a5da37'), cutoffLabel: '今日余量', status: 'active',
  },
  {
    id: 'offer-milk', name: '鲜牛乳双瓶装', categoryId: 'drink', description: '冷藏鲜牛乳 2 瓶，取货后请及时冷藏。', unit: '2 瓶', price: 14.8, originalPrice: 26, stock: 3,
    storeName: '奶与面包', address: '文一路 146 号', distance: '2.2km', pickupStart: '18:00', pickupEnd: '20:00', image: photo('photo-1563636619-e9143da7973b'), cutoffLabel: '冷藏取货', status: 'active',
  },
]
