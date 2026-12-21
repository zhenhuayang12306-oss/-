<template>
  <div
    ref="rootRef"
    class="desk-root"
    :data-mode="isLight ? 'light' : 'dark'"
    :class="{ 'is-motion-paused': !motionEnabled }"
  >
    <div class="desk-shell">
      <!-- 顶栏：传统政务一网统管指挥条 -->
      <header class="desk-header bento-surface">
        <div class="brand-cluster">
          <router-link to="/portal" class="desk-wordmark" aria-label="返回时邻门户首页">时邻</router-link>
          <span class="brand-divider" aria-hidden="true"></span>
          <div class="brand-title-wrap">
            <h1>社区老龄互助一网统管态势台</h1>
            <span class="live-status-chip" role="status">
              <span class="radar-dot" aria-hidden="true">
                <i class="radar-ring"></i>
                <i class="radar-core"></i>
              </span>
              实时监测中
            </span>
            <button
              v-if="selectedGridName"
              type="button"
              class="scope-pill"
              @click="selectGrid(undefined)"
            >
              下钻：{{ selectedGridName.replace('阳光社区', '') }} ×
            </button>
          </div>
        </div>

        <div class="header-controls" data-tour="dash-controls">
          <div class="select-wrap">
            <label for="desk-grid-filter" class="sr-only">按社区网格筛选</label>
            <select
              id="desk-grid-filter"
              v-model="selectedGridId"
              class="desk-select"
              :disabled="loading"
              @change="loadAll(false)"
            >
              <option :value="undefined">全社区（4个网格）</option>
              <option v-for="g in grids" :key="g.id" :value="g.id">
                {{ g.gridName }}
              </option>
            </select>
          </div>

          <!-- 一键操作指引与手册入口 -->
          <button
            type="button"
            class="desk-btn desk-btn--icon"
            title="重播大屏聚光灯新手导览或查看手册"
            @click="guideOpen = true"
          >
            <PhQuestion :size="15" weight="bold" aria-hidden="true" />
            <span>操作指引</span>
          </button>

          <!-- 一键动效总开关（遵循 UX 动效可控红线） -->
          <button
            type="button"
            class="desk-btn desk-btn--icon"
            :aria-pressed="motionEnabled"
            :title="motionEnabled ? '点击暂停全部动态效果' : '点击开启动态效果'"
            @click="toggleMotion"
          >
            <PhPause v-if="motionEnabled" :size="15" weight="bold" aria-hidden="true" />
            <PhPlay v-else :size="15" weight="bold" aria-hidden="true" />
            <span>{{ motionEnabled ? '动效开' : '动效关' }}</span>
          </button>

          <div class="mode-switch" role="group" aria-label="大屏色彩模式">
            <button
              type="button"
              class="mode-btn"
              :class="{ 'is-active': isLight }"
              :aria-pressed="isLight"
              @click="setLight(true)"
            >
              <PhSun :size="14" weight="bold" aria-hidden="true" />
              <span>日光政务</span>
            </button>
            <button
              type="button"
              class="mode-btn"
              :class="{ 'is-active': !isLight }"
              :aria-pressed="!isLight"
              @click="setLight(false)"
            >
              <PhMoon :size="14" weight="bold" aria-hidden="true" />
              <span>夜间指挥</span>
            </button>
          </div>

          <button
            type="button"
            class="desk-btn desk-btn--icon"
            :disabled="loading"
            :aria-busy="loading"
            @click="loadAll(true)"
          >
            <PhArrowsClockwise
              :size="15"
              weight="bold"
              :class="{ 'is-spinning': loading }"
              aria-hidden="true"
            />
            <span>{{ loading ? '同步中' : '刷新数据' }}</span>
          </button>

          <!-- M3: GSAP 弹性磁吸主操作按钮 -->
          <button
            ref="magneticBtnRef"
            type="button"
            class="desk-btn desk-btn--primary"
            @mousemove="onMagneticMove"
            @mouseleave="onMagneticLeave"
            @click="$router.push('/admin/elders')"
          >
            <span>进入管理后台</span>
            <PhArrowUpRight :size="15" weight="bold" aria-hidden="true" />
          </button>
        </div>
      </header>

      <!-- 错误兜底态 -->
      <div v-if="loadError" class="desk-error" role="alert">
        <div class="error-left">
          <PhWarningCircle :size="18" weight="fill" aria-hidden="true" />
          <span>{{ loadError }}</span>
        </div>
        <button type="button" class="desk-btn" @click="loadAll(true)">重新加载</button>
      </div>

      <main class="desk-main" :class="{ 'is-refreshing': loading && initialized }">
        <!-- 第一层：S1 便当盒 4 列动态 KPI 带（M1 数字滚动计数 + 入场波浪错峰 + M3 悬浮微抬） -->
        <section class="kpi-grid" aria-label="核心运行指标" data-tour="dash-kpi">
          <button
            type="button"
            class="bento-card kpi-card kpi-card--action"
            @click="$router.push('/admin/elders')"
          >
            <div class="kpi-top">
              <div class="kpi-title-row">
                <span class="icon-badge icon-badge--blue" aria-hidden="true">
                  <PhUsers :size="18" weight="duotone" />
                </span>
                <span class="kpi-label">社区在册老人</span>
              </div>
              <span class="state-tag state-tag--blue">前往档案库 ↗</span>
            </div>
            <div class="kpi-figure">
              <span v-if="!initialized && loading" class="skel-shimmer skel-num" aria-hidden="true"></span>
              <template v-else>{{ animatedKpi.totalElders }}<small>人</small></template>
            </div>
            <dl class="kpi-meta">
              <div>
                <dt>重点独居失能</dt>
                <dd>{{ overview.focusElders ?? 0 }} 人</dd>
              </div>
              <div>
                <dt>无手机档案</dt>
                <dd>{{ overview.noPhoneElders ?? 0 }} 人</dd>
              </div>
            </dl>
          </button>

          <button
            type="button"
            class="bento-card kpi-card kpi-card--action"
            @click="$router.push('/admin/orders?status=PENDING')"
          >
            <div class="kpi-top">
              <div class="kpi-title-row">
                <span class="icon-badge icon-badge--warn" aria-hidden="true">
                  <PhClock :size="18" weight="duotone" />
                </span>
                <span class="kpi-label">公海待接单</span>
              </div>
              <span
                class="state-tag"
                :class="(overview.poolOrders ?? 0) > 0 ? 'state-tag--warn' : 'state-tag--green'"
              >
                {{ (overview.poolOrders ?? 0) > 0 ? '待派单' : '已清零' }}
              </span>
            </div>
            <div class="kpi-figure">
              <span v-if="!initialized && loading" class="skel-shimmer skel-num" aria-hidden="true"></span>
              <template v-else>{{ animatedKpi.poolOrders }}<small>单</small></template>
            </div>
            <dl class="kpi-meta">
              <div>
                <dt>平均响应</dt>
                <dd>{{ overview.avgResponseMinutes ?? 0 }} 分钟</dd>
              </div>
              <div>
                <dt>快捷调度</dt>
                <dd class="kpi-link-text">前往智能派单</dd>
              </div>
            </dl>
          </button>

          <button
            type="button"
            class="bento-card kpi-card kpi-card--action"
            @click="$router.push('/admin/reviews')"
          >
            <div class="kpi-top">
              <div class="kpi-title-row">
                <span class="icon-badge icon-badge--danger" aria-hidden="true">
                  <PhShieldWarning :size="18" weight="duotone" />
                </span>
                <span class="kpi-label">异常风控待复核</span>
              </div>
              <span
                class="state-tag"
                :class="(overview.pendingReviewOrders ?? 0) > 0 ? 'state-tag--danger' : 'state-tag--green'"
              >
                <i v-if="(overview.pendingReviewOrders ?? 0) > 0" class="mini-pulse-dot" aria-hidden="true"></i>
                {{ (overview.pendingReviewOrders ?? 0) > 0 ? '需人工核验' : '无异常' }}
              </span>
            </div>
            <div class="kpi-figure">
              <span v-if="!initialized && loading" class="skel-shimmer skel-num" aria-hidden="true"></span>
              <template v-else>{{ animatedKpi.pendingReviewOrders }}<small>单</small></template>
            </div>
            <dl class="kpi-meta">
              <div>
                <dt>准时履约率</dt>
                <dd>{{ sla.onTimeRate ?? 0 }}%</dd>
              </div>
              <div>
                <dt>风控拦截率</dt>
                <dd>{{ sla.anomalyInterceptRate ?? 0 }}%</dd>
              </div>
            </dl>
          </button>

          <button
            type="button"
            class="bento-card kpi-card kpi-card--action"
            @click="$router.push('/admin/timebank')"
          >
            <div class="kpi-top">
              <div class="kpi-title-row">
                <span class="icon-badge icon-badge--green" aria-hidden="true">
                  <PhCoins :size="18" weight="duotone" />
                </span>
                <span class="kpi-label">时间银行流通总量</span>
              </div>
              <span class="state-tag state-tag--green">前往驿站 ↗</span>
            </div>
            <div class="kpi-figure">
              <span v-if="!initialized && loading" class="skel-shimmer skel-num" aria-hidden="true"></span>
              <template v-else>{{ formatNum(animatedKpi.totalCirculatingCoins) }}<small>币</small></template>
            </div>
            <dl class="kpi-meta">
              <div>
                <dt>累计志愿工时</dt>
                <dd>{{ overview.totalVolunteerHours ?? 0 }} h</dd>
              </div>
              <div>
                <dt>服务满意度</dt>
                <dd>{{ sla.avgSatisfaction ?? 4.85 }} 星</dd>
              </div>
            </dl>
          </button>
        </section>

        <!-- 第二层：7:5 便当盒（左 G1 交互空间热力矩阵 + M2 Flip 下钻；右 M4 自动巡航待办队列） -->
        <section class="desk-mid" aria-label="空间网格态势与实时风控待办">
          <article class="bento-card spatial-bento" data-tour="dash-spatial">
            <div class="card-head">
              <div class="head-left">
                <span class="head-icon" aria-hidden="true">
                  <PhMapTrifold :size="19" weight="duotone" />
                </span>
                <div>
                  <h2>社区四网格与 12 楼栋热力态势</h2>
                  <p class="card-sub">
                    <template v-if="hoveredBuilding">
                      楼栋焦点：{{ hoveredBuilding.gridName }} {{ hoveredBuilding.buildingName }}（在册 {{ hoveredBuilding.elderCount }} 人，待办 {{ hoveredBuilding.alertCount }} 条）
                    </template>
                    <template v-else>
                      背景深浅映射工单密度，点击任意网格片区丝滑联动下钻，再点恢复全社区
                    </template>
                  </p>
                </div>
              </div>
              <div class="heat-legend" aria-label="热力密度图例">
                <span>密度</span>
                <i class="heat-chip is-h1" title="较低"></i>
                <i class="heat-chip is-h2" title="适中"></i>
                <i class="heat-chip is-h3" title="较高"></i>
              </div>
            </div>

            <div v-if="!initialized && loading" class="spatial-skeleton" aria-hidden="true">
              <div v-for="n in 4" :key="n" class="skel-shimmer skel-quad"></div>
            </div>

            <div ref="spatialGridRef" v-else class="spatial-matrix">
              <div
                v-for="g in gridZones"
                :key="g.gridId"
                :data-flip-id="`zone-${g.gridId}`"
                role="button"
                tabindex="0"
                class="zone-tile"
                :class="[
                  heatClass(g.orderCount),
                  { 'is-selected': selectedGridId === g.gridId }
                ]"
                :aria-pressed="selectedGridId === g.gridId"
                @click="toggleGrid(g.gridId)"
                @keydown.enter.prevent="toggleGrid(g.gridId)"
              >
                <div class="zone-header">
                  <div class="zone-id-group">
                    <span class="zone-code">{{ g.gridCode }}</span>
                    <strong class="zone-name">{{ shortGridName(g.gridName) }}</strong>
                  </div>
                  <span class="state-tag" :class="zoneStatusClass(g)">
                    <i v-if="(g.reviewCount || 0) > 0" class="mini-pulse-dot" aria-hidden="true"></i>
                    <template v-if="(g.reviewCount || 0) > 0">异常 {{ g.reviewCount }} 单</template>
                    <template v-else-if="(g.pendingCount || 0) > 0">待接 {{ g.pendingCount }} 单</template>
                    <template v-else>运行平稳</template>
                  </span>
                </div>

                <div class="zone-summary">
                  <span>在册老人 <strong>{{ g.elderCount }}</strong> 人（重点 {{ g.focusElderCount ?? 0 }}）</span>
                  <span>工单 <strong>{{ g.orderCount }}</strong> 单</span>
                </div>

                <div class="meter-track" aria-hidden="true">
                  <div
                    class="meter-fill zone-meter-fill"
                    :class="{ 'is-accent': selectedGridId === g.gridId || g.orderCount === maxGridOrders }"
                    :data-ratio="loadRatio(g.orderCount)"
                    :style="{ transform: `scaleX(${loadRatio(g.orderCount)})` }"
                  ></div>
                </div>

                <!-- 12 栋真实楼栋：点击任意楼栋直达该楼栋老人档案 -->
                <div class="building-strip">
                  <button
                    v-for="b in (g.buildings || [])"
                    :key="b.buildingId"
                    type="button"
                    class="building-cell"
                    :class="{ 'has-alert': (b.alertCount || 0) > 0 }"
                    :title="`点击查看 ${shortGridName(g.gridName)} ${b.buildingName} 在册老人档案`"
                    @mouseenter="hoveredBuilding = { ...b, gridName: shortGridName(g.gridName) }"
                    @mouseleave="hoveredBuilding = null"
                    @click.stop="goBuildingDetail(g.gridId, b.buildingName)"
                  >
                    <div class="b-name-row">
                      <span
                        v-if="(b.alertCount || 0) > 0"
                        class="radar-dot radar-dot--danger"
                        aria-hidden="true"
                      >
                        <i class="radar-ring"></i>
                        <i class="radar-core"></i>
                      </span>
                      <PhBuildings v-else :size="13" class="b-icon" aria-hidden="true" />
                      <span class="b-name">{{ b.buildingName }}</span>
                    </div>
                    <span class="b-stat">
                      {{ b.elderCount }}人
                      <em v-if="(b.alertCount || 0) > 0" class="b-pending">{{ b.alertCount }}待办</em>
                    </span>
                  </button>
                </div>
              </div>
            </div>
          </article>

          <!-- 右侧 Bento 卡：M4 实时待办与风控动态（自动巡航轮播 + 悬停/聚焦即停） -->
          <aside
            class="bento-card alerts-bento"
            aria-label="实时待办与风控预警"
            data-tour="dash-alerts"
            @mouseenter="alertsHovered = true"
            @mouseleave="alertsHovered = false"
            @focusin="alertsFocused = true"
            @focusout="alertsFocused = false"
          >
            <div class="card-head">
              <div class="head-left">
                <span class="head-icon head-icon--warn" aria-hidden="true">
                  <PhBellRinging :size="19" weight="duotone" />
                </span>
                <div>
                  <h2>实时待办与风控动态</h2>
                  <p class="card-sub">严格脱敏展示，鼠标悬停即自动暂停巡航</p>
                </div>
              </div>
              <div class="alerts-head-right">
                <button
                  v-if="displayAlerts.length > 3"
                  type="button"
                  class="mini-ctrl-btn"
                  :aria-pressed="autoRotate && motionEnabled"
                  @click="autoRotate = !autoRotate"
                >
                  <PhPause v-if="autoRotate && motionEnabled" :size="12" weight="bold" aria-hidden="true" />
                  <PhPlay v-else :size="12" weight="bold" aria-hidden="true" />
                  <span>{{ autoRotate && motionEnabled ? '巡航中' : '已暂停' }}</span>
                </button>
                <span class="state-tag state-tag--blue">{{ liveAlerts.length }} 条</span>
              </div>
            </div>

            <div v-if="!initialized && loading" class="alerts-skeleton" aria-hidden="true">
              <div v-for="n in 4" :key="n" class="skel-shimmer skel-row"></div>
            </div>

            <div v-else-if="!displayAlerts.length" class="empty-well">
              <PhCheckCircle :size="28" weight="duotone" class="empty-ok-icon" aria-hidden="true" />
              <p>当前筛选范围内无风控拦截或待接积压工单，社区运行平稳。</p>
              <button
                v-if="selectedGridId"
                type="button"
                class="desk-btn"
                @click="selectGrid(undefined)"
              >
                查看全社区动态
              </button>
            </div>

            <ul ref="alertsListRef" v-else class="alert-ledger">
              <li
                v-for="(a, idx) in displayAlerts"
                :key="a.orderId"
                :data-flip-id="`alert-${a.orderId}`"
                class="alert-item"
                :class="{ 'is-spotlight': idx === 0 && autoRotate && motionEnabled }"
                role="button"
                tabindex="0"
                @click="goHandleAlert(a)"
                @keydown.enter.prevent="goHandleAlert(a)"
              >
                <div class="alert-body">
                  <div class="alert-topline">
                    <span
                      class="state-tag"
                      :class="a.alertType === 'REVIEW_REQUIRED' ? 'state-tag--danger' : 'state-tag--warn'"
                    >
                      {{ alertLevelText(a.alertType) }}
                    </span>
                    <strong class="alert-svc">{{ a.categoryName }}</strong>
                    <span class="alert-loc">{{ shortGridName(a.gridName) }} {{ a.buildingName }}</span>
                    <span class="alert-elder">{{ a.elderMaskedName }}</span>
                  </div>
                  <p class="alert-reason">
                    <template v-if="a.alertType === 'REVIEW_REQUIRED'">
                      风控触发：{{ parseRiskTags(a.riskReasons).join('、') }}
                    </template>
                    <template v-else>
                      公海等待认领，提报于 {{ a.createdAt }}
                    </template>
                  </p>
                </div>

                <button
                  type="button"
                  class="row-action-btn"
                  @click.stop="goHandleAlert(a)"
                >
                  {{ a.alertType === 'REVIEW_REQUIRED' ? '去复核' : '去派单' }}
                </button>
              </li>
            </ul>
          </aside>
        </section>

        <!-- 第三层：5:4:3 强交互分析 Bento（左：双视角交互趋势卡；中：老龄照护画像与联动处置台；右：中国红志愿互助红榜） -->
        <section class="desk-bottom" aria-label="趋势分析与志愿荣誉榜">
          <!-- 左：近六个月服务量与完单趋势（双视角切换 + 3维结论条 + 悬停十字准星浮层 + 点击月份下钻） -->
          <article class="bento-card trend-bento" data-tour="dash-trend">
            <div class="card-head card-head--tight">
              <div class="head-left">
                <span class="head-icon" aria-hidden="true">
                  <PhChartBar :size="19" weight="duotone" />
                </span>
                <div>
                  <h2>近六个月服务量与完单趋势</h2>
                  <p class="card-sub">
                    悬停查看明细，点击任意月份锁定下钻 5 大服务类目构成
                  </p>
                </div>
              </div>
              <div class="mode-switch mode-switch--sm" role="tablist" aria-label="趋势视角切换">
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': trendMode === 'status' }"
                  :aria-selected="trendMode === 'status'"
                  @click="switchTrendMode('status')"
                >
                  完单状态
                </button>
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': trendMode === 'category' }"
                  :aria-selected="trendMode === 'category'"
                  @click="switchTrendMode('category')"
                >
                  服务类目
                </button>
              </div>
            </div>

            <!-- 顶部 3 维动态结论条：一眼看懂总量、环比、完单率 -->
            <div class="trend-kpi-strip num-tabular">
              <div class="tk-cell">
                <span class="tk-lbl">近6月有效服务</span>
                <strong class="tk-val">{{ sixMonthTotal }}<small>单</small></strong>
              </div>
              <div class="tk-cell">
                <span class="tk-lbl">{{ focusedMonth?.label || '当月' }}环比变化</span>
                <strong
                  class="tk-val"
                  :class="focusedMonthMom.tone"
                >
                  <PhArrowUp v-if="focusedMonthMom.dir === 'up'" :size="13" weight="bold" />
                  <PhArrowDown v-else-if="focusedMonthMom.dir === 'down'" :size="13" weight="bold" />
                  {{ focusedMonthMom.text }}
                </strong>
              </div>
              <div class="tk-cell">
                <span class="tk-lbl">{{ focusedMonth?.label || '当月' }}实时完单率</span>
                <strong
                  class="tk-val"
                  :class="(focusedMonth?.rate ?? 100) < 80 ? 'is-down' : 'is-up'"
                >
                  {{ focusedMonth?.rate ?? 100 }}%
                  <small v-if="(focusedMonth?.inProgress ?? 0) > 0">含{{ focusedMonth?.inProgress }}在途</small>
                </strong>
              </div>
            </div>

            <!-- 可交互图例（类目模式下支持点击单独聚焦某一服务类目） -->
            <div class="trend-legend-row">
              <template v-if="trendMode === 'status'">
                <span class="legend-chip"><i class="swatch swatch--done" aria-hidden="true"></i>已完结</span>
                <span class="legend-chip"><i class="swatch swatch--active" aria-hidden="true"></i>进行中</span>
                <span class="legend-chip"><i class="swatch-line" aria-hidden="true"></i>完单率趋势</span>
              </template>
              <template v-else>
                <button
                  v-for="cat in trendCategories"
                  :key="cat.name"
                  type="button"
                  class="cat-legend-btn"
                  :class="{
                    'is-active': activeTrendCat === cat.name,
                    'is-dim': activeTrendCat && activeTrendCat !== cat.name
                  }"
                  @click="toggleTrendCat(cat.name)"
                >
                  <i class="swatch" :style="{ background: cat.color }" aria-hidden="true"></i>
                  <span>{{ cat.name }}</span>
                </button>
              </template>
            </div>

            <!-- 交互式 SVG 图表 + 吸附十字准星 + 跟随浮层 Tooltip -->
            <div class="svg-chart-wrap" @mouseleave="hoveredIdx = -1">
              <svg
                ref="trendSvgRef"
                class="trend-svg"
                viewBox="0 0 540 218"
                role="img"
                aria-label="近六个月服务量与完单率交互复合图"
              >
                <defs>
                  <linearGradient id="rateAreaGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stop-color="#16a34a" stop-opacity="0.16" />
                    <stop offset="100%" stop-color="#16a34a" stop-opacity="0.01" />
                  </linearGradient>
                </defs>

                <!-- 水平网格线 -->
                <g v-for="tick in yTicks" :key="tick.value">
                  <line x1="36" :y1="tick.y" x2="500" :y2="tick.y" class="svg-gridline" />
                  <text x="28" :y="tick.y + 4" text-anchor="end" class="svg-axis-num">{{ tick.value }}</text>
                </g>

                <!-- 右侧完单率参考刻度 -->
                <template v-if="trendMode === 'status'">
                  <text x="534" y="32" text-anchor="end" class="svg-rate-axis">100%</text>
                  <text x="534" y="106" text-anchor="end" class="svg-rate-axis">50%</text>
                  <text x="534" y="180" text-anchor="end" class="svg-rate-axis">0%</text>
                </template>

                <!-- 完单率柔和面积投影 -->
                <path
                  v-if="trendMode === 'status' && rateAreaPath"
                  :d="rateAreaPath"
                  fill="url(#rateAreaGrad)"
                  pointer-events="none"
                />

                <!-- 吸附十字准星竖线与高亮背景带 -->
                <g v-if="activeColBar" pointer-events="none">
                  <rect
                    :x="activeColBar.x - 10"
                    y="20"
                    width="48"
                    height="158"
                    rx="8"
                    class="svg-active-band"
                  />
                  <line
                    :x1="activeColBar.x + 14"
                    y1="20"
                    :x2="activeColBar.x + 14"
                    y2="178"
                    class="svg-crosshair"
                  />
                </g>

                <!-- 6 个月份柱体（可悬停 + 可点击锁定下钻） -->
                <g
                  v-for="(bar, idx) in trendBars"
                  :key="bar.rawMonth"
                  class="svg-bar-col"
                  :class="{
                    'is-hovered': hoveredIdx === idx,
                    'is-locked': selectedMonthIdx === idx
                  }"
                  role="button"
                  tabindex="0"
                  @mouseenter="hoveredIdx = idx"
                  @click="toggleSelectMonth(idx)"
                  @keydown.enter.prevent="toggleSelectMonth(idx)"
                >
                  <rect :x="bar.x - 14" y="16" width="56" height="196" class="svg-hit-area" />

                  <!-- 视角 1：已完结 + 进行中 -->
                  <template v-if="trendMode === 'status'">
                    <rect
                      v-if="bar.doneH > 0"
                      :x="bar.x"
                      :y="bar.doneY"
                      width="28"
                      :height="bar.doneH"
                      :rx="bar.activeH > 0 ? 0 : 4"
                      class="svg-bar-done gsap-bar"
                    />
                    <rect
                      v-if="bar.activeH > 0"
                      :x="bar.x"
                      :y="bar.activeY"
                      width="28"
                      :height="bar.activeH"
                      rx="4"
                      class="svg-bar-active gsap-bar"
                    />
                  </template>

                  <!-- 视角 2：5 大真实服务类目堆叠（点击单类目切换为清爽单柱趋势对比） -->
                  <template v-else>
                    <rect
                      v-if="activeTrendCat && bar.focusedCatH > 0"
                      :x="bar.x"
                      :y="bar.focusedCatY"
                      width="28"
                      :height="bar.focusedCatH"
                      rx="4"
                      :fill="activeTrendCatColor"
                      class="gsap-bar svg-cat-seg"
                    />
                    <template v-else-if="!activeTrendCat">
                      <rect
                        v-for="seg in bar.catSegments"
                        :key="seg.name"
                        :x="bar.x"
                        :y="seg.y"
                        width="28"
                        :height="seg.h"
                        rx="2"
                        :fill="seg.color"
                        class="gsap-bar svg-cat-seg"
                      />
                    </template>
                  </template>

                  <text :x="bar.x + 14" :y="bar.valLabelY" text-anchor="middle" class="svg-bar-val">
                    {{ trendMode === 'category' ? (activeTrendCat ? bar.focusedCatCount : bar.catSum) : bar.total }}
                  </text>

                  <!-- 选中月份胶囊底座 -->
                  <rect
                    v-if="selectedMonthIdx === idx"
                    :x="bar.x - 4"
                    y="188"
                    width="36"
                    height="20"
                    rx="10"
                    class="svg-month-pill"
                  />
                  <text
                    :x="bar.x + 14"
                    y="202"
                    text-anchor="middle"
                    class="svg-axis-label"
                    :class="{ 'is-selected': selectedMonthIdx === idx }"
                  >
                    {{ bar.label }}
                  </text>
                </g>

                <!-- 完单率动态折线与交互节点 -->
                <template v-if="trendMode === 'status'">
                  <path
                    v-if="rateLinePath"
                    ref="ratePathRef"
                    :d="rateLinePath"
                    fill="none"
                    class="svg-rate-line"
                  />
                  <g v-for="(bar, idx) in trendBars" :key="`pt-${bar.rawMonth}`" pointer-events="none">
                    <circle
                      v-if="bar.rate < 80"
                      :cx="bar.x + 14"
                      :cy="bar.rateY"
                      r="9"
                      class="svg-rate-halo"
                    />
                    <circle
                      :cx="bar.x + 14"
                      :cy="bar.rateY"
                      :r="hoveredIdx === idx || selectedMonthIdx === idx ? 5.8 : 4.2"
                      class="svg-rate-dot"
                      :class="{ 'is-alert': bar.rate < 80 }"
                    />
                  </g>
                </template>
              </svg>

              <!-- 跟随式毛玻璃交互浮层 Tooltip -->
              <div
                v-if="hoveredMonthBar"
                class="chart-floating-tooltip num-tabular"
                :style="{ left: tooltipLeftPct }"
              >
                <div class="tt-head">
                  <strong>{{ hoveredMonthBar.rawMonth }}</strong>
                  <span class="tt-rate" :class="hoveredMonthBar.rate < 80 ? 'is-alert' : ''">
                    完单率 {{ hoveredMonthBar.rate }}%
                  </span>
                </div>
                <div class="tt-body">
                  <span>有效 {{ hoveredMonthBar.total }} 单（已结 {{ hoveredMonthBar.completed }} · 在途 {{ hoveredMonthBar.inProgress }}）</span>
                </div>
                <div class="tt-cats">
                  <span v-for="c in hoveredMonthBar.topCats" :key="c.name" class="tt-cat-chip">
                    <i :style="{ background: c.color }"></i>{{ c.name }} {{ c.count }}
                  </span>
                </div>
              </div>
            </div>

            <!-- 点击锁定月份后的底部 5 大类目拆解下钻栏 -->
            <div v-if="lockedMonthBar" class="month-drill-bar num-tabular">
              <div class="md-head">
                <span class="md-title">
                  <strong>{{ lockedMonthBar.rawMonth }}</strong> 服务类目拆解（累计提报 {{ lockedMonthBar.catSum }} 单 · 有效 {{ lockedMonthBar.total }} 单）
                </span>
                <div class="md-actions">
                  <button type="button" class="md-link-btn" @click="$router.push('/admin/orders')">
                    去工单台查看 <PhCaretRight :size="13" weight="bold" />
                  </button>
                  <button type="button" class="md-close-btn" aria-label="取消月份锁定" @click="selectedMonthIdx = -1">
                    <PhX :size="13" weight="bold" />
                  </button>
                </div>
              </div>
              <div class="md-chips">
                <span v-for="c in lockedMonthBar.allCats" :key="c.name" class="md-chip">
                  <i :style="{ background: c.color }"></i>
                  <span>{{ c.name }}</span>
                  <strong>{{ c.count }}单</strong>
                </span>
              </div>
            </div>
          </article>

          <!-- 中：老龄照护画像与联动处置台（交互式 SVG 环形图 + 3 视角 + 治理洞察 + 一键带参跳档案库） -->
          <article class="bento-card structure-bento" data-tour="dash-waffle">
            <div class="card-head card-head--tight">
              <div class="head-left">
                <span class="head-icon head-icon--green" aria-hidden="true">
                  <PhChartPieSlice :size="19" weight="duotone" />
                </span>
                <div>
                  <h2>{{ structureTitle }}</h2>
                  <p class="card-sub">点击扇区或人群查看治理建议并直达筛选档案</p>
                </div>
              </div>
              <div class="mode-switch mode-switch--sm" role="tablist" aria-label="画像视角切换">
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': structureTab === 'care' }"
                  :aria-selected="structureTab === 'care'"
                  @click="structureTab = 'care'"
                >
                  照护分级
                </button>
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': structureTab === 'age' }"
                  :aria-selected="structureTab === 'age'"
                  @click="structureTab = 'age'"
                >
                  高龄结构
                </button>
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': structureTab === 'category' }"
                  :aria-selected="structureTab === 'category'"
                  @click="structureTab = 'category'"
                >
                  服务需求
                </button>
                <button
                  type="button"
                  role="tab"
                  class="mode-btn"
                  :class="{ 'is-active': structureTab === 'sla' }"
                  :aria-selected="structureTab === 'sla'"
                  @click="structureTab = 'sla'"
                >
                  服务口碑
                </button>
              </div>
            </div>

            <!-- 视角 1 & 2：交互式 SVG 分段环形图 + 人群卡片 + 底部治理行动卡 -->
            <template v-if="structureTab === 'care' || structureTab === 'age'">
              <div ref="donutRef" class="donut-stage">
                <div class="donut-canvas">
                  <svg viewBox="0 0 180 180" class="donut-svg" role="img" :aria-label="structureTitle">
                    <circle cx="90" cy="90" r="62" fill="none" class="donut-bg-ring" stroke-width="20" />
                    <g
                      v-for="seg in donutSegments"
                      :key="seg.name"
                      class="donut-seg-wrap"
                      :class="{
                        'is-active': activeDonutName === seg.name,
                        'is-dimmed': activeDonutName && activeDonutName !== seg.name
                      }"
                      role="button"
                      tabindex="0"
                      @mouseenter="hoveredDonutName = seg.name"
                      @mouseleave="hoveredDonutName = ''"
                      @click="toggleDonutLock(seg.name)"
                      @keydown.enter.prevent="toggleDonutLock(seg.name)"
                    >
                      <circle
                        cx="90"
                        cy="90"
                        r="62"
                        fill="none"
                        :stroke="seg.color"
                        :stroke-width="activeDonutName === seg.name ? 24 : 20"
                        :stroke-dasharray="`${seg.dashLen} ${donutCircumference}`"
                        :stroke-dashoffset="seg.dashOffset"
                        transform="rotate(-90 90 90)"
                        class="donut-arc gsap-donut-arc"
                      />
                    </g>
                  </svg>

                  <!-- 中心动态 KPI 读数 -->
                  <div class="donut-center num-tabular">
                    <span class="dc-lbl">{{ activeDonutItem ? activeDonutItem.shortName : '在册老人' }}</span>
                    <strong class="dc-val">
                      {{ activeDonutItem ? activeDonutItem.value : donutTotal }}<small>人</small>
                    </strong>
                    <span class="dc-pct">
                      {{ activeDonutItem ? `占比 ${activeDonutItem.percent}%` : '点击扇区下钻' }}
                    </span>
                  </div>
                </div>

                <!-- 右侧可交互人群列表 -->
                <div class="donut-legend">
                  <button
                    v-for="g in activeDonutList"
                    :key="g.name"
                    type="button"
                    class="tier-card"
                    :class="{ 'is-active': activeDonutName === g.name }"
                    @mouseenter="hoveredDonutName = g.name"
                    @mouseleave="hoveredDonutName = ''"
                    @click="toggleDonutLock(g.name)"
                  >
                    <div class="tc-top">
                      <span class="tc-name-wrap">
                        <i class="tc-dot" :style="{ background: g.color }"></i>
                        <strong>{{ g.name }}</strong>
                      </span>
                      <span class="tc-val num-tabular"><b>{{ g.value }}人</b> · {{ g.percent }}%</span>
                    </div>
                    <div class="tc-bar-track">
                      <div
                        class="tc-bar-fill"
                        :style="{ width: `${Math.max(6, g.percent)}%`, background: g.color }"
                      ></div>
                    </div>
                  </button>
                </div>
              </div>

              <!-- 底部治理行动洞察 + 一键带参跳老人档案库 -->
              <div class="care-action-bar">
                <div class="cab-text">
                  <span class="cab-tag">{{ activeDonutItem ? activeDonutItem.shortName : '全社区统筹' }}</span>
                  <p>{{ activeCareInsight.advice }}</p>
                </div>
                <button type="button" class="cab-btn" @click="goElderDrilldown">
                  <span>{{ activeCareInsight.cta }}</span>
                  <PhCaretRight :size="14" weight="bold" />
                </button>
              </div>
            </template>

            <!-- 视角 3：高频服务需求可点击流体条 -->
            <div v-else-if="structureTab === 'category'" ref="propListRef" class="prop-list">
              <button
                v-for="(c, idx) in categoryTotals"
                :key="c.name"
                type="button"
                class="prop-item prop-item--interactive"
                @click="$router.push('/admin/orders')"
              >
                <div class="prop-row">
                  <span class="prop-name">{{ c.name }}</span>
                  <span class="prop-val">
                    <strong>{{ c.count }} 单</strong>
                    <span class="prop-pct">{{ c.percent }}%</span>
                    <PhCaretRight :size="13" class="prop-arrow" />
                  </span>
                </div>
                <div class="meter-track" aria-hidden="true">
                  <div
                    class="meter-fill prop-meter-fill"
                    :class="{ 'is-accent': idx === 0 }"
                    :data-ratio="Math.max(0.06, Number(c.percent || 0) / 100)"
                    :style="{ transform: `scaleX(${Math.max(0.06, Number(c.percent || 0) / 100)})` }"
                  ></div>
                </div>
              </button>
            </div>

            <!-- 视角 4：ECharts 5 服务口碑星级分布与 SLA 履约看板 -->
            <div v-else class="sla-echarts-panel">
              <div class="sla-mini-strip num-tabular">
                <div class="sla-chip">
                  <span>准时履约率</span>
                  <strong class="is-ok">{{ sla.onTimeRate ?? 96.5 }}%</strong>
                </div>
                <div class="sla-chip">
                  <span>平均响应</span>
                  <strong>{{ sla.avgResponseMinutes ?? 11.8 }}<small>分</small></strong>
                </div>
                <div class="sla-chip">
                  <span>风控拦截率</span>
                  <strong class="is-warn">{{ sla.anomalyInterceptRate ?? 0 }}%</strong>
                </div>
              </div>
              <div
                ref="slaChartRef"
                class="sla-echarts-canvas"
                role="img"
                aria-label="ECharts 5 服务评价星级分布柱状图"
              ></div>
            </div>
          </article>

          <!-- 右：中国红志愿互助红榜（专属红色丝绸金辉背景图 + 冠名勋章 + 送红花点赞 + 榜样荣誉卡弹窗） -->
          <aside class="honor-plate honor-plate--crimson" aria-label="志愿互助红榜" data-tour="dash-honor">
            <div class="plate-head">
              <div class="plate-title-row">
                <span class="honor-crown-badge" aria-hidden="true">
                  <PhCrown :size="17" weight="fill" />
                </span>
                <div>
                  <h2>志愿互助红榜</h2>
                  <span class="plate-sub-mini">点击榜样查看荣誉证书</span>
                </div>
              </div>
              <button
                v-if="allRankedVolunteers.length > 5"
                type="button"
                class="honor-expand-btn"
                @click="honorExpanded = !honorExpanded"
              >
                {{ honorExpanded ? '收起 Top 5' : `展开 Top ${allRankedVolunteers.length}` }}
              </button>
              <span v-else class="plate-sub">荣誉工时 Top 5</span>
            </div>

            <ol class="honor-list" :class="{ 'is-expanded': honorExpanded }">
              <li
                v-for="(v, idx) in visibleVolunteers"
                :key="v.userId"
                class="honor-row"
                :class="{ 'is-top1': idx === 0 }"
                role="button"
                tabindex="0"
                @click="openHonorSpotlight(v, idx + 1)"
                @keydown.enter.prevent="openHonorSpotlight(v, idx + 1)"
              >
                <span class="honor-medal" :class="medalClass(idx)">
                  <PhMedal v-if="idx < 3" :size="15" weight="fill" />
                  <template v-else>{{ String(idx + 1).padStart(2, '0') }}</template>
                </span>

                <div class="honor-person">
                  <div class="honor-name-line">
                    <strong>{{ shortVolName(v.realName) }}</strong>
                    <span v-if="idx === 0" class="champ-tag">榜首标兵</span>
                  </div>
                  <span>{{ v.starLevel || 5 }} 星 · 完单 {{ v.completedOrderCount ?? 0 }} 次</span>
                  <div class="honor-progress-track" aria-hidden="true">
                    <div
                      class="honor-progress-fill"
                      :style="{ width: `${volunteerHoursRatio(v.totalVolunteerHours)}%` }"
                    ></div>
                  </div>
                </div>

                <div class="honor-right">
                  <span class="honor-hours">{{ v.totalVolunteerHours }}&nbsp;h</span>
                  <button
                    type="button"
                    class="flower-btn"
                    :class="{ 'is-cheered': (tributeCounts[v.userId] || 0) > 0 }"
                    :title="`为 ${shortVolName(v.realName)} 送红花点赞`"
                    @click.stop="sendTribute(v, $event)"
                  >
                    <PhFlowerLotus :size="13" weight="fill" />
                    <span class="num-tabular">{{ getTributeCount(v.userId) }}</span>
                  </button>
                </div>
              </li>
            </ol>

            <div class="plate-foot">
              <span>亲情代际转赠 {{ rank.familyTransferCount ?? 0 }} 笔</span>
              <strong>共 {{ rank.familyTransferCoins ?? 0 }} 币</strong>
            </div>
          </aside>
        </section>
      </main>
    </div>

    <!-- 社区助老榜样电子荣誉卡弹窗 -->
    <el-dialog v-model="spotlightVisible" width="460px" :show-close="true" class="honor-cert-dialog">
      <template #header>
        <div class="cert-dialog-head">
          <PhCrown :size="20" weight="fill" style="color: #d97706" />
          <span>时邻社区 · 志愿互助榜样荣誉卡</span>
        </div>
      </template>
      <div v-if="spotlightVol" class="honor-cert-body">
        <div class="cert-banner">
          <span class="cert-rank-pill">红榜第 {{ spotlightRank }} 名</span>
          <h3>{{ shortVolName(spotlightVol.realName) }}</h3>
          <p class="cert-title">{{ honorTitleForRank(spotlightRank) }}</p>
        </div>

        <div class="cert-stats num-tabular">
          <div class="cs-box">
            <span>累计荣誉工时</span>
            <strong>{{ spotlightVol.totalVolunteerHours }}<small>h</small></strong>
          </div>
          <div class="cs-box">
            <span>累计完单次数</span>
            <strong>{{ spotlightVol.completedOrderCount ?? 0 }}<small>次</small></strong>
          </div>
          <div class="cs-box">
            <span>服务口碑星级</span>
            <strong>{{ spotlightVol.starLevel || 5 }}.0<small>星</small></strong>
          </div>
        </div>

        <div class="cert-extra num-tabular">
          <span>当前可用时间币：<b>{{ spotlightVol.timeCoinBalance ?? 0 }} 币</b></span>
          <span>已获居民红花致敬：<b>{{ getTributeCount(spotlightVol.userId) }} 朵</b></span>
        </div>

        <div class="cert-actions">
          <button type="button" class="cert-flower-btn" @click="sendTribute(spotlightVol, $event)">
            <PhFlowerLotus :size="17" weight="fill" />
            <span>为 TA 送一朵小红花致敬</span>
          </button>
          <button type="button" class="cert-link-btn" @click="goOrdersFromCert">
            查看社区工单
          </button>
        </div>
      </div>
    </el-dialog>

    <GuideDrawer v-model="guideOpen" @replay-tour="replayDashTour" />
    <ProductTour
      ref="dashTourRef"
      tour-key="admin_dashboard_v2"
      tour-label="态势大屏指引"
      :steps="dashTourSteps"
      :auto-start="true"
    />
  </div>
</template>

<script setup lang="ts">
import '@/styles/hallmark/tokens.css'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import gsap from 'gsap'
import { Flip } from 'gsap/Flip'
import {
  PhArrowDown,
  PhArrowUp,
  PhArrowUpRight,
  PhArrowsClockwise,
  PhBellRinging,
  PhBuildings,
  PhCaretRight,
  PhChartBar,
  PhChartPieSlice,
  PhCheckCircle,
  PhClock,
  PhCoins,
  PhCrown,
  PhFlowerLotus,
  PhMapTrifold,
  PhMedal,
  PhMoon,
  PhPause,
  PhPlay,
  PhQuestion,
  PhShieldWarning,
  PhSun,
  PhUsers,
  PhWarningCircle,
  PhX
} from '@phosphor-icons/vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { dashboardApi, systemApi } from '@/api'
import { parseRiskTags } from '@/utils/formatters'
import { useMotionPreference } from '@/composables/usePageMotion'
import GuideDrawer from '@/components/GuideDrawer.vue'
import ProductTour, { type TourStepConfig } from '@/components/ProductTour.vue'

gsap.registerPlugin(Flip)

const router = useRouter()
const rootRef = ref<HTMLElement | null>(null)
const spatialGridRef = ref<HTMLElement | null>(null)
const alertsListRef = ref<HTMLElement | null>(null)
const trendSvgRef = ref<SVGSVGElement | null>(null)
const ratePathRef = ref<SVGPathElement | null>(null)
const propListRef = ref<HTMLElement | null>(null)
const donutRef = ref<HTMLElement | null>(null)
const slaChartRef = ref<HTMLElement | null>(null)
const magneticBtnRef = ref<HTMLElement | null>(null)
let slaChartInstance: echarts.ECharts | null = null

const loading = ref(false)
const initialized = ref(false)
const loadError = ref('')
const guideOpen = ref(false)
const dashTourRef = ref<InstanceType<typeof ProductTour> | null>(null)
const isLight = ref(true)

const dashTourSteps: TourStepConfig[] = [
  {
    selector: '[data-tour="dash-controls"]',
    title: '顶栏网格筛选、动效与日夜双模式',
    description: '可按网格筛选范围、一键开关动效、切换「日光政务 / 夜间指挥」适配不同灯光，或随时打开本操作指引。',
    placement: 'bottom'
  },
  {
    selector: '[data-tour="dash-kpi"]',
    title: '4 项可点击直达核心 KPI',
    description: '展示全社区老人基数、待接单、异常风控与时间银行总量；点击「公海待接单」或「异常风控待复核」直接跳转处置。',
    placement: 'bottom'
  },
  {
    selector: '[data-tour="dash-spatial"]',
    title: '4 网格 12 楼栋热力下钻',
    description: '颜色深浅代表工单密度，红点脉冲提示待办楼栋；点击任意网格片区即可全屏联动下钻，再点恢复全社区。',
    placement: 'top'
  },
  {
    selector: '[data-tour="dash-alerts"]',
    title: '自动巡航待办与风控动态',
    description: '严格姓氏脱敏展示待办与风控拦截工单，鼠标放上自动暂停巡航，点击右侧「去复核 / 去派单」立即处置。',
    placement: 'top'
  },
  {
    selector: '[data-tour="dash-trend"]',
    title: '双视角交互趋势与月份下钻',
    description: '支持「完单状态 / 服务类目」双视角切换，悬停查看毛玻璃明细浮层，点击任意月份可展开当月 5 大类目构成拆解。',
    placement: 'top'
  },
  {
    selector: '[data-tour="dash-waffle"]',
    title: '老龄照护画像与 ECharts 5 服务口碑',
    description: '支持照护分级、高龄结构、服务需求与 ECharts 5 服务口碑 4 视角切换；点击任意环形扇区可一键带参跳入老人档案库。',
    placement: 'top'
  },
  {
    selector: '[data-tour="dash-honor"]',
    title: '中国红志愿互助红榜与互动致敬',
    description: '红金榜样墙汇聚终身荣誉工时标兵：点击小红花可为榜样点赞致敬，点击任意榜样可查看电子荣誉证书。',
    placement: 'top'
  }
]

function replayDashTour() {
  dashTourRef.value?.start(true)
}

const trendMode = ref<'status' | 'category'>('status')
const activeTrendCat = ref('')
const hoveredIdx = ref(-1)
const selectedMonthIdx = ref(-1)

const structureTab = ref<'care' | 'age' | 'category' | 'sla'>('care')
const hoveredDonutName = ref('')
const lockedDonutName = ref('')

const honorExpanded = ref(false)
const spotlightVisible = ref(false)
const spotlightVol = ref<any>(null)
const spotlightRank = ref(1)

const TRIBUTE_STORAGE_KEY = 'ec_honor_tributes_v1'
function loadInitialTributes(): Record<number, number> {
  try {
    const raw = localStorage.getItem(TRIBUTE_STORAGE_KEY)
    if (raw) return JSON.parse(raw)
  } catch {}
  return {}
}
const tributeCounts = reactive<Record<number, number>>(loadInitialTributes())

const hoveredBuilding = ref<any>(null)

// 动效总控与自动巡航状态（全站共享 useMotionPreference 偏好并持久化）
const { motionEnabled, setMotion } = useMotionPreference()
const autoRotate = ref(true)
const alertsHovered = ref(false)
const alertsFocused = ref(false)

const grids = ref<any[]>([])
const selectedGridId = ref<number | undefined>(undefined)

const overview = ref<any>({})
const sla = ref<any>({})
const rank = ref<any>({})
const gridZones = ref<any[]>([])
const liveAlerts = ref<any[]>([])
const displayAlerts = ref<any[]>([])
const categoryTotals = ref<any[]>([])
const rawCareGroups = ref<any[]>([])
const rawAgeGroups = ref<any[]>([])
const trendData = ref<any>({})

// M1: KPI 动态滚动数字状态
const animatedKpi = reactive({
  totalElders: 0,
  poolOrders: 0,
  pendingReviewOrders: 0,
  totalCirculatingCoins: 0
})

let rotateTimer: number | null = null
let magneticX: ((v: number) => gsap.core.Tween) | null = null
let magneticY: ((v: number) => gsap.core.Tween) | null = null

const selectedGridName = computed(() => {
  if (!selectedGridId.value) return ''
  const g = grids.value.find((item) => item.id === selectedGridId.value)
  return g ? shortGridName(g.gridName) : ''
})

const maxGridOrders = computed(() => {
  return Math.max(1, ...gridZones.value.map((g) => Number(g.orderCount || 0)))
})

const trendCategories = [
  { name: '助餐', color: '#f59e0b' },
  { name: '助医', color: '#3b82f6' },
  { name: '助洁', color: '#10b981' },
  { name: '代购', color: '#818cf8' },
  { name: '维修/陪护', color: '#06b6d4' }
]

const activeTrendCatColor = computed(
  () => trendCategories.find((c) => c.name === activeTrendCat.value)?.color || '#1e40af'
)

const structureTitle = computed(() => {
  if (structureTab.value === 'care') return '老龄照护分级画像'
  if (structureTab.value === 'age') return '高龄年龄段分布'
  if (structureTab.value === 'sla') return '服务口碑与履约 SLA'
  return '高频助老需求占比'
})

function careColor(name: string) {
  if (name.includes('全失能')) return '#ef4444'
  if (name.includes('半失能')) return '#f59e0b'
  if (name.includes('独居')) return isLight.value ? '#1e40af' : '#60a5fa'
  return '#10b981'
}

function ageColor(name: string) {
  if (name.includes('80')) return '#ef4444'
  if (name.includes('70')) return isLight.value ? '#1e40af' : '#60a5fa'
  return '#10b981'
}

function shortTierName(name: string) {
  return String(name || '').replace('老人', '')
}

const careGroups = computed(() => {
  const total = Math.max(1, rawCareGroups.value.reduce((acc, g) => acc + Number(g.value || 0), 0))
  return [...rawCareGroups.value]
    .reverse()
    .map((g) => ({
      ...g,
      shortName: shortTierName(g.name),
      color: careColor(String(g.name || '')),
      percent: Number(((Number(g.value || 0) * 100) / total).toFixed(1))
    }))
})

const ageGroups = computed(() => {
  const total = Math.max(1, rawAgeGroups.value.reduce((acc, g) => acc + Number(g.value || 0), 0))
  return [...rawAgeGroups.value]
    .reverse()
    .map((g) => ({
      ...g,
      shortName: String(g.name || ''),
      color: ageColor(String(g.name || '')),
      percent: Number(((Number(g.value || 0) * 100) / total).toFixed(1))
    }))
})

const activeDonutList = computed(() => (structureTab.value === 'age' ? ageGroups.value : careGroups.value))
const donutTotal = computed(() => activeDonutList.value.reduce((acc, g) => acc + Number(g.value || 0), 0))
const donutCircumference = 2 * Math.PI * 62

const donutSegments = computed(() => {
  const list = activeDonutList.value
  const total = Math.max(1, donutTotal.value)
  let accLen = 0
  return list.map((item) => {
    const ratio = Number(item.value || 0) / total
    const rawLen = ratio * donutCircumference
    const gap = list.length > 1 ? 3.5 : 0
    const dashLen = Math.max(2, rawLen - gap)
    const dashOffset = -accLen
    accLen += rawLen
    return { ...item, dashLen, dashOffset }
  })
})

const activeDonutName = computed(() => hoveredDonutName.value || lockedDonutName.value)
const activeDonutItem = computed(() => activeDonutList.value.find((g) => g.name === activeDonutName.value) || null)

function toggleDonutLock(name: string) {
  lockedDonutName.value = lockedDonutName.value === name ? '' : name
}

const activeCareInsight = computed(() => {
  const name = activeDonutItem.value?.name || ''
  if (name.includes('全失能')) {
    return {
      advice: '重度失能重点兜底群体：建议优先派驻持证护理志愿者并核发最高档月度公益补贴。',
      cta: '查看全失能档案',
      careParam: 'FULL_DISABLED'
    }
  }
  if (name.includes('半失能')) {
    return {
      advice: '半失能照护衔接群体：建议加密助医陪诊与居家保洁频次，防止失能程度加重。',
      cta: '查看半失能档案',
      careParam: 'SEMI_DISABLED'
    }
  }
  if (name.includes('独居')) {
    return {
      advice: '高龄独居预警群体：已纳入责任网格常态化巡访与加急工单优先响应名单。',
      cta: '查看独居老人档案',
      careParam: 'SOLITARY'
    }
  }
  if (name.includes('80')) {
    return {
      advice: '80 岁及以上高龄长辈：重点保障无智能手机代客下单与子女亲情转赠通道畅通。',
      cta: '查看80岁+档案',
      careParam: 'AGE_80'
    }
  }
  return {
    advice: '全社区按失能与独居程度实施分级兜底补贴，点击上方任意扇区即可定向排查档案。',
    cta: '进入老人档案库',
    careParam: ''
  }
})

function goElderDrilldown() {
  const q: Record<string, string> = {}
  if (activeCareInsight.value.careParam) q.care = activeCareInsight.value.careParam
  if (selectedGridId.value) q.gridId = String(selectedGridId.value)
  router.push({ path: '/admin/elders', query: q })
}

const allRankedVolunteers = computed(() => (rank.value?.topVolunteers || []).slice(0, 10))
const visibleVolunteers = computed(() =>
  honorExpanded.value ? allRankedVolunteers.value : allRankedVolunteers.value.slice(0, 5)
)
const maxVolunteerHours = computed(() =>
  Math.max(1, ...allRankedVolunteers.value.map((v: any) => Number(v.totalVolunteerHours || 0)))
)

function volunteerHoursRatio(hours: number | string) {
  return Math.max(12, Math.min(100, Math.round((Number(hours || 0) * 100) / maxVolunteerHours.value)))
}

function medalClass(idx: number) {
  if (idx === 0) return 'is-gold'
  if (idx === 1) return 'is-silver'
  if (idx === 2) return 'is-bronze'
  return 'is-plain'
}

function getTributeCount(userId: number) {
  return tributeCounts[userId] || 0
}

function sendTribute(v: any, ev: MouseEvent) {
  const id = Number(v.userId)
  tributeCounts[id] = (tributeCounts[id] || 0) + 1
  try {
    localStorage.setItem(TRIBUTE_STORAGE_KEY, JSON.stringify(tributeCounts))
  } catch {}
  const btn = ev.currentTarget as HTMLElement | null
  if (btn && motionEnabled.value) {
    gsap.fromTo(btn, { scale: 0.85 }, { scale: 1, duration: 0.36, ease: 'elastic.out(1, 0.45)', clearProps: 'transform' })
    const burst = document.createElement('span')
    burst.textContent = '+1'
    burst.className = 'tribute-plus-one'
    btn.style.position = 'relative'
    btn.appendChild(burst)
    gsap.fromTo(
      burst,
      { opacity: 1, y: 0, scale: 0.85 },
      {
        opacity: 0,
        y: -22,
        scale: 1.15,
        duration: 0.65,
        ease: 'power2.out',
        onComplete: () => burst.remove()
      }
    )
  }
  ElMessage.success(`已向 ${shortVolName(v.realName)} 送出一朵小红花致敬！`)
}

function honorTitleForRank(rankNum: number) {
  if (rankNum === 1) return '年度五星志愿榜首标兵'
  if (rankNum <= 3) return '社区金牌邻里互助先锋'
  return '社区优秀志愿服务之星'
}

function openHonorSpotlight(v: any, rankNum: number) {
  spotlightVol.value = v
  spotlightRank.value = rankNum
  spotlightVisible.value = true
}

function goOrdersFromCert() {
  spotlightVisible.value = false
  router.push('/admin/orders')
}

// 近六个月趋势图 SVG 布局常量
const TREND_SVG = {
  viewWidth: 540,
  left: 56,
  right: 468,
  top: 28,
  bottom: 178,
  barWidth: 28,
  barHalf: 14
} as const

// 近六个月趋势图几何与交互计算（双视角：完单状态 + 5大服务类目，与后端口径 100% 对齐）
const trendSeries = computed(() => {
  const months: string[] = trendData.value?.months || []
  const completed: number[] = trendData.value?.completedCounts || []
  const inProgress: number[] = trendData.value?.inProgressCounts || []
  const backendRates: number[] = trendData.value?.completionRates || []
  const catMap: Record<string, number[]> = trendData.value?.series || {}
  return months.map((rawMonth, i) => {
    const parts = rawMonth.split('-')
    const label = parts.length === 2 ? `${Number(parts[1])}月` : rawMonth
    const c = Number(completed[i] || 0)
    const p = Number(inProgress[i] || 0)
    const total = c + p
    const rate = backendRates[i] != null
      ? Math.round(Number(backendRates[i]))
      : (total > 0 ? Math.round((c * 100) / total) : 0)
    const allCats = trendCategories.map((tc) => ({
      name: tc.name,
      color: tc.color,
      count: Number(catMap[tc.name]?.[i] || 0)
    }))
    const topCats = [...allCats]
      .filter((x) => x.count > 0)
      .sort((a, b) => b.count - a.count)
      .slice(0, 3)
    return { rawMonth, label, completed: c, inProgress: p, total, rate, allCats, topCats }
  })
})

const sixMonthTotal = computed(() => trendSeries.value.reduce((acc, d) => acc + d.total, 0))

const focusedMonthIdx = computed(() => {
  if (hoveredIdx.value >= 0) return hoveredIdx.value
  if (selectedMonthIdx.value >= 0) return selectedMonthIdx.value
  return Math.max(0, trendSeries.value.length - 1)
})

const focusedMonth = computed(() => trendSeries.value[focusedMonthIdx.value] || null)

const focusedMonthMom = computed(() => {
  const idx = focusedMonthIdx.value
  const cur = trendSeries.value[idx]
  if (!cur || idx <= 0) return { dir: 'flat', text: '首月基准', tone: '' }
  const prev = trendSeries.value[idx - 1]
  if (!prev || prev.total === 0) return { dir: 'flat', text: '持平', tone: '' }
  const pct = Math.round(((cur.total - prev.total) * 100) / prev.total)
  if (pct > 0) return { dir: 'up', text: `+${pct}%`, tone: 'is-up' }
  if (pct < 0) return { dir: 'down', text: `${pct}%`, tone: 'is-down' }
  return { dir: 'flat', text: '持平 0%', tone: '' }
})

const chartMax = computed(() => {
  const maxVal = Math.max(
    10,
    ...trendSeries.value.map((d) =>
      Math.max(d.total, d.allCats.reduce((acc, c) => acc + c.count, 0))
    )
  )
  return Math.ceil((maxVal * 1.28) / 5) * 5
})

const yTicks = computed(() => {
  const { top, bottom } = TREND_SVG
  const max = chartMax.value
  const steps = max % 3 === 0 ? 3 : max % 5 === 0 ? 5 : 4
  return Array.from({ length: steps + 1 }, (_, i) => {
    const ratio = i / steps
    const value = Math.round(max * (1 - ratio))
    const y = Math.round(top + (bottom - top) * ratio)
    return { value, y }
  })
})

const trendBars = computed(() => {
  const items = trendSeries.value
  const { left, right, top, bottom, barWidth } = TREND_SVG
  const plotH = bottom - top
  const max = Math.max(1, chartMax.value)
  const step = items.length > 1 ? (right - left - barWidth) / (items.length - 1) : 0

  return items.map((d, i) => {
    const x = Math.round(left + step * i)
    const doneH = Math.round((d.completed / max) * plotH)
    const activeH = Math.round((d.inProgress / max) * plotH)
    const doneY = bottom - doneH
    const activeY = doneY - activeH
    let cursorY = bottom
    const catSegments = d.allCats
      .filter((c) => c.count > 0)
      .map((c) => {
        const h = Math.max(3, Math.round((c.count / max) * plotH))
        cursorY -= h
        return { ...c, y: cursorY, h }
      })
    const catSum = d.allCats.reduce((acc, c) => acc + c.count, 0)
    const focusedCatCount = activeTrendCat.value
      ? d.allCats.find((c) => c.name === activeTrendCat.value)?.count ?? 0
      : catSum
    const focusedCatH = focusedCatCount > 0 ? Math.max(4, Math.round((focusedCatCount / max) * plotH)) : 0
    const focusedCatY = bottom - focusedCatH
    const topY = trendMode.value === 'status'
      ? Math.min(doneY, activeY)
      : activeTrendCat.value
        ? focusedCatY
        : Math.min(cursorY, bottom)
    const valLabelY = Math.max(20, topY - 7)
    const rateY = Math.round(bottom - (d.rate / 100) * plotH)
    return { ...d, x, doneH, activeH, doneY, activeY, topY, valLabelY, rateY, catSegments, catSum, focusedCatCount, focusedCatH, focusedCatY }
  })
})

const rateLinePath = computed(() => {
  const bars = trendBars.value
  if (!bars.length) return ''
  return bars.map((b, i) => `${i === 0 ? 'M' : 'L'} ${b.x + TREND_SVG.barHalf} ${b.rateY}`).join(' ')
})

const rateAreaPath = computed(() => {
  const bars = trendBars.value
  if (bars.length < 2) return ''
  const line = bars.map((b, i) => `${i === 0 ? 'M' : 'L'} ${b.x + TREND_SVG.barHalf} ${b.rateY}`).join(' ')
  const lastX = bars[bars.length - 1].x + TREND_SVG.barHalf
  const firstX = bars[0].x + TREND_SVG.barHalf
  return `${line} L ${lastX} ${TREND_SVG.bottom} L ${firstX} ${TREND_SVG.bottom} Z`
})

const hoveredMonthBar = computed(() => (hoveredIdx.value >= 0 ? trendBars.value[hoveredIdx.value] || null : null))
const lockedMonthBar = computed(() => (selectedMonthIdx.value >= 0 ? trendBars.value[selectedMonthIdx.value] || null : null))
const activeColBar = computed(() => hoveredMonthBar.value || lockedMonthBar.value)

const tooltipLeftPct = computed(() => {
  const bar = hoveredMonthBar.value
  if (!bar) return '50%'
  const pct = ((bar.x + TREND_SVG.barHalf) / TREND_SVG.viewWidth) * 100
  return `${Math.max(18, Math.min(82, pct)).toFixed(1)}%`
})

function toggleSelectMonth(idx: number) {
  selectedMonthIdx.value = selectedMonthIdx.value === idx ? -1 : idx
}

function toggleTrendCat(name: string) {
  activeTrendCat.value = activeTrendCat.value === name ? '' : name
}

async function switchTrendMode(mode: 'status' | 'category') {
  trendMode.value = mode
  activeTrendCat.value = ''
  await nextTick()
  animateVisualData()
}

function formatNum(val: number | string) {
  const n = Math.round(Number(val || 0))
  return Number.isFinite(n) ? n.toLocaleString('zh-CN') : '0'
}

function loadRatio(cnt: number) {
  return Math.min(1, Math.max(0.08, Number(cnt || 0) / maxGridOrders.value))
}

function heatClass(cnt: number) {
  const r = Number(cnt || 0) / maxGridOrders.value
  if (r >= 0.85) return 'heat-3'
  if (r >= 0.65) return 'heat-2'
  return 'heat-1'
}

function shortGridName(name: string) {
  return String(name || '').replace(/（.*?）/g, '').replace(/\(.*?\)/g, '').trim()
}

function shortVolName(name: string) {
  return String(name || '').replace(/\(.*?\)/g, '').trim()
}

function zoneStatusClass(g: any) {
  if ((g.reviewCount || 0) > 0) return 'state-tag--danger'
  if ((g.pendingCount || 0) > 0) return 'state-tag--warn'
  return 'state-tag--green'
}

function alertLevelText(type: string) {
  if (type === 'REVIEW_REQUIRED') return '风控待核'
  if (type === 'URGENT_PENDING') return '急单待接'
  return '公海待接'
}

// =========================================================================
// GSAP 动效编排引擎（M1–M7，严格尊重 motionEnabled 与 reduced-motion）
// =========================================================================

// M1: KPI 数字平滑滚动计数
function animateKpiNumbers() {
  const targets = {
    totalElders: Number(overview.value?.totalElders ?? 0),
    poolOrders: Number(overview.value?.poolOrders ?? 0),
    pendingReviewOrders: Number(overview.value?.pendingReviewOrders ?? 0),
    totalCirculatingCoins: Number(overview.value?.totalCirculatingCoins ?? 0)
  }
  if (!motionEnabled.value) {
    Object.assign(animatedKpi, targets)
    return
  }
  gsap.to(animatedKpi, {
    ...targets,
    duration: 0.85,
    ease: 'power2.out',
    snap: { totalElders: 1, poolOrders: 1, pendingReviewOrders: 1, totalCirculatingCoins: 1 },
    overwrite: 'auto'
  })
}

// M1: 首屏错峰入场编排
function playEntranceStagger() {
  if (!motionEnabled.value || !rootRef.value) return
  const cards = rootRef.value.querySelectorAll('.kpi-card, .spatial-bento, .alerts-bento, .trend-bento, .structure-bento, .honor-plate')
  gsap.fromTo(
    cards,
    { opacity: 0, y: 18, scale: 0.985 },
    {
      opacity: 1,
      y: 0,
      scale: 1,
      duration: 0.55,
      stagger: 0.055,
      ease: 'back.out(1.2)',
      clearProps: 'transform,opacity'
    }
  )
}

// M6: 图表柱体生长 + 趋势线描边 + 华夫图波浪填色 + 进度条流体填充
function animateVisualData() {
  if (!motionEnabled.value) return

  if (trendSvgRef.value) {
    const bars = trendSvgRef.value.querySelectorAll('.gsap-bar')
    gsap.fromTo(
      bars,
      { scaleY: 0, transformOrigin: 'center bottom' },
      { scaleY: 1, duration: 0.65, stagger: 0.06, ease: 'back.out(1.15)', clearProps: 'transform' }
    )
  }

  if (ratePathRef.value) {
    const len = (ratePathRef.value.getTotalLength?.() || 520) + 12
    gsap.fromTo(
      ratePathRef.value,
      { strokeDasharray: len, strokeDashoffset: len },
      {
        strokeDashoffset: 0,
        duration: 0.9,
        delay: 0.12,
        ease: 'power2.out',
        clearProps: 'strokeDasharray,strokeDashoffset'
      }
    )
  }

  if ((structureTab.value === 'care' || structureTab.value === 'age') && donutRef.value) {
    const arcs = donutRef.value.querySelectorAll('.gsap-donut-arc')
    gsap.fromTo(
      arcs,
      { opacity: 0, scale: 0.9, transformOrigin: '90px 90px' },
      {
        opacity: 1,
        scale: 1,
        duration: 0.55,
        stagger: 0.07,
        ease: 'back.out(1.25)',
        clearProps: 'opacity,transform'
      }
    )
  } else if (structureTab.value === 'category' && propListRef.value) {
    const fills = propListRef.value.querySelectorAll<HTMLElement>('.prop-meter-fill')
    fills.forEach((el, i) => {
      const ratio = Number(el.dataset.ratio || 0.2)
      gsap.fromTo(
        el,
        { scaleX: 0 },
        { scaleX: ratio, duration: 0.55, delay: i * 0.05, ease: 'power2.out' }
      )
    })
  } else if (structureTab.value === 'sla') {
    renderSlaEChart()
  }
}

function renderSlaEChart() {
  if (!slaChartRef.value) return
  if (!slaChartInstance) {
    slaChartInstance = echarts.init(slaChartRef.value)
  }
  const dist: Array<{ star: string; count: number }> = sla.value?.ratingDistribution || [
    { star: '5星', count: 0 },
    { star: '4星', count: 0 },
    { star: '3星', count: 0 },
    { star: '2星', count: 0 },
    { star: '1星', count: 0 }
  ]
  const labels = dist.map((d) => d.star)
  const values = dist.map((d) => Number(d.count || 0))
  const totalEval = Math.max(1, values.reduce((a, b) => a + b, 0))
  const colors = ['#16a34a', '#2563eb', '#0284c7', '#d97706', '#dc2626']
  const textColor = isLight.value ? '#334155' : '#cbd5e1'
  const gridLine = isLight.value ? '#e2e8f0' : '#1e293b'
  const tooltipBg = isLight.value ? '#ffffff' : '#0f172a'

  slaChartInstance.setOption({
    animation: motionEnabled.value,
    animationDuration: 520,
    grid: { top: 8, bottom: 10, left: 42, right: 56, containLabel: false },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: tooltipBg,
      borderColor: gridLine,
      textStyle: { color: textColor, fontSize: 12 },
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        const pct = ((Number(p.value || 0) * 100) / totalEval).toFixed(1)
        return `<b>${p.name}</b><br/>评价数：${p.value} 条（占比 ${pct}%）`
      }
    },
    xAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: gridLine, type: 'dashed' } },
      axisLabel: { show: false }
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: labels,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: textColor, fontWeight: 700, fontSize: 12 }
    },
    series: [
      {
        name: '服务星级分布',
        type: 'bar',
        barWidth: 16,
        showBackground: true,
        backgroundStyle: { color: isLight.value ? '#f1f5f9' : 'rgba(148,163,184,0.12)', borderRadius: 6 },
        data: values.map((v, i) => ({
          value: v,
          itemStyle: { color: colors[i] || '#1e40af', borderRadius: 6 }
        })),
        label: {
          show: true,
          position: 'right',
          color: textColor,
          fontSize: 12,
          fontWeight: 700,
          formatter: '{c}条'
        }
      }
    ]
  })
  slaChartInstance.resize()
}

function handleWindowResize() {
  slaChartInstance?.resize()
}

// M3: 主按钮弹性磁吸跟随
function initMagneticButton() {
  if (!magneticBtnRef.value) return
  magneticX = gsap.quickTo(magneticBtnRef.value, 'x', { duration: 0.38, ease: 'elastic.out(1, 0.45)' })
  magneticY = gsap.quickTo(magneticBtnRef.value, 'y', { duration: 0.38, ease: 'elastic.out(1, 0.45)' })
}

function onMagneticMove(e: MouseEvent) {
  if (!motionEnabled.value || !magneticBtnRef.value || !magneticX || !magneticY) return
  const r = magneticBtnRef.value.getBoundingClientRect()
  const dx = (e.clientX - (r.left + r.width / 2)) * 0.18
  const dy = (e.clientY - (r.top + r.height / 2)) * 0.24
  magneticX(Math.max(-8, Math.min(8, dx)))
  magneticY(Math.max(-6, Math.min(6, dy)))
}

function onMagneticLeave() {
  magneticX?.(0)
  magneticY?.(0)
}

// M4: 右侧待办队列丝滑自动巡航轮播（无重叠退场+上滑补位，悬停/聚焦即停）
function cycleAlertsOnce() {
  if (!motionEnabled.value || !autoRotate.value || alertsHovered.value || alertsFocused.value) return
  if (document.hidden || displayAlerts.value.length <= 3) return

  const firstEl = alertsListRef.value?.querySelector('.alert-item')
  if (!firstEl) return

  gsap.to(firstEl, {
    opacity: 0,
    y: -8,
    duration: 0.24,
    ease: 'power2.in',
    onComplete: () => {
      const [first, ...rest] = displayAlerts.value
      displayAlerts.value = [...rest, first]
      nextTick(() => {
        const items = alertsListRef.value?.querySelectorAll('.alert-item')
        if (!items?.length) return
        const lastEl = items[items.length - 1]
        gsap.set(items, { clearProps: 'opacity,transform' })
        gsap.fromTo(
          Array.from(items).slice(0, -1),
          { y: 10 },
          { y: 0, duration: 0.32, ease: 'power2.out', clearProps: 'transform' }
        )
        gsap.fromTo(
          lastEl,
          { opacity: 0, y: 12 },
          { opacity: 1, y: 0, duration: 0.34, ease: 'power2.out', clearProps: 'opacity,transform' }
        )
      })
    }
  })
}

function startAlertCarousel() {
  stopAlertCarousel()
  rotateTimer = window.setInterval(cycleAlertsOnce, 4500)
}

function stopAlertCarousel() {
  if (rotateTimer !== null) {
    window.clearInterval(rotateTimer)
    rotateTimer = null
  }
}

function toggleMotion() {
  setMotion(!motionEnabled.value)
  if (!motionEnabled.value) {
    onMagneticLeave()
  } else {
    nextTick(() => animateVisualData())
  }
}

// M2: 点击网格片区采用 GSAP Flip 平滑形变下钻
async function toggleGrid(gridId: number) {
  const zones = spatialGridRef.value?.querySelectorAll('.zone-tile')
  const state = motionEnabled.value && zones?.length ? Flip.getState(zones) : null
  selectedGridId.value = selectedGridId.value === gridId ? undefined : gridId
  await loadAll(false)
  if (state && zones?.length) {
    Flip.from(state, { duration: 0.45, ease: 'expo.inOut', simple: true })
  }
}

function selectGrid(gridId: number | undefined) {
  selectedGridId.value = gridId
  loadAll(false)
}

function goHandleAlert(alert: any) {
  if (alert.alertType === 'REVIEW_REQUIRED') {
    router.push('/admin/reviews')
  } else {
    router.push('/admin/orders?status=PENDING')
  }
}

function goBuildingDetail(gridId: number, buildingName: string) {
  router.push({ path: '/admin/elders', query: { gridId: String(gridId), buildingName } })
}

function setLight(val: boolean) {
  if (isLight.value === val) return
  isLight.value = val
  if (structureTab.value === 'sla') {
    nextTick(() => renderSlaEChart())
  }
}

async function loadAll(refresh = false) {
  const firstRun = !initialized.value
  loading.value = true
  loadError.value = ''
  try {
    const params: any = { refresh }
    if (selectedGridId.value) params.gridId = selectedGridId.value

    const [ov, es, tr, hm, sm, vr, la]: any = await Promise.all([
      dashboardApi.overview(params),
      dashboardApi.elderStructure(params),
      dashboardApi.orderTrend(params),
      dashboardApi.gridHeatmap({ refresh }),
      dashboardApi.slaMetrics(params),
      dashboardApi.volunteerRank({ refresh }),
      dashboardApi.liveAlerts(params)
    ])

    overview.value = ov.data || {}
    rawCareGroups.value = es.data?.careGroups || []
    rawAgeGroups.value = es.data?.ageGroups || []
    trendData.value = tr.data || {}
    categoryTotals.value = tr.data?.categoryTotals || []
    gridZones.value = hm.data?.grids || []
    sla.value = sm.data || {}
    rank.value = vr.data || {}
    liveAlerts.value = (la.data?.alerts || []).slice(0, 6)
    displayAlerts.value = [...liveAlerts.value]
    initialized.value = true

    await nextTick()
    animateKpiNumbers()
    if (firstRun) {
      playEntranceStagger()
    }
    animateVisualData()
  } catch (err: any) {
    loadError.value = err?.message || '社区态势数据拉取失败，请检查后端服务状态后重试。'
  } finally {
    loading.value = false
  }
}

watch(structureTab, async (tab) => {
  hoveredDonutName.value = ''
  lockedDonutName.value = ''
  if (tab !== 'sla' && slaChartInstance) {
    slaChartInstance.dispose()
    slaChartInstance = null
  }
  await nextTick()
  if (tab === 'sla') {
    renderSlaEChart()
  } else {
    animateVisualData()
  }
})

onMounted(async () => {
  initMagneticButton()
  startAlertCarousel()
  window.addEventListener('resize', handleWindowResize)
  try {
    const gRes: any = await systemApi.listGrids()
    grids.value = gRes.data || []
  } catch {
    // 网格列表失败由主 loadAll 统一反馈
  }
  await loadAll(false)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleWindowResize)
  stopAlertCarousel()
  gsap.killTweensOf(animatedKpi)
  if (slaChartInstance) {
    slaChartInstance.dispose()
    slaChartInstance = null
  }
})
</script>

<style scoped>
.desk-root {
  min-height: 100vh;
  width: 100%;
  background: var(--color-paper);
  color: var(--color-ink);
  font-family: var(--font-body);
  font-size: var(--text-md);
  line-height: 1.5;
  caret-color: var(--color-accent);
  scrollbar-color: var(--color-muted) var(--color-paper);
  transition: background-color var(--dur-short) var(--ease-out), color var(--dur-short) var(--ease-out);
}

.desk-shell {
  width: 100%;
  max-width: var(--container);
  margin-inline: auto;
  padding: var(--space-md) var(--gutter) var(--space-lg);
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

/* 通用 Bento 卡片容器（S1 便当盒 + M3 悬浮轻抬） */
.bento-surface,
.bento-card {
  background: var(--color-surface);
  color: var(--color-ink);
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-bento);
  transition: transform var(--dur-short) var(--ease-out),
    box-shadow var(--dur-short) var(--ease-out),
    border-color var(--dur-micro) var(--ease-out),
    background-color var(--dur-short) var(--ease-out);
}

/* 顶栏 */
.desk-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-sm);
  padding: var(--space-sm) var(--space-lg);
  border-top: 3px solid var(--color-accent);
}

.brand-cluster {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-wrap: wrap;
  min-width: 0;
}

.desk-wordmark {
  font-family: var(--font-display);
  font-size: var(--text-2xl);
  font-weight: var(--display-weight);
  letter-spacing: var(--tracking-display);
  line-height: 1;
  color: var(--color-accent);
  text-decoration: none;
  white-space: nowrap;
}

.desk-wordmark:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.brand-divider {
  width: var(--rule-hair);
  height: 22px;
  background: var(--color-rule);
}

.brand-title-wrap {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-wrap: wrap;
}

.desk-header h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: var(--text-lg);
  font-weight: var(--display-weight);
  letter-spacing: var(--tracking-display);
  color: var(--color-ink);
}

/* M5: 实时监测呼吸脉冲标 */
.live-status-chip {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  background: var(--color-success-soft);
  color: var(--color-success-soft-ink);
  font-size: var(--text-xs);
  font-weight: 600;
  white-space: nowrap;
}

.radar-dot {
  position: relative;
  width: 10px;
  height: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.radar-core {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-success);
  position: relative;
  z-index: 2;
}

.radar-ring {
  position: absolute;
  inset: -2px;
  border-radius: 50%;
  background: var(--color-success);
  opacity: 0.4;
  animation: radar-pulse 2.2s var(--ease-out) infinite;
}

.radar-dot--danger .radar-core,
.radar-dot--danger .radar-ring {
  background: var(--color-error);
}

.mini-pulse-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-error);
  margin-right: 5px;
  animation: soft-blink 1.8s ease-in-out infinite;
}

@keyframes radar-pulse {
  0% {
    transform: scale(0.7);
    opacity: 0.65;
  }
  70% {
    transform: scale(2.1);
    opacity: 0;
  }
  100% {
    transform: scale(2.1);
    opacity: 0;
  }
}

@keyframes soft-blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.35; }
}

.desk-root.is-motion-paused .radar-ring,
.desk-root.is-motion-paused .mini-pulse-dot {
  animation: none;
  opacity: 0;
}

.scope-pill {
  appearance: none;
  border: var(--rule-hair) solid var(--color-accent);
  background: var(--color-accent-soft);
  color: var(--color-accent-soft-ink);
  font-family: inherit;
  font-size: var(--text-xs);
  font-weight: 600;
  padding: 4px 12px;
  border-radius: var(--radius-pill);
  white-space: nowrap;
  cursor: pointer;
}

.header-controls {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  flex-wrap: wrap;
}

.select-wrap {
  display: inline-flex;
  align-items: center;
}

.desk-select {
  height: 38px;
  min-width: 176px;
  padding: 0 var(--space-sm);
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-control);
  background-color: var(--color-paper-2);
  color: var(--color-ink);
  font-family: inherit;
  font-size: var(--text-sm);
  cursor: pointer;
  outline: 2px solid transparent;
  outline-offset: -2px;
}

.desk-select:focus-visible {
  outline-color: var(--color-focus);
}

.mode-switch {
  display: inline-flex;
  align-items: center;
  height: 38px;
  padding: 3px;
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-control);
  background: var(--color-paper-2);
  gap: 2px;
}

.mode-switch--sm {
  height: 34px;
}

.mode-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 100%;
  border: none;
  background: transparent;
  color: var(--color-ink-2);
  font-family: inherit;
  font-size: var(--text-xs);
  font-weight: 500;
  padding: 0 10px;
  border-radius: 7px;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color var(--dur-micro) var(--ease-out), color var(--dur-micro) var(--ease-out);
}

.mode-btn.is-active {
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-weight: 600;
}

.mode-btn:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.desk-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-control);
  background: var(--color-paper-2);
  color: var(--color-ink);
  font-family: inherit;
  font-size: var(--text-sm);
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color var(--dur-micro) var(--ease-out), border-color var(--dur-micro) var(--ease-out);
}

.desk-btn:hover {
  background: var(--color-paper-3);
  border-color: var(--color-muted);
}

.desk-btn:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.desk-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.desk-btn--primary {
  background: var(--color-accent);
  border-color: var(--color-accent);
  color: var(--color-accent-ink);
}

.desk-btn--primary:hover {
  background: var(--color-accent-hover);
  border-color: var(--color-accent-hover);
}

.is-spinning {
  animation: spin-icon 0.9s linear infinite;
}

@keyframes spin-icon {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

/* 错误横幅 */
.desk-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-sm) var(--space-md);
  border: var(--rule-hair) solid var(--color-error);
  border-radius: var(--radius-inner);
  background: var(--color-error-soft);
  color: var(--color-error-soft-ink);
  font-size: var(--text-sm);
}

.error-left {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
}

.desk-main {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  transition: opacity var(--dur-micro) var(--ease-out);
}

.desk-main.is-refreshing {
  opacity: 0.78;
}

/* 语义胶囊标签 */
.state-tag {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  border-radius: var(--radius-pill);
  font-size: var(--text-xs);
  font-weight: 600;
  line-height: 1.5;
  white-space: nowrap;
}

.state-tag--blue {
  background: var(--color-accent-soft);
  color: var(--color-accent-soft-ink);
}

.state-tag--green {
  background: var(--color-success-soft);
  color: var(--color-success-soft-ink);
}

.state-tag--warn {
  background: var(--color-warn-soft);
  color: var(--color-warn-soft-ink);
}

.state-tag--danger {
  background: var(--color-error-soft);
  color: var(--color-error-soft-ink);
}

/* 第一层：4 列 Bento KPI */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-md);
}

.kpi-card {
  appearance: none;
  text-align: left;
  font-family: inherit;
  padding: var(--space-md) 20px;
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  min-width: 0;
}

.kpi-card--action {
  cursor: pointer;
}

.kpi-card--action:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-bento-hover);
  border-color: var(--color-accent-soft-ink);
}

.kpi-card--action:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-xs);
}

.kpi-title-row {
  display: inline-flex;
  align-items: center;
  gap: var(--space-xs);
  min-width: 0;
}

.icon-badge {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.icon-badge--blue { background: var(--color-accent-soft); color: var(--color-accent); }
.icon-badge--green { background: var(--color-success-soft); color: var(--color-success); }
.icon-badge--warn { background: var(--color-warn-soft); color: var(--color-warn); }
.icon-badge--danger { background: var(--color-error-soft); color: var(--color-error); }

.kpi-label {
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--color-ink-2);
  white-space: nowrap;
}

.kpi-figure {
  font-family: var(--font-display);
  font-size: var(--text-3xl);
  font-weight: var(--display-weight);
  letter-spacing: var(--tracking-display);
  line-height: 1.05;
  color: var(--color-ink);
  font-variant-numeric: tabular-nums;
}

.kpi-figure small {
  font-size: var(--text-sm);
  font-weight: 500;
  color: var(--color-muted);
  margin-left: 4px;
}

.kpi-meta {
  margin: 0;
  padding-top: var(--space-xs);
  border-top: var(--rule-hair) solid var(--color-rule-2);
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
}

.kpi-meta > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.kpi-meta dt {
  font-size: var(--text-xs);
  color: var(--color-muted);
}

.kpi-meta dd {
  margin: 0;
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--color-ink);
  font-variant-numeric: tabular-nums;
}

.kpi-link-text {
  color: var(--color-accent) !important;
  text-decoration: underline;
  text-underline-offset: 0.2em;
}

/* Bento 卡片标题栏 */
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-sm);
  padding-bottom: var(--space-sm);
  border-bottom: var(--rule-hair) solid var(--color-rule-2);
}

.card-head--tight {
  align-items: center;
}

.head-left {
  display: flex;
  align-items: flex-start;
  gap: var(--space-sm);
  min-width: 0;
}

.head-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.head-icon--warn { background: var(--color-warn-soft); color: var(--color-warn); }
.head-icon--green { background: var(--color-success-soft); color: var(--color-success); }

.card-head h2,
.plate-head h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: var(--text-md);
  font-weight: 700;
  color: var(--color-ink);
  line-height: 1.25;
}

.card-sub {
  margin: 3px 0 0;
  font-size: var(--text-xs);
  color: var(--color-muted);
}

/* 第二层：7:5 Bento */
.desk-mid {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  gap: var(--space-md);
  align-items: stretch;
}

.spatial-bento,
.alerts-bento {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  min-width: 0;
}

.heat-legend {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--text-xs);
  color: var(--color-muted);
  white-space: nowrap;
}

.heat-chip {
  width: 14px;
  height: 10px;
  border-radius: 3px;
  border: var(--rule-hair) solid var(--color-rule);
}

.heat-chip.is-h1 { background: var(--heat-1); }
.heat-chip.is-h2 { background: var(--heat-2); }
.heat-chip.is-h3 { background: var(--heat-3); }

/* G1 交互空间热力 2x2 网格 */
.spatial-matrix {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-sm);
  flex: 1;
}

.zone-tile {
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-inner);
  padding: var(--space-sm) var(--space-md);
  display: flex;
  flex-direction: column;
  gap: 10px;
  cursor: pointer;
  min-width: 0;
  transition: transform var(--dur-short) var(--ease-out),
    border-color var(--dur-micro) var(--ease-out),
    box-shadow var(--dur-short) var(--ease-out),
    background-color var(--dur-short) var(--ease-out);
}

.zone-tile.heat-1 { background: var(--heat-1); }
.zone-tile.heat-2 { background: var(--heat-2); }
.zone-tile.heat-3 { background: var(--heat-3); }

.zone-tile:hover {
  transform: translateY(-2px);
  border-color: var(--color-accent);
  box-shadow: var(--shadow-bento-hover);
}

.zone-tile.is-selected {
  border-color: var(--color-accent);
  box-shadow: inset 0 0 0 1px var(--color-accent), var(--shadow-bento-hover);
}

.zone-tile:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.zone-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-xs);
}

.zone-id-group {
  display: flex;
  align-items: baseline;
  gap: var(--space-xs);
  min-width: 0;
}

.zone-code {
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--color-accent);
  white-space: nowrap;
}

.zone-name {
  font-size: var(--text-sm);
  font-weight: 700;
  color: var(--color-ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.zone-summary {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: var(--text-xs);
  color: var(--color-ink-2);
  font-variant-numeric: tabular-nums;
}

.zone-summary strong {
  color: var(--color-ink);
  font-weight: 700;
  font-size: var(--text-sm);
}

.meter-track {
  height: 6px;
  background: var(--color-paper-3);
  border-radius: var(--radius-pill);
  overflow: hidden;
}

.meter-fill {
  height: 100%;
  width: 100%;
  background: var(--color-bar-sub);
  border-radius: var(--radius-pill);
  transform-origin: left center;
  transition: transform var(--dur-short) var(--ease-out);
}

.meter-fill.is-accent {
  background: var(--color-accent);
}

/* 12 楼栋微交互条 */
.building-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
  padding-top: var(--space-xs);
  border-top: var(--rule-hair) solid var(--color-rule);
  margin-top: auto;
}

.building-cell {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 5px 7px;
  border-radius: 8px;
  background: var(--color-surface);
  border: var(--rule-hair) solid var(--color-rule-2);
  min-width: 0;
  cursor: pointer;
  transition: border-color var(--dur-micro) var(--ease-out), transform var(--dur-micro) var(--ease-out);
}

.building-cell:hover {
  border-color: var(--color-accent);
  transform: translateY(-1px);
}

.building-cell.has-alert {
  border-color: var(--color-error-soft-ink);
}

.b-name-row {
  display: flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.b-icon {
  color: var(--color-muted);
  flex-shrink: 0;
}

.b-name {
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--color-ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.b-stat {
  font-size: 11.5px;
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
  display: flex;
  align-items: baseline;
  gap: 4px;
  flex-wrap: wrap;
}

.b-pending {
  font-style: normal;
  font-weight: 700;
  color: var(--color-error);
}

/* M4: 实时待办巡航队列 */
.alerts-head-right {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.mini-ctrl-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 9px;
  border: var(--rule-hair) solid var(--color-rule);
  border-radius: var(--radius-pill);
  background: var(--color-paper-2);
  color: var(--color-ink-2);
  font-family: inherit;
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.mini-ctrl-btn:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.empty-well {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: var(--space-sm);
  padding: var(--space-lg);
  color: var(--color-ink-2);
  font-size: var(--text-sm);
}

.empty-ok-icon {
  color: var(--color-success);
}

.alert-ledger {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.alert-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-sm);
  padding: 9px 11px;
  border-radius: 10px;
  border: var(--rule-hair) solid var(--color-rule-2);
  background: var(--color-paper-2);
  cursor: pointer;
  transition: border-color var(--dur-micro) var(--ease-out), background-color var(--dur-micro) var(--ease-out), transform var(--dur-micro) var(--ease-out);
}

.alert-item:hover {
  border-color: var(--color-accent);
  transform: translateX(2px);
}

.alert-item.is-spotlight {
  background: var(--color-accent-soft);
  border-color: var(--color-accent);
}

.alert-body {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.alert-topline {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.alert-svc {
  font-size: var(--text-sm);
  font-weight: 700;
  color: var(--color-ink);
}

.alert-loc {
  font-size: var(--text-xs);
  color: var(--color-ink-2);
}

.alert-elder {
  font-size: var(--text-xs);
  color: var(--color-muted);
}

.alert-reason {
  margin: 0;
  font-size: var(--text-xs);
  color: var(--color-muted);
  font-variant-numeric: tabular-nums;
}

.row-action-btn {
  appearance: none;
  height: 30px;
  padding: 0 11px;
  border: var(--rule-hair) solid var(--color-accent);
  border-radius: 8px;
  background: var(--color-surface);
  color: var(--color-accent);
  font-family: inherit;
  font-size: var(--text-xs);
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
  transition: background-color var(--dur-micro) var(--ease-out), color var(--dur-micro) var(--ease-out);
}

.row-action-btn:hover {
  background: var(--color-accent);
  color: var(--color-accent-ink);
}

.row-action-btn:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

/* 第三层：5:4:3 Bento 分析行 */
.desk-bottom {
  display: grid;
  grid-template-columns: minmax(0, 5fr) minmax(0, 4fr) minmax(0, 3fr);
  gap: var(--space-md);
  align-items: stretch;
}

.trend-bento,
.structure-bento {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

/* 顶部 3 维动态结论条 */
.trend-kpi-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.tk-cell {
  background: var(--color-paper-2);
  border: var(--rule-hair) solid var(--color-rule-2);
  border-radius: 10px;
  padding: 8px 11px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.tk-lbl {
  font-size: 11.5px;
  color: var(--color-muted);
  font-weight: 500;
}

.tk-val {
  display: inline-flex;
  align-items: baseline;
  gap: 3px;
  font-size: 16.5px;
  font-weight: 800;
  color: var(--color-ink);
  line-height: 1.2;
}

.tk-val small {
  font-size: 11px;
  font-weight: 600;
  color: var(--color-muted);
  margin-left: 2px;
}

.tk-val.is-up {
  color: var(--color-success);
}

.tk-val.is-down {
  color: var(--color-error);
}

.trend-legend-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.legend-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--text-xs);
  color: var(--color-ink-2);
  white-space: nowrap;
}

.cat-legend-btn {
  appearance: none;
  font-family: inherit;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 999px;
  border: var(--rule-hair) solid var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-ink-2);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 150ms var(--ease-out);
}

.cat-legend-btn:hover,
.cat-legend-btn.is-active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.cat-legend-btn.is-dim {
  opacity: 0.45;
}

.swatch {
  width: 9px;
  height: 9px;
  border-radius: 2px;
  display: inline-block;
}

.swatch--done { background: var(--color-accent); }
.swatch--active { background: var(--color-warn); }

.swatch-line {
  width: 14px;
  height: 3px;
  border-radius: 2px;
  background: var(--color-success);
  display: inline-block;
}

.svg-chart-wrap {
  position: relative;
  width: 100%;
  min-width: 0;
}

.trend-svg {
  width: 100%;
  height: auto;
  display: block;
}

.svg-gridline {
  stroke: var(--color-rule-2);
  stroke-width: 1;
}

.svg-active-band {
  fill: var(--color-accent-soft);
  opacity: 0.65;
}

.svg-crosshair {
  stroke: var(--color-accent);
  stroke-width: 1.2;
  stroke-dasharray: 3 3;
  opacity: 0.7;
}

.svg-axis-num {
  fill: var(--color-muted);
  font-family: var(--font-outlier);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.svg-rate-axis {
  fill: var(--color-success);
  font-family: var(--font-outlier);
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
}

.svg-axis-label {
  fill: var(--color-ink-2);
  font-family: var(--font-body);
  font-size: 12px;
  font-weight: 600;
}

.svg-axis-label.is-selected {
  fill: #ffffff;
}

.svg-month-pill {
  fill: var(--color-accent);
}

.svg-bar-val {
  fill: var(--color-ink);
  font-family: var(--font-outlier);
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.svg-hit-area {
  fill: transparent;
  cursor: pointer;
}

.svg-bar-done {
  fill: var(--color-accent);
  transition: opacity var(--dur-micro) var(--ease-out);
}

.svg-bar-active {
  fill: var(--color-warn);
  transition: opacity var(--dur-micro) var(--ease-out);
}

.svg-cat-seg {
  transition: opacity 180ms var(--ease-out);
}

.svg-bar-col:focus-visible {
  outline: none;
}

.svg-bar-col.is-hovered .svg-bar-done,
.svg-bar-col.is-hovered .svg-bar-active {
  filter: brightness(1.08);
}

.svg-rate-line {
  stroke: var(--color-success);
  stroke-width: 2.3;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.svg-rate-dot {
  fill: var(--color-surface);
  stroke: var(--color-success);
  stroke-width: 2.2;
  transition: r var(--dur-micro) var(--ease-out);
}

.svg-rate-dot.is-alert {
  stroke: var(--color-error);
}

.svg-rate-halo {
  fill: var(--color-error);
  opacity: 0.22;
  animation: soft-blink 1.8s ease-in-out infinite;
}

.desk-root.is-motion-paused .svg-rate-halo {
  animation: none;
}

/* 跟随式毛玻璃交互 Tooltip */
.chart-floating-tooltip {
  position: absolute;
  top: 4px;
  transform: translateX(-50%);
  min-width: 215px;
  padding: 9px 12px;
  border-radius: 10px;
  background: rgba(15, 23, 42, 0.92);
  backdrop-filter: blur(10px);
  color: #f8fafc;
  border: 1px solid rgba(255, 255, 255, 0.14);
  box-shadow: 0 12px 26px rgba(15, 23, 42, 0.26);
  pointer-events: none;
  z-index: 6;
  transition: left 140ms ease-out;
}

.tt-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  padding-bottom: 5px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
}

.tt-rate {
  font-size: 11.5px;
  font-weight: 700;
  color: #4ade80;
}

.tt-rate.is-alert {
  color: #fca5a5;
}

.tt-body {
  margin-top: 5px;
  font-size: 11.5px;
  color: #cbd5e1;
}

.tt-cats {
  margin-top: 6px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tt-cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.1);
  color: #ffffff;
}

.tt-cat-chip i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

/* 锁定月份后的 5 大类目构成拆解栏 */
.month-drill-bar {
  background: var(--color-accent-soft);
  border: var(--rule-hair) solid var(--color-accent);
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.md-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.md-title {
  font-size: 12.5px;
  color: var(--color-ink);
}

.md-actions {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.md-link-btn {
  appearance: none;
  border: none;
  background: var(--color-accent);
  color: #ffffff;
  font-family: inherit;
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  cursor: pointer;
}

.md-close-btn {
  appearance: none;
  border: none;
  background: transparent;
  color: var(--color-ink-2);
  width: 22px;
  height: 22px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.md-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.md-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--color-surface);
  border: var(--rule-hair) solid var(--color-rule);
  font-size: 11.5px;
  color: var(--color-ink-2);
}

.md-chip i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.md-chip strong {
  color: var(--color-ink);
}

/* 横向比例条（服务需求可点击） */
.prop-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 4px;
}

.prop-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.prop-item--interactive {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  background: var(--color-paper-2);
  border: var(--rule-hair) solid var(--color-rule-2);
  border-radius: 10px;
  padding: 9px 11px;
  cursor: pointer;
  transition: border-color 160ms var(--ease-out), transform 160ms var(--ease-out);
}

.prop-item--interactive:hover {
  border-color: var(--color-accent);
  transform: translateX(2px);
}

.prop-arrow {
  color: var(--color-muted);
}

.prop-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: var(--space-sm);
}

.prop-name {
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--color-ink);
}

.prop-val {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--text-sm);
  font-variant-numeric: tabular-nums;
}

.prop-pct {
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
  color: var(--color-muted);
}

/* 中：交互式 SVG 照护画像环形图 + 治理行动卡 */
.donut-stage {
  display: grid;
  grid-template-columns: 164px minmax(0, 1fr);
  gap: 16px;
  align-items: center;
  margin-block: auto;
}

.donut-canvas {
  position: relative;
  width: 164px;
  height: 164px;
}

.donut-svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.donut-bg-ring {
  stroke: var(--color-paper-3);
}

.donut-seg-wrap {
  cursor: pointer;
  transform-origin: 90px 90px;
  transition: transform 200ms var(--ease-out), opacity 180ms var(--ease-out);
}

.donut-seg-wrap:focus-visible {
  outline: none;
}

.donut-seg-wrap.is-active {
  transform: scale(1.05);
  filter: drop-shadow(0 4px 10px rgba(15, 23, 42, 0.2));
}

.donut-seg-wrap.is-dimmed {
  opacity: 0.34;
}

.donut-arc {
  transition: stroke-width 180ms var(--ease-out);
}

.donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
  text-align: center;
}

.dc-lbl {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--color-muted);
}

.dc-val {
  font-size: 26px;
  font-weight: 800;
  color: var(--color-ink);
  line-height: 1.1;
  margin-top: 2px;
}

.dc-val small {
  font-size: 12px;
  font-weight: 600;
  color: var(--color-muted);
  margin-left: 2px;
}

.dc-pct {
  margin-top: 3px;
  font-size: 11px;
  font-weight: 600;
  color: var(--color-accent);
}

.donut-legend {
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}

.tier-card {
  appearance: none;
  font-family: inherit;
  text-align: left;
  width: 100%;
  padding: 7px 10px;
  border-radius: 9px;
  border: var(--rule-hair) solid var(--color-rule-2);
  background: var(--color-paper-2);
  cursor: pointer;
  transition: all 160ms var(--ease-out);
}

.tier-card:hover,
.tier-card.is-active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  transform: translateX(2px);
}

.tc-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}

.tc-name-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--color-ink);
  white-space: nowrap;
}

.tc-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.tc-val {
  font-size: 11.5px;
  color: var(--color-muted);
  white-space: nowrap;
}

.tc-val b {
  color: var(--color-ink);
}

.tc-bar-track {
  margin-top: 5px;
  height: 4px;
  border-radius: 999px;
  background: var(--color-paper-3);
  overflow: hidden;
}

.tc-bar-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 320ms var(--ease-out);
}

.care-action-bar {
  margin-top: auto;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-paper-2);
  border: var(--rule-hair) solid var(--color-rule);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.cab-text {
  min-width: 0;
  flex: 1;
}

.cab-tag {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  margin-bottom: 3px;
}

.cab-text p {
  margin: 0;
  font-size: 12px;
  color: var(--color-ink-2);
  line-height: 1.45;
}

.cab-btn {
  appearance: none;
  font-family: inherit;
  flex-shrink: 0;
  border: none;
  background: var(--color-accent);
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
  padding: 7px 11px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  white-space: nowrap;
  transition: transform 150ms var(--ease-out), filter 150ms var(--ease-out);
}

.cab-btn:hover {
  filter: brightness(1.08);
  transform: translateY(-1px);
}

/* 右：中国红志愿互助红榜（红色绸缎金辉背景图 + 暖金冠名勋章 + 送红花点赞） */
.honor-plate.honor-plate--crimson {
  position: relative;
  overflow: hidden;
  background-color: #8b1518;
  background-image:
    linear-gradient(155deg, rgba(168, 22, 26, 0.52) 0%, rgba(127, 20, 24, 0.72) 56%, rgba(88, 12, 17, 0.88) 100%),
    url('/assets/real/honor-red-bg.svg');
  background-size: cover;
  background-position: center;
  color: #fffbeb;
  border: 1px solid rgba(251, 191, 36, 0.52);
  border-top: 3px solid #fbbf24;
  border-radius: var(--radius-card);
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  box-shadow: 0 12px 28px rgba(153, 27, 27, 0.28), inset 0 1px 0 rgba(254, 243, 199, 0.35);
}

.plate-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-xs);
  padding-bottom: 10px;
  border-bottom: 1px solid rgba(254, 243, 199, 0.22);
}

.plate-title-row {
  display: inline-flex;
  align-items: center;
  gap: 9px;
}

.honor-crown-badge {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: linear-gradient(135deg, #fde68a 0%, #f59e0b 100%);
  color: #7f1d1d;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 12px rgba(245, 158, 11, 0.35);
  flex-shrink: 0;
}

.plate-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 800;
  color: #ffffff;
  letter-spacing: 0.02em;
}

.plate-sub-mini {
  display: block;
  font-size: 11px;
  color: rgba(254, 243, 199, 0.82);
}

.honor-expand-btn {
  appearance: none;
  font-family: inherit;
  border: 1px solid rgba(253, 230, 138, 0.45);
  background: rgba(255, 255, 255, 0.12);
  color: #fef3c7;
  font-size: 11.5px;
  font-weight: 700;
  padding: 4px 9px;
  border-radius: 999px;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 150ms ease;
}

.honor-expand-btn:hover {
  background: rgba(253, 230, 138, 0.24);
}

.plate-sub {
  font-size: var(--text-xs);
  color: #fde68a;
  white-space: nowrap;
}

.honor-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
}

.honor-list.is-expanded {
  max-height: 315px;
  overflow-y: auto;
  padding-right: 3px;
}

.honor-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 9px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(254, 243, 199, 0.12);
  cursor: pointer;
  transition: background-color 160ms var(--ease-out), transform 160ms var(--ease-out), border-color 160ms var(--ease-out);
}

.honor-row:hover {
  background: rgba(255, 255, 255, 0.16);
  border-color: rgba(253, 230, 138, 0.48);
  transform: translateX(2px);
}

.honor-row.is-top1 {
  background: linear-gradient(90deg, rgba(251, 191, 36, 0.22) 0%, rgba(255, 255, 255, 0.1) 100%);
  border-color: rgba(253, 230, 138, 0.5);
}

.honor-medal {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-outlier);
  font-size: 11px;
  font-weight: 800;
  flex-shrink: 0;
}

.honor-medal.is-gold {
  background: linear-gradient(135deg, #fef08a 0%, #f59e0b 100%);
  color: #78350f;
  box-shadow: 0 2px 8px rgba(245, 158, 11, 0.45);
}

.honor-medal.is-silver {
  background: linear-gradient(135deg, #f8fafc 0%, #cbd5e1 100%);
  color: #334155;
}

.honor-medal.is-bronze {
  background: linear-gradient(135deg, #fed7aa 0%, #d97706 100%);
  color: #7c2d12;
}

.honor-medal.is-plain {
  background: rgba(255, 255, 255, 0.14);
  color: #fde68a;
}

.honor-person {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.honor-name-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.honor-person strong {
  font-size: 13.5px;
  font-weight: 700;
  color: #ffffff;
}

.honor-person .champ-tag {
  font-size: 10.5px;
  font-weight: 800;
  padding: 1px 7px;
  border-radius: 999px;
  background: #fef08a;
  color: #7f1d1d;
  line-height: 1.4;
}

.honor-person span {
  font-size: 11px;
  color: rgba(254, 243, 199, 0.8);
  font-variant-numeric: tabular-nums;
}

.honor-progress-track {
  margin-top: 2px;
  height: 3.5px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  overflow: hidden;
}

.honor-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #fde68a 0%, #f59e0b 100%);
}

.honor-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  flex-shrink: 0;
}

.honor-hours {
  font-family: var(--font-outlier);
  font-size: 13.5px;
  font-weight: 800;
  color: #fde68a;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.flower-btn {
  appearance: none;
  font-family: inherit;
  border: 1px solid rgba(253, 230, 138, 0.35);
  background: rgba(255, 255, 255, 0.12);
  color: #fef3c7;
  font-size: 11px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 999px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  transition: background-color 140ms ease, transform 140ms ease;
}

.flower-btn:hover,
.flower-btn.is-cheered {
  background: #f59e0b;
  border-color: #fde68a;
  color: #450a0a;
}

.plate-foot {
  padding-top: 9px;
  border-top: 1px solid rgba(254, 243, 199, 0.22);
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: var(--text-xs);
  color: rgba(254, 243, 199, 0.86);
  font-variant-numeric: tabular-nums;
}

.plate-foot strong {
  color: #fde68a;
  font-weight: 800;
}

/* 社区助老榜样电子荣誉卡弹窗 */
.cert-dialog-head {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 800;
  color: #991b1b;
}

.honor-cert-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cert-banner {
  border-radius: 14px;
  padding: 20px 18px;
  text-align: center;
  color: #ffffff;
  background-color: #991b1b;
  background-image:
    linear-gradient(145deg, rgba(185, 28, 28, 0.72), rgba(115, 18, 18, 0.92)),
    url('/assets/real/honor-red-bg.svg');
  background-size: cover;
  border: 1.5px solid #fbbf24;
}

.cert-rank-pill {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 999px;
  background: #fde68a;
  color: #7f1d1d;
  font-size: 12px;
  font-weight: 800;
}

.cert-banner h3 {
  margin: 10px 0 4px;
  font-size: 24px;
  font-weight: 800;
}

.cert-title {
  margin: 0;
  font-size: 13.5px;
  color: #fef3c7;
}

.cert-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.cs-box {
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 10px;
  padding: 10px 8px;
  text-align: center;
}

.cs-box span {
  display: block;
  font-size: 11.5px;
  color: #92400e;
}

.cs-box strong {
  display: block;
  margin-top: 4px;
  font-size: 20px;
  font-weight: 800;
  color: #991b1b;
}

.cs-box small {
  font-size: 12px;
  margin-left: 2px;
}

.cert-extra {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: #475569;
  padding: 8px 12px;
  border-radius: 8px;
  background: #f8fafc;
}

.cert-extra b {
  color: #0f172a;
}

.cert-actions {
  display: flex;
  gap: 10px;
}

.cert-flower-btn {
  appearance: none;
  font-family: inherit;
  flex: 1;
  height: 42px;
  border-radius: 10px;
  border: none;
  background: linear-gradient(135deg, #dc2626 0%, #991b1b 100%);
  color: #fef3c7;
  font-size: 14px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
}

.cert-link-btn {
  appearance: none;
  font-family: inherit;
  height: 42px;
  padding: 0 16px;
  border-radius: 10px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #1e40af;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
}

/* ECharts 5 服务口碑星级分布与 SLA 履约子面板 */
.sla-echarts-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.sla-mini-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.sla-chip {
  background: var(--color-paper-2);
  border: 1px solid var(--color-rule);
  border-radius: 10px;
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.sla-chip span {
  font-size: 11px;
  color: var(--color-muted);
}

.sla-chip strong {
  font-size: 16px;
  font-weight: 800;
  color: var(--color-ink);
}

.sla-chip strong small {
  font-size: 11px;
  font-weight: 600;
  margin-left: 2px;
}

.sla-chip strong.is-ok {
  color: var(--color-ok);
}

.sla-chip strong.is-warn {
  color: var(--color-warn);
}

.sla-echarts-canvas {
  width: 100%;
  height: 176px;
}

:deep(.tribute-plus-one) {
  position: absolute;
  top: -10px;
  right: 4px;
  font-size: 12px;
  font-weight: 800;
  color: #fde047;
  pointer-events: none;
  text-shadow: 0 2px 6px rgba(127, 29, 29, 0.55);
}

/* M7: 丝滑微光骨架屏 */
.skel-shimmer {
  background: linear-gradient(90deg, var(--color-paper-2) 25%, var(--color-paper-3) 50%, var(--color-paper-2) 75%);
  background-size: 200% 100%;
  animation: shimmer-wave 1.35s ease-in-out infinite;
  border-radius: 8px;
}

@keyframes shimmer-wave {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

.skel-num { display: inline-block; width: 92px; height: 34px; }
.spatial-skeleton { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-sm); }
.skel-quad { height: 148px; }
.alerts-skeleton { display: flex; flex-direction: column; gap: 10px; }
.skel-row { height: 52px; }

/* 响应式断电 */
@media (max-width: 1220px) {
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .desk-mid,
  .desk-bottom { grid-template-columns: minmax(0, 1fr); }
}

@media (max-width: 640px) {
  .desk-shell { padding: var(--space-sm); }
  .kpi-grid,
  .spatial-matrix { grid-template-columns: minmax(0, 1fr); }
  .donut-stage { grid-template-columns: 1fr; justify-items: center; }
  .trend-kpi-strip { grid-template-columns: 1fr; }
}

@media (prefers-reduced-motion: reduce) {
  .radar-ring,
  .mini-pulse-dot,
  .svg-rate-halo,
  .skel-shimmer,
  .is-spinning {
    animation: none !important;
  }
  .bento-card,
  .zone-tile,
  .building-cell,
  .alert-item,
  .donut-seg-wrap {
    transition-duration: 0.01ms !important;
  }
}
</style>
