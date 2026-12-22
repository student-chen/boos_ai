import { onMounted, reactive, ref } from 'vue'

export function cleanParams(obj: Record<string, any>): Record<string, any> {
  const out: Record<string, any> = {}
  for (const k of Object.keys(obj || {})) {
    const v = obj[k]
    if (v !== '' && v !== null && v !== undefined) out[k] = v
  }
  return out
}

export function useList<T = any>(fetcher: (params: any) => Promise<any>, initial: Record<string, any> = {}, auto = true) {
  const list = ref<T[]>([])
  const total = ref(0)
  const loading = ref(false)
  const query = reactive<Record<string, any>>({ pageNum: 1, pageSize: 10, ...initial })

  async function load() {
    loading.value = true
    try {
      const data: any = await fetcher(cleanParams(query))
      list.value = (data && data.list) || []
      total.value = Number((data && data.total) || 0)
    } finally {
      loading.value = false
    }
  }

  function search() {
    query.pageNum = 1
    load()
  }

  function reset() {
    Object.keys(query).forEach((k) => delete query[k])
    Object.assign(query, { pageNum: 1, pageSize: 10, ...initial })
    load()
  }

  if (auto) onMounted(load)

  return { list, total, loading, query, load, search, reset }
}
