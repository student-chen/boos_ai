<script setup lang="ts">
import { onLaunch, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { useChatStore } from '@/stores/chat'
import { useNoticeStore } from '@/stores/notice'

onLaunch(() => {
  // 应用启动：后续可在此校验登录态 / 拉取配置
})
onShow(() => {
  const user = useUserStore()
  if (!user.token) return
  try {
    useChatStore().connect(user.token)
  } catch {
    /* ignore */
  }
  try {
    useNoticeStore().refresh()
  } catch {
    /* ignore */
  }
  if (!user.me) {
    user
      .fetchMe()
      .then(() => user.syncPushDevice())
      .catch(() => undefined)
  } else {
    user.syncPushDevice()
  }
})
</script>

<style>
page {
  background-color: #f2f6f7;
  color: #1f2d2f;
  font-size: 28rpx;
  line-height: 1.5;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

/* BOSS 风格原生按钮统一 */
button,
uni-button {
  border-radius: 16rpx;
  font-weight: 600;
  line-height: 2.6;
}
button::after,
uni-button::after { border: none; }
button[type='primary'],
uni-button[type='primary'],
button.uni-button--primary {
  background: linear-gradient(135deg, #35d6c9 0%, #0aa59c 100%) !important;
  color: #fff !important;
  border: none !important;
  box-shadow: 0 10rpx 24rpx rgba(10, 165, 156, 0.24);
}
button[type='primary'][plain],
uni-button[type='primary'][plain],
button.uni-button--primary.uni-button--plain {
  background: #eefaf9 !important;
  color: #07857f !important;
  border: 1rpx solid #b8e8e4 !important;
  box-shadow: none;
}
button[type='warn'],
uni-button[type='warn'],
button.uni-button--warn {
  background: #fff !important;
  color: #e88012 !important;
  border: 1rpx solid #f2d3b1 !important;
  box-shadow: none;
}
button[disabled],
uni-button[disabled] {
  opacity: 0.55;
}
input::placeholder,
textarea::placeholder,
.uni-input-placeholder,
.uni-textarea-placeholder {
  color: #a3b3b4;
}
</style>
