<template>
  <div ref="pageRef" class="profile-page">
    <!-- Deep Civic Navy Identity Card -->
    <section class="profile-hero reveal-item">
      <div class="p-monogram">{{ (auth.user?.realName || '邻').slice(0, 1) }}</div>
      <div class="p-info">
        <h1 class="p-name">{{ shortName }}</h1>
        <p class="p-account num-tabular">账号：{{ auth.user?.username }}</p>
        <div class="role-pills">
          <span v-for="r in auth.roles" :key="r" class="r-pill">{{ roleLabel(r) }}</span>
          <span v-if="elderInfo?.gridName || auth.user?.gridId" class="r-pill">
            {{ elderInfo?.gridName ? elderInfo.gridName.replace(/（.*?）/g, '') : `第 ${auth.user?.gridId} 网格` }}
          </span>
        </div>
      </div>
    </section>

    <!-- Elder Health Record -->
    <section v-if="elderInfo" class="sheet-block reveal-item">
      <h2 class="card-title"><PhHeartbeat :size="18" weight="duotone" />社区健康档案</h2>
      <div class="info-list">
        <div class="ig-row">
          <span><PhMapPinLine :size="14" />居住地址</span>
          <strong>{{ elderInfo.gridName }} {{ elderInfo.buildingName }} {{ elderInfo.roomNo }}</strong>
        </div>
        <div class="ig-row">
          <span><PhPhoneCall :size="14" />紧急联系</span>
          <strong>{{ elderInfo.emergencyContactName || '社区网格员' }}（{{ elderInfo.emergencyContactPhone || '13800000002' }}）</strong>
        </div>
        <div class="ig-row">
          <span><PhShieldCheck :size="14" />健康备注</span>
          <strong>{{ elderInfo.chronicDiseases || '无特殊慢病记录' }}</strong>
        </div>
      </div>
    </section>

    <!-- Bound Family List -->
    <section v-if="(auth.isFamily || auth.isVolunteer) && boundList.length" class="sheet-block reveal-item">
      <h2 class="card-title"><PhUsersThree :size="18" weight="duotone" />已绑定亲属档案</h2>
      <div class="info-list">
        <div v-for="b in boundList" :key="b.bindId" class="bound-row">
          <div>
            <strong>{{ b.elder?.name }}（{{ b.relationType }}）</strong>
            <div class="meta">{{ b.elder?.gridName }} {{ b.elder?.buildingName }}</div>
          </div>
          <span class="status-inline" :class="b.bindStatus === 'APPROVED' ? 'ok' : 'warn'">
            {{ b.bindStatus === 'APPROVED' ? '已生效' : '审核中' }}
          </span>
        </div>
      </div>
    </section>

    <!-- Family Bind Application -->
    <section v-if="auth.isFamily || auth.isVolunteer" class="sheet-block reveal-item">
      <h2 class="card-title"><PhUserPlus :size="18" weight="duotone" />新增亲情绑定</h2>
      <p class="meta" style="margin-bottom: 10px">绑定后即可远程代父母预约助老服务与实时转赠时间币。</p>
      <van-field v-model="bindForm.elderName" required label="父母姓名" placeholder="如 张建国" class="clean-field" />
      <van-field v-model="bindForm.idCardLast4" label="身份证后 4 位" maxlength="4" placeholder="填后 4 位自动核验（如 1234）" class="clean-field" />
      <van-cell title="亲属关系" :border="false" class="clean-cell">
        <template #value>
          <van-radio-group v-model="bindForm.relationType" direction="horizontal">
            <van-radio name="子女">子女</van-radio>
            <van-radio name="配偶">配偶</van-radio>
            <van-radio name="其他亲属">其他</van-radio>
          </van-radio-group>
        </template>
      </van-cell>
      <van-button type="primary" block :loading="binding" class="action-btn" @click="submitBind">提交亲情绑定</van-button>
    </section>

    <div class="bottom-actions reveal-item">
      <van-button v-if="auth.canAccessAdmin" type="primary" plain block class="action-btn" @click="goPcWorkspace">
        <PhDesktop :size="17" style="margin-right: 6px; vertical-align: -3px" />
        {{ auth.isAdmin ? '进入 PC 老龄态势大屏' : '进入 PC 网格一线工作台' }}
      </van-button>
      <van-button type="danger" plain block class="action-btn logout-btn" @click="handleLogout">
        <PhSignOut :size="17" style="margin-right: 6px; vertical-align: -3px" />退出登录
      </van-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showSuccessToast, showFailToast } from 'vant'
import {
  PhDesktop,
  PhHeartbeat,
  PhMapPinLine,
  PhPhoneCall,
  PhShieldCheck,
  PhSignOut,
  PhUserPlus,
  PhUsersThree
} from '@phosphor-icons/vue'
import { elderApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { defaultHomeForAuth } from '@/router'
import { roleLabel } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'

const auth = useAuthStore()
const router = useRouter()
const { staggerReveal } = useMotionPreference()

const pageRef = ref<HTMLElement | null>(null)
const shortName = computed(() => String(auth.user?.realName || '用户').replace(/\(.*?\)/g, ''))
const binding = ref(false)
const boundList = ref<any[]>([])
const elderInfo = ref<any>(null)
const bindForm = reactive({ elderName: '', idCardLast4: '', relationType: '子女' })

function goPcWorkspace() {
  router.push(defaultHomeForAuth(auth))
}

async function loadProfileExtras() {
  if (auth.isFamily || auth.isVolunteer) {
    try {
      const bRes: any = await elderApi.myBoundElders()
      boundList.value = bRes.data || []
    } catch {}
  }
  if (auth.isElder) {
    try {
      const eRes: any = await elderApi.myProfile()
      elderInfo.value = eRes.data
    } catch {}
  }
}

async function submitBind() {
  const name = bindForm.elderName.trim()
  const last4 = bindForm.idCardLast4.trim()
  if (!name) {
    showFailToast({ message: '请输入父母姓名', position: 'bottom' })
    return
  }
  if (last4 && !/^[0-9Xx]{4}$/.test(last4)) {
    showFailToast({ message: '身份证后 4 位须为 4 位数字或 X', position: 'bottom' })
    return
  }
  binding.value = true
  try {
    const res: any = await elderApi.applyBind({
      elderName: name,
      idCardLast4: last4,
      relationType: bindForm.relationType
    })
    showSuccessToast(res.data?.bindStatus === 'APPROVED' ? '核验通过，亲情绑定已生效' : '已提交绑定，等待网格员审核')
    bindForm.elderName = ''
    bindForm.idCardLast4 = ''
    await loadProfileExtras()
  } catch {
  } finally {
    binding.value = false
  }
}

async function handleLogout() {
  await auth.logout()
  router.push('/login')
}

onMounted(async () => {
  await loadProfileExtras()
  await nextTick()
  staggerReveal(pageRef.value, '.reveal-item', { y: 12, duration: 0.44, stagger: 0.06 })
})
</script>

<style scoped>
.profile-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.profile-hero {
  background: linear-gradient(135deg, #13295c 0%, #1e40af 100%);
  color: #ffffff;
  border-radius: 16px;
  padding: 20px 18px;
  display: flex;
  align-items: center;
  gap: 14px;
  box-shadow: 0 10px 26px rgba(30, 64, 175, 0.22);
}

.p-monogram {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.25);
  color: #ffffff;
  font-size: 24px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.p-info {
  min-width: 0;
}

.p-name {
  margin: 0;
  font-size: 21px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.p-account {
  margin: 3px 0 0;
  font-size: 13px;
  color: rgba(219, 234, 254, 0.85);
}

.role-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.r-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  color: #fde68a;
}

.sheet-block {
  background: var(--bg-surface);
  border: 1px solid var(--line);
  border-radius: 15px;
  padding: 16px 18px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
}

.card-title {
  margin: 0 0 10px;
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 16px;
  font-weight: 700;
  color: var(--ink-primary);
}

.info-list {
  display: flex;
  flex-direction: column;
}

.ig-row {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line);
}

.ig-row:first-child {
  padding-top: 2px;
}

.ig-row:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.ig-row span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--text-sm);
  color: var(--ink-muted);
}

.ig-row strong {
  font-size: var(--text-body);
  color: var(--ink-primary);
  font-weight: 600;
}

.bound-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  padding: 11px 0;
  border-bottom: 1px solid var(--line);
}

.bound-row:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.clean-field {
  padding-left: 0 !important;
  padding-right: 0 !important;
}

.clean-cell {
  padding-left: 0 !important;
  padding-right: 0 !important;
  background: transparent !important;
}

.meta {
  font-size: var(--text-sm);
  color: var(--ink-muted);
  margin: 2px 0 0;
}

.bottom-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.action-btn {
  height: 46px;
  border-radius: 11px;
  font-weight: 700;
}

.logout-btn {
  color: #b91c1c !important;
  border-color: #f87171 !important;
  background: #fff5f5 !important;
}
</style>
