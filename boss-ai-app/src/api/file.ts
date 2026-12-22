import { request } from '@/utils/request'

export const fileApi = {
  fileUrl(fileId: string | number) {
    return request<any>({ url: `/api/file/v1/files/${fileId}/url`, method: 'GET' })
  },
  remove(fileId: string | number) {
    return request<any>({ url: `/api/file/v1/files/${fileId}`, method: 'DELETE' })
  }
}
