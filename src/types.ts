export type CategoryId = 'fruit' | 'vegetable' | 'bakery' | 'dessert' | 'deli' | 'drink' | (string & {})
export type OrderStatus = 'pending' | 'ready' | 'completed' | 'cancelled' | 'rejected' | 'expired'
export type MerchantStatus = 'none' | 'pending' | 'approved' | 'revision'

export interface FoodCategory {
  id: CategoryId
  name: string
  description: string
}

export interface FoodOffer {
  id: string
  name: string
  categoryId: CategoryId
  description: string
  unit: string
  price: number
  originalPrice: number
  stock: number
  storeName: string
  address: string
  distance: string
  pickupStart: string
  pickupEnd: string
  image: string
  featured?: boolean
  surprise?: boolean
  cutoffLabel: string
  status: 'active' | 'draft' | 'hidden'
}

export interface CartLine {
  offerId: string
  quantity: number
}

export interface PickupOrderLine {
  offerId: string
  name: string
  unit: string
  price: number
  quantity: number
  image: string
}

export interface PickupOrder {
  id: string
  code: string
  storeName: string
  address: string
  pickupStart: string
  pickupEnd: string
  createdAt: string
  status: OrderStatus
  lines: PickupOrderLine[]
}

export interface MerchantApplication {
  id: string
  shopName: string
  contactName: string
  phone: string
  categoryId: CategoryId
  address: string
  status: MerchantStatus
  note: string
  submittedAt: string
}

export interface ToastMessage {
  id: number
  message: string
  tone: 'success' | 'info' | 'error'
}
