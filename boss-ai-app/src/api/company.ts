import { request } from '@/utils/request'

export const companyApi = {
  mine() {
    return request<any>({ url: '/api/user/v1/companies/mine', method: 'GET' })
  },
  profile() {
    return request<any>({ url: '/api/user/v1/companies/mine/profile', method: 'GET' })
  },
  updateProfile(data: any) {
    return request<any>({ url: '/api/user/v1/companies/mine/profile', method: 'PUT', data })
  },
  submitVerify(data: any) {
    return request<any>({ url: '/api/user/v1/companies/mine/verify', method: 'POST', data })
  },
  team() {
    return request<any>({ url: '/api/user/v1/companies/mine/team', method: 'GET' })
  },
  invite(data: { phone: string; memberRole: number; realName: string; positionTitle?: string }) {
    return request<any>({ url: '/api/user/v1/companies/mine/members/invite', method: 'POST', data })
  },
  updateRole(memberId: string, memberRole: number) {
    return request<any>({ url: `/api/user/v1/companies/mine/members/${memberId}`, method: 'PUT', data: { memberRole } })
  },
  removeMember(memberId: string) {
    return request<any>({ url: `/api/user/v1/companies/mine/members/${memberId}`, method: 'DELETE' })
  },
  transferAdmin(userId: string) {
    return request<any>({ url: '/api/user/v1/companies/mine/transfer-admin', method: 'POST', data: { userId } })
  }
}

export const TEAM_ROLE_OPTIONS = [
  { value: 2, label: 'HR' },
  { value: 3, label: '面试官' }
]

export function teamRoleText(role: any) {
  switch (Number(role)) {
    case 1: return '企业管理员'
    case 2: return 'HR'
    case 3: return '面试官'
    default: return ''
  }
}
