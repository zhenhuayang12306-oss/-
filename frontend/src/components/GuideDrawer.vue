<template>
  <el-drawer
    :model-value="modelValue"
    title="时邻 · 操作指引与分角色使用手册"
    size="480px"
    append-to-body
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="guide-body">
      <!-- 当前角色 3 步快速上手 -->
      <section class="guide-card is-highlight">
        <div class="guide-card-head">
          <span class="role-badge">{{ currentRoleMeta.badge }}</span>
          <h3>您当前的 3 步快速上手路线</h3>
        </div>
        <ol class="quick-steps">
          <li v-for="(s, idx) in currentRoleMeta.steps" :key="idx">
            <span class="step-no">{{ idx + 1 }}</span>
            <div>
              <strong>{{ s.title }}</strong>
              <p>{{ s.desc }}</p>
            </div>
          </li>
        </ol>
        <div v-if="showReplayTour" class="replay-bar">
          <el-button type="primary" size="default" @click="handleReplay">
            重新播放本页聚光灯交互导览
          </el-button>
        </div>
      </section>

      <!-- 全系统 5 角色分工速查（解决“居委会管理员 vs 网格员”职责混淆） -->
      <section class="guide-card">
        <h3 class="sec-title">五角色权责分工速查</h3>
        <div class="role-matrix">
          <div v-for="r in allRoles" :key="r.name" class="role-item">
            <div class="role-item-head">
              <strong>{{ r.name }}</strong>
              <span class="role-scope">{{ r.scope }}</span>
            </div>
            <p>{{ r.duty }}</p>
          </div>
        </div>
      </section>

      <!-- 高频常见问题解答 -->
      <section class="guide-card">
        <h3 class="sec-title">常见操作疑问解答</h3>
        <el-collapse accordion>
          <el-collapse-item title="1. 不会用智能手机的高龄老人怎么用这套系统？" name="1">
            由对应网格员上门登记建立「无手机健康档案」，系统会自动开通独立时间银行账户并发放月度社区公益补贴；平时由网格员或已审核绑定的子女代客下单，老人只需在家接受服务即可。
          </el-collapse-item>
          <el-collapse-item title="2. 居委会管理员和网格员有什么区别？" name="2">
            居委会管理员面向全社区 4 个网格，负责态势大屏监控、公益补贴发放、志愿者认证、算法权重配置以及<strong>异常工单的唯一资金终审</strong>；网格员严格锁定在自己负责的 1 个网格（3 栋楼），专注一线建档、代下单、异常现场核实上报与爱心驿站线下核销，形成双岗制衡。
          </el-collapse-item>
          <el-collapse-item title="3. 为什么有的工单完成后没有立刻发放时间币？" name="3">
            当系统检测到「地理围栏偏离超 200 米」「服务时长过短/超时」或「老人低星评价/申诉」时，风控引擎会自动暂停结算并拦截至异常队列，先由网格员现场核实说明，再由居委会管理员核查现场水印照片后裁定放行或驳回。
          </el-collapse-item>
          <el-collapse-item title="4. 在明亮的会议室或答辩教室怎么让大屏更清楚？" name="4">
            在全社区态势大屏右上角点击「日光政务」与「夜间指挥」可一键切换亮/暗双模式；点击「动效开 / 动效关」可随时暂停或开启雷达脉冲与轮播巡航。
          </el-collapse-item>
        </el-collapse>
      </section>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'

const props = withDefaults(defineProps<{
  modelValue: boolean
  showReplayTour?: boolean
}>(), {
  showReplayTour: true
})

const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'replay-tour'): void
}>()

const auth = useAuthStore()

const currentRoleMeta = computed(() => {
  if (auth.isAdmin) {
    return {
      badge: '居委会管理员 · 全局统筹',
      steps: [
        { title: '看态势大屏抓重点', desc: '在「全社区态势大屏」点击 4 个网格片区即可联动下钻，右侧待办队列一键直达异常单与待派单。' },
        { title: '审异常工单保资金安全', desc: '进入「异常工单终审」，查看现场水印照片与网格员提交的核实说明，裁定放行结算或驳回防刷单。' },
        { title: '配补贴规则与查审计日志', desc: '在「时间银行与驿站」管理物资库存与公益补贴；在「老人档案」申请明文查阅将自动留痕审计。' }
      ]
    }
  }
  if (auth.isGridWorker) {
    return {
      badge: '社区网格员 · 一线包片',
      steps: [
        { title: '看本网格 3 栋楼今日待办', desc: '登录后直达「本网格一线工作台」，掌握归属楼栋的无手机老人、待接急单与需核实异常单。' },
        { title: '上门建档、代下单与现场核实', desc: '为无手机老人建档或代下单；对触发风控的工单上门核实后点击「现场核实」填写说明，上报居委会终审。' },
        { title: '社区爱心驿站扫码核销发物资', desc: '在「爱心驿站线下核销」输入居民出示的 8 位核销码，核验无误后线下发放米面粮油等物资。' }
      ]
    }
  }
  if (auth.isVolunteer) {
    return {
      badge: '社区志愿者 · 接单履约',
      steps: [
        { title: '在公海任务池抢单', desc: '进入底部「任务池」挑选就近助老工单，接单后履约期间自动显示老人完整门牌与电话。' },
        { title: '上门围栏签入与水印签出', desc: '到达楼栋后点击签入校验地理围栏；完工后上传现场照片（后端自动加盖时间与网格水印）。' },
        { title: '赚取时间币与荣誉工时', desc: '老人确认好评后时间币实时入账，可转赠家中长辈或在社区爱心驿站兑换生活物资。' }
      ]
    }
  }
  return {
    badge: '居家老人 / 子女家属 · 便捷求助',
    steps: [
      { title: '开启超大字「长辈关怀模式」', desc: '点击移动端右上角「长辈关怀模式」，一键放大字号与按钮热区，看字不费力。' },
      { title: '两步发起助餐 / 陪诊 / 保洁预约', desc: '在首页点击对应服务卡片，选好时间即可下单，优先自动抵扣每月社区公益补贴额度。' },
      { title: '查看进度、完工照与亲情转赠', desc: '子女可在「时间银行」把自己的志愿时间币实时转赠给父母，并远程验收现场水印完工照。' }
    ]
  }
})

const allRoles = [
  { name: '居委会管理员', scope: '全社区 4 网格', duty: '全社区态势大屏、跨网格调度、异常工单唯一终审裁决、公益补贴与库存管理、志愿者认证与算法配置。' },
  { name: '社区网格员', scope: '锁定归属 1 网格', duty: '本网格一线工作台、无手机老人上门建档与代下单、亲情绑定初核、异常工单现场核实上报、爱心驿站核销。' },
  { name: '社区志愿者', scope: '公海接单 / 履约中可见明文', duty: '并发安全抢单、楼栋地理围栏上门签入、现场水印拍照签出、累计时间币与终身荣誉工时。' },
  { name: '子女 / 家属', scope: '已审核绑定长辈', duty: '远程代无手机父母发起助老预约、查看服务现场水印照、将个人时间币实时亲情转赠父母。' },
  { name: '居家老人', scope: '本人健康档案与账本', duty: '一键切换大字高对比「长辈关怀模式」、两步预约居家助老服务、消耗公益补贴并评价服务。' }
]

function handleReplay() {
  emit('update:modelValue', false)
  emit('replay-tour')
}
</script>

<style scoped>
.guide-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding-bottom: 16px;
}

.guide-card {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 16px 18px;
}

.guide-card.is-highlight {
  background: #eff6ff;
  border-color: #bfdbfe;
}

.guide-card-head {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 12px;
}

.role-badge {
  align-self: flex-start;
  font-size: 12px;
  font-weight: 700;
  color: #1e40af;
  background: #dbeafe;
  padding: 2px 10px;
  border-radius: 999px;
}

.guide-card h3,
.sec-title {
  margin: 0 0 12px;
  font-size: 15.5px;
  font-weight: 700;
  color: #0f172a;
}

.guide-card-head h3 {
  margin: 0;
}

.quick-steps {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.quick-steps li {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.step-no {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #1e40af;
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 2px;
}

.quick-steps strong {
  display: block;
  font-size: 14px;
  color: #0f172a;
}

.quick-steps p {
  margin: 3px 0 0;
  font-size: 13px;
  color: #475569;
  line-height: 1.55;
}

.replay-bar {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #bfdbfe;
}

.role-matrix {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.role-item {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 10px 12px;
}

.role-item-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}

.role-item-head strong {
  font-size: 13.5px;
  color: #0f172a;
}

.role-scope {
  font-size: 11.5px;
  font-weight: 600;
  color: #1e40af;
  background: #eff6ff;
  padding: 1px 8px;
  border-radius: 999px;
}

.role-item p {
  margin: 0;
  font-size: 12.5px;
  color: #475569;
  line-height: 1.5;
}
</style>
