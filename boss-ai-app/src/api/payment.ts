import { request } from '@/utils/request'

export const paymentApi = {
  packages(params?: { userType?: number; packageType?: number; includeOff?: number }) {
    return request<any>({ url: '/api/payment/v1/packages', method: 'GET', data: params })
  },
  packageDetail(id: any) {
    return request<any>({ url: `/api/payment/v1/packages/${id}`, method: 'GET' })
  },
  createOrder(data: { packageId: any; quantity: number; payChannel: number }, idempotencyKey: string) {
    return request<any>({
      url: '/api/payment/v1/orders',
      method: 'POST',
      data,
      header: { 'Idempotency-Key': idempotencyKey }
    })
  },
  orderDetail(orderNo: string) {
    return request<any>({ url: `/api/payment/v1/orders/${orderNo}`, method: 'GET' })
  },
  cancelOrder(orderNo: string) {
    return request<any>({ url: `/api/payment/v1/orders/${orderNo}/cancel`, method: 'POST', data: {} })
  },
  payResult(orderNo: string) {
    return request<any>({ url: `/api/payment/v1/orders/${orderNo}/pay-result`, method: 'GET' })
  },
  myOrders(params: { status?: number; userRole?: number; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/payment/v1/me/orders', method: 'GET', data: params })
  },
  membership(params?: { userRole?: number }) {
    return request<any>({ url: '/api/payment/v1/me/membership', method: 'GET', data: params })
  },
  assets(params?: { userRole?: number }) {
    return request<any>({ url: '/api/payment/v1/me/assets', method: 'GET', data: params })
  },
  assetLogs(params: { assetType?: number; userRole?: number; pageNum?: number; pageSize?: number }) {
    return request<any>({ url: '/api/payment/v1/me/asset-logs', method: 'GET', data: params })
  },
  mockCallback(orderNo: string, result: 'success' | 'fail') {
    return request<any>({ url: '/api/payment/v1/callback/mock', method: 'POST', data: { orderNo, result }, auth: false })
  }
}

export function idempotencyKey() {
  return `app-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}
