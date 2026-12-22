<template>
  <el-dialog
    :model-value="modelValue"
    :title="step === 'confirm' ? '确认订单' : '订单已创建'"
    width="540px"
    :close-on-click-modal="false"
    destroy-on-close
    @update:model-value="onVisibleChange"
    @closed="onClosed"
  >
    <template v-if="step === 'confirm' && pkg">
      <div class="pkg-head">
        <div class="pkg-name">{{ pkg.name }}</div>
        <el-tag size="small" effect="plain">{{ pkg.userTypeText || (pkg.userType === 2 ? '招聘者' : '求职者') }} · {{ pkg.packageTypeText || packageTypeText(pkg.packageType) }}</el-tag>
      </div>
      <div class="pkg-desc">{{ pkg.description || '—' }}</div>

      <el-descriptions :column="2" border size="small" class="pkg-table">
        <el-descriptions-item label="单价">¥{{ yuan(pkg.price) }}</el-descriptions-item>
        <el-descriptions-item label="原价">
          <span :class="{ origin: pkg.originalPrice && pkg.originalPrice > pkg.price }">¥{{ yuan(pkg.originalPrice || pkg.price) }}</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="pkg.durationDays" label="有效期">{{ pkg.durationDays }} 天</el-descriptions-item>
        <el-descriptions-item label="购买数量">
          <el-input-number v-model="quantity" :min="1" :max="99" size="small" />
        </el-descriptions-item>
      </el-descriptions>

      <div v-if="grantTagList.length" class="grant-tags">
        <el-tag v-for="t in grantTagList" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
      </div>

      <div class="sub-title">支付方式</div>
      <el-radio-group v-model="payChannel" class="channel-group">
        <el-radio v-for="c in PAY_CHANNELS" :key="c.value" :value="c.value" :disabled="c.disabled" border class="channel-item">
          <div class="channel-main">
            <div class="channel-name">{{ c.label }}</div>
            <div class="channel-desc">{{ c.desc }}</div>
          </div>
        </el-radio>
      </el-radio-group>

      <div class="total-row">
        <span>应付金额</span>
        <span class="amount">¥{{ yuan(totalCents) }}</span>
      </div>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="演示环境使用 Mock 支付：提交订单后进入收银台，点击「模拟支付成功」即可完成支付并发放权益。"
        style="margin-top: 14px"
      />
    </template>

    <template v-else-if="step === 'created' && order">
      <div class="created-head">
        <div class="created-badge">✓</div>
        <div>
          <div class="created-title">订单创建成功</div>
          <div class="created-sub">订单号：{{ order.orderNo }}</div>
        </div>
      </div>
      <div class="created-info">
        <div class="info-row"><span>商品</span><b>{{ order.packageName }}</b></div>
        <div class="info-row"><span>数量</span><b>{{ order.quantity }}</b></div>
        <div class="info-row"><span>应付金额</span><b class="amount">¥{{ yuan(order.payAmount) }}</b></div>
        <div class="info-row"><span>支付方式</span><b>{{ order.payChannelText || channelText(order.payChannel) }}</b></div>
        <div class="info-row"><span>支付截止</span><b>{{ shortTime(order.expireAt) }}</b></div>
      </div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="订单已创建，请点击下方「前往收银台支付」，在 Mock 收银台完成模拟支付。"
        style="margin-top: 14px"
      />
    </template>

    <template #footer>
      <template v-if="step === 'confirm'">
        <el-button @click="close">取消</el-button>
        <el-button type="primary" :loading="submitting" :disabled="!pkg || pkg.purchasable === false" @click="submit">提交订单</el-button>
      </template>
      <template v-else>
        <el-button @click="step = 'confirm'">返回</el-button>
        <el-button type="primary" :loading="going" @click="goCashier">前往收银台支付</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { paymentApi } from '@/api'
import { PAY_CHANNELS, channelText, grantTags, packageTypeText, shortTime, yuan } from '@/utils/pay'

const props = defineProps<{ modelValue: boolean; pkg: any | null }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const route = useRoute()
const router = useRouter()

const step = ref<'confirm' | 'created'>('confirm')
const quantity = ref(1)
const payChannel = ref(5)
const submitting = ref(false)
const going = ref(false)
const order = ref<any>(null)

const grantTagList = computed(() => grantTags(props.pkg?.grantConfig))
const totalCents = computed(() => Number(props.pkg?.price || 0) * quantity.value)

function reset() {
  step.value = 'confirm'
  quantity.value = 1
  payChannel.value = 5
  submitting.value = false
  going.value = false
  order.value = null
}

watch(
  () => props.modelValue,
  (v) => {
    if (v) reset()
  }
)
watch(
  () => props.pkg?.id,
  () => {
    if (props.modelValue) reset()
  }
)

function onVisibleChange(v: boolean) {
  emit('update:modelValue', v)
}

function onClosed() {
  reset()
}

function close() {
  emit('update:modelValue', false)
}

function idempotencyKey() {
  return `web-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

async function submit() {
  if (!props.pkg || submitting.value) return
  submitting.value = true
  try {
    const data = await paymentApi.createOrder(
      { packageId: props.pkg.id, quantity: quantity.value, payChannel: payChannel.value },
      idempotencyKey()
    )
    order.value = data
    step.value = 'created'
  } catch {
    /* 错误提示由 request 拦截器统一处理 */
  } finally {
    submitting.value = false
  }
}

async function goCashier() {
  const orderNo = order.value?.orderNo
  if (!orderNo || going.value) return
  going.value = true
  const redirect = route.fullPath
  const role = props.pkg?.userType === 2 ? 'recruiter' : 'seeker'
  try {
    emit('update:modelValue', false)
    await router.push({ path: '/pay/mock', query: { orderNo, redirect, role } })
  } finally {
    going.value = false
  }
}
</script>

<style scoped>
.pkg-head { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.pkg-name { font-size: 16px; font-weight: 600; }
.pkg-desc { color: #909399; font-size: 13px; margin-top: 6px; line-height: 1.6; }
.pkg-table { margin-top: 14px; }
.origin { color: #909399; text-decoration: line-through; }
.grant-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }
.sub-title { font-weight: 600; margin: 16px 0 10px; }
.channel-group { display: flex; flex-direction: column; gap: 8px; width: 100%; }
.channel-item { width: 100%; margin-right: 0; height: auto; padding: 10px 12px; align-items: center; }
.channel-item :deep(.el-radio__label) { flex: 1; padding-left: 10px; }
.channel-main { display: flex; flex-direction: column; gap: 2px; }
.channel-name { font-size: 14px; color: #303133; }
.channel-desc { font-size: 12px; color: #909399; line-height: 1.4; }
.total-row { display: flex; align-items: baseline; justify-content: space-between; margin-top: 16px; padding-top: 12px; border-top: 1px dashed #ebeef5; }
.amount { color: #ff6b00; font-size: 20px; font-weight: 700; }
.created-head { display: flex; align-items: center; gap: 12px; }
.created-badge { width: 40px; height: 40px; border-radius: 50%; background: #67c23a; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 700; }
.created-title { font-size: 16px; font-weight: 600; }
.created-sub { color: #909399; font-size: 13px; margin-top: 4px; }
.created-info { margin-top: 16px; border: 1px solid #ebeef5; border-radius: 8px; padding: 4px 14px; }
.info-row { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px dashed #ebeef5; font-size: 14px; }
.info-row:last-child { border-bottom: none; }
.info-row span { color: #909399; }
</style>
