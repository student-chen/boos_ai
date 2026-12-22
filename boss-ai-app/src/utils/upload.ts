import { getAccessToken } from '@/utils/request'

const baseURL = (import.meta.env.VITE_API_BASE_URL as string) || ''

export interface UploadedFile {
  fileId: number | string
  fileKey?: string
  objectKey: string
  fileName: string
  fileType: string
  mimeType?: string
  size: number
  bizType: string
  bucket?: string
  isPublic?: boolean
  url?: string
}

export function uploadFile(filePath: string, bizType: string): Promise<UploadedFile> {
  return new Promise((resolve, reject) => {
    const header: Record<string, string> = { 'X-Client': 'app' }
    const token = getAccessToken()
    if (token) header['Authorization'] = `Bearer ${token}`
    uni.uploadFile({
      url: baseURL + '/api/file/v1/upload',
      filePath,
      name: 'file',
      header,
      formData: { bizType },
      success: (res: any) => {
        let body: any = res?.data
        if (typeof body === 'string') {
          try {
            body = JSON.parse(body)
          } catch {
            body = null
          }
        }
        if (body && (body.code === 0 || body.code === 200) && body.data) {
          resolve(body.data as UploadedFile)
          return
        }
        const msg = (body && body.message) || `上传失败（HTTP ${res?.statusCode || '未知'}）`
        uni.showToast({ title: msg, icon: 'none' })
        reject(Object.assign(new Error(msg), { code: body?.code }))
      },
      fail: (err: any) => {
        uni.showToast({ title: '文件上传失败，请检查网络后重试', icon: 'none' })
        reject(err)
      }
    })
  })
}
