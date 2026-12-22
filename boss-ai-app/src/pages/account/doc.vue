<template>
  <view class="page">
    <view class="card">
      <text class="doc-title">{{ doc.title }}</text>
      <text class="doc-updated">{{ doc.updatedAt }}</text>
      <view class="divider"></view>
      <text class="doc-intro">{{ doc.intro }}</text>
      <view v-for="(s, i) in doc.sections" :key="i" class="sec">
        <text class="sec-title">{{ s.title }}</text>
        <text class="sec-text">{{ s.text }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'

interface DocSection {
  title: string
  text: string
}
interface DocItem {
  title: string
  updatedAt: string
  intro: string
  sections: DocSection[]
}

const DOCS: Record<string, DocItem> = {
  agreement: {
    title: '用户服务协议',
    updatedAt: '更新日期：2026-12-19',
    intro: '欢迎使用 BOSS AI 直聘（以下简称“本平台”）。在使用本平台提供的职位搜索、在线沟通、简历投递、招聘管理等服务前，请仔细阅读并同意本协议。',
    sections: [
      {
        title: '一、账号注册与使用',
        text: '你应使用真实、有效的手机号注册账号，并妥善保管账号密码。因个人保管不善导致的账号风险由用户自行承担。招聘者账号需完成企业认证后方可发布职位。'
      },
      {
        title: '二、用户行为规范',
        text: '用户不得发布虚假职位、虚假简历、违法违规或侵犯他人合法权益的信息；不得利用平台从事骚扰、欺诈、传销等行为。平台有权对违规内容进行处理，情节严重的将限制或终止账号使用。'
      },
      {
        title: '三、服务内容',
        text: '平台提供求职招聘信息撮合、在线沟通、面试管理、会员增值等服务。部分增值服务需付费购买，具体以页面展示为准。虚拟商品与会员权益的退款规则以购买页面说明为准。'
      },
      {
        title: '四、隐私保护',
        text: '平台重视用户隐私，个人信息的收集、使用与保护规则详见《隐私政策》。未经用户同意，平台不会向无关第三方披露可识别个人身份的信息。用户可在设置中管理简历可见范围、屏蔽企业与通知偏好。'
      },
      {
        title: '五、免责声明',
        text: '平台对用户自行发布的职位与简历信息的真实性尽到合理审核义务，但不对因用户自身原因或第三方原因造成的损失承担责任。用户应自行判断并核实相关信息。'
      },
      {
        title: '六、协议变更',
        text: '平台有权根据业务需要更新本协议，更新后将在平台内公示。继续使用本平台即视为同意更新后的协议。'
      }
    ]
  },
  privacy: {
    title: '隐私政策',
    updatedAt: '更新日期：2026-12-19',
    intro: 'BOSS AI 直聘（以下简称“我们”）深知个人信息对你的重要性，并会尽全力保护你的个人信息安全。本隐私政策说明我们如何收集、使用、存储和保护你的个人信息。',
    sections: [
      {
        title: '一、我们收集的信息',
        text: '1. 账号信息：手机号、昵称、头像等；2. 求职信息：简历内容、求职意向、教育与工作经历、附件简历；3. 招聘信息：企业名称、认证资料、招聘者信息、发布的职位；4. 使用信息：浏览记录、搜索历史、沟通消息、设备与日志信息。'
      },
      {
        title: '二、信息的使用',
        text: '我们使用上述信息为你提供职位推荐、在线沟通、简历投递、面试安排、消息通知与安全保障等服务。经你授权或为履行法定义务的除外，我们不会将个人信息用于其他目的。'
      },
      {
        title: '三、信息的共享与披露',
        text: '仅在你主动投递简历或发起沟通后，招聘者才可查看你的简历与联系方式；你可随时在账号设置中调整简历可见性、隐藏活跃状态或屏蔽特定企业。实名信息经加密存储，仅用于身份核验。'
      },
      {
        title: '四、你的权利',
        text: '你有权查询、更正、删除你的个人信息，有权撤回授权同意、注销账号。注销申请提交后有 7 天冷静期，冷静期内可撤销；生效后我们将停止为你提供服务并按规定处理你的个人信息。'
      },
      {
        title: '五、信息安全',
        text: '我们采用加密传输、加密存储、访问控制、去标识化等技术措施保障你的信息安全，并建立数据安全管理制度。'
      },
      {
        title: '六、联系我们',
        text: '如对本隐私政策有任何疑问、意见或建议，可通过“帮助中心-意见反馈”与我们联系，我们会尽快处理你的请求。'
      }
    ]
  }
}

const type = ref('agreement')
const doc = computed<DocItem>(() => DOCS[type.value] || DOCS.agreement)

onLoad((options: any) => {
  const t = String(options?.type || 'agreement')
  type.value = t === 'privacy' ? 'privacy' : 'agreement'
  uni.setNavigationBarTitle({ title: doc.value.title })
})
</script>

<style scoped>
.page { padding: 24rpx 24rpx 80rpx; }
.card { background: #fff; border-radius: 16rpx; padding: 32rpx 28rpx; }
.doc-title { display: block; font-size: 36rpx; font-weight: 700; color: #1f2d2f; }
.doc-updated { display: block; margin-top: 10rpx; font-size: 23rpx; color: #8fa2a3; }
.divider { height: 1rpx; background: #edf4f4; margin: 24rpx 0; }
.doc-intro { display: block; font-size: 27rpx; color: #5f7375; line-height: 1.8; }
.sec { margin-top: 28rpx; }
.sec-title { display: block; font-size: 29rpx; font-weight: 600; color: #1f2d2f; }
.sec-text { display: block; margin-top: 12rpx; font-size: 27rpx; color: #5f7375; line-height: 1.8; }
</style>
